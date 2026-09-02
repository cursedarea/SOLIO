package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recurring_transactions")
data class RecurringTransaction(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val amount: Double, // positive = income, negative = expense
    val category: String,
    val note: String,
    val paymentMode: String = "Cash",
    val dayOfMonth: Int, // 1 to 31
    val lastTriggeredMonth: Int, // YearMonth encoded as YYYYMM, e.g. 202606
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
