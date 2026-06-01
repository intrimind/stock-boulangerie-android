package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "stock_items")
data class StockItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val unit: String, // kg, L, sac, bouteille, piece, etc.
    val category: String, // Ingrédient, Emballage, Autre
    val alertThreshold: Double,
    val currentStock: Double = 0.0,
    val borrowedQuantity: Double = 0.0, // Quantity we currently owe to others (borrowed from others)
    val lentQuantity: Double = 0.0 // Quantity others owe to us (lent to them)
)
