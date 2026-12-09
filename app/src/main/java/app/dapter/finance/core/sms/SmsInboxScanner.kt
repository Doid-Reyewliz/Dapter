package app.dapter.finance.core.sms

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import app.dapter.finance.domain.model.BankBrand

/**
 * Raw SMS record read from Android's `content://sms/inbox` provider.
 */
data class RawSmsMessage(
    val id: Long,
    val address: String,
    val body: String,
    val timestampMillis: Long
)

/**
 * Retrospective SMS inbox reader and Kazakhstan bank SMS filter.
 */
object SmsInboxScanner {

    private val SMS_INBOX_URI: Uri = Uri.parse("content://sms/inbox")
    private val PROJECTION = arrayOf("_id", "address", "body", "date")

    private val BANK_SENDER_KEYWORDS = listOf(
        "kaspi", "каспи",
        "halyk", "халык", "homebank",
        "bcc", "бцк", "centercredit", "центркредит", "starbanking",
        "forte", "форте",
        "jusan", "jysan", "жусан",
        "alatau", "алатау",
        "freedom", "ffin", "фридом",
        "bereke", "береке",
        "eurasian", "eubank", "евразийский", "smartbank",
        "homecredit", "home credit", "хоум",
        "simply", "altyn", "nurbank", "rbk"
    )

    private val FINANCIAL_ACTION_KEYWORDS = listOf(
        "покупк", "оплат", "оплач", "списан", "снят", "перевод", "перевед",
        "пополн", "зачисл", "начисл", "поступ", "возврат", "отмен",
        "кешбэк", "кэшбэк", "кэшбек", "кешбек", "бонус", "зарплат",
        "остаток", "доступно", "баланс", "выдан", "выдача", "платеж", "платёж", "комисси",
        "төлем", "төлен", "аударым", "толықтыр", "қайтару", "қалдық", "қалдығ", "қолжетімді", "кіріс", "шығыс",
        "purchase", "payment", "paid", "spent", "debit", "credit", "transfer",
        "deposit", "withdraw", "refund", "cashback", "balance", "available",
        "pokupk", "oplat", "spisan", "perevod", "popoln", "zachisl",
        "ostatok", "dostupno", "otmen", "vozvrat", "summa"
    )

    private val CURRENCY_OR_CARD_KEYWORDS = listOf(
        "₸", "kzt", "тенге", "тг", "usd", "eur", "rub", "gbp", "$", "€", "₽",
        "карта", "карт*", "karta", "шот", "счет", "счёт"
    )

    /**
     * Queries `content://sms/inbox` via [Context.getContentResolver] and returns bank SMS
     * received at or after [sinceMillis]. Returns an empty list if `READ_SMS` permission
     * is missing or the SMS provider is unavailable.
     */
    fun scanInbox(
        context: Context,
        sinceMillis: Long = 0L,
        limit: Int = 500
    ): List<RawSmsMessage> = scanInbox(
        contentResolver = context.contentResolver,
        sinceMillis = sinceMillis,
        limit = limit
    )

    /**
     * Queries `content://sms/inbox` via [ContentResolver] and filters for Kazakhstan bank SMS.
     */
    fun scanInbox(
        contentResolver: ContentResolver,
        sinceMillis: Long = 0L,
        limit: Int = 500
    ): List<RawSmsMessage> {
        if (limit <= 0) return emptyList()
        val selection = if (sinceMillis > 0L) "date >= ?" else null
        val selectionArgs = if (sinceMillis > 0L) arrayOf(sinceMillis.toString()) else null
        val collected = ArrayList<RawSmsMessage>()

        return try {
            contentResolver.query(
                SMS_INBOX_URI,
                PROJECTION,
                selection,
                selectionArgs,
                "date DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex("_id")
                val addressIdx = cursor.getColumnIndex("address")
                val bodyIdx = cursor.getColumnIndex("body")
                val dateIdx = cursor.getColumnIndex("date")
                if (addressIdx < 0 || bodyIdx < 0) return emptyList()

                while (cursor.moveToNext() && collected.size < limit) {
                    val id = if (idIdx >= 0 && !cursor.isNull(idIdx)) cursor.getLong(idIdx) else 0L
                    val address = if (!cursor.isNull(addressIdx)) cursor.getString(addressIdx).orEmpty() else ""
                    val body = if (!cursor.isNull(bodyIdx)) cursor.getString(bodyIdx).orEmpty() else ""
                    val timestamp = if (dateIdx >= 0 && !cursor.isNull(dateIdx)) cursor.getLong(dateIdx) else 0L

                    val msg = RawSmsMessage(
                        id = id,
                        address = address,
                        body = body,
                        timestampMillis = timestamp
                    )
                    if (isBankSms(msg, sinceMillis)) {
                        collected.add(msg)
                    }
                }
                collected
            } ?: emptyList()
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Pure filtering overload for unit testing without Android [ContentResolver].
     */
    fun filterBankSms(
        messages: List<RawSmsMessage>,
        sinceMillis: Long = 0L
    ): List<RawSmsMessage> {
        return messages.filter { isBankSms(it, sinceMillis) }
    }

    fun isBankSms(
        message: RawSmsMessage,
        sinceMillis: Long = 0L
    ): Boolean {
        if (message.timestampMillis < sinceMillis) return false
        if (message.address.isBlank() || message.body.isBlank()) return false
        return isBankSender(message.address) && hasFinancialKeyword(message.body)
    }

    fun isBankSender(address: String): Boolean {
        val normalized = address.trim().lowercase()
        if (normalized.isEmpty()) return false
        return BANK_SENDER_KEYWORDS.any { keyword -> normalized.contains(keyword) }
    }

    fun hasFinancialKeyword(body: String): Boolean {
        val normalized = body.trim().lowercase()
        if (normalized.isEmpty()) return false
        if (FINANCIAL_ACTION_KEYWORDS.any { normalized.contains(it) }) {
            return true
        }
        val hasDigit = normalized.any { it in '0'..'9' }
        return hasDigit && CURRENCY_OR_CARD_KEYWORDS.any { normalized.contains(it) }
    }

    fun detectBankBrand(address: String, body: String = ""): BankBrand {
        val combined = "$address $body".lowercase()
        return when {
            combined.contains("kaspi") || combined.contains("каспи") -> BankBrand.KASPI
            combined.contains("halyk") || combined.contains("халык") || combined.contains("homebank") -> BankBrand.HALYK
            combined.contains("freedom") || combined.contains("ffin") || combined.contains("фридом") -> BankBrand.FREEDOM
            combined.contains("forte") || combined.contains("форте") -> BankBrand.FORTE
            combined.contains("bereke") || combined.contains("береке") -> BankBrand.BEREKE
            combined.contains("bcc") || combined.contains("бцк") || combined.contains("centercredit") || combined.contains("центркредит") -> BankBrand.BCC
            combined.contains("jusan") || combined.contains("jysan") || combined.contains("жусан") -> BankBrand.JUSAN
            combined.contains("eurasian") || combined.contains("eubank") || combined.contains("евразийский") || combined.contains("smartbank") -> BankBrand.EUBANK
            combined.contains("homecredit") || combined.contains("home credit") || combined.contains("хоум") -> BankBrand.HCB
            combined.contains("simply") -> BankBrand.SIMPLY
            else -> BankBrand.OTHER
        }
    }
}
