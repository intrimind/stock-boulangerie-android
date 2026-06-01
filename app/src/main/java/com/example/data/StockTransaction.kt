package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "stock_transactions")
data class StockTransaction(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val itemId: Int,
    val itemName: String,
    val itemUnit: String,
    val quantity: Double,
    val type: String, // "ENTREE", "SORTIE", "EMPRUNT" (we borrow from partner), "PRET" (we lend to partner), "RETOUR_EMPRUNT" (we return borrowed), "RETOUR_PRET" (partner returns to us)
    val partnerName: String = "", // e.g. "Boulangerie de la Place" or "Moulin d'Alger"
    val timestamp: Long = System.currentTimeMillis(),
    val notes: String = "",
    val totalPrice: Double = 0.0,
    val amountPaid: Double = 0.0,
    val isPaymentConfigured: Boolean = false
)
