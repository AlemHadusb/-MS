package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cashiers",
    indices = [
        Index(value = ["username"], unique = true)
    ]
)
data class EqubCashier(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val username: String,
    val phone: String,
    val pinHash: String,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "payment_logs")
data class PaymentLog(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val memberDbId: Long,
    val memberId: String,
    val memberName: String,
    val day: Int,
    val amount: Long,
    val collectorName: String,
    val collectorUsername: String,
    val collectorRole: String, // "ADMIN" or "CASHIER"
    val timestamp: Long = System.currentTimeMillis()
)
