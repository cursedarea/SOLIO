package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "savings_goals")
data class SavingsGoal(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val targetAmount: Double,
    val currentSavedAmount: Double = 0.0,
    val targetDate: Long? = null, // timestamp (optional)
    val notes: String? = null,
    val iconName: String = "Star", // icon tag
    val colorHex: String = "#FF4F7A5B", // ARGB Hex representation
    val completedDate: Long? = null
)
