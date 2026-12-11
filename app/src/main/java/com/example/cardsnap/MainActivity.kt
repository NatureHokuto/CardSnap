package com.example.cardsnap

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

enum class ScanIntentTarget {
    FRONT_SIDE,
    BACK_SIDE
}

private fun resolvePhoneLanguageCode(): String {
    val phoneLang = Locale.getDefault().language.lowercase(Locale.ROOT)
    return if (phoneLang == "ja") "ja" else "en"
}

private fun contextForLanguage(base: Context, languageCode: String): Context {
    val targetLocale = if (languageCode.equals("ja", ignoreCase = true)) {
        Locale.forLanguageTag("ja-JP")
    } else {
        Locale.forLanguageTag("en-US")
    }
    val config = Configuration(base.resources.configuration).apply {
        setLocale(targetLocale)
    }
    return base.createConfigurationContext(config)
}

private fun uiText(lang: String, en: String, ja: String): String =
    if (lang.equals("ja", ignoreCase = true)) ja else en

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialLang = resolvePhoneLanguageCode()
        val storage = LocalStorage(this.applicationContext)
        setContent {
            var activeLanguage by remember { mutableStateOf(initialLang) }
            val localizedContext = remember(activeLanguage) {
                contextForLanguage(this@MainActivity, activeLanguage)
            }
            CardSnapTheme {
                CardSnapApp(
                    activity = this@MainActivity,
                    uiContext = localizedContext,
                    storage = storage,
                    activeLanguage = activeLanguage,
                    onToggleLanguage = {
                        activeLanguage = if (activeLanguage == "ja") "en" else "ja"
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardSnapApp(
    activity: Activity,
    uiContext: Context,
    storage: LocalStorage,
    activeLanguage: String,
    onToggleLanguage: () -> Unit
) {
    val appContext = uiContext.applicationContext
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableIntStateOf(0) }
    var stagedCards by remember { mutableStateOf(storage.getStagedCards()) }
    var userProfile by remember { mutableStateOf(storage.getUserProfile()) }
    var twoSidedMode by remember { mutableStateOf(storage.twoSidedMode) }
    var apiKey by remember { mutableStateOf(storage.geminiApiKey) }
    var targetGmail by remember { mutableStateOf(storage.targetGmailAccount) }
    var availableAccounts by remember { mutableStateOf<List<String>>(emptyList()) }

    var pendingFrontUri by remember { mutableStateOf<Uri?>(null) }
    var pendingBackUri by remember { mutableStateOf<Uri?>(null) }
    var activeScanTarget by remember { mutableStateOf(ScanIntentTarget.FRONT_SIDE) }

    var isProcessingScan by remember { mutableStateOf(false) }
    var processingProgress by remember { mutableStateOf("") }
    var isSyncing by remember { mutableStateOf(false) }
    var syncingCardId by remember { mutableStateOf<String?>(null) }
    var editingCard by remember { mutableStateOf<ScannedCard?>(null) }

    fun updateCards(newList: List<ScannedCard>) {
        stagedCards = newList
        storage.saveStagedCards(newList)
    }

    fun refreshAccounts() {
        val found = ContactsSyncHelper.getAvailableGoogleAccounts(appContext)
        availableAccounts = found
        if (targetGmail.isBlank() && found.isNotEmpty()) {
            targetGmail = found.first()
            storage.targetGmailAccount = targetGmail
        }
    }

    suspend fun runSyncForCards(cardsToSync: List<ScannedCard>, singleCardId: String? = null) {
        if (cardsToSync.isEmpty()) return
        if (singleCardId != null) {
            syncingCardId = singleCardId
        } else {
            isSyncing = true
        }
        try {
            val (result, syncedIds) = ContactsSyncHelper.syncBatchToGoogleContacts(
                context = appContext,
                cards = cardsToSync,
                gmailAccount = targetGmail
            )
            val syncedSet = syncedIds.toSet()
            val remaining = stagedCards.filterNot { it.id in syncedSet }
            updateCards(remaining)
            val targetLabel = targetGmail.ifBlank { uiText(activeLanguage, "Phone Contacts", "端末の連絡先") }
            snackbarHostState.showSnackbar(
                "Synced ${result.insertedCount} to $targetLabel (${result.skippedDuplicates} skipped)"
            )
        } finally {
            syncingCardId = null
            isSyncing = false
        }
    }

    var pendingSyncAfterPermission by remember { mutableStateOf(false) }
    var pendingSingleCardSync by remember { mutableStateOf<ScannedCard?>(null) }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.READ_CONTACTS] == true &&
                perms[Manifest.permission.WRITE_CONTACTS] == true
        if (granted) {
            refreshAccounts()
            val single = pendingSingleCardSync
            val bulk = pendingSyncAfterPermission
            pendingSingleCardSync = null
            pendingSyncAfterPermission = false
            if (single != null) {
                scope.launch { runSyncForCards(listOf(single), singleCardId = single.id) }
            } else if (bulk) {
                scope.launch { runSyncForCards(stagedCards) }
            }
        } else {
            pendingSingleCardSync = null
            pendingSyncAfterPermission = false
            scope.launch {
                snackbarHostState.showSnackbar("Contacts permission is required to sync contacts.")
            }
        }
    }

    fun hasContactsPermissions(): Boolean {
        val readOk = ContextCompat.checkSelfPermission(
            appContext, Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        val writeOk = ContextCompat.checkSelfPermission(
            appContext, Manifest.permission.WRITE_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        return readOk && writeOk
    }

    fun syncSingleCard(card: ScannedCard) {
        if (!hasContactsPermissions()) {
            pendingSingleCardSync = card
            contactsPermissionLauncher.launch(
                arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS)
            )
            return
        }
        scope.launch { runSyncForCards(listOf(card), singleCardId = card.id) }
    }

    fun triggerBulkSync() {
        if (stagedCards.isEmpty()) return
        if (!hasContactsPermissions()) {
            pendingSyncAfterPermission = true
            contactsPermissionLauncher.launch(
                arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS)
            )
            return
        }
        scope.launch { runSyncForCards(stagedCards) }
    }

    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            refreshAccounts()
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { pickedUri: Uri? ->
        if (pickedUri == null) return@rememberLauncherForActivityResult
        when (activeScanTarget) {
            ScanIntentTarget.FRONT_SIDE -> pendingFrontUri = pickedUri
            ScanIntentTarget.BACK_SIDE -> pendingBackUri = pickedUri
        }
    }

    fun launchGalleryPicker(target: ScanIntentTarget) {
        activeScanTarget = target
        runCatching {
            galleryLauncher.launch("image/*")
        }.onFailure { e ->
            Toast.makeText(
                activity,
                "Gallery unavailable: ${e.localizedMessage}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val scannerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        if (activityResult.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(activityResult.data)
            val pages = scanResult?.pages.orEmpty()
            if (pages.isEmpty()) return@rememberLauncherForActivityResult

            when (activeScanTarget) {
                ScanIntentTarget.FRONT_SIDE -> {
                    pendingFrontUri = pages.first().imageUri
                    if (twoSidedMode && pages.size >= 2 && pendingBackUri == null) {
                        pendingBackUri = pages[1].imageUri
                    }
                }

                ScanIntentTarget.BACK_SIDE -> {
                    pendingBackUri = pages.first().imageUri
                }
            }
        }
    }

    fun launchScanner(target: ScanIntentTarget, pageLimit: Int = 1) {
        activeScanTarget = target
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(pageLimit)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()

        GmsDocumentScanning.getClient(options)
            .getStartScanIntent(activity)
            .addOnSuccessListener { intentSender ->
                scannerLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
            }
            .addOnFailureListener { e ->
                Toast.makeText(
                    activity,
                    "Scanner unavailable: ${e.localizedMessage}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    fun extractFrontAndBackCard() {
        val front = pendingFrontUri ?: return
        val back = if (twoSidedMode) pendingBackUri else null
        scope.launch {
            isProcessingScan = true
            processingProgress = if (back != null) {
                uiText(activeLanguage, "Extracting Front + Back details...", "表面＋裏面のデータを抽出中...")
            } else {
                uiText(activeLanguage, "Extracting Front side details...", "表面のデータを抽出中...")
            }
            val card = CardExtractor.processCardSides(
                context = appContext,
                frontUri = front,
                backUri = back,
                apiKey = apiKey
            )
            updateCards(listOf(card) + stagedCards)
            pendingFrontUri = null
            pendingBackUri = null
            isProcessingScan = false
            processingProgress = ""
            snackbarHostState.showSnackbar(
                uiText(activeLanguage, "Card extracted and ready in Scan list.", "名刺データを抽出し、スキャン一覧に追加しました。")
            )
        }
    }

    Scaffold(
        containerColor = CardSnapColors.ScreenBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "CardSnap",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = Color.White
                        )
                        Text(
                            text = when (selectedTab) {
                                0 -> "${stagedCards.size} • ${if (apiKey.isNotBlank()) "AI + OCR" else "Offline OCR"}"
                                1 -> uiText(activeLanguage, "Digital vCard QR Pass", "デジタルvCard QRパス")
                                else -> uiText(activeLanguage, "Destination & OCR Settings", "同期先・OCR設定")
                            },
                            fontSize = 12.sp,
                            color = CardSnapColors.TealContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = onToggleLanguage,
                        colors = ButtonDefaults.textButtonColors(contentColor = Color.White)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = "Language",
                            tint = CardSnapColors.TealContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (activeLanguage == "ja") "EN" else "日本語",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = CardSnapColors.NavyPrimary,
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = CardSnapColors.CardSurface,
                tonalElevation = 0.dp
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (stagedCards.isNotEmpty()) {
                                    Badge(
                                        containerColor = CardSnapColors.TealPrimary,
                                        contentColor = Color.White
                                    ) {
                                        Text("${stagedCards.size}")
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Outlined.Style, contentDescription = null)
                        }
                    },
                    label = { Text(uiText(activeLanguage, "Scan", "スキャン")) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CardSnapColors.NavyPrimary,
                        selectedTextColor = CardSnapColors.NavyPrimary,
                        indicatorColor = CardSnapColors.TealContainer,
                        unselectedIconColor = CardSnapColors.TextSecondary,
                        unselectedTextColor = CardSnapColors.TextSecondary
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Outlined.QrCode2, contentDescription = null) },
                    label = { Text(uiText(activeLanguage, "My QR", "マイQR")) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CardSnapColors.NavyPrimary,
                        selectedTextColor = CardSnapColors.NavyPrimary,
                        indicatorColor = CardSnapColors.TealContainer,
                        unselectedIconColor = CardSnapColors.TextSecondary,
                        unselectedTextColor = CardSnapColors.TextSecondary
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = {
                        selectedTab = 2
                        if (ContextCompat.checkSelfPermission(
                                appContext, Manifest.permission.READ_CONTACTS
                            ) == PackageManager.PERMISSION_GRANTED
                        ) {
                            refreshAccounts()
                        }
                    },
                    icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                    label = { Text(uiText(activeLanguage, "Settings", "設定")) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CardSnapColors.NavyPrimary,
                        selectedTextColor = CardSnapColors.NavyPrimary,
                        indicatorColor = CardSnapColors.TealContainer,
                        unselectedIconColor = CardSnapColors.TextSecondary,
                        unselectedTextColor = CardSnapColors.TextSecondary
                    )
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CardSnapColors.ScreenBackground)
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> QueueScreen(
                    lang = activeLanguage,
                    cards = stagedCards,
                    twoSidedMode = twoSidedMode,
                    frontUri = pendingFrontUri,
                    backUri = pendingBackUri,
                    isProcessingScan = isProcessingScan,
                    processingProgress = processingProgress,
                    isSyncing = isSyncing,
                    syncingCardId = syncingCardId,
                    onManualAddClick = { editingCard = ScannedCard(extractionMethod = "Manual") },
                    onScanFrontClick = {
                        launchScanner(
                            ScanIntentTarget.FRONT_SIDE,
                            pageLimit = if (twoSidedMode) 2 else 1
                        )
                    },
                    onPickFrontGalleryClick = { launchGalleryPicker(ScanIntentTarget.FRONT_SIDE) },
                    onScanBackClick = { launchScanner(ScanIntentTarget.BACK_SIDE, pageLimit = 1) },
                    onPickBackGalleryClick = { launchGalleryPicker(ScanIntentTarget.BACK_SIDE) },
                    onClearSidesClick = {
                        pendingFrontUri = null
                        pendingBackUri = null
                    },
                    onExtractCardClick = { extractFrontAndBackCard() },
                    onSyncAllClick = { triggerBulkSync() },
                    onSyncCard = { syncSingleCard(it) },
                    onEditCard = { editingCard = it },
                    onDeleteCard = { cardToDelete ->
                        listOf(cardToDelete.imagePath, cardToDelete.backImagePath)
                            .filter { it.isNotBlank() }
                            .forEach { path -> runCatching { File(path).delete() } }
                        updateCards(stagedCards.filterNot { it.id == cardToDelete.id })
                    },
                    onClearAll = {
                        stagedCards.forEach { c ->
                            listOf(c.imagePath, c.backImagePath)
                                .filter { it.isNotBlank() }
                                .forEach { path -> runCatching { File(path).delete() } }
                        }
                        updateCards(emptyList())
                    }
                )

                1 -> MyQrCardScreen(
                    lang = activeLanguage,
                    activity = activity,
                    profile = userProfile,
                    onSaveProfile = { updated ->
                        userProfile = updated
                        storage.saveUserProfile(updated)
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                uiText(activeLanguage, "My QR Card saved.", "マイQRカードを保存しました。")
                            )
                        }
                    }
                )

                else -> SettingsScreen(
                    lang = activeLanguage,
                    availableAccounts = availableAccounts,
                    currentGmail = targetGmail,
                    currentApiKey = apiKey,
                    twoSidedMode = twoSidedMode,
                    onToggleTwoSided = { enabled ->
                        twoSidedMode = enabled
                        storage.twoSidedMode = enabled
                    },
                    onRefreshAccounts = { refreshAccounts() },
                    onSaveSettings = { newKey, newGmail ->
                        apiKey = newKey
                        targetGmail = newGmail
                        storage.geminiApiKey = newKey
                        storage.targetGmailAccount = newGmail
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                uiText(activeLanguage, "Settings saved.", "設定を保存しました。")
                            )
                        }
                    }
                )
            }
        }
    }

    editingCard?.let { card ->
        EditCardDialog(
            lang = activeLanguage,
            card = card,
            onDismiss = { editingCard = null },
            onSave = { updated ->
                val exists = stagedCards.any { it.id == updated.id }
                val updatedList = if (exists) {
                    stagedCards.map { if (it.id == updated.id) updated else it }
                } else {
                    listOf(updated) + stagedCards
                }
                updateCards(updatedList)
                editingCard = null
            }
        )
    }
}

@Composable
fun QueueScreen(
    lang: String,
    cards: List<ScannedCard>,
    twoSidedMode: Boolean,
    frontUri: Uri?,
    backUri: Uri?,
    isProcessingScan: Boolean,
    processingProgress: String,
    isSyncing: Boolean,
    syncingCardId: String?,
    onManualAddClick: () -> Unit,
    onScanFrontClick: () -> Unit,
    onPickFrontGalleryClick: () -> Unit,
    onScanBackClick: () -> Unit,
    onPickBackGalleryClick: () -> Unit,
    onClearSidesClick: () -> Unit,
    onExtractCardClick: () -> Unit,
    onSyncAllClick: () -> Unit,
    onSyncCard: (ScannedCard) -> Unit,
    onEditCard: (ScannedCard) -> Unit,
    onDeleteCard: (ScannedCard) -> Unit,
    onClearAll: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    shape = CardShape,
                    colors = navyTealCardColors(),
                    border = navyTealBorder(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = uiText(lang, "Business Card Capture", "名刺スキャン"),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = CardSnapColors.NavyPrimary
                            )
                            if (frontUri != null || backUri != null) {
                                TextButton(
                                    onClick = onClearSidesClick,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                ) {
                                    Text(
                                        text = uiText(lang, "Reset", "リセット"),
                                        color = CardSnapColors.TealDark,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        if (frontUri == null) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Button(
                                    onClick = onScanFrontClick,
                                    enabled = !isProcessingScan,
                                    colors = tealButtonColors(),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CameraAlt,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(uiText(lang, "Tap to Scan", "タップしてスキャン"), fontWeight = FontWeight.SemiBold)
                                }
                                Text(
                                    text = if (twoSidedMode) {
                                        uiText(lang, "Front + Back Enabled", "表面＋裏面 有効")
                                    } else {
                                        uiText(lang, "Single-Sided Mode", "片面モード")
                                    },
                                    fontSize = 11.sp,
                                    color = CardSnapColors.TextSecondary
                                )
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = CardSnapColors.SubtleSurface,
                                border = navyTealBorder(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = CardSnapColors.TealPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = uiText(lang, "Front side captured", "表面を読み取りました"),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = CardSnapColors.NavyPrimary
                                            )
                                        }
                                        Row {
                                            TextButton(
                                                onClick = onPickFrontGalleryClick,
                                                enabled = !isProcessingScan,
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                            ) {
                                                Text(
                                                    text = uiText(lang, "Gallery", "ギャラリー"),
                                                    fontSize = 12.sp,
                                                    color = CardSnapColors.NavyPrimary,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                            TextButton(
                                                onClick = onScanFrontClick,
                                                enabled = !isProcessingScan,
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                            ) {
                                                Text(
                                                    text = uiText(lang, "Retake Front", "表面を再撮影"),
                                                    fontSize = 12.sp,
                                                    color = CardSnapColors.TealDark,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = "Front: ${frontUri.lastPathSegment ?: frontUri}",
                                        fontSize = 11.sp,
                                        color = CardSnapColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    if (twoSidedMode) {
                                        HorizontalDivider(color = CardSnapColors.BorderOutline.copy(alpha = 0.7f))

                                        if (backUri == null) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = onScanBackClick,
                                                    enabled = !isProcessingScan,
                                                    border = navyTealBorder(CardSnapColors.TealPrimary),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(42.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.AddAPhoto,
                                                        contentDescription = null,
                                                        tint = CardSnapColors.TealPrimary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(
                                                        text = uiText(lang, "Scan Back", "裏面スキャン"),
                                                        color = CardSnapColors.TealDark,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }

                                                OutlinedButton(
                                                    onClick = onPickBackGalleryClick,
                                                    enabled = !isProcessingScan,
                                                    border = navyTealBorder(CardSnapColors.NavyPrimary),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(42.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.PhotoLibrary,
                                                        contentDescription = null,
                                                        tint = CardSnapColors.NavyPrimary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(
                                                        text = uiText(lang, "Gallery", "ギャラリー"),
                                                        color = CardSnapColors.NavyPrimary,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        } else {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.CheckCircle,
                                                        contentDescription = null,
                                                        tint = CardSnapColors.TealDark,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Text(
                                                        text = uiText(lang, "Back side captured", "裏面を読み取りました"),
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = CardSnapColors.TealDark
                                                    )
                                                }
                                                Row {
                                                    TextButton(
                                                        onClick = onPickBackGalleryClick,
                                                        enabled = !isProcessingScan,
                                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                                    ) {
                                                        Text(
                                                            text = uiText(lang, "Gallery", "ギャラリー"),
                                                            fontSize = 12.sp,
                                                            color = CardSnapColors.NavyPrimary,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                    }
                                                    TextButton(
                                                        onClick = onScanBackClick,
                                                        enabled = !isProcessingScan,
                                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                                    ) {
                                                        Text(
                                                            text = uiText(lang, "Retake Back", "裏面を再撮影"),
                                                            fontSize = 12.sp,
                                                            color = CardSnapColors.TealDark,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                    }
                                                }
                                            }

                                            Text(
                                                text = "Back: ${backUri.lastPathSegment ?: backUri}",
                                                fontSize = 11.sp,
                                                color = CardSnapColors.TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = onExtractCardClick,
                                enabled = !isProcessingScan,
                                colors = navyButtonColors(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DocumentScanner,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = uiText(lang, "Extract Card", "名刺データを抽出"),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        if (isProcessingScan) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                LinearProgressIndicator(
                                    color = CardSnapColors.TealPrimary,
                                    trackColor = CardSnapColors.TealContainer,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (processingProgress.isNotBlank()) {
                                    Text(
                                        text = processingProgress,
                                        fontSize = 12.sp,
                                        color = CardSnapColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onPickFrontGalleryClick,
                        enabled = !isProcessingScan && !isSyncing && syncingCardId == null,
                        border = navyTealBorder(CardSnapColors.NavyPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            tint = CardSnapColors.NavyPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = uiText(lang, "Gallery", "ギャラリー"),
                            color = CardSnapColors.NavyPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = onManualAddClick,
                        enabled = !isProcessingScan && !isSyncing && syncingCardId == null,
                        border = navyTealBorder(CardSnapColors.NavyPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PersonAdd,
                            contentDescription = null,
                            tint = CardSnapColors.NavyPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = uiText(lang, "Manual", "手動入力"),
                            color = CardSnapColors.NavyPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (cards.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (lang == "ja") "抽出済み名刺（${cards.size}件）" else "Extracted Cards (${cards.size})",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = CardSnapColors.NavyDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onClearAll,
                            enabled = !isSyncing && syncingCardId == null && !isProcessingScan,
                            border = navyTealBorder(CardSnapColors.NavyPrimary),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = null,
                                tint = CardSnapColors.NavyPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = uiText(lang, "Clear All", "すべて削除"),
                                color = CardSnapColors.NavyPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = onSyncAllClick,
                            enabled = !isSyncing && syncingCardId == null && !isProcessingScan,
                            colors = tealButtonColors(),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = uiText(lang, "Sync All", "すべて同期"),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        items(cards, key = { it.id }) { card ->
            val isThisCardSyncing = syncingCardId == card.id
            val canEdit = !isSyncing && syncingCardId == null
            Card(
                shape = CardShape,
                colors = navyTealCardColors(),
                border = navyTealBorder(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = canEdit) { onEditCard(card) },
                        verticalAlignment = Alignment.Top
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CardSnapColors.NavyContainer,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = card.fullName.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = CardSnapColors.NavyPrimary
                                )
                            }
                        }

                        Spacer(Modifier.width(12.dp))

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = card.fullName.ifBlank { uiText(lang, "Unnamed Contact", "名称未設定の連絡先") },
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CardSnapColors.NavyPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (card.extractionMethod.isNotBlank()) {
                                    Surface(
                                        shape = PillShape,
                                        color = CardSnapColors.TealContainer
                                    ) {
                                        Text(
                                            text = card.extractionMethod,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = CardSnapColors.TealDark,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            val roleOrg = listOf(card.jobTitle, card.company)
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                            if (roleOrg.isNotBlank()) {
                                Text(
                                    text = roleOrg,
                                    fontSize = 13.sp,
                                    color = CardSnapColors.TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (card.email.isNotBlank()) {
                                Text(
                                    text = card.email,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = CardSnapColors.TealDark,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            val phone = card.mobilePhone.ifBlank { card.workPhone }
                            if (phone.isNotBlank()) {
                                Text(
                                    text = phone,
                                    fontSize = 13.sp,
                                    color = CardSnapColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = CardSnapColors.BorderOutline.copy(alpha = 0.7f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onEditCard(card) },
                            enabled = canEdit
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                tint = CardSnapColors.NavyPrimary
                            )
                        }

                        IconButton(
                            onClick = { onSyncCard(card) },
                            enabled = !isSyncing && syncingCardId == null && !isProcessingScan
                        ) {
                            if (isThisCardSyncing) {
                                CircularProgressIndicator(
                                    color = CardSnapColors.TealPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = null,
                                    tint = CardSnapColors.TealPrimary
                                )
                            }
                        }

                        IconButton(
                            onClick = { onDeleteCard(card) },
                            enabled = !isSyncing && syncingCardId == null
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = null,
                                tint = CardSnapColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MyQrCardScreen(
    lang: String,
    activity: Activity,
    profile: UserProfile,
    onSaveProfile: (UserProfile) -> Unit
) {
    var fullName by remember(profile) { mutableStateOf(profile.fullName) }
    var jobTitle by remember(profile) { mutableStateOf(profile.jobTitle) }
    var department by remember(profile) { mutableStateOf(profile.department) }
    var company by remember(profile) { mutableStateOf(profile.company) }
    var phone by remember(profile) { mutableStateOf(profile.phone) }
    var mobile by remember(profile) { mutableStateOf(profile.mobile) }
    var email by remember(profile) { mutableStateOf(profile.email) }
    var website by remember(profile) { mutableStateOf(profile.website) }
    var address by remember(profile) { mutableStateOf(profile.address) }

    val fieldColors = navyTealFieldColors()
    val currentDraft = UserProfile(
        fullName = fullName.trim(),
        jobTitle = jobTitle.trim(),
        department = department.trim(),
        company = company.trim(),
        phone = phone.trim(),
        mobile = mobile.trim(),
        email = email.trim(),
        website = website.trim(),
        address = address.trim()
    )
    val vCardText = remember(currentDraft) { currentDraft.toVCard() }
    val qrBitmap = remember(vCardText) { generateQrBitmap(vCardText, size = 420) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            shape = CardShape,
            colors = navyTealCardColors(),
            border = navyTealBorder(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = navyTealBorder(CardSnapColors.NavyPrimary.copy(alpha = 0.25f))
                ) {
                    qrBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "My vCard QR Code",
                            modifier = Modifier
                                .size(190.dp)
                                .padding(12.dp)
                        )
                    }
                }

                Text(
                    text = fullName.ifBlank { uiText(lang, "Your Name", "お名前") },
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = CardSnapColors.NavyPrimary
                )
                val subtitle = listOf(jobTitle, department, company)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                if (subtitle.isNotBlank()) {
                    Text(subtitle, fontSize = 13.sp, color = CardSnapColors.TextSecondary)
                }

                OutlinedButton(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/x-vcard"
                            putExtra(Intent.EXTRA_TEXT, vCardText)
                        }
                        activity.startActivity(Intent.createChooser(sendIntent, "Share vCard"))
                    },
                    border = navyTealBorder(CardSnapColors.TealPrimary),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, tint = CardSnapColors.TealPrimary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(uiText(lang, "Share vCard", "vCardを共有"), color = CardSnapColors.TealDark, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Card(
            shape = CardShape,
            colors = navyTealCardColors(),
            border = navyTealBorder(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(uiText(lang, "Edit QR Contact Details", "QR連絡先情報の編集"), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = CardSnapColors.NavyPrimary)
                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text(uiText(lang, "Full Name", "氏名")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = jobTitle, onValueChange = { jobTitle = it }, label = { Text(uiText(lang, "Job Title", "役職")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = department, onValueChange = { department = it }, label = { Text(uiText(lang, "Department", "部署")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text(uiText(lang, "Company", "会社名")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text(uiText(lang, "Mobile", "携帯番号")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(uiText(lang, "Work Phone", "勤務先電話")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text(uiText(lang, "Email", "メール")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = website, onValueChange = { website = it }, label = { Text(uiText(lang, "Website", "Webサイト")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(uiText(lang, "Address", "住所")) }, maxLines = 3, colors = fieldColors, modifier = Modifier.fillMaxWidth())

                Button(
                    onClick = { onSaveProfile(currentDraft) },
                    colors = navyButtonColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(uiText(lang, "Save QR Card", "QRカードを保存"), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun generateQrBitmap(content: String, size: Int): Bitmap? {
    return try {
        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply {
            for (x in 0 until size) {
                for (y in 0 until size) {
                    setPixel(x, y, if (bitMatrix[x, y]) AndroidColor.parseColor("#0D2B4E") else AndroidColor.WHITE)
                }
            }
        }
    } catch (_: Exception) {
        null
    }
}

@Composable
fun EditCardDialog(
    lang: String,
    card: ScannedCard,
    onDismiss: () -> Unit,
    onSave: (ScannedCard) -> Unit
) {
    var fullName by remember(card.id) { mutableStateOf(card.fullName) }
    var phoneticName by remember(card.id) { mutableStateOf(card.phoneticName) }
    var company by remember(card.id) { mutableStateOf(card.company) }
    var department by remember(card.id) { mutableStateOf(card.department) }
    var jobTitle by remember(card.id) { mutableStateOf(card.jobTitle) }
    var email by remember(card.id) { mutableStateOf(card.email) }
    var mobilePhone by remember(card.id) { mutableStateOf(card.mobilePhone) }
    var workPhone by remember(card.id) { mutableStateOf(card.workPhone) }
    var fax by remember(card.id) { mutableStateOf(card.fax) }
    var website by remember(card.id) { mutableStateOf(card.website) }
    var address by remember(card.id) { mutableStateOf(card.address) }
    var japaneseAddress by remember(card.id) { mutableStateOf(card.japaneseAddress) }
    var notes by remember(card.id) { mutableStateOf(card.notes) }

    val fieldColors = navyTealFieldColors()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSnapColors.CardSurface,
        shape = CardShape,
        title = {
            Column {
                Text(
                    text = uiText(lang, "Review & Edit Card", "名刺データの確認・編集"),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = CardSnapColors.NavyPrimary
                )
                Text(
                    text = uiText(lang, "Verify fields before syncing to destination", "同期する前に項目を確認してください"),
                    fontSize = 12.sp,
                    color = CardSnapColors.TealDark
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("IDENTITY", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CardSnapColors.TealDark)
                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text(uiText(lang, "Full Name", "氏名")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phoneticName, onValueChange = { phoneticName = it }, label = { Text(uiText(lang, "Phonetic Name", "フリガナ")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())

                Text("ROLE & ORGANIZATION", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CardSnapColors.TealDark)
                OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text(uiText(lang, "Company", "会社名")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = department, onValueChange = { department = it }, label = { Text(uiText(lang, "Department", "部署")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = jobTitle, onValueChange = { jobTitle = it }, label = { Text(uiText(lang, "Job Title", "役職")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())

                Text("CONTACT", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CardSnapColors.TealDark)
                OutlinedTextField(value = email, onValueChange = { email = it.trim() }, label = { Text(uiText(lang, "Email", "メール")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = mobilePhone, onValueChange = { mobilePhone = it }, label = { Text(uiText(lang, "Mobile Phone", "携帯番号")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = workPhone, onValueChange = { workPhone = it }, label = { Text(uiText(lang, "Work Phone", "勤務先電話")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = fax, onValueChange = { fax = it }, label = { Text(uiText(lang, "Fax", "FAX")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = website, onValueChange = { website = it.trim() }, label = { Text(uiText(lang, "Website", "Webサイト")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())

                Text("ADDRESS & NOTES", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CardSnapColors.TealDark)
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(uiText(lang, "Address", "住所")) }, maxLines = 3, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = japaneseAddress, onValueChange = { japaneseAddress = it }, label = { Text(uiText(lang, "Japanese Address", "日本語住所")) }, maxLines = 3, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(uiText(lang, "Notes", "メモ")) }, maxLines = 3, colors = fieldColors, modifier = Modifier.fillMaxWidth())
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(uiText(lang, "Cancel", "キャンセル"), color = CardSnapColors.TextSecondary)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        card.copy(
                            fullName = fullName.trim(),
                            phoneticName = phoneticName.trim(),
                            company = company.trim(),
                            department = department.trim(),
                            jobTitle = jobTitle.trim(),
                            email = email.trim(),
                            mobilePhone = mobilePhone.trim(),
                            workPhone = workPhone.trim(),
                            fax = fax.trim(),
                            website = website.trim(),
                            address = address.trim(),
                            japaneseAddress = japaneseAddress.trim(),
                            notes = notes.trim()
                        )
                    )
                },
                colors = navyButtonColors(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(uiText(lang, "Save", "保存"), fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    lang: String,
    availableAccounts: List<String>,
    currentGmail: String,
    currentApiKey: String,
    twoSidedMode: Boolean,
    onToggleTwoSided: (Boolean) -> Unit,
    onRefreshAccounts: () -> Unit,
    onSaveSettings: (String, String) -> Unit
) {
    var gmailInput by remember(currentGmail) { mutableStateOf(currentGmail) }
    var keyInput by remember(currentApiKey) { mutableStateOf(currentApiKey) }
    var dropdownExpanded by remember { mutableStateOf(false) }
    val fieldColors = navyTealFieldColors()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            shape = CardShape,
            colors = navyTealCardColors(),
            border = navyTealBorder(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiText(lang, "Sync Destination", "同期先"),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = CardSnapColors.NavyPrimary
                        )
                        Text(
                            text = uiText(lang, "Pick an account from the dropdown or enter an email.", "ドロップダウンから選択するか、メールを入力してください。"),
                            fontSize = 12.sp,
                            color = CardSnapColors.TextSecondary
                        )
                    }
                    TextButton(onClick = onRefreshAccounts) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = CardSnapColors.TealPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(uiText(lang, "Refresh", "更新"), color = CardSnapColors.TealDark, fontWeight = FontWeight.SemiBold)
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = dropdownExpanded,
                    onExpandedChange = { dropdownExpanded = !dropdownExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = gmailInput,
                        onValueChange = { gmailInput = it },
                        label = { Text(uiText(lang, "Select or Enter Account", "アカウントを選択または入力")) },
                        placeholder = { Text(uiText(lang, "Phone Contacts (Default)", "端末の連絡先（デフォルト）")) },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded)
                        },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )

                    ExposedDropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false },
                        containerColor = CardSnapColors.CardSurface
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = uiText(lang, "Phone Contacts (Default)", "端末の連絡先（デフォルト）"),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = CardSnapColors.NavyPrimary
                                )
                            },
                            onClick = {
                                gmailInput = ""
                                dropdownExpanded = false
                            }
                        )
                        availableAccounts.forEach { acc ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = acc,
                                        fontSize = 14.sp,
                                        color = CardSnapColors.NavyDark
                                    )
                                },
                                onClick = {
                                    gmailInput = acc
                                    dropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }

        Card(
            shape = CardShape,
            colors = navyTealCardColors(),
            border = navyTealBorder(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = uiText(lang, "Capture & AI Extraction", "スキャンとAI抽出"),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = CardSnapColors.NavyPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(uiText(lang, "Two-Sided Mode", "両面モード"), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = CardSnapColors.NavyDark)
                        Text(uiText(lang, "Capture front and back sides before extraction", "抽出前に表面と裏面の両方をスキャンします"), fontSize = 12.sp, color = CardSnapColors.TextSecondary)
                    }
                    Switch(
                        checked = twoSidedMode,
                        onCheckedChange = onToggleTwoSided,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = CardSnapColors.TealPrimary,
                            uncheckedThumbColor = CardSnapColors.NavyPrimary,
                            uncheckedTrackColor = CardSnapColors.NavyContainer
                        )
                    )
                }

                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    label = { Text(uiText(lang, "Gemini API Key", "Gemini APIキー")) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Button(
            onClick = { onSaveSettings(keyInput.trim(), gmailInput.trim()) },
            colors = navyButtonColors(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(uiText(lang, "Save Configuration", "設定を保存"), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}