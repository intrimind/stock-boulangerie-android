package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class StockRepository(private val stockDao: StockDao) {

    val allItems: Flow<List<StockItem>> = stockDao.getAllItemsFlow()
    val allTransactions: Flow<List<StockTransaction>> = stockDao.getAllTransactionsFlow()
    val allBackupLogs: Flow<List<BackupLog>> = stockDao.getAllBackupLogsFlow()
    val latest5BackupLogs: Flow<List<BackupLog>> = stockDao.getLatest5BackupLogsFlow()

    suspend fun getItemsSnapshot(): List<StockItem> = stockDao.getAllItems()

    /**
     * Prepopulates default starter ingredients if database is empty.
     */
    suspend fun checkAndPrepopulate() {
        val existing = stockDao.getAllItems()
        if (existing.isEmpty()) {
            val starterItems = listOf(
                StockItem(name = "Farine Type 55", unit = "kg", category = "Matières Premières", alertThreshold = 100.0, currentStock = 250.0),
                StockItem(name = "Sucre Semoule", unit = "kg", category = "Matières Premières", alertThreshold = 50.0, currentStock = 120.0),
                StockItem(name = "Levure Boulangère", unit = "kg", category = "Matières Premières", alertThreshold = 8.0, currentStock = 12.0),
                StockItem(name = "Huile Végétale", unit = "L", category = "Matières Premières", alertThreshold = 20.0, currentStock = 15.0), // Below threshold alert
                StockItem(name = "Sel Fin", unit = "kg", category = "Matières Premières", alertThreshold = 10.0, currentStock = 25.0),
                StockItem(name = "Sacs Kraft (Grand)", unit = "bouteilles", category = "Emballages", alertThreshold = 500.0, currentStock = 1200.0),
                StockItem(name = "Beurre de Feuilletage", unit = "kg", category = "Matières Premières", alertThreshold = 25.0, currentStock = 5.0) // Red alert!
            )
            for (item in starterItems) {
                stockDao.insertItem(item)
            }
        }
    }

    suspend fun insertItem(item: StockItem): Long {
        return stockDao.insertItem(item)
    }

    suspend fun updateItem(item: StockItem) {
        stockDao.updateItem(item)
    }

    suspend fun deleteItem(item: StockItem) {
        // Also clean up transactions for this item
        stockDao.deleteTransactionsByItemId(item.id)
        stockDao.deleteItem(item)
    }

    suspend fun addTransaction(transaction: StockTransaction): Boolean {
        val item = stockDao.getItemById(transaction.itemId) ?: return false

        // Calculate new stock and balance updates
        var newStock = item.currentStock
        var newBorrowed = item.borrowedQuantity
        var newLent = item.lentQuantity

        when (transaction.type) {
            "ENTREE" -> {
                newStock += transaction.quantity
            }
            "SORTIE" -> {
                newStock -= transaction.quantity
                if (newStock < 0) newStock = 0.0 // prevent negative stock
            }
            "EMPRUNT" -> {
                // We borrowed from partner -> increases our current stock, increases our borrowed obligation
                newStock += transaction.quantity
                newBorrowed += transaction.quantity
            }
            "PRET" -> {
                // We lent to partner -> decreases our current stock, increases our lent balance
                newStock -= transaction.quantity
                if (newStock < 0) newStock = 0.0
                newLent += transaction.quantity
            }
            "RETOUR_EMPRUNT" -> {
                // We return borrowed stock -> decreases our current stock (we physically hand it back), decreases our borrowed obligation
                newStock -= transaction.quantity
                if (newStock < 0) newStock = 0.0
                newBorrowed -= transaction.quantity
                if (newBorrowed < 0) newBorrowed = 0.0
            }
            "RETOUR_PRET" -> {
                // Partner returns to us -> increases our stock (we physically receive it back), decreases our lent balance
                newStock += transaction.quantity
                newLent -= transaction.quantity
                if (newLent < 0) newLent = 0.0
            }
        }

        // Update item in database
        val updatedItem = item.copy(
            currentStock = newStock,
            borrowedQuantity = newBorrowed,
            lentQuantity = newLent
        )
        stockDao.updateItem(updatedItem)

        // Insert the transaction logs
        stockDao.insertTransaction(transaction.copy(
            itemName = item.name,
            itemUnit = item.unit
        ))
        return true
    }

    suspend fun deleteTransaction(transaction: StockTransaction) {
        // Revert its effect upon deletion
        val item = stockDao.getItemById(transaction.itemId)
        if (item != null) {
            var newStock = item.currentStock
            var newBorrowed = item.borrowedQuantity
            var newLent = item.lentQuantity

            when (transaction.type) {
                "ENTREE" -> {
                    newStock -= transaction.quantity
                    if (newStock < 0) newStock = 0.0
                }
                "SORTIE" -> {
                    newStock += transaction.quantity
                }
                "EMPRUNT" -> {
                    newStock -= transaction.quantity
                    if (newStock < 0) newStock = 0.0
                    newBorrowed -= transaction.quantity
                    if (newBorrowed < 0) newBorrowed = 0.0
                }
                "PRET" -> {
                    newStock += transaction.quantity
                    newLent -= transaction.quantity
                    if (newLent < 0) newLent = 0.0
                }
                "RETOUR_EMPRUNT" -> {
                    newStock += transaction.quantity
                    newBorrowed += transaction.quantity
                }
                "RETOUR_PRET" -> {
                    newStock -= transaction.quantity
                    if (newStock < 0) newStock = 0.0
                    newLent += transaction.quantity
                }
            }
            val revertedItem = item.copy(
                currentStock = newStock,
                borrowedQuantity = newBorrowed,
                lentQuantity = newLent
            )
            stockDao.updateItem(revertedItem)
        }
        stockDao.deleteTransaction(transaction)
    }

    suspend fun insertBackupLog(log: BackupLog) {
        stockDao.insertBackupLog(log)
    }

    suspend fun deleteBackupLog(log: BackupLog) {
        stockDao.deleteBackupLog(log)
    }

    suspend fun updateTransaction(transaction: StockTransaction) {
        stockDao.insertTransaction(transaction)
    }
}
