package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class StockViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val repository = StockRepository(db.stockDao())

    val allItems: StateFlow<List<StockItem>> = repository.allItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTransactions: StateFlow<List<StockTransaction>> = repository.allTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allBackupLogs: StateFlow<List<BackupLog>> = repository.allBackupLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val latest5BackupLogs: StateFlow<List<BackupLog>> = repository.latest5BackupLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // App configurations saved to SharedPreferences
    private val prefs = application.getSharedPreferences("stock_boulangerie_prefs", Context.MODE_PRIVATE)

    private val _themeColor = MutableStateFlow(prefs.getString("theme_color", "blue") ?: "blue")
    val themeColor: StateFlow<String> = _themeColor.asStateFlow()

    private val _darkTheme = MutableStateFlow(prefs.getBoolean("dark_theme", false))
    val darkTheme: StateFlow<Boolean> = _darkTheme.asStateFlow()

    private val _backupFolder = MutableStateFlow(prefs.getString("backup_folder", "Dossier") ?: "Dossier")
    val backupFolder: StateFlow<String> = _backupFolder.asStateFlow()

    private val _backupFolderUri = MutableStateFlow(prefs.getString("backup_folder_uri", "") ?: "")
    val backupFolderUri: StateFlow<String> = _backupFolderUri.asStateFlow()

    private val _appPassword = MutableStateFlow(prefs.getString("app_password", "") ?: "")
    val appPassword: StateFlow<String> = _appPassword.asStateFlow()

    private val _isAuthenticated = MutableStateFlow(false)
    val isAuthenticated: StateFlow<Boolean> = _isAuthenticated.asStateFlow()

    private val _activeTab = MutableStateFlow("stock") // "stock", "reception", "produits", "archives"
    val activeTab: StateFlow<String> = _activeTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    init {
        viewModelScope.launch {
            repository.checkAndPrepopulate()
        }
    }

    fun setThemeColor(color: String) {
        _themeColor.value = color
        prefs.edit().putString("theme_color", color).apply()
    }

    fun setAppPassword(password: String) {
        _appPassword.value = password
        prefs.edit().putString("app_password", password).apply()
    }

    fun setAuthenticated(auth: Boolean) {
        _isAuthenticated.value = auth
    }

    fun setLastBackupToday() {
        val todayDateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        prefs.edit().putString("last_backup_date", todayDateStr).apply()
    }

    fun hasBackedUpToday(): Boolean {
        val todayDateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val lastBackupDateStr = prefs.getString("last_backup_date", "")
        return todayDateStr == lastBackupDateStr
    }

    fun setDarkTheme(enabled: Boolean) {
        _darkTheme.value = enabled
        prefs.edit().putBoolean("dark_theme", enabled).apply()
    }

    fun setBackupFolder(folderPath: String, folderUri: String) {
        _backupFolder.value = folderPath
        _backupFolderUri.value = folderUri
        prefs.edit()
            .putString("backup_folder", folderPath)
            .putString("backup_folder_uri", folderUri)
            .apply()
    }

    fun setActiveTab(tab: String) {
        _activeTab.value = tab
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    // --- Business Logic Actions ---

    fun addProduct(name: String, unit: String, alertThreshold: Double, category: String, initialStock: Double) {
        if (name.isBlank() || unit.isBlank() || category.isBlank()) return
        viewModelScope.launch {
            val item = StockItem(
                name = name.trim(),
                unit = unit.trim(),
                category = category.trim(),
                alertThreshold = alertThreshold,
                currentStock = initialStock
            )
            repository.insertItem(item)
        }
    }

    fun updateProduct(item: StockItem) {
        viewModelScope.launch {
            repository.updateItem(item)
        }
    }

    fun deleteProduct(item: StockItem) {
        viewModelScope.launch {
            repository.deleteItem(item)
        }
    }

    fun addTransaction(
        itemId: Int,
        quantity: Double,
        type: String,
        partnerName: String,
        notes: String = "",
        totalPrice: Double = 0.0,
        amountPaid: Double = 0.0,
        isPaymentConfigured: Boolean = false
    ) {
        if (itemId <= 0 || quantity <= 0.0) return
        viewModelScope.launch {
            val currentItems = allItems.value
            val item = currentItems.find { it.id == itemId } ?: return@launch

            val tx = StockTransaction(
                itemId = itemId,
                itemName = item.name,
                itemUnit = item.unit,
                quantity = quantity,
                type = type,
                partnerName = partnerName.trim(),
                notes = notes.trim(),
                timestamp = System.currentTimeMillis(),
                totalPrice = totalPrice,
                amountPaid = amountPaid,
                isPaymentConfigured = isPaymentConfigured
            )
            repository.addTransaction(tx)
        }
    }

    fun updateTransactionFinance(transactionId: Int, partnerName: String, totalPrice: Double, amountPaid: Double) {
        viewModelScope.launch {
            val transactions = allTransactions.value
            val tx = transactions.find { it.id == transactionId } ?: return@launch
            val updatedTx = tx.copy(
                partnerName = partnerName.trim(),
                totalPrice = totalPrice,
                amountPaid = amountPaid,
                isPaymentConfigured = true
            )
            repository.updateTransaction(updatedTx)
        }
    }

    fun paySupplierDebt(supplierName: String, paymentAmount: Double) {
        viewModelScope.launch {
            if (supplierName.isBlank() || paymentAmount <= 0.0) return@launch
            var remainingPayment = paymentAmount
            val transactions = allTransactions.value
            // Find all ENTREEs with unpaid/debt for this supplier, oldest first
            val unpaidEntrees = transactions
                .filter { it.type == "ENTREE" && it.partnerName.lowercase().trim() == supplierName.lowercase().trim() && it.totalPrice > it.amountPaid }
                .sortedBy { it.timestamp }

            for (tx in unpaidEntrees) {
                if (remainingPayment <= 0.0) break
                val debt = tx.totalPrice - tx.amountPaid
                if (debt <= 0.0) continue
                
                val toPay = minOf(remainingPayment, debt)
                val updatedTx = tx.copy(
                    amountPaid = tx.amountPaid + toPay,
                    isPaymentConfigured = true
                )
                repository.updateTransaction(updatedTx)
                remainingPayment -= toPay
            }
        }
    }

    fun deleteTransaction(transaction: StockTransaction) {
        viewModelScope.launch {
            repository.deleteTransaction(transaction)
        }
    }

    /**
     * Prepares backup data.
     */
    fun prepareBackupData(): Pair<String, String> {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val dateString = sdf.format(Date())
        val itemsList = allItems.value
        val transactionsList = allTransactions.value

        if (itemsList.isEmpty()) return "" to ""

        val csvBuilder = StringBuilder()
        csvBuilder.append("--- MATIERES ---\n")
        csvBuilder.append("ID,Nom,Categorie,Unite,StockActuel,SeuilAlerte,Emprunts,Prets,DernierPartenaire\n")
        var totalQty = 0.0
        for (item in itemsList) {
            val latestTx = transactionsList.filter {
                it.itemId == item.id && (it.type == "EMPRUNT" || it.type == "PRET")
            }.maxByOrNull { it.timestamp }

            val partner = latestTx?.partnerName ?: ""
            // Sanitize strings
            val safeName = item.name.replace("\"", "\"\"")
            val safeCategory = item.category.replace("\"", "\"\"")
            val safeUnit = item.unit.replace("\"", "\"\"")
            val safePartner = partner.replace("\"", "\"\"")
            
            csvBuilder.append("${item.id},\"$safeName\",\"$safeCategory\",\"$safeUnit\",${item.currentStock},${item.alertThreshold},${item.borrowedQuantity},${item.lentQuantity},\"$safePartner\"\n")
            totalQty += item.currentStock
        }

        csvBuilder.append("\n--- TRANSACTIONS ---\n")
        csvBuilder.append("ID,ItemId,ItemName,ItemUnit,Quantite,Type,Partenaire,Motif,TotalPrix,MontantPaye,PaiementConfigure,Timestamp\n")
        for (tx in transactionsList) {
            val safeItemName = tx.itemName.replace("\"", "\"\"")
            val safeItemUnit = tx.itemUnit.replace("\"", "\"\"")
            val safePartner = tx.partnerName.replace("\"", "\"\"")
            val safeNotes = tx.notes.replace("\"", "\"\"")
            csvBuilder.append("${tx.id},${tx.itemId},\"$safeItemName\",\"$safeItemUnit\",${tx.quantity},\"${tx.type}\",\"$safePartner\",\"$safeNotes\",${tx.totalPrice},${tx.amountPaid},${tx.isPaymentConfigured},${tx.timestamp}\n")
        }

        val finalFileName = "Bilan_Stock_${dateString}_${System.currentTimeMillis() % 10000}.csv"
        return finalFileName to csvBuilder.toString()
    }

    fun saveBackupLog(fileName: String, dateString: String, csvContent: String, itemsCount: Int, totalStockQty: Double, folderName: String) {
        val log = BackupLog(
            fileName = fileName,
            dateString = dateString,
            itemsCount = itemsCount,
            totalStockQty = totalStockQty,
            csvContent = csvContent,
            chosenFolder = folderName,
            timestamp = System.currentTimeMillis()
        )

        viewModelScope.launch {
            repository.insertBackupLog(log)
        }
    }

    /**
     * Restore database item stock values from a saved CSV-like backup log!
     */
    fun restoreFromBackup(backup: BackupLog) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val lines = backup.csvContent.split("\n")
            if (lines.size <= 1) return@launch

            // Parse lines and update matching products
            val itemsSnapshot = repository.getItemsSnapshot()
            var parsingMode = "MATIERES" // default compatibility with old CSVs

            for (i in 1 until lines.size) {
                val line = lines[i].trim()
                if (line.isEmpty()) continue
                if (line.startsWith("--- TRANSACTIONS ---")) {
                    parsingMode = "TRANSACTIONS"
                    continue
                }
                if (line.startsWith("--- MATIERES ---")) {
                    parsingMode = "MATIERES"
                    continue
                }
                
                // Skip headers
                if (line.startsWith("ID,Nom") || line.startsWith("ID,ItemId")) continue

                val parts = line.split(",")
                if (parsingMode == "MATIERES" && parts.size >= 5) {
                    val name = parts[1].replace("\"", "")
                    val stockValue = parts[4].toDoubleOrNull() ?: 0.0
                    val borrowedVal = parts.getOrNull(6)?.toDoubleOrNull() ?: 0.0
                    val lentVal = parts.getOrNull(7)?.toDoubleOrNull() ?: 0.0

                    // Try to find item by name and update its stock / borrowings / lent levels
                    val matchedItem = itemsSnapshot.find { it.name.lowercase() == name.lowercase() }
                    if (matchedItem != null) {
                        repository.updateItem(matchedItem.copy(
                            currentStock = stockValue,
                            borrowedQuantity = borrowedVal,
                            lentQuantity = lentVal
                        ))
                    }
                }
            }
        }
    }

    fun deleteBackup(backup: BackupLog) {
        viewModelScope.launch {
            repository.deleteBackupLog(backup)
        }
    }
}
