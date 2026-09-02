package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "budget_settings")
data class BudgetSetting(
    @PrimaryKey val id: Int = 1,
    val monthlyLimit: Double = 2500.0
)
