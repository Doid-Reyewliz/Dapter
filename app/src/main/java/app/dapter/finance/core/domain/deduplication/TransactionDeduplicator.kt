package app.dapter.finance.core.domain.deduplication

import android.content.Context
import android.content.SharedPreferences
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Collections
import java.util.Locale
import kotlin.math.abs

enum class TransactionChannel {
    PUSH,
    SMS,
    STATEMENT,
    MANUAL
}

/**
 * Incoming candidate transaction extracted from SMS, Push notification, or statement scan.
 */
data class DeduplicationCandidate(
    val id: Long = 0L,
    val amount: Double,
    val currency: String = "KZT",
    val merchant: String,
    val timestampMillis: Long,
    val type: TransactionType = TransactionType.EXPENSE,
    val accountId: Long? = null,
    val cardLastFour: String? = null,
    val balanceAfter: Double? = null,
    val channel: TransactionChannel = TransactionChannel.SMS,
    val rawText: String? = null,
    val suggestedCategoryId: Long = 4L
)

/**
 * Snapshot of an already-persisted transaction used for cross-channel matching and balance enrichment.
 */
data class ExistingTransactionSnapshot(
    val id: Long,
    val amount: Double,
    val currency: String = "KZT",
    val merchant: String,
    val timestampMillis: Long,
    val type: TransactionType = TransactionType.EXPENSE,
    val accountId: Long? = null,
    val cardLastFour: String? = null,
    val balanceAfter: Double? = null,
    val channel: TransactionChannel = TransactionChannel.PUSH
)

fun Transaction.toDeduplicationSnapshot(
    cardLastFour: String? = null,
    balanceAfter: Double? = null,
    channel: TransactionChannel = if (isAutoCaptured) TransactionChannel.PUSH else TransactionChannel.MANUAL
): ExistingTransactionSnapshot = ExistingTransactionSnapshot(
    id = id,
    amount = amount,
    currency = currency,
    merchant = merchant,
    timestampMillis = timestamp,
    type = type,
    accountId = accountId,
    cardLastFour = cardLastFour,
    balanceAfter = balanceAfter,
    channel = channel
)

/**
 * Enrichment emitted when a duplicate from a secondary channel (e.g. SMS) carries [newBalanceAfter]
 * for an existing transaction (e.g. Push) that previously lacked balance metadata.
 */
data class BalanceEnrichment(
    val existingTransactionId: Long,
    val existingAccountId: Long?,
    val cardLastFour: String?,
    val newBalanceAfter: Double,
    val matchedCandidate: DeduplicationCandidate
)

data class DeduplicationResult(
    val uniqueToInsert: List<DeduplicationCandidate>,
    val skippedAsDuplicate: List<DeduplicationCandidate>,
    val skippedAsDeletedTombstone: List<DeduplicationCandidate>,
    val balanceEnrichments: List<BalanceEnrichment>
)

/**
 * Storage contract for tombstone hashes of user-deleted transactions (`deleted_transaction_hashes`).
 */
interface DeletedTransactionHashStore {
    fun addHash(hash: String)
    fun containsHash(hash: String): Boolean
    fun getAllHashes(): Set<String>
    fun removeHash(hash: String)
    fun clear()
    fun pruneExpired(
        maxAgeMillis: Long = TransactionDeduplicator.DEFAULT_TOMBSTONE_TTL_MS,
        maxEntries: Int = TransactionDeduplicator.DEFAULT_MAX_TOMBSTONES,
        nowMillis: Long = System.currentTimeMillis()
    ): Int = 0
}

/**
 * Thread-safe in-memory tombstone store suitable for pure JVM unit tests.
 */
class InMemoryDeletedHashStore(
    initialHashes: Collection<String> = emptyList()
) : DeletedTransactionHashStore {
    private val hashes: MutableSet<String> = Collections.synchronizedSet(HashSet(initialHashes))

    override fun addHash(hash: String) {
        hashes.add(hash)
    }

    override fun containsHash(hash: String): Boolean = hashes.contains(hash)

    override fun getAllHashes(): Set<String> = synchronized(hashes) { hashes.toSet() }

    override fun removeHash(hash: String) {
        hashes.remove(hash)
    }

    override fun clear() {
        hashes.clear()
    }
}

/**
 * Android [SharedPreferences]-backed tombstone store using the `deleted_transaction_hashes` key.
 */
class SharedPreferencesDeletedHashStore(
    private val prefs: SharedPreferences,
    private val key: String = TransactionDeduplicator.KEY_DELETED_HASHES,
    private val timestampsKey: String = TransactionDeduplicator.KEY_DELETED_HASH_TIMESTAMPS
) : DeletedTransactionHashStore {

    constructor(
        context: Context,
        prefsName: String = TransactionDeduplicator.PREFS_NAME,
        key: String = TransactionDeduplicator.KEY_DELETED_HASHES
    ) : this(
        prefs = context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE),
        key = key,
        timestampsKey = TransactionDeduplicator.KEY_DELETED_HASH_TIMESTAMPS
    )

    private val lock = Any()

    override fun addHash(hash: String) {
        synchronized(lock) {
            val current = HashSet(prefs.getStringSet(key, emptySet()) ?: emptySet())
            val timestamps = loadTimestampsLocked()
            val nowSec = System.currentTimeMillis() / 1000L
            val changed = current.add(hash)
            timestamps[hash] = nowSec

            // Enforce bounded size so SharedPreferences XML never grows without limit
            if (current.size > TransactionDeduplicator.DEFAULT_MAX_TOMBSTONES) {
                val sortedOldest = current.sortedBy { timestamps[it] ?: 0L }
                val excess = current.size - TransactionDeduplicator.DEFAULT_MAX_TOMBSTONES
                for (old in sortedOldest.take(excess)) {
                    current.remove(old)
                    timestamps.remove(old)
                }
            }

            if (changed || timestamps.containsKey(hash)) {
                saveLocked(current, timestamps)
            }
        }
    }

    override fun containsHash(hash: String): Boolean = synchronized(lock) {
        prefs.getStringSet(key, emptySet())?.contains(hash) == true
    }

    override fun getAllHashes(): Set<String> = synchronized(lock) {
        HashSet(prefs.getStringSet(key, emptySet()) ?: emptySet())
    }

    override fun removeHash(hash: String) {
        synchronized(lock) {
            val current = HashSet(prefs.getStringSet(key, emptySet()) ?: emptySet())
            val timestamps = loadTimestampsLocked()
            val removedHash = current.remove(hash)
            val removedTs = timestamps.remove(hash) != null
            if (removedHash || removedTs) {
                saveLocked(current, timestamps)
            }
        }
    }

    override fun clear() {
        synchronized(lock) {
            prefs.edit().remove(key).remove(timestampsKey).apply()
        }
    }

    override fun pruneExpired(maxAgeMillis: Long, maxEntries: Int, nowMillis: Long): Int = synchronized(lock) {
        val current = HashSet(prefs.getStringSet(key, emptySet()) ?: emptySet())
        if (current.isEmpty()) return@synchronized 0

        val timestamps = loadTimestampsLocked()
        val nowSec = nowMillis / 1000L
        val cutoffSec = (nowMillis - maxAgeMillis.coerceAtLeast(0L)) / 1000L
        var removedCount = 0

        // Backfill missing timestamps for legacy entries so they expire gracefully on future runs
        var backfilled = false
        for (h in current) {
            if (!timestamps.containsKey(h)) {
                timestamps[h] = nowSec
                backfilled = true
            }
        }

        val iterator = current.iterator()
        while (iterator.hasNext()) {
            val h = iterator.next()
            val ts = timestamps[h] ?: nowSec
            if (ts < cutoffSec) {
                iterator.remove()
                timestamps.remove(h)
                removedCount++
            }
        }

        val cap = maxEntries.coerceAtLeast(1)
        if (current.size > cap) {
            val excess = current.size - cap
            val oldest = current.sortedBy { timestamps[it] ?: 0L }.take(excess)
            for (h in oldest) {
                current.remove(h)
                timestamps.remove(h)
                removedCount++
            }
        }

        // Remove orphaned timestamp records
        timestamps.keys.retainAll(current)

        if (removedCount > 0 || backfilled) {
            saveLocked(current, timestamps)
        }
        removedCount
    }

    private fun loadTimestampsLocked(): MutableMap<String, Long> {
        val raw = prefs.getString(timestampsKey, null) ?: return mutableMapOf()
        val map = mutableMapOf<String, Long>()
        for (entry in raw.split(',')) {
            val idx = entry.indexOf(':')
            if (idx > 0 && idx < entry.length - 1) {
                val h = entry.substring(0, idx)
                val ts = entry.substring(idx + 1).toLongOrNull()
                if (ts != null) map[h] = ts
            }
        }
        return map
    }

    private fun saveLocked(hashes: Set<String>, timestamps: Map<String, Long>) {
        val encoded = timestamps.entries.joinToString(",") { "${it.key}:${it.value}" }
        prefs.edit()
            .putStringSet(key, hashes)
            .putString(timestampsKey, encoded)
            .apply()
    }
}

/**
 * Cross-channel transaction deduplicator (SMS + Push + Statement) with `balanceAfter`
 * enrichment and tombstone suppression for deleted transactions.
 */
class TransactionDeduplicator(
    private val tombstoneStore: DeletedTransactionHashStore = InMemoryDeletedHashStore()
) {

    fun markDeleted(
        amount: Double,
        merchant: String,
        timestampMillis: Long
    ): String {
        val hash = computeTombstoneHash(amount, merchant, timestampMillis)
        tombstoneStore.addHash(hash)
        return hash
    }

    fun markDeleted(transaction: Transaction): String =
        markDeleted(transaction.amount, transaction.merchant, transaction.timestamp)

    fun markDeleted(snapshot: ExistingTransactionSnapshot): String =
        markDeleted(snapshot.amount, snapshot.merchant, snapshot.timestampMillis)

    fun isDeletedTombstone(
        amount: Double,
        merchant: String,
        timestampMillis: Long,
        bucketTolerance: Long = DEDUP_WINDOW_MS / 60_000L
    ): Boolean {
        val baseBucket = timestampMillis / 60_000L
        val radius = bucketTolerance.coerceAtLeast(0L)
        for (delta in -radius..radius) {
            val hash = computeTombstoneHashForBucket(amount, merchant, baseBucket + delta)
            if (tombstoneStore.containsHash(hash)) {
                return true
            }
        }
        return false
    }

    fun isDeletedTombstone(transaction: Transaction): Boolean =
        isDeletedTombstone(transaction.amount, transaction.merchant, transaction.timestamp)

    fun isDeletedTombstone(candidate: DeduplicationCandidate): Boolean =
        isDeletedTombstone(candidate.amount, candidate.merchant, candidate.timestampMillis)

    fun getDeletedHashes(): Set<String> = tombstoneStore.getAllHashes()

    fun clearDeletedHashes() = tombstoneStore.clear()

    fun pruneExpiredTombstones(
        maxAgeMillis: Long = DEFAULT_TOMBSTONE_TTL_MS,
        maxEntries: Int = DEFAULT_MAX_TOMBSTONES,
        nowMillis: Long = System.currentTimeMillis()
    ): Int = tombstoneStore.pruneExpired(maxAgeMillis, maxEntries, nowMillis)

    /**
     * Checks [incoming] against [existing]; if it is a duplicate, returns an enriched snapshot
     * (filling [ExistingTransactionSnapshot.balanceAfter] if missing) and `true`.
     */
    fun mergeOrEnrich(
        existing: ExistingTransactionSnapshot,
        incoming: DeduplicationCandidate,
        windowMillis: Long = DEDUP_WINDOW_MS
    ): Pair<ExistingTransactionSnapshot, Boolean> {
        if (!isCrossChannelDuplicate(existing, incoming, windowMillis)) {
            return existing to false
        }
        val enrichedBalance = existing.balanceAfter ?: incoming.balanceAfter
        val enrichedCard = existing.cardLastFour ?: incoming.cardLastFour
        return existing.copy(
            balanceAfter = enrichedBalance,
            cardLastFour = enrichedCard
        ) to true
    }

    /**
     * Filters [candidates] against deleted tombstones and [existingTransactions] (and earlier
     * accepted candidates in the same batch), emitting [BalanceEnrichment] records whenever a
     * duplicate SMS/secondary entry supplies `balanceAfter` for an existing record lacking one.
     */
    fun deduplicateAndFilter(
        candidates: List<DeduplicationCandidate>,
        existingTransactions: List<ExistingTransactionSnapshot> = emptyList(),
        windowMillis: Long = DEDUP_WINDOW_MS
    ): DeduplicationResult {
        val workingSnapshots = existingTransactions.toMutableList()
        val uniqueToInsert = ArrayList<DeduplicationCandidate>()
        val skippedAsDuplicate = ArrayList<DeduplicationCandidate>()
        val skippedAsDeletedTombstone = ArrayList<DeduplicationCandidate>()
        val balanceEnrichments = ArrayList<BalanceEnrichment>()

        for (candidate in candidates) {
            if (isDeletedTombstone(candidate)) {
                skippedAsDeletedTombstone.add(candidate)
                continue
            }

            var matchedIndex = -1
            for (i in workingSnapshots.indices) {
                if (isCrossChannelDuplicate(workingSnapshots[i], candidate, windowMillis)) {
                    matchedIndex = i
                    break
                }
            }

            if (matchedIndex >= 0) {
                val existing = workingSnapshots[matchedIndex]
                if (existing.balanceAfter == null && candidate.balanceAfter != null) {
                    workingSnapshots[matchedIndex] = existing.copy(
                        balanceAfter = candidate.balanceAfter,
                        cardLastFour = existing.cardLastFour ?: candidate.cardLastFour
                    )
                    balanceEnrichments.add(
                        BalanceEnrichment(
                            existingTransactionId = existing.id,
                            existingAccountId = existing.accountId,
                            cardLastFour = candidate.cardLastFour ?: existing.cardLastFour,
                            newBalanceAfter = candidate.balanceAfter,
                            matchedCandidate = candidate
                        )
                    )
                }
                skippedAsDuplicate.add(candidate)
            } else {
                uniqueToInsert.add(candidate)
                workingSnapshots.add(
                    ExistingTransactionSnapshot(
                        id = candidate.id,
                        amount = candidate.amount,
                        currency = candidate.currency,
                        merchant = candidate.merchant,
                        timestampMillis = candidate.timestampMillis,
                        type = candidate.type,
                        accountId = candidate.accountId,
                        cardLastFour = candidate.cardLastFour,
                        balanceAfter = candidate.balanceAfter,
                        channel = candidate.channel
                    )
                )
            }
        }

        return DeduplicationResult(
            uniqueToInsert = uniqueToInsert,
            skippedAsDuplicate = skippedAsDuplicate,
            skippedAsDeletedTombstone = skippedAsDeletedTombstone,
            balanceEnrichments = balanceEnrichments
        )
    }

    fun deduplicateTransactions(
        candidates: List<DeduplicationCandidate>,
        existingTransactions: List<Transaction>,
        windowMillis: Long = DEDUP_WINDOW_MS
    ): DeduplicationResult = deduplicateAndFilter(
        candidates = candidates,
        existingTransactions = existingTransactions.map { it.toDeduplicationSnapshot() },
        windowMillis = windowMillis
    )

    companion object {
        const val DEDUP_WINDOW_MS: Long = 180_000L
        const val AMOUNT_EPSILON: Double = 0.01
        const val PREFS_NAME: String = "dapter_dedup_prefs"
        const val KEY_DELETED_HASHES: String = "deleted_transaction_hashes"
        const val KEY_DELETED_HASH_TIMESTAMPS: String = "deleted_transaction_hash_timestamps"
        const val DEFAULT_TOMBSTONE_TTL_MS: Long = 90L * 24L * 60L * 60L * 1000L
        const val DEFAULT_MAX_TOMBSTONES: Int = 1000

        private val GENERIC_MERCHANT_PLACEHOLDERS = setOf(
            "", "платеж", "банковская операция", "покупка", "перевод", "пополнение", "unknown"
        )

        fun inMemory(initialHashes: Collection<String> = emptyList()): TransactionDeduplicator =
            TransactionDeduplicator(InMemoryDeletedHashStore(initialHashes))

        fun fromSharedPreferences(context: Context): TransactionDeduplicator =
            TransactionDeduplicator(SharedPreferencesDeletedHashStore(context))

        fun isWithinWindow(
            t1Millis: Long,
            t2Millis: Long,
            windowMillis: Long = DEDUP_WINDOW_MS
        ): Boolean = abs(t1Millis - t2Millis) <= windowMillis

        fun isSameAmount(a1: Double, a2: Double): Boolean = abs(a1 - a2) < AMOUNT_EPSILON

        fun normalizeMerchant(merchant: String): String {
            val cleaned = merchant
                .replace('\u00A0', ' ')
                .replace('\u202F', ' ')
                .trim()
                .trim('"', '\'', '«', '»', '.', ',', ';', ':')
                .lowercase(Locale.ROOT)

            val sb = StringBuilder(cleaned.length)
            var lastWasSpace = false
            for (ch in cleaned) {
                if (ch.isWhitespace()) {
                    if (!lastWasSpace) {
                        sb.append(' ')
                        lastWasSpace = true
                    }
                } else {
                    sb.append(ch)
                    lastWasSpace = false
                }
            }
            return sb.toString().trim()
        }

        fun normalizeCardLastFour(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val digits = raw.filter { it.isDigit() }
            return when {
                digits.length >= 4 -> digits.takeLast(4)
                digits.isNotEmpty() -> digits
                else -> null
            }
        }

        fun computeCanonicalKey(
            amount: Double,
            merchant: String,
            timestampMillis: Long
        ): String = computeCanonicalKeyForBucket(
            amount = amount,
            merchant = merchant,
            minuteBucket = timestampMillis / 60_000L
        )

        fun computeTombstoneHash(
            amount: Double,
            merchant: String,
            timestampMillis: Long
        ): String = sha256(computeCanonicalKey(amount, merchant, timestampMillis))

        private fun computeCanonicalKeyForBucket(
            amount: Double,
            merchant: String,
            minuteBucket: Long
        ): String {
            val formattedAmount = String.format(Locale.US, "%.2f", abs(amount))
            val normMerchant = normalizeMerchant(merchant)
            return "$formattedAmount|$normMerchant|$minuteBucket"
        }

        private fun computeTombstoneHashForBucket(
            amount: Double,
            merchant: String,
            minuteBucket: Long
        ): String = sha256(computeCanonicalKeyForBucket(amount, merchant, minuteBucket))

        fun sha256(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val bytes = digest.digest(input.toByteArray(StandardCharsets.UTF_8))
            val hexChars = CharArray(bytes.size * 2)
            val alphabet = "0123456789abcdef"
            for (i in bytes.indices) {
                val v = bytes[i].toInt() and 0xFF
                hexChars[i * 2] = alphabet[v ushr 4]
                hexChars[i * 2 + 1] = alphabet[v and 0x0F]
            }
            return String(hexChars)
        }

        fun isCrossChannelDuplicate(
            first: ExistingTransactionSnapshot,
            second: DeduplicationCandidate,
            windowMillis: Long = DEDUP_WINDOW_MS
        ): Boolean {
            if (!isWithinWindow(first.timestampMillis, second.timestampMillis, windowMillis)) return false
            if (!isSameAmount(first.amount, second.amount)) return false
            if (first.type != second.type) return false
            if (first.currency.isNotBlank() && second.currency.isNotBlank() &&
                !first.currency.equals(second.currency, ignoreCase = true)
            ) {
                return false
            }

            val card1 = normalizeCardLastFour(first.cardLastFour)
            val card2 = normalizeCardLastFour(second.cardLastFour)
            if (card1 != null && card2 != null && card1 != card2) {
                return false
            }

            if (first.accountId != null && second.accountId != null && first.accountId != second.accountId) {
                return false
            }

            return areMerchantsCompatible(
                merchant1 = first.merchant,
                merchant2 = second.merchant,
                sameAccountOrCard = (card1 != null && card1 == card2) ||
                    (first.accountId != null && first.accountId == second.accountId)
            )
        }

        private fun areMerchantsCompatible(
            merchant1: String,
            merchant2: String,
            sameAccountOrCard: Boolean
        ): Boolean {
            val norm1 = normalizeMerchant(merchant1)
            val norm2 = normalizeMerchant(merchant2)

            if (norm1 == norm2) return true

            val isGeneric1 = norm1 in GENERIC_MERCHANT_PLACEHOLDERS
            val isGeneric2 = norm2 in GENERIC_MERCHANT_PLACEHOLDERS
            if ((isGeneric1 || isGeneric2) && sameAccountOrCard) {
                return true
            }

            if (norm1.length >= 3 && norm2.length >= 3) {
                if (norm1.contains(norm2) || norm2.contains(norm1)) {
                    return true
                }
            }

            return false
        }
    }
}
