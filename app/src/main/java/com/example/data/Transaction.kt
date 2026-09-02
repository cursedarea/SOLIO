package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transactions")
data class Transaction(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val amount: Double, // positive = income, negative = expense
    val category: String,
    val note: String,
    val timestamp: Long = System.currentTimeMillis(),
    val paymentMode: String = "Cash",
    
    // Split features (defaults maintain backward compatibility)
    val isSplit: Boolean = false,
    val splitTotalAmount: Double = 0.0,
    val splitPeopleCount: Int = 1,
    val splitYourShare: Double = 0.0,
    val splitRemainingShare: Double = 0.0,
    val splitWith: String = "",
    val splitStatus: String = "Pending", // Paid, Pending, Received
    val latitude: Double? = null,
    val longitude: Double? = null
)
