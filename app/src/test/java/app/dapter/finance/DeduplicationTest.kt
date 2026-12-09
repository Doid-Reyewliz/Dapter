package app.dapter.finance

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.core.domain.deduplication.DeduplicationCandidate
import app.dapter.finance.core.domain.deduplication.ExistingTransactionSnapshot
import app.dapter.finance.core.domain.deduplication.TransactionChannel
import app.dapter.finance.core.domain.deduplication.TransactionDeduplicator
import app.dapter.finance.core.sms.RawSmsMessage
import app.dapter.finance.core.sms.SmsInboxScanner
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.parser.CustomRuleEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DeduplicationTest {

    @Test
    fun crossChannelDeduplication_respectsThreeMinuteWindow() {
        assertEquals(180_000L, TransactionDeduplicator.DEDUP_WINDOW_MS)
        val deduplicator = TransactionDeduplicator.inMemory()
        val pushTime = 1_700_000_000_000L

        val existingPush = ExistingTransactionSnapshot(
            id = 101L,
            amount = 4_550.0,
            currency = "KZT",
            merchant = "Magnum Cash&Carry",
            timestampMillis = pushTime,
            type = TransactionType.EXPENSE,
            accountId = 1L,
            cardLastFour = "1234",
            balanceAfter = null,
            channel = TransactionChannel.PUSH
        )

        val withinWindowSms = DeduplicationCandidate(
            amount = 4_550.0,
            currency = "KZT",
            merchant = "Magnum",
            timestampMillis = pushTime + 120_000L, // +2 minutes <= 180_000L
            type = TransactionType.EXPENSE,
            accountId = 1L,
            cardLastFour = "1234",
            balanceAfter = null,
            channel = TransactionChannel.SMS
        )

        val exactBoundarySms = withinWindowSms.copy(
            timestampMillis = pushTime + TransactionDeduplicator.DEDUP_WINDOW_MS
        )

        val outsideWindowSms = withinWindowSms.copy(
            timestampMillis = pushTime + TransactionDeduplicator.DEDUP_WINDOW_MS + 1L
        )

        val result = deduplicator.deduplicateAndFilter(
            candidates = listOf(withinWindowSms, exactBoundarySms, outsideWindowSms),
            existingTransactions = listOf(existingPush)
        )

        assertEquals(2, result.skippedAsDuplicate.size)
        assertEquals(listOf(outsideWindowSms), result.uniqueToInsert)
        assertTrue(result.skippedAsDeletedTombstone.isEmpty())
    }

    @Test
    fun balanceEnrichment_populatesMissingBalanceWithoutCreatingDuplicate() {
        val deduplicator = TransactionDeduplicator.inMemory()
        val pushTime = 1_700_000_600_000L

        val pushWithoutBalance = ExistingTransactionSnapshot(
            id = 202L,
            amount = 12_900.0,
            currency = "KZT",
            merchant = "Yandex Go",
            timestampMillis = pushTime,
            accountId = 2L,
            cardLastFour = "8899",
            balanceAfter = null,
            channel = TransactionChannel.PUSH
        )

        val smsWithBalance = DeduplicationCandidate(
            amount = 12_900.0,
            currency = "KZT",
            merchant = "YANDEX GO",
            timestampMillis = pushTime + 45_000L,
            accountId = 2L,
            cardLastFour = "8899",
            balanceAfter = 184_320.50,
            channel = TransactionChannel.SMS
        )

        val (mergedSnapshot, isDup) = deduplicator.mergeOrEnrich(pushWithoutBalance, smsWithBalance)
        assertTrue(isDup)
        assertEquals(184_320.50, mergedSnapshot.balanceAfter!!, 0.001)

        val batchResult = deduplicator.deduplicateAndFilter(
            candidates = listOf(smsWithBalance),
            existingTransactions = listOf(pushWithoutBalance)
        )
        assertTrue(batchResult.uniqueToInsert.isEmpty())
        assertEquals(1, batchResult.skippedAsDuplicate.size)
        assertEquals(1, batchResult.balanceEnrichments.size)
        assertEquals(202L, batchResult.balanceEnrichments.first().existingTransactionId)
        assertEquals(184_320.50, batchResult.balanceEnrichments.first().newBalanceAfter, 0.001)

        // Existing non-null balance is preserved even if a third duplicate arrives
        val secondSms = smsWithBalance.copy(balanceAfter = 180_000.0, timestampMillis = pushTime + 60_000L)
        val preservedResult = deduplicator.deduplicateAndFilter(
            candidates = listOf(smsWithBalance, secondSms),
            existingTransactions = listOf(pushWithoutBalance)
        )
        assertEquals(1, preservedResult.balanceEnrichments.size)
        assertEquals(184_320.50, preservedResult.balanceEnrichments.first().newBalanceAfter, 0.001)
    }

    @Test
    fun deletedTransactionHashes_preventsResurrectionAcrossRetrospectiveSmsRescan() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences(TransactionDeduplicator.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        val deduplicator = TransactionDeduplicator.fromSharedPreferences(context)
        val txTimestamp = 1_700_001_200_000L
        val deletedTx = Transaction(
            id = 55L,
            accountId = 1L,
            amount = 3_400.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            categoryId = 3L,
            merchant = "Coffee Boom",
            timestamp = txTimestamp
        )

        val tombstoneHash = deduplicator.markDeleted(deletedTx)
        assertTrue(tombstoneHash.isNotBlank())
        assertTrue(deduplicator.isDeletedTombstone(deletedTx))

        // Reloading from SharedPreferences persists `deleted_transaction_hashes`
        val reloadedPrefs = context.getSharedPreferences(TransactionDeduplicator.PREFS_NAME, Context.MODE_PRIVATE)
        val storedSet = reloadedPrefs.getStringSet(TransactionDeduplicator.KEY_DELETED_HASHES, emptySet())
        assertTrue(storedSet!!.contains(tombstoneHash))

        val reloadedDeduplicator = TransactionDeduplicator.fromSharedPreferences(context)
        val deletedSms = RawSmsMessage(
            id = 1L,
            address = "Kaspi.kz",
            body = "Покупка 3 400 ₸ в Coffee Boom",
            timestampMillis = txTimestamp + 30_000L
        )
        val survivingSms = RawSmsMessage(
            id = 2L,
            address = "Kaspi.kz",
            body = "Покупка 1 950 ₸ в Glovo",
            timestampMillis = txTimestamp + 300_000L
        )

        val rule = CustomRuleEngine.createRule(
            name = "Kaspi SMS",
            pattern = "Покупка {amount} {currency} в {merchant}"
        )

        val scanResult = CustomRuleEngine.runRetrospectiveScan(
            messages = listOf(deletedSms, survivingSms),
            rules = listOf(rule),
            deduplicator = reloadedDeduplicator,
            existingTransactions = emptyList(),
            fallbackToBuiltIn = false
        )

        assertEquals(2, scanResult.parsedCount)
        assertEquals(1, scanResult.tombstoneSkippedCount)
        assertEquals(1, scanResult.uniqueTransactionsToInsert.size)
        assertEquals("Glovo", scanResult.uniqueTransactionsToInsert.first().merchant)
        assertFalse(
            scanResult.uniqueTransactionsToInsert.any {
                it.merchant.equals("Coffee Boom", ignoreCase = true)
            }
        )
    }

    @Test
    fun smsInboxScanner_filtersKazakhstanBankSendersAndKeywords() {
        val baseTime = 1_700_000_000_000L
        val messages = listOf(
            RawSmsMessage(1L, "Kaspi.kz", "Покупка 2 500 ₸ в Small. Доступно 45 000 ₸", baseTime + 1_000L),
            RawSmsMessage(2L, "HalykBank", "Оплата 8 900 KZT Magnum. Остаток: 120 000 KZT", baseTime + 2_000L),
            RawSmsMessage(3L, "BCC.KZ", "Списание 4 100 ₸ Coffee. Баланс 50 000 ₸", baseTime + 3_000L),
            RawSmsMessage(4L, "ForteBank", "Перевод 15 000 тг с карты *4411", baseTime + 4_000L),
            RawSmsMessage(5L, "Jusan", "Зачисление 200 000 KZT на счет", baseTime + 5_000L),
            RawSmsMessage(6L, "FreedomBank", "Покупка 3 200 ₸ в Wolt. Кешбэк 160 ₸", baseTime + 6_000L),
            RawSmsMessage(7L, "BerekeBank", "Пополнение карты на 50 000 KZT", baseTime + 7_000L),
            RawSmsMessage(8L, "EurasianBank", "Выдача 10 000 ₸ банкомат", baseTime + 8_000L),
            // Should be ignored: non-bank sender
            RawSmsMessage(9L, "+77015550101", "Покупка 2 500 ₸ на ужин", baseTime + 9_000L),
            // Should be ignored: bank sender without financial keywords or currency
            RawSmsMessage(10L, "Kaspi.kz", "Ваш одноразовый код подтверждения: 4829", baseTime + 10_000L),
            // Should be ignored: older than sinceMillis
            RawSmsMessage(11L, "Kaspi.kz", "Покупка 999 ₸ вчера", baseTime - 5_000L)
        )

        val filtered = SmsInboxScanner.filterBankSms(messages, sinceMillis = baseTime)
        assertEquals((1L..8L).toList(), filtered.map { it.id })

        assertEquals(BankBrand.KASPI, SmsInboxScanner.detectBankBrand("Kaspi.kz"))
        assertEquals(BankBrand.HALYK, SmsInboxScanner.detectBankBrand("HalykBank"))
        assertEquals(BankBrand.BCC, SmsInboxScanner.detectBankBrand("BCC.KZ"))
        assertEquals(BankBrand.FORTE, SmsInboxScanner.detectBankBrand("ForteBank"))
        assertEquals(BankBrand.JUSAN, SmsInboxScanner.detectBankBrand("Jusan"))
        assertEquals(BankBrand.FREEDOM, SmsInboxScanner.detectBankBrand("FreedomBank"))
    }
}
