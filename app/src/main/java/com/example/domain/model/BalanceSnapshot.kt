package com.example.domain.model

data class BalanceSnapshot(
    val id: Long = 0,
    val accountId: Long,
    val balance: Double,
    val currency: String = "KZT",
    val timestamp: Long = System.currentTimeMillis(),
    val source: String = "notification"
)
