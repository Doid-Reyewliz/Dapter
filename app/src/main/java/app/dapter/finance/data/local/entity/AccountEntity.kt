package app.dapter.finance.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,
    val balance: Double,
    val currency: String,
    val bankBrand: String,
    val colorHex: String,
    val lastFourDigits: String? = null,
    val isArchived: Boolean = false
) {
    fun toDomain(): Account = Account(
        id = id,
        name = name,
        type = try { AccountType.valueOf(type) } catch (e: Exception) { AccountType.DEBIT_CARD },
        balance = balance,
        currency = currency,
        bankBrand = try { BankBrand.valueOf(bankBrand) } catch (e: Exception) { BankBrand.OTHER },
        colorHex = colorHex,
        lastFourDigits = lastFourDigits,
        isArchived = isArchived
    )

    companion object {
        fun fromDomain(account: Account): AccountEntity = AccountEntity(
            id = account.id,
            name = account.name,
            type = account.type.name,
            balance = account.balance,
            currency = account.currency,
            bankBrand = account.bankBrand.name,
            colorHex = account.colorHex,
            lastFourDigits = account.lastFourDigits,
            isArchived = account.isArchived
        )
    }
}
