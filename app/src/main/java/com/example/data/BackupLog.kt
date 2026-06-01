package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "backup_logs")
data class BackupLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val fileName: String,
    val dateString: String, // e.g. "2026-05-26"
    val timestamp: Long = System.currentTimeMillis(),
    val itemsCount: Int = 0,
    val totalStockQty: Double = 0.0,
    val csvContent: String, // Full string content of the backup (csv representation or helper list structure)
    val chosenFolder: String = "" // Folder where it was exported
)
