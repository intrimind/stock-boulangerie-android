@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.example.ui

import androidx.documentfile.provider.DocumentFile
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.BackupLog
import com.example.data.StockItem
import com.example.data.StockTransaction
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

fun formatQty(v: Double): String {
    val df = java.text.DecimalFormat("#,##0.###", java.text.DecimalFormatSymbols(java.util.Locale.US).apply {
        groupingSeparator = ' '
        decimalSeparator = '.'
    })
    return df.format(v)
}

fun abbreviateUnit(unit: String): String {
    return when (unit.lowercase().trim()) {
        "bouteille" -> "Bl"
        "carton" -> "Ct"
        "kg" -> "Kg"
        "sac" -> "Sc"
        "boite" -> "Bte"
        "fardeau" -> "Fd"
        "unité" -> "Un"
        "gramme" -> "Gr"
        "litre" -> "Lt"
        "millilitre" -> "Ml"
        else -> unit.take(3)
    }
}

@Composable
fun StockMainScreen(viewModel: StockViewModel) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val currentTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val isDarkTheme by viewModel.darkTheme.collectAsStateWithLifecycle()
    val backupFolderLocation by viewModel.backupFolder.collectAsStateWithLifecycle()
    val backupFolderUri by viewModel.backupFolderUri.collectAsStateWithLifecycle()
    val itemsList by viewModel.allItems.collectAsStateWithLifecycle()
    val latest5Backups by viewModel.latest5BackupLogs.collectAsStateWithLifecycle()
    val allBackups by viewModel.allBackupLogs.collectAsStateWithLifecycle()
    val transactionsList by viewModel.allTransactions.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()

    var showSettingsDialog by remember { mutableStateOf(false) }
    var selectedItemForDetail by remember { mutableStateOf<StockItem?>(null) }
    var showDeleteConfirmItem by remember { mutableStateOf<StockItem?>(null) }
    var showBackupPreview by remember { mutableStateOf<BackupLog?>(null) }
    var showRestoreConfirm by remember { mutableStateOf<BackupLog?>(null) }

    // Directory selector Launcher
    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            // Persist the read/write permissions
            val takeFlags: Int = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            try {
                context.contentResolver.takePersistableUriPermission(uri, takeFlags)
            } catch (e: Exception) {
                // Ignore if security policy differs on emulator
            }
            
            // Extract a user-friendly path representation
            val docId = uri.lastPathSegment ?: ""
            val cleanName = if (docId.contains(":")) {
                docId.substringAfter(":")
            } else {
                "Boulangerie_Backups"
            }
            viewModel.setBackupFolder(cleanName, uri.toString())
            Toast.makeText(context, "Dossier défini : $cleanName", Toast.LENGTH_SHORT).show()
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = if (isDarkTheme) Color(0xFF321C1C) else Color(0xFFFFCDD2),
                    contentColor = if (isDarkTheme) Color.White else Color.Black
                )
            }
        },
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Custom baguette icon
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isDarkTheme) BakeryBlueDark.copy(alpha = 0.2f) else BakeryBlueLight)
                                .padding(4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Inventory2,
                                contentDescription = "Stocks",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Stock",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Suivi & Emprunts",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                    }
                },
                actions = {
                    // Current Date Badge
                    Box(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFECEBFC))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "2026-05-26", // Visual matching the standard date from metadata
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) BakeryBlueDark else BakeryBlue
                        )
                    }

                    // Settings Gear Button
                    IconButton(
                        onClick = { showSettingsDialog = true },
                        modifier = Modifier
                            .testTag("settings_button")
                            .minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Réglages & Aide",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
                windowInsets = WindowInsets.navigationBars
            ) {
                NavigationBarItem(
                    selected = currentTab == "stock",
                    onClick = { viewModel.setActiveTab("stock") },
                    icon = { Icon(Icons.AutoMirrored.Outlined.List, contentDescription = "Stock") },
                    label = { Text("Stock") },
                    modifier = Modifier.testTag("nav_stock")
                )
                NavigationBarItem(
                    selected = currentTab == "reception",
                    onClick = { viewModel.setActiveTab("reception") },
                    icon = { Icon(Icons.Default.CompareArrows, contentDescription = "Mouvements") },
                    label = { Text("Mouvements") },
                    modifier = Modifier.testTag("nav_mouvements")
                )
                NavigationBarItem(
                    selected = currentTab == "finances",
                    onClick = { viewModel.setActiveTab("finances") },
                    icon = { Icon(Icons.Default.AttachMoney, contentDescription = "Dettes") },
                    label = { Text("Finances") },
                    modifier = Modifier.testTag("nav_finances")
                )
                NavigationBarItem(
                    selected = currentTab == "produits",
                    onClick = { viewModel.setActiveTab("produits") },
                    icon = { Icon(Icons.Default.Build, contentDescription = "Produits") },
                    label = { Text("Produits") },
                    modifier = Modifier.testTag("nav_produits")
                )
                NavigationBarItem(
                    selected = currentTab == "archives",
                    onClick = { viewModel.setActiveTab("archives") },
                    icon = { Icon(Icons.Default.History, contentDescription = "Archives") },
                    label = { Text("Archives") },
                    modifier = Modifier.testTag("nav_archives")
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        val isActivated by viewModel.isActivated.collectAsStateWithLifecycle()
        val daysRemaining = viewModel.getDaysRemaining()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(onTap = {
                        focusManager.clearFocus()
                    })
                }
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (!isActivated) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFFFF3CD))
                            .clickable { showSettingsDialog = true }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = Color(0xFF856404),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Version d'essai • $daysRemaining jour(s) restant(s) • Activer maintenant",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF856404)
                        )
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    when (currentTab) {
                        "stock" -> StockOverviewTab(
                            viewModel = viewModel,
                            itemsList = itemsList,
                            searchQuery = searchQuery,
                            onItemClick = { selectedItemForDetail = it }
                        )
                        "reception" -> TransactionsTab(
                            viewModel = viewModel,
                            itemsList = itemsList,
                            transactionsList = transactionsList,
                            scope = scope,
                            snackbarHostState = snackbarHostState
                        )
                        "finances" -> FinancesTab(
                            viewModel = viewModel,
                            transactionsList = transactionsList,
                            scope = scope,
                            snackbarHostState = snackbarHostState
                        )
                        "produits" -> ConfigProductsTab(
                            viewModel = viewModel,
                            itemsList = itemsList,
                            onDeleteRequest = { showDeleteConfirmItem = it },
                            scope = scope,
                            snackbarHostState = snackbarHostState
                        )
                        "archives" -> ArchivesTab(
                            viewModel = viewModel,
                            latest5 = latest5Backups,
                            allBackups = allBackups,
                            backupFolder = backupFolderLocation,
                            backupFolderUri = backupFolderUri,
                            onChooseFolder = { folderPickerLauncher.launch(null) },
                            onPreviewBackup = { showBackupPreview = it },
                            onRestoreRequest = { showRestoreConfirm = it },
                            scope = scope,
                            snackbarHostState = snackbarHostState
                        )
                    }
                }
            }
        }
    }

    // --- DIALOGS & OVERLAYS ---

    // 1. Settings, User Guide & IntriMind dialog
    if (showSettingsDialog) {
        Dialog(onDismissRequest = { showSettingsDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(12.dp)
            ) {
                val settingsScrollState = rememberScrollState()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 560.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                            .padding(bottom = 60.dp)
                            .verticalScroll(settingsScrollState),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Réglages & Aide",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(onClick = { showSettingsDialog = false }) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Fermer")
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                    // Mode Sombre Option
                    Text(
                        text = "AFFICHAGE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Start
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.background)
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.WbSunny, contentDescription = null)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(text = "Mode Sombre", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(text = "Activer l'affichage sombre ou clair", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                            }
                        }
                        Switch(
                            checked = isDarkTheme,
                            onCheckedChange = { viewModel.setDarkTheme(it) },
                            modifier = Modifier.testTag("dark_mode_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // User Guide Expandable Section
                    var isGuideExpanded by remember { mutableStateOf(false) }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isGuideExpanded = !isGuideExpanded }
                            .clip(RoundedCornerShape(16.dp)),
                        border = if (isDarkTheme) null else BorderStroke(1.5.dp, BakeryBlue.copy(alpha = 0.5f)),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDarkTheme) Color(0xFF1E293B) else BakeryBlueLight
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = null,
                                        tint = if (isDarkTheme) BakeryBlueDark else BakeryBlue,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Guide Utilisateur...",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = if (isDarkTheme) Color.White else BakeryDarkText
                                    )
                                }
                                Icon(
                                    imageVector = if (isGuideExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = if (isGuideExpanded) "Réduire" else "Développer",
                                    tint = if (isDarkTheme) BakeryBlueDark else BakeryBlue
                                )
                            }

                            AnimatedVisibility(visible = isGuideExpanded) {
                                Column(modifier = Modifier.padding(top = 10.dp)) {
                                    Text(
                                        text = "• Enregistrez vos ingrédients de boulangerie dans l'onglet 'Produits'.\n" +
                                                "• Visualisez l'état avec des alertes de couleur configurées par vos soins (Vert, Orange, Rouge).\n" +
                                                "• Suivez les emprunts contractés ou les prêts accordés/récupérés.\n" +
                                                "• Sauvegardez un bilan .CSV dans votre dossier choisi.",
                                        fontSize = 12.sp,
                                        color = if (isDarkTheme) BakeryDarkTextLight else BakeryDarkText,
                                        lineHeight = 18.sp
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Activation & Licence Section
                    Text(
                        text = "ACTIVATION & LICENCE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Start
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    val isLicensed by viewModel.isActivated.collectAsStateWithLifecycle()
                    val devId = viewModel.getDeviceId()
                    val daysRemaining = viewModel.getDaysRemaining()

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFF1F5F9)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp)
                        ) {
                            if (isLicensed) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = Color(0xFF4CAF50),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Licence Active",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = Color(0xFF4CAF50)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Votre application est activée à vie sur cet appareil.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = Color(0xFFE65100),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Version d'essai : $daysRemaining jour(s)",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = Color(0xFFE65100)
                                    )
                                }
                                
                                Spacer(modifier = Modifier.height(10.dp))
                                
                                Text(
                                    text = "Rapprochez-vous du développeur pour l'activation.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                // Device ID copy section
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isDarkTheme) Color(0xFF332B25) else Color(0xFFFFF6ED))
                                        .clickable {
                                            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                            val clip = android.content.ClipData.newPlainText("ID de l'appareil", devId)
                                            clipboard.setPrimaryClip(clip)
                                            android.widget.Toast.makeText(context, "ID copié !", android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("ID DE L'APPAREIL", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (isDarkTheme) Color(0xFFFFD180) else Color(0xFF8D6E63))
                                        Text(devId, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (isDarkTheme) Color(0xFFFFD180) else Color(0xFF8D6E63))
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copier",
                                        tint = if (isDarkTheme) Color(0xFFFFD180) else Color(0xFF8D6E63),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                var keyInput by remember { mutableStateOf("") }
                                var keyError by remember { mutableStateOf(false) }

                                OutlinedTextField(
                                    value = keyInput,
                                    onValueChange = {
                                        keyInput = it.uppercase()
                                        keyError = false
                                    },
                                    placeholder = { Text("LIC-XXXX-...") },
                                    label = { Text("Clé d'activation") },
                                    singleLine = true,
                                    isError = keyError,
                                    modifier = Modifier.fillMaxWidth(),
                                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp)
                                )

                                if (keyError) {
                                    Text(
                                        text = "Clé d'activation incorrecte !",
                                        color = MaterialTheme.colorScheme.error,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Button(
                                    onClick = {
                                        val success = viewModel.activateApp(keyInput)
                                        if (success) {
                                            android.widget.Toast.makeText(context, "Suite activée avec succès !", android.widget.Toast.LENGTH_LONG).show()
                                        } else {
                                            keyError = true
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("Valider la licence", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Contact & Creation
                    Text(
                        text = "CONTACT & CRÉATION",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Start
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // Styled Intrimind Profile Container Card
                    val mainCardBg = if (isDarkTheme) Color(0xFF26242D) else Color(0xFFF5F3F7)
                    val avatarBg = if (isDarkTheme) Color(0xFF4A3B2C) else Color(0xFFFFF2D4)
                    val avatarText = if (isDarkTheme) Color(0xFFFFCC80) else Color(0xFF5D4037)
                    val badgeBg = if (isDarkTheme) Color(0xFF332B25) else Color(0xFFFFF6ED)
                    val badgeTextTint = if (isDarkTheme) Color(0xFFFFECB3) else Color(0xFF5D4037)
                    val footerTint = if (isDarkTheme) Color(0xFF9E9E9E) else Color(0xFF757575)
                    val goldAccent = if (isDarkTheme) Color(0xFFFFD180) else Color(0xFF8D6E63)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(mainCardBg)
                            .padding(16.dp)
                    ) {
                        // Profile Header with Avatar IM
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Mini modern badge avatar
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(avatarBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "IM",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = avatarText
                                )
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            Column {
                                Text(
                                    text = "IntriMind",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Application Architect & Craftsman",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = goldAccent
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Box 1: Email
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(badgeBg)
                                .clickable {
                                    val intent = Intent(Intent.ACTION_SENDTO).apply {
                                        data = Uri.parse("mailto:intrimind@gmail.com")
                                    }
                                    context.startActivity(intent)
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Email,
                                contentDescription = null,
                                tint = badgeTextTint,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = "intrimind@gmail.com",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = badgeTextTint
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Box 2: Phone number
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(badgeBg)
                                .clickable {
                                    val intent = Intent(Intent.ACTION_DIAL).apply {
                                        data = Uri.parse("tel:0792848410")
                                    }
                                    context.startActivity(intent)
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Phone,
                                contentDescription = null,
                                tint = badgeTextTint,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = "0792848410",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = badgeTextTint
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Box 3: Telegram
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(badgeBg)
                                .clickable {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/intrimind"))
                                    context.startActivity(intent)
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Send,
                                contentDescription = null,
                                tint = badgeTextTint,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = "@intrimind",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = badgeTextTint
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Footer (City Bejaia & Year 2026)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = footerTint,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Bejaia",
                                    fontSize = 11.sp,
                                    color = footerTint,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Text(
                                text = "2026",
                                fontSize = 11.sp,
                                color = footerTint,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = { showSettingsDialog = false },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("dismiss_settings"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Text(text = "OK, J'ai compris !", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    }

                    // Floating scroll discovery-arrow indicator
                    androidx.compose.animation.AnimatedVisibility(
                        visible = settingsScrollState.value < settingsScrollState.maxValue,
                        enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
                        exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 }),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 16.dp)
                    ) {
                        Surface(
                            onClick = {
                                scope.launch {
                                    settingsScrollState.animateScrollTo(settingsScrollState.maxValue)
                                }
                            },
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            tonalElevation = 6.dp,
                            shadowElevation = 6.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowDownward,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Faites défiler pour voir plus d'infos",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 2. Individual Item Ledger Detail sheet
    if (selectedItemForDetail != null) {
        val activeItem = selectedItemForDetail!!
        // Filter history transactions specifically for this item
        val itemTransactions = transactionsList.filter { it.itemId == activeItem.id }

        Dialog(onDismissRequest = { selectedItemForDetail = null }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            activeItem.currentStock <= activeItem.alertThreshold -> AlertRed
                                            activeItem.currentStock <= activeItem.alertThreshold * 1.5 -> AlertOrange
                                            else -> AlertGreen
                                        }
                                    )
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = activeItem.name,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = activeItem.category,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                )
                            }
                        }
                        IconButton(onClick = { selectedItemForDetail = null }) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Fermer")
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                    // Stock Info Badges
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Card(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = if (isDarkTheme) Color(0xFF321C1C) else Color(0xFFFFCDD2))
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(text = "Physique", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                Text(text = "${formatQty(activeItem.currentStock)} ${activeItem.unit}", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        }

                        Card(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = if (isDarkTheme) Color(0xFF321C1C) else Color(0xFFFFCDD2))
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(text = "Seuil Alerte", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                Text(text = "${formatQty(activeItem.alertThreshold)} ${activeItem.unit}", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Card(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = if (isDarkTheme) Color(0xFF321C1C) else Color(0xFFFFCDD2))
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(text = "Vous l'avez emprunté", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                Text(
                                    text = "${formatQty(activeItem.borrowedQuantity)} ${activeItem.unit}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = if (activeItem.borrowedQuantity > 0) AlertOrange else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Card(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = if (isDarkTheme) Color(0xFF321C1C) else Color(0xFFFFCDD2))
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(text = "Vous l'avez prêté", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                Text(
                                    text = "${formatQty(activeItem.lentQuantity)} ${activeItem.unit}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = if (activeItem.lentQuantity > 0) AlertGreen else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "DERNIERS MOUVEMENTS",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (itemTransactions.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Aucun mouvement enregistré",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(itemTransactions.take(8)) { tx ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.background)
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            text = when (tx.type) {
                                                "ENTREE" -> "Entrée Standard"
                                                "SORTIE" -> "Sortie Standard"
                                                "EMPRUNT" -> "Emprunté de : ${tx.partnerName.ifBlank { "Partenaire" }}"
                                                "PRET" -> "Prêté à : ${tx.partnerName.ifBlank { "Partenaire" }}"
                                                "RETOUR_EMPRUNT" -> "Rendu au partenaire"
                                                "RETOUR_PRET" -> "Partenaire a rendu"
                                                else -> tx.type
                                            },
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                        val df = SimpleDateFormat("HH:mm - dd/MM", Locale.getDefault())
                                        Text(
                                            text = df.format(Date(tx.timestamp)) + if (tx.notes.isNotBlank()) " • ${tx.notes}" else "",
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                        )
                                    }

                                    Text(
                                        text = "${if (tx.type in listOf("ENTREE", "EMPRUNT", "RETOUR_PRET")) "+" else "-"}${tx.quantity} ${tx.itemUnit}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = when (tx.type) {
                                            "ENTREE", "RETOUR_PRET" -> AlertGreen
                                            "EMPRUNT" -> AlertOrange
                                            else -> AlertRed
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = { selectedItemForDetail = null },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(text = "Fermer")
                    }
                }
            }
        }
    }

    // 3. Delete Product confirmation
    if (showDeleteConfirmItem != null) {
        val prod = showDeleteConfirmItem!!
        AlertDialog(
            onDismissRequest = { showDeleteConfirmItem = null },
            title = { Text(text = "Supprimer le produit ?") },
            text = { Text(text = "Voulez-vous supprimer définitivement '${prod.name}' ? Cela effacera également tous ses mouvements associés.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteProduct(prod)
                        showDeleteConfirmItem = null
                        Toast.makeText(context, "Produit supprimé", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text(text = "Supprimer", color = AlertRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmItem = null }) {
                    Text(text = "Annuler")
                }
            }
        )
    }

    // 4. Archive detail preview
    if (showBackupPreview != null) {
        val backup = showBackupPreview!!
        val records = backup.csvContent.split("\n").drop(1).filter { it.isNotBlank() }

        Dialog(onDismissRequest = { showBackupPreview = null }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Aperçu de Sauvegarde",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = backup.fileName,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { showBackupPreview = null }) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Fermer")
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                    Text(
                        text = "Éléments enregistrés (${backup.itemsCount}) :",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(records) { rLine ->
                            val parts = rLine.split(",")
                            if (parts.size >= 8) {
                                val name = parts[1].replace("\"", "")
                                val cat = parts[2].replace("\"", "")
                                val unit = parts[3].replace("\"", "")
                                val qtyRaw = parts[4].toDoubleOrNull() ?: 0.0
                                val qtyFormatted = formatQty(qtyRaw)
                                val borrowedRaw = parts[6].toDoubleOrNull() ?: 0.0
                                val lentRaw = parts[7].toDoubleOrNull() ?: 0.0

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.background)
                                        .padding(8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(text = name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text(text = cat, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(text = "$qtyFormatted ${abbreviateUnit(unit)}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                                        Text(text = "E:${formatQty(borrowedRaw)} P:${formatQty(lentRaw)}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                showRestoreConfirm = backup
                                showBackupPreview = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BakeryAccent),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(text = "Charger", color = Color.White)
                        }

                        OutlinedButton(
                            onClick = { showBackupPreview = null },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(text = "Fermer")
                        }
                    }
                }
            }
        }
    }

    // 5. Restore stock values confirmation
    if (showRestoreConfirm != null) {
        val backup = showRestoreConfirm!!
        AlertDialog(
            onDismissRequest = { showRestoreConfirm = null },
            title = { Text("Charger cette sauvegarde ?") },
            text = { Text("ATTENTION : Cette action va écraser les niveaux de stock physiques et d'emprunts actuels de tous vos produits correspondants par ceux de la sauvegarde du '${backup.dateString}'.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.restoreFromBackup(backup)
                        showRestoreConfirm = null
                        Toast.makeText(context, "Sauvegarde chargée avec succès !", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BakeryAccent)
                ) {
                    Text("Confirmer le chargement", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirm = null }) {
                    Text("Annuler")
                }
            }
        )
    }
}

// ================= TAB COMPOSABLES =================

// 1. STOCK OVERVIEW TAB
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StockOverviewTab(
    viewModel: StockViewModel,
    itemsList: List<StockItem>,
    searchQuery: String,
    onItemClick: (StockItem) -> Unit
) {
    val filteredItems = itemsList.filter {
        it.name.contains(searchQuery, ignoreCase = true) ||
        it.category.contains(searchQuery, ignoreCase = true)
    }

    // Calculations
    val lowStockCount = itemsList.count { it.currentStock <= it.alertThreshold }
    val warningStockCount = itemsList.count { it.currentStock > it.alertThreshold && it.currentStock <= it.alertThreshold * 1.5 }
    val okStockCount = itemsList.count { it.currentStock > it.alertThreshold * 1.5 }

    val isDarkTheme by viewModel.darkTheme.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        // Welcoming header instructions
        Text(
            text = "État global du Stock",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Consultez ici l'état physique, les alertes et les dettes de matières.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Stock count summary badges
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // OK Badge
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = if (isDarkTheme) AlertGreen.copy(alpha = 0.12f) else Color(0xFFE5FFE5))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = "Sain", fontSize = 11.sp, color = AlertGreen, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = "$okStockCount", fontSize = 18.sp, fontWeight = FontWeight.Black, color = AlertGreen)
                }
            }

            // Warning Badge
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = if (isDarkTheme) AlertOrange.copy(alpha = 0.12f) else Color(0xFFFFF6E5))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = "Bas", fontSize = 11.sp, color = AlertOrange, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = "$warningStockCount", fontSize = 18.sp, fontWeight = FontWeight.Black, color = AlertOrange)
                }
            }

            // Low alert Badge
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = if (isDarkTheme) AlertRed.copy(alpha = 0.12f) else Color(0xFFFFE5E5))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = "Alerte", fontSize = 11.sp, color = AlertRed, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = "$lowStockCount", fontSize = 18.sp, fontWeight = FontWeight.Black, color = AlertRed)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Search text field
        TextField(
            value = searchQuery,
            onValueChange = { viewModel.setSearchQuery(it) },
            placeholder = { Text("Rechercher un produit ou une catégorie...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.setSearchQuery("") }) {
                        Icon(Icons.Default.Clear, contentDescription = null)
                    }
                }
            },
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surface,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search_bar")
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Detailed table layout (Tableau détaillé grouped by Category)
        Text(
            text = "Tableau détaillé",
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(10.dp))

        if (filteredItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Aucun produit ne correspond",
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    fontSize = 13.sp
                )
            }
        } else {
            // Group filtered items by category
            val grouped = filteredItems.groupBy { it.category }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    // Header row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "Produit", modifier = Modifier.weight(2f), fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                        Text(text = "Physique", modifier = Modifier.weight(1.2f), fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
                        Text(text = "Emprunté", modifier = Modifier.weight(1.2f), fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
                        Text(text = "Prêté", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
                        Text(text = "Seuil", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), thickness = 1.dp)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        grouped.forEach { (category, items) ->
                            // Subheading
                            Text(
                                text = category,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.background)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            items.forEach { item ->
                                val statusIndicatorColor = when {
                                    item.currentStock <= item.alertThreshold -> AlertRed
                                    item.currentStock <= item.alertThreshold * 1.5 -> AlertOrange
                                    else -> AlertGreen
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onItemClick(item) }
                                        .padding(vertical = 12.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Product block
                                    Row(
                                        modifier = Modifier.weight(2f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(statusIndicatorColor)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Column {
                                            Text(text = item.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(text = "Unité : ${item.unit}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                                        }
                                    }

                                    // Physique qty
                                    Text(
                                        text = formatQty(item.currentStock),
                                        fontWeight = FontWeight.Black,
                                        fontSize = 13.sp,
                                        modifier = Modifier.weight(1.2f),
                                        textAlign = TextAlign.Center
                                    )

                                    // Emprunté qty
                                    Text(
                                        text = formatQty(item.borrowedQuantity),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = if (item.borrowedQuantity > 0) AlertOrange else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                        modifier = Modifier.weight(1.2f),
                                        textAlign = TextAlign.Center
                                    )

                                    // Prêté qty
                                    Text(
                                        text = formatQty(item.lentQuantity),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = if (item.lentQuantity > 0) AlertGreen else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                        modifier = Modifier.weight(1f),
                                        textAlign = TextAlign.Center
                                    )

                                    // Alert Threshold
                                    Text(
                                        text = formatQty(item.alertThreshold),
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                        modifier = Modifier.weight(1f),
                                        textAlign = TextAlign.Center
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.background.copy(alpha = 0.5f), thickness = 0.5.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

// 2. TRANSACTIONS TAB (Entrées, Sorties & Emprunts/Prêts Sub-tabs)
@Composable
fun TransactionsTab(
    viewModel: StockViewModel,
    itemsList: List<StockItem>,
    transactionsList: List<StockTransaction>,
    scope: CoroutineScope,
    snackbarHostState: SnackbarHostState
) {
    var subTabState by remember { mutableStateOf(0) } // 0: Standard movement, 1: Emprunt & Prêt movement

    // Standard states
    var standardType by remember { mutableStateOf("ENTREE") } // "ENTREE" or "SORTIE"
    var selectedItemId by remember { mutableStateOf(0) }
    var qtyString by remember { mutableStateOf("") }
    var standardSupplier by remember { mutableStateOf("") }
    var noteString by remember { mutableStateOf("") }

    // Borrow Loan states
    var borrowType by remember { mutableStateOf("EMPRUNT") } // "EMPRUNT", "PRET", "RETOUR_EMPRUNT", "RETOUR_PRET"
    var selectedBorrowItemId by remember { mutableStateOf(0) }
    var borrowQtyString by remember { mutableStateOf("") }
    var partnerName by remember { mutableStateOf("") }
    var borrowNoteString by remember { mutableStateOf("") }

    val isDarkTheme by viewModel.darkTheme.collectAsStateWithLifecycle()
    var showDeleteConfirmTx by remember { mutableStateOf<StockTransaction?>(null) }

    val context = LocalContext.current

    // Initialize default picker IDs
    if (selectedItemId == 0 && itemsList.isNotEmpty()) {
        selectedItemId = itemsList.first().id
    }
    if (selectedBorrowItemId == 0 && itemsList.isNotEmpty()) {
        selectedBorrowItemId = itemsList.first().id
    }

    val focusManager = LocalFocusManager.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { focusManager.clearFocus() })
            }
            .imePadding()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        // Explanations
        Text(
            text = "Enregistrement des Mouvements",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Ajoutez des entrées en stock ou gérez vos prêts de matières avec d'autres boulangeries.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Tab sub controls
        TabRow(
            selectedTabIndex = subTabState,
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.clip(RoundedCornerShape(12.dp))
        ) {
            Tab(
                selected = subTabState == 0,
                onClick = { subTabState = 0 },
                text = { Text("Physique (E/S)", fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                modifier = Modifier.testTag("subtab_standard")
            )
            Tab(
                selected = subTabState == 1,
                onClick = { subTabState = 1 },
                text = { Text("Emprunts/Prêts", fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                modifier = Modifier.testTag("subtab_loans")
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (itemsList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Veuillez d'abord créer des produits dans 'Produits' !",
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold
                )
            }
        } else {
            // Tab 1: Standard Stock Adjustment
            if (subTabState == 0) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "Ajustement de stock standard",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        // Type Choice buttons (Same dimensions and style!)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val activeBg = MaterialTheme.colorScheme.primary
                            val inactiveBg = if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFE2E8F0)
                            val activeTextColor = Color.White
                            val inactiveTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)

                            Button(
                                onClick = { standardType = "ENTREE" },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (standardType == "ENTREE") activeBg else inactiveBg,
                                    contentColor = if (standardType == "ENTREE") activeTextColor else inactiveTextColor
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("chip_entree")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Entrée", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            Button(
                                onClick = { standardType = "SORTIE" },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (standardType == "SORTIE") activeBg else inactiveBg,
                                    contentColor = if (standardType == "SORTIE") activeTextColor else inactiveTextColor
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("chip_sortie")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sortie", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Product selector spinner simulations
                        Text(
                            text = "Sélectionner le produit",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        var expandedSpinner by remember { mutableStateOf(false) }
                        val activeItem = itemsList.find { it.id == selectedItemId } ?: itemsList.first()

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.background)
                                .clickable { expandedSpinner = true }
                                .padding(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = "${activeItem.name} (${activeItem.category})", fontWeight = FontWeight.Bold)
                                Icon(imageVector = Icons.Default.ArrowDropDown, contentDescription = null)
                            }

                            DropdownMenu(
                                expanded = expandedSpinner,
                                onDismissRequest = { expandedSpinner = false },
                                modifier = Modifier.fillMaxWidth(0.85f)
                            ) {
                                itemsList.forEach { p ->
                                    DropdownMenuItem(
                                        text = { Text("${p.name} (${p.category})") },
                                        onClick = {
                                            selectedItemId = p.id
                                            expandedSpinner = false
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Quantity input
                        Text(
                            text = "Quantité à impacter (Unité : ${activeItem.unit})",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = qtyString,
                            onValueChange = { qtyString = it },
                            placeholder = { Text("0") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("qty_input")
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        if (standardType == "ENTREE") {
                            Text(
                                text = "Fournisseur (Obligatoire pour les entrées)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = standardSupplier,
                                onValueChange = { standardSupplier = it },
                                placeholder = { Text("Ex: Fournisseur X") },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("supplier_input")
                            )

                            Spacer(modifier = Modifier.height(14.dp))
                        }

                        // Observation / notes
                        Text(
                            text = "Notes / Motif (optionnel)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = noteString,
                            onValueChange = { noteString = it },
                            placeholder = { Text("Ex: Reçu livraison du moulin") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("note_input")
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        Button(
                            onClick = {
                                val dQty = qtyString.replace("\\s+".toRegex(), "").replace(",", ".").toDoubleOrNull()
                                if (dQty == null || dQty <= 0) {
                                    scope.launch { snackbarHostState.showSnackbar("Veuillez saisir une quantité valide (> 0)") }
                                    return@Button
                                }
                                if (standardType == "ENTREE" && standardSupplier.isBlank()) {
                                    scope.launch { snackbarHostState.showSnackbar("Veuillez remplir le fournisseur") }
                                    return@Button
                                }
                                viewModel.addTransaction(
                                    itemId = selectedItemId,
                                    quantity = dQty,
                                    type = standardType,
                                    partnerName = if (standardType == "ENTREE") standardSupplier else "",
                                    notes = noteString
                                )
                                qtyString = ""
                                if (standardType == "ENTREE") {
                                    standardSupplier = ""
                                }
                                noteString = ""
                                Toast.makeText(context, "Mouvement enregistré avec succès !", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_standard_movement"),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text(text = "Enregistrer le mouvement", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                // Tab 2: Borrow / Loan system to partners
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "Gestion des Emprunts & Prêts de matière",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Prêtez de la farine ou empruntez d'autres composants, l'impact sur le stock physique et les obligations sera calculé automatiquement.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        val activeBg = MaterialTheme.colorScheme.primary
                        val inactiveBg = if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFE2E8F0)
                        val activeTextColor = Color.White
                        val inactiveTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { borrowType = "EMPRUNT" },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (borrowType == "EMPRUNT") activeBg else inactiveBg,
                                        contentColor = if (borrowType == "EMPRUNT") activeTextColor else inactiveTextColor
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("chip_borrow"),
                                    contentPadding = PaddingValues(horizontal = 4.dp)
                                ) {
                                    Text("📥 Emprunté", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                                Button(
                                    onClick = { borrowType = "PRET" },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (borrowType == "PRET") activeBg else inactiveBg,
                                        contentColor = if (borrowType == "PRET") activeTextColor else inactiveTextColor
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("chip_lend"),
                                    contentPadding = PaddingValues(horizontal = 4.dp)
                                ) {
                                    Text("📤 Prêté", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { borrowType = "RETOUR_EMPRUNT" },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (borrowType == "RETOUR_EMPRUNT") activeBg else inactiveBg,
                                        contentColor = if (borrowType == "RETOUR_EMPRUNT") activeTextColor else inactiveTextColor
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("chip_return_borrow"),
                                    contentPadding = PaddingValues(horizontal = 4.dp)
                                ) {
                                    Text("📤 Rendu", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                                Button(
                                    onClick = { borrowType = "RETOUR_PRET" },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (borrowType == "RETOUR_PRET") activeBg else inactiveBg,
                                        contentColor = if (borrowType == "RETOUR_PRET") activeTextColor else inactiveTextColor
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("chip_reclaim_lend"),
                                    contentPadding = PaddingValues(horizontal = 4.dp)
                                ) {
                                    Text("📥 Récupéré", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }


                        Spacer(modifier = Modifier.height(14.dp))

                        // Partner selection
                        Text(
                            text = "Nom du partenaire / Boulangerie confrère",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = partnerName,
                            onValueChange = { partnerName = it },
                            placeholder = { Text("Ex: Boulangerie Al Rayan") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("partner_input")
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Product selector spinner simulations
                        Text(
                            text = "Produit concerné",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        var expandedSpinner2 by remember { mutableStateOf(false) }
                        val activeItem2 = itemsList.find { it.id == selectedBorrowItemId } ?: itemsList.first()

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.background)
                                .clickable { expandedSpinner2 = true }
                                .padding(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = "${activeItem2.name} (${activeItem2.category})", fontWeight = FontWeight.Bold)
                                Icon(imageVector = Icons.Default.ArrowDropDown, contentDescription = null)
                            }

                            DropdownMenu(
                                expanded = expandedSpinner2,
                                onDismissRequest = { expandedSpinner2 = false },
                                modifier = Modifier.fillMaxWidth(0.85f)
                            ) {
                                itemsList.forEach { p ->
                                    DropdownMenuItem(
                                        text = { Text("${p.name} (${p.category})") },
                                        onClick = {
                                            selectedBorrowItemId = p.id
                                            expandedSpinner2 = false
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Quantity input
                        Text(
                            text = "Quantité (Unité : ${activeItem2.unit})",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = borrowQtyString,
                            onValueChange = { borrowQtyString = it },
                            placeholder = { Text("0") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("borrow_qty_input")
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Observation
                        Text(
                            text = "Notes / Motif d'emprunt",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = borrowNoteString,
                            onValueChange = { borrowNoteString = it },
                            placeholder = { Text("Ex: Panne de farine chez eux") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("borrow_note_input")
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        Button(
                            onClick = {
                                val dQty = borrowQtyString.replace("\\s+".toRegex(), "").replace(",", ".").toDoubleOrNull()
                                if (partnerName.isBlank()) {
                                    scope.launch { snackbarHostState.showSnackbar("Veuillez spécifier le nom du partenaire") }
                                    return@Button
                                }
                                if (dQty == null || dQty <= 0) {
                                    scope.launch { snackbarHostState.showSnackbar("Saisissez une quantité valide (> 0)") }
                                    return@Button
                                }
                                viewModel.addTransaction(
                                    itemId = selectedBorrowItemId,
                                    quantity = dQty,
                                    type = borrowType,
                                    partnerName = partnerName,
                                    notes = borrowNoteString
                                )
                                borrowQtyString = ""
                                partnerName = ""
                                borrowNoteString = ""
                                Toast.makeText(context, "Opération d'emprunt enregistrée !", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_borrow_movement"),
                            colors = ButtonDefaults.buttonColors(containerColor = BakeryAccent)
                        ) {
                            Text(text = "Enregistrer l'opération", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // History logs at the bottom
        Text(
            text = "Journal récent des transactions",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(10.dp))

        if (transactionsList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Aucun historique disponible",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )
            }
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    transactionsList.take(15).forEach { tx ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when (tx.type) {
                                                "ENTREE" -> AlertGreen.copy(alpha = 0.15f)
                                                "SORTIE" -> AlertRed.copy(alpha = 0.15f)
                                                "EMPRUNT" -> AlertOrange.copy(alpha = 0.15f)
                                                "PRET" -> BakeryBlueDark.copy(alpha = 0.15f)
                                                else -> AlertMuted.copy(alpha = 0.15f)
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = when (tx.type) {
                                            "ENTREE" -> Icons.Default.Add
                                            "SORTIE" -> Icons.Default.Remove
                                            "EMPRUNT" -> Icons.Default.ArrowDownward
                                            "PRET" -> Icons.Default.ArrowUpward
                                            else -> Icons.Default.SwapCalls
                                        },
                                        contentDescription = null,
                                        tint = when (tx.type) {
                                            "ENTREE" -> AlertGreen
                                            "SORTIE" -> AlertRed
                                            "EMPRUNT" -> AlertOrange
                                            "PRET" -> BakeryBlue
                                            else -> AlertMuted
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                Column {
                                    Text(
                                        text = "${tx.itemName} — " + when (tx.type) {
                                            "ENTREE" -> "Entrée"
                                            "SORTIE" -> "Dépense"
                                            "EMPRUNT" -> "Emprunté de : ${tx.partnerName}"
                                            "PRET" -> "Prêté à : ${tx.partnerName}"
                                            "RETOUR_EMPRUNT" -> "Rendu : ${tx.partnerName}"
                                            "RETOUR_PRET" -> "Récupéré : ${tx.partnerName}"
                                            else -> tx.type
                                        },
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val df = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                                    Text(
                                        text = df.format(Date(tx.timestamp)) + if (tx.notes.isNotBlank()) " • ${tx.notes}" else "",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${if (tx.type in listOf("ENTREE", "EMPRUNT", "RETOUR_PRET")) "+" else "-"}${tx.quantity} ${tx.itemUnit}",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp,
                                    color = when (tx.type) {
                                        "ENTREE", "EMPRUNT", "RETOUR_PRET" -> AlertGreen
                                        else -> AlertRed
                                    }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                IconButton(
                                    onClick = { showDeleteConfirmTx = tx },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Supprimer",
                                        tint = AlertRed.copy(alpha = 0.5f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.background.copy(alpha = 0.5f), thickness = 0.5.dp)
                    }
                }
            }
        }
    }

    if (showDeleteConfirmTx != null) {
        val tx = showDeleteConfirmTx!!
        val df = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        AlertDialog(
            onDismissRequest = { showDeleteConfirmTx = null },
            title = { Text(text = "Supprimer le mouvement ?") },
            text = { Text(text = "Voulez-vous supprimer définitivement ce mouvement de ${tx.quantity} ${tx.itemUnit} du ${df.format(Date(tx.timestamp))} ? Le stock physique sera recalculé.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteTransaction(tx)
                        showDeleteConfirmTx = null
                        Toast.makeText(context, "Mouvement supprimé", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text(text = "Supprimer", color = AlertRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmTx = null }) {
                    Text(text = "Annuler")
                }
            }
        )
    }
}

// 3. CATALOGUE / CONFIG PRODUCTS TAB
@Composable
fun ConfigProductsTab(
    viewModel: StockViewModel,
    itemsList: List<StockItem>,
    onDeleteRequest: (StockItem) -> Unit,
    scope: CoroutineScope,
    snackbarHostState: SnackbarHostState
) {
    val isDarkTheme by viewModel.darkTheme.collectAsStateWithLifecycle()
    var prodName by remember { mutableStateOf("") }
    var prodThresholdString by remember { mutableStateOf("") }
    var prodUnit by remember { mutableStateOf("kg") }
    var prodCategory by remember { mutableStateOf("Matières Premières") }
    var initialStockString by remember { mutableStateOf("") }

    val context = LocalContext.current

    val units = listOf("Sac", "Bouteille", "Kg", "Boite", "Carton", "fardeau", "Unité")
    val categories = listOf("Matières Premières", "Emballages", "Autres")

    val focusManager = LocalFocusManager.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { focusManager.clearFocus() })
            }
            .imePadding()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "Catalogue & Nouveau Produit",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Enregistrez ici les matières premières que le boulanger possède en stock.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Create Container Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = "Ajouter un produit au stock",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(12.dp))

                // Name field
                Text(
                    text = "Nom du produit (Ex: Farine Sec, Levure, Sucre...)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = prodName,
                    onValueChange = { prodName = it },
                    placeholder = { Text("Ex: Farine de Force") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_product_name")
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Threshold & Initial stock values
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Seuil d'alerte",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = prodThresholdString,
                            onValueChange = { prodThresholdString = it },
                            placeholder = { Text("0") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("new_product_threshold")
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Stock initial",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = initialStockString,
                            onValueChange = { initialStockString = it },
                            placeholder = { Text("0") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("new_product_stock_initial")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Unit selection
                Text(
                    text = "Unités de mesure",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
                Spacer(modifier = Modifier.height(6.dp))
                var expanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded }
                ) {
                    OutlinedTextField(
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(),
                        readOnly = true,
                        value = prodUnit,
                        onValueChange = {},
                        label = { Text("Sélectionnez l'unité") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        colors = OutlinedTextFieldDefaults.colors(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        units.forEach { selectionOption ->
                            DropdownMenuItem(
                                text = { Text(selectionOption) },
                                onClick = {
                                    prodUnit = selectionOption
                                    expanded = false
                                },
                                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Category chips
                Text(
                    text = "Catégorie",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val activeBg = MaterialTheme.colorScheme.primary
                    val inactiveBg = if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFE2E8F0)
                    val activeTextColor = Color.White
                    val inactiveTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)

                    categories.forEach { c ->
                        Button(
                            onClick = { prodCategory = c },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (prodCategory == c) activeBg else inactiveBg,
                                contentColor = if (prodCategory == c) activeTextColor else inactiveTextColor
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .testTag("category_chip_$c"),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = c,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = {
                        val dThresh = prodThresholdString.replace("\\s+".toRegex(), "").replace(",", ".").toDoubleOrNull() ?: 0.0
                        val dInit = initialStockString.replace("\\s+".toRegex(), "").replace(",", ".").toDoubleOrNull() ?: 0.0

                        if (prodName.isBlank()) {
                            scope.launch { snackbarHostState.showSnackbar("Saisissez un nom de produit") }
                            return@Button
                        }
                        if (dThresh < 0) {
                            scope.launch { snackbarHostState.showSnackbar("Le seuil doit être supérieur ou égal à 0") }
                            return@Button
                        }

                        viewModel.addProduct(
                            name = prodName,
                            unit = prodUnit,
                            alertThreshold = dThresh,
                            category = prodCategory,
                            initialStock = dInit
                        )

                        prodName = ""
                        prodThresholdString = ""
                        initialStockString = "0"

                        Toast.makeText(context, "Produit enregistré dans le catalogue !", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("submit_product"),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text(text = "+ Enregistrer le produit", fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Catalog List
        Text(
            text = "Catalogue Produits",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(10.dp))

        if (itemsList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "Aucun produit dans le catalogue", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
            }
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    itemsList.forEach { p ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(text = p.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(text = "${p.category} • Seuil: ${p.alertThreshold} ${p.unit}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                            }

                            IconButton(
                                onClick = { onDeleteRequest(p) },
                                modifier = Modifier.testTag("delete_item_${p.id}")
                            ) {
                                Icon(imageVector = Icons.Default.Delete, contentDescription = "Supprimer", tint = AlertRed)
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.background.copy(alpha = 0.5f), thickness = 0.5.dp)
                    }
                }
            }
        }
    }
}

// 4. ARCHIVES / BACKUPS TAB
@Composable
fun ArchivesTab(
    viewModel: StockViewModel,
    latest5: List<BackupLog>,
    allBackups: List<BackupLog>,
    backupFolder: String,
    backupFolderUri: String,
    onChooseFolder: () -> Unit,
    onPreviewBackup: (BackupLog) -> Unit,
    onRestoreRequest: (BackupLog) -> Unit,
    scope: CoroutineScope,
    snackbarHostState: SnackbarHostState
) {
    val context = LocalContext.current
    var showDeleteConfirmBackup by remember { mutableStateOf<BackupLog?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "Archives de la Boulangerie",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Retrouvez vos journées sauvegardées depuis les fichiers CSV de vos dossiers de sauvegarde.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Save Folder Chooser Layout (As requested!)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "Dossier de sauvegarde", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    TextButton(
                        onClick = { onChooseFolder() },
                        modifier = Modifier.testTag("change_folder_btn")
                    ) {
                        Text(text = "Changer", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Shows the selected folder path
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.background)
                        .padding(14.dp)
                ) {
                    Text(
                        text = if (backupFolder == "Dossier") "Dossier non sélectionné (Interne par défaut)" else backupFolder,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        color = if (backupFolder == "Dossier") MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                var showBackupWarningDialog by remember { mutableStateOf(false) }

                val executeSyncBackup = {
                    scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        val (fileName, csvData) = viewModel.prepareBackupData()
                        if (fileName.isEmpty() || csvData.isEmpty()) {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                snackbarHostState.showSnackbar("Ajoutez d'abord des matières au stock !")
                            }
                        } else {
                            var success = false
                            
                            if (backupFolderUri.isNotEmpty()) {
                                try {
                                    val treeUri = Uri.parse(backupFolderUri)
                                    val pickedDir = DocumentFile.fromTreeUri(context, treeUri)
                                    if (pickedDir != null && pickedDir.exists()) {
                                        val newFile = pickedDir.createFile("text/csv", fileName)
                                        if (newFile != null) {
                                            context.contentResolver.openOutputStream(newFile.uri)?.use { os ->
                                                os.write(csvData.toByteArray())
                                            }
                                            success = true
                                        }
                                    }
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                }
                            }
                            
                            // Fallback to app-specific directory if necessary
                            if (!success) {
                                 try {
                                     val fallbackDir = context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS)
                                     if (fallbackDir != null) {
                                         val file = java.io.File(fallbackDir, fileName)
                                         file.writeText(csvData)
                                         success = true
                                     }
                                 } catch (e: Exception) {
                                     e.printStackTrace()
                                 }
                            }

                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                if (success) {
                                     viewModel.saveBackupLog(fileName, SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()), csvData, 0, 0.0, backupFolder)
                                     viewModel.setLastBackupToday()
                                     snackbarHostState.showSnackbar("Sauvegarde créée avec succès!")
                                } else {
                                     snackbarHostState.showSnackbar("Erreur lors de la création de la sauvegarde.")
                                }
                            }
                        }
                    }
                }

                if (showBackupWarningDialog) {
                    AlertDialog(
                        onDismissRequest = { showBackupWarningDialog = false },
                        title = { Text("Attention") },
                        text = { Text("Une sauvegarde a déjà été effectuée aujourd'hui. Voulez-vous vraiment créer une nouvelle sauvegarde et potentiellement créer un doublon ?") },
                        confirmButton = {
                            Button(onClick = {
                                showBackupWarningDialog = false
                                executeSyncBackup()
                            }) {
                                Text("Oui, Sauvegarder")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showBackupWarningDialog = false }) {
                                Text("Annuler")
                            }
                        }
                    )
                }

                // Save button
                Button(
                    onClick = {
                        if (viewModel.hasBackedUpToday()) {
                            showBackupWarningDialog = true
                        } else {
                            executeSyncBackup()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("export_csv_btn"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BakeryAccent)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.Save, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "Créer une Sauvegarde / Exporter CSV", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // List of last 5 Saves
        Text(
            text = "Les 5 dernières sauvegardes",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(10.dp))

        if (latest5.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "Aucune sauvegarde enregistrée pour l'instant", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
            }
        } else {
            latest5.forEach { log ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Backup,
                                contentDescription = null,
                                tint = BakeryAccent,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Journée du ${log.dateString}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "${log.itemsCount} produits • ${log.fileName}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            TextButton(
                                onClick = { onPreviewBackup(log) },
                                modifier = Modifier.testTag("preview_${log.id}")
                            ) {
                                Text(text = "Voir", fontWeight = FontWeight.Bold, color = BakeryAccent)
                            }
                            IconButton(onClick = { showDeleteConfirmBackup = log }) {
                                Icon(imageVector = Icons.Default.Delete, contentDescription = "Supprimer", tint = AlertRed.copy(alpha = 0.6f))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirmBackup != null) {
        val backup = showDeleteConfirmBackup!!
        AlertDialog(
            onDismissRequest = { showDeleteConfirmBackup = null },
            title = { Text(text = "Supprimer la sauvegarde ?") },
            text = { Text(text = "Voulez-vous supprimer définitivement la sauvegarde du '${backup.dateString}' (${backup.fileName}) ? Cette action est irréversible.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteBackup(backup)
                        showDeleteConfirmBackup = null
                        Toast.makeText(context, "Sauvegarde supprimée", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text(text = "Supprimer", color = AlertRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmBackup = null }) {
                    Text(text = "Annuler")
                }
            }
        )
    }
}

// Supporting helper class for Supplier ledger summarizing
private data class SupplierFinanceInfo(
    val name: String,
    val totalPurchased: Double,
    val totalPaid: Double,
    val outstandingDebt: Double
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinancesTab(
    viewModel: StockViewModel,
    transactionsList: List<StockTransaction>,
    scope: CoroutineScope,
    snackbarHostState: SnackbarHostState
) {
    var selectedSubTab by remember { mutableStateOf(0) } // 0: Échéances d'Achats, 1: Par Fournisseur
    var statusFilter by remember { mutableStateOf("ALL") } // "ALL", "DEBT", "PAID", "UNCONFIGURED"
    var searchText by remember { mutableStateOf("") }

    // Dialog editing states
    var editingTransaction by remember { mutableStateOf<StockTransaction?>(null) }
    var editSupplier by remember { mutableStateOf("") }
    var editTotalPrice by remember { mutableStateOf("") }
    var editAmountPaid by remember { mutableStateOf("") }

    // Repayment states
    var supplierRepaymentTarget by remember { mutableStateOf<String?>(null) }
    var repaymentAmount by remember { mutableStateOf("") }

    val isDarkTheme by viewModel.darkTheme.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Only "ENTREE" represents material purchasing
    val entrees = transactionsList.filter { it.type == "ENTREE" }

    // Aggregate statistics
    val totalPurchasedAll = entrees.sumOf { it.totalPrice }
    val totalPaidAll = entrees.sumOf { it.amountPaid }
    val totalDebtAll = totalPurchasedAll - totalPaidAll

    // Grouping by supplier name for debt lists
    val suppliersData = entrees
        .filter { it.partnerName.isNotBlank() }
        .groupBy { it.partnerName.trim() }
        .map { (supplier, txs) ->
            val totalPurchased = txs.sumOf { it.totalPrice }
            val totalPaid = txs.sumOf { it.amountPaid }
            val totalDebt = totalPurchased - totalPaid
            SupplierFinanceInfo(supplier, totalPurchased, totalPaid, totalDebt)
        }
        .filter { info ->
            searchText.isEmpty() || info.name.contains(searchText, ignoreCase = true)
        }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Headers
        Text(
            text = "Gestion des Achats & Dettes",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Suivi des paiements cash et arriérés de crédit pour vos matières premières.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Aggregate stats banner
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFECEBFC)
            ),
            shape = RoundedCornerShape(14.dp),
            elevation = CardDefaults.cardElevation(2.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Bilan Financier Global",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Achats Totaux",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${formatQty(totalPurchasedAll)} DA",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sommes Réglées",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${formatQty(totalPaidAll)} DA",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = AlertGreen
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Dettes Restantes",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${formatQty(totalDebtAll)} DA",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = if (totalDebtAll > 0) AlertRed else AlertMuted
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Sub categories switching
        TabRow(
            selectedTabIndex = selectedSubTab,
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.clip(RoundedCornerShape(12.dp))
        ) {
            Tab(
                selected = selectedSubTab == 0,
                onClick = { selectedSubTab = 0 },
                text = { Text("Achats", fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                modifier = Modifier.testTag("subtab_purchases")
            )
            Tab(
                selected = selectedSubTab == 1,
                onClick = { selectedSubTab = 1 },
                text = { Text("Échéances d'achats", fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                modifier = Modifier.testTag("subtab_suppliers")
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Search Bar for either suppliers or items
        OutlinedTextField(
            value = searchText,
            onValueChange = { searchText = it },
            placeholder = { Text(if (selectedSubTab == 0) "Rechercher une matière ou fournisseur..." else "Rechercher un fournisseur...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("finance_search_field"),
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (selectedSubTab == 0) {
            // Filter Chips for Buying status
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = statusFilter == "ALL",
                    onClick = { statusFilter = "ALL" },
                    label = { Text("Tout voir") }
                )
                FilterChip(
                    selected = statusFilter == "UNCONFIGURED",
                    onClick = { statusFilter = "UNCONFIGURED" },
                    label = { Text("À Configurer") }
                )
                FilterChip(
                    selected = statusFilter == "DEBT",
                    onClick = { statusFilter = "DEBT" },
                    label = { Text("Avec Dettes") }
                )
                FilterChip(
                    selected = statusFilter == "PAID",
                    onClick = { statusFilter = "PAID" },
                    label = { Text("Payées Cash") }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Filtering entrees based on chips + search text
            val filteredEntrees = entrees.filter { entry ->
                val matchesSearch = entry.itemName.contains(searchText, ignoreCase = true) || 
                                    entry.partnerName.contains(searchText, ignoreCase = true)
                val matchesFilter = when (statusFilter) {
                    "UNCONFIGURED" -> !entry.isPaymentConfigured
                    "DEBT" -> entry.isPaymentConfigured && (entry.totalPrice > entry.amountPaid)
                    "PAID" -> entry.isPaymentConfigured && (entry.totalPrice > 0.0 && entry.totalPrice == entry.amountPaid)
                    else -> true
                }
                matchesSearch && matchesFilter
            }

            if (filteredEntrees.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.CompareArrows,
                            contentDescription = "No Purchases",
                            modifier = Modifier.size(60.dp),
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Aucun achat ne correspond.",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                        )
                        Text(
                            text = "Ajoutez des entrées de stock dans l'onglet Mouvements pour alimenter ce tableau.",
                            textAlign = TextAlign.Center,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredEntrees) { tx ->
                        val formattedDate = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(tx.timestamp))
                        val outstanding = tx.totalPrice - tx.amountPaid

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    editingTransaction = tx
                                    editSupplier = tx.partnerName
                                    editTotalPrice = if (tx.totalPrice > 0) formatQty(tx.totalPrice) else ""
                                    editAmountPaid = if (tx.isPaymentConfigured) formatQty(tx.amountPaid) else ""
                                },
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (!tx.isPaymentConfigured) MaterialTheme.colorScheme.outlineVariant else Color.Transparent
                            )
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tx.itemName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp
                                        )
                                        Text(
                                            text = "Reçu le $formattedDate",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                        )
                                    }
                                    
                                    // Raw quantity
                                    Text(
                                        text = "+ ${formatQty(tx.quantity)} ${abbreviateUnit(tx.itemUnit)}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = AlertGreen
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Business,
                                            contentDescription = "Fournisseur",
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (tx.partnerName.isNotBlank()) tx.partnerName else "Fournisseur non défini",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                        )
                                    }

                                    // Dynamic badge
                                    val badgeColor = if (!tx.isPaymentConfigured) {
                                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f)
                                    } else if (outstanding <= 0.0 && tx.totalPrice > 0.0) {
                                        AlertGreen.copy(alpha = 0.15f)
                                    } else if (tx.amountPaid > 0.0) {
                                        AlertOrange.copy(alpha = 0.15f)
                                    } else {
                                        AlertRed.copy(alpha = 0.15f)
                                    }

                                    val badgeTextColor = if (!tx.isPaymentConfigured) {
                                        MaterialTheme.colorScheme.secondary
                                    } else if (outstanding <= 0.0 && tx.totalPrice > 0.0) {
                                        AlertGreen
                                    } else if (tx.amountPaid > 0.0) {
                                        AlertOrange
                                    } else {
                                        AlertRed
                                    }

                                    val badgeText = if (!tx.isPaymentConfigured) {
                                        "À Configurer"
                                    } else if (outstanding <= 0.0 && tx.totalPrice > 0.0) {
                                        "Payé Cash"
                                    } else if (tx.amountPaid > 0.0) {
                                        "Dette Partielle"
                                    } else {
                                        "Dette Totale"
                                    }

                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(badgeColor)
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = badgeText,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = badgeTextColor
                                        )
                                    }
                                }

                                if (tx.isPaymentConfigured) {
                                    Divider(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Achat: ${formatQty(tx.totalPrice)} DA",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Réglé: ${formatQty(tx.amountPaid)} DA",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = AlertGreen
                                        )
                                        Text(
                                            text = "Dette: ${formatQty(outstanding)} DA",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (outstanding > 0) AlertRed else AlertMuted
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "⚡ Appuyez ici pour renseigner le prix et l'acompte payé.",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Suppliers aggregation list
            val filteredSuppliers = suppliersData.filter { it.outstandingDebt > 0.0 }
            if (filteredSuppliers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "No Debts",
                            modifier = Modifier.size(60.dp),
                            tint = AlertGreen.copy(alpha = 0.3f)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Félicitations ! Aucune dette.",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = AlertGreen
                        )
                        Text(
                            text = "Toutes vos factures enregistrées sont d'ores et déjà réglées auprès de vos fournisseurs.",
                            textAlign = TextAlign.Center,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredSuppliers) { info ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(
                                            imageVector = Icons.Default.Business,
                                            contentDescription = "Supplier",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = info.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(AlertRed.copy(alpha = 0.15f))
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "Crédit En Cours",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = AlertRed
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            text = "Total Engagé",
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                        )
                                        Text(
                                            text = "${formatQty(info.totalPurchased)} DA",
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 13.sp
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "Déjà Réglé",
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                        )
                                        Text(
                                            text = "${formatQty(info.totalPaid)} DA",
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 13.sp,
                                            color = AlertGreen
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "Dette Restante",
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                        )
                                        Text(
                                            text = "${formatQty(info.outstandingDebt)} DA",
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 14.sp,
                                            color = AlertRed
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                Button(
                                    onClick = {
                                        supplierRepaymentTarget = info.name
                                        repaymentAmount = ""
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Settle",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Régler / Versement Cash",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // --- DIALOG 1: CONFIGURING OR EDITING AN INSTANCE OF PURCHASE (ENTREE) ---
    if (editingTransaction != null) {
        val tx = editingTransaction!!
        Dialog(onDismissRequest = { editingTransaction = null }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                val focusManager = LocalFocusManager.current
                Column(
                    modifier = Modifier
                        .pointerInput(Unit) {
                            detectTapGestures(onTap = { focusManager.clearFocus() })
                        }
                        .imePadding()
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Détails Financiers Achat",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Matière : ${tx.itemName} (${formatQty(tx.quantity)} ${tx.itemUnit})",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // TextField Supplier
                    OutlinedTextField(
                        value = editSupplier,
                        onValueChange = { editSupplier = it },
                        label = { Text("Nom du Fournisseur") },
                        placeholder = { Text("Ex: Moulin d'Alger, Sarl Farine") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // TextField Total Price
                    OutlinedTextField(
                        value = editTotalPrice,
                        onValueChange = { editTotalPrice = it },
                        label = { Text("Somme Totale Achat (DA)") },
                        placeholder = { Text("Ex: 12500") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(8.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // TextField Amount Paid
                    OutlinedTextField(
                        value = editAmountPaid,
                        onValueChange = { editAmountPaid = it },
                        label = { Text("Montant Réglé Cash (DA)") },
                        placeholder = { Text("Ex: 5000") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(8.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Quick utility buttons to automate calculations on touch screens
                    Text(
                        text = "Raccourcis Mobiles :",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = {
                                editAmountPaid = editTotalPrice
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AlertGreen.copy(alpha = 0.15f),
                                contentColor = AlertGreen
                            ),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text("Plein Cash", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                val tot = editTotalPrice.replace("\\s+".toRegex(), "").replace(",", ".").toDoubleOrNull() ?: 0.0
                                editAmountPaid = formatQty(tot / 2.0)
                            },
                            modifier = Modifier.weight(1.5f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AlertOrange.copy(alpha = 0.15f),
                                contentColor = AlertOrange
                            ),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text("Moitié (50%)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                editAmountPaid = "0"
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AlertRed.copy(alpha = 0.15f),
                                contentColor = AlertRed
                            ),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text("Crédit (0)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { editingTransaction = null }) {
                            Text("Annuler")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val total = editTotalPrice.replace("\\s+".toRegex(), "").replace(",", ".").toDoubleOrNull() ?: 0.0
                                val paid = editAmountPaid.replace("\\s+".toRegex(), "").replace(",", ".").toDoubleOrNull() ?: 0.0
                                viewModel.updateTransactionFinance(tx.id, editSupplier, total, paid)
                                editingTransaction = null
                                Toast.makeText(context, "Détails financiers mis à jour !", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Enregistrer")
                        }
                    }
                }
            }
        }
    }

    // --- DIALOG 2: RECORDING DEBT REPAYMENT TOWARDS A SUPPLIER ---
    if (supplierRepaymentTarget != null) {
        val supplierName = supplierRepaymentTarget!!
        val info = suppliersData.find { it.name == supplierName }
        val maxRepayment = info?.outstandingDebt ?: 0.0

        Dialog(onDismissRequest = { supplierRepaymentTarget = null }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                val focusManager = LocalFocusManager.current
                Column(
                    modifier = Modifier
                        .pointerInput(Unit) {
                            detectTapGestures(onTap = { focusManager.clearFocus() })
                        }
                        .imePadding()
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Règlement dette Fournisseur",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Crédit total dû à '$supplierName' : ${formatQty(maxRepayment)} DA",
                        fontSize = 12.sp,
                        color = AlertRed,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = repaymentAmount,
                        onValueChange = { repaymentAmount = it },
                        label = { Text("Montant du versement cash (DA)") },
                        placeholder = { Text("Ex: 5000") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(8.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { repaymentAmount = formatQty(maxRepayment) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AlertGreen.copy(alpha = 0.1f),
                                contentColor = AlertGreen
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Tout régler", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = { repaymentAmount = formatQty(maxRepayment / 2.0) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AlertOrange.copy(alpha = 0.1f),
                                contentColor = AlertOrange
                            ),
                            modifier = Modifier.weight(1.2f)
                        ) {
                            Text("Régler Moitié", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { supplierRepaymentTarget = null }) {
                            Text("Annuler")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val amount = repaymentAmount.replace("\\s+".toRegex(), "").replace(",", ".").toDoubleOrNull() ?: 0.0
                                if (amount > 0.0) {
                                    viewModel.paySupplierDebt(supplierName, amount)
                                    supplierRepaymentTarget = null
                                    Toast.makeText(context, "Versement de ${formatQty(amount)} DA enregistré !", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Veuillez saisir un montant valide.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Confirmer")
                        }
                    }
                }
            }
        }
    }
}
