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
    JUSAN("Jusan Bank", "#FE5000", "kz.tsb.app3"),
    CASH("Cash / Manual", "#3949AB", null),
    OTHER("Other Bank", "#546E7A", null)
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
    val isArchived: Boolean = false
)
