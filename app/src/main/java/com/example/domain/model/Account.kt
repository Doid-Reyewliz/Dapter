package com.example.domain.model

enum class AccountType(val displayName: String) {
    DEBIT_CARD("Debit Card"),
    CREDIT_CARD("Credit Card"),
    SAVINGS("Savings Deposit"),
    CASH("Cash Wallet")
}

enum class BankBrand(val displayName: String, val defaultColorHex: String, val packageName: String?) {
    KASPI("Kaspi Bank", "#F14635", "kz.kaspi.mobile"),
    HALYK("Halyk Bank", "#008248", "kz.halykbank.mobile"),
    FREEDOM("Freedom Bank", "#00A887", "kz.ffin.bank"),
    FORTE("ForteBank", "#941838", "kz.forte.app"),
    BEREKE("Bereke Bank", "#007A3D", "kz.berekebank.mobile"),
    BCC("CenterCredit", "#009688", "kz.bcc.starbanking"),
    JUSAN("Jusan Bank", "#FE5000", "kz.tsb.jysan"),
    EUBANK("Eurasian Bank", "#1976D2", "kz.eubank.smartbank"),
    HCB("Home Credit Bank", "#E51937", "kz.homecredit.mobile"),
    SIMPLY("Simply", "#FF7A00", "kz.simply.app"),
    CASH("Cash / Manual", "#3949AB", null),
    OTHER("Other Bank", "#546E7A", null)
}

enum class CoverStyle(val primaryHex: String, val secondaryHex: String, val tertiaryHex: String) {
    NONE("#2B313C", "#1E242E", "#12161E"),
    AURORA("#FF5E57", "#FF8F6B", "#7B1FA2"),
    WAVE("#00C896", "#00897B", "#004D40"),
    MESH("#00B4D8", "#0077B6", "#48CAE4"),
    SUNSET("#FF6B6B", "#FFA502", "#FF4757"),
    OCEAN("#0288D1", "#00ACC1", "#0D47A1"),
    FOREST("#2E7D32", "#00897B", "#1B5E20"),
    LAVENDER_MIST("#8E24AA", "#BA68C8", "#4A148C"),
    MIDNIGHT("#1A237E", "#311B92", "#0D1B2A"),
    ROSE_GOLD("#D81B60", "#F48FB1", "#880E4F"),
    NORTHERN_LIGHTS("#00E5FF", "#00C853", "#6200EA");

    companion object {
        fun defaultFor(bankBrand: BankBrand): CoverStyle = when (bankBrand) {
            BankBrand.KASPI -> AURORA
            BankBrand.HALYK -> WAVE
            BankBrand.FREEDOM -> MESH
            BankBrand.FORTE -> LAVENDER_MIST
            BankBrand.BEREKE -> FOREST
            BankBrand.BCC -> OCEAN
            BankBrand.JUSAN -> SUNSET
            BankBrand.EUBANK -> MIDNIGHT
            BankBrand.HCB -> ROSE_GOLD
            BankBrand.SIMPLY -> SUNSET
            BankBrand.CASH -> NORTHERN_LIGHTS
            BankBrand.OTHER -> OCEAN
        }

        fun fromRaw(raw: String?, bankBrand: BankBrand): CoverStyle {
            if (raw.isNullOrBlank()) return defaultFor(bankBrand)
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: defaultFor(bankBrand)
        }
    }
}

data class Account(
    val id: Long = 0,
    val name: String,
    val type: AccountType,
    val balance: Double,
    val currency: String = "KZT",
    val bankBrand: BankBrand,
    val colorHex: String,
    val lastFourDigits: String? = null,
    val isArchived: Boolean = false,
    val coverStyle: CoverStyle = CoverStyle.defaultFor(bankBrand)
)
