package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

data class CategoryConfig(
    val name: String,
    val icon: ImageVector,
    val color: Color
)

object CategoryRegistry {
    val categories = listOf(
        CategoryConfig("Food", Icons.Filled.Restaurant, Color(0xFF4F7A5B)),
        CategoryConfig("Shopping", Icons.Filled.ShoppingCart, Color(0xFFC2A878)),
        CategoryConfig("Travel", Icons.Filled.DirectionsCar, Color(0xFFC89B3C)),
        CategoryConfig("Utilities", Icons.Filled.FlashOn, Color(0xFF6B8CA7)),
        CategoryConfig("Leisure", Icons.Filled.LocalPlay, Color(0xFFB94A48)),
        CategoryConfig("Salary", Icons.Filled.AccountBalanceWallet, Color(0xFF4F7A5B)),
        CategoryConfig("Other", Icons.Filled.Category, Color(0xFF6E6A66))
    )

    fun getConfigFor(name: String): CategoryConfig {
        return categories.find { it.name.equals(name, ignoreCase = true) }
            ?: CategoryConfig(name, Icons.Filled.Category, Color(0xFF6E6A66))
    }
}
