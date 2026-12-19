package com.example.cardsnap

import com.example.cardsnap.BuildConfig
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
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MenuAnchorType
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

private fun proPriceLabel(lang: String, style: String): String {
    val isJa = lang.equals("ja", ignoreCase = true)
    return when (style) {
        "card_title" -> if (isJa) "Pro版 — ¥800 買い切り" else "Pro Version — ~\$4.94 One-Time"
        "card_button" -> if (isJa) "Proを入手 — ¥800 買い切り" else "Get Pro — ~\$4.94 One-Time"
        "dialog_offer" -> if (isJa) "早期オファー: ¥800 買い切り" else "Early Offer: ~\$4.94 one-time purchase"
        "dialog_button" -> if (isJa) "Proに参加（¥800）" else "Join Pro (~\$4.94)"
        else -> if (isJa) "¥800" else "~\$4.94"
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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

    var isPro: Boolean by remember { mutableStateOf(storage.isProUnlocked) }
    var showProDialog by remember { mutableStateOf(false) }
    var proFeatureContext by remember { mutableStateOf("") }

    var selectedTab by remember { mutableIntStateOf(0) }
    var stagedCards by remember { mutableStateOf(storage.getStagedCards()) }
    var userProfile by remember { mutableStateOf(storage.getUserProfile()) }
    var twoSidedMode by remember { mutableStateOf(isPro && storage.twoSidedMode) }
    var selectedProvider by remember {
        mutableStateOf(if (isPro) storage.aiProvider else CardAiProvider.GEMINI)
    }
    var geminiKey by remember { mutableStateOf(storage.geminiApiKey) }
    var openAiKey by remember { mutableStateOf(storage.openAiApiKey) }
    var claudeKey by remember { mutableStateOf(storage.claudeApiKey) }
    var targetGmail by remember {
        mutableStateOf(if (isPro) storage.targetGmailAccount else "")
    }
    var availableAccounts by remember { mutableStateOf<List<String>>(emptyList()) }

    var pendingFrontUri by remember { mutableStateOf<Uri?>(null) }
    var pendingBackUri by remember { mutableStateOf<Uri?>(null) }
    var activeScanTarget by remember { mutableStateOf(ScanIntentTarget.FRONT_SIDE) }

    var isProcessingScan by remember { mutableStateOf(false) }
    var processingProgress by remember { mutableStateOf("") }
    var isSyncing by remember { mutableStateOf(false) }
    var syncingCardId by remember { mutableStateOf<String?>(null) }
    var editingCard by remember { mutableStateOf<ScannedCard?>(null) }

    fun promptJoinPro(featureName: String) {
        proFeatureContext = featureName
        showProDialog = true
    }

    fun unlockPro() {
        isPro = true
        storage.isProUnlocked = true
        showProDialog = false
        scope.launch {
            snackbarHostState.showSnackbar(
                uiText(
                    activeLanguage,
                    "Welcome to Meishi Reader Pro! All Pro features unlocked.",
                    "Meishi Reader Proへようこそ！全Pro機能が解放されました。"
                )
            )
        }
    }

    fun keyForProvider(provider: CardAiProvider): String = when (provider) {
        CardAiProvider.GEMINI -> geminiKey
        CardAiProvider.OPENAI -> openAiKey
        CardAiProvider.CLAUDE -> claudeKey
    }

    fun setKeyForProvider(provider: CardAiProvider, newKey: String) {
        when (provider) {
            CardAiProvider.GEMINI -> {
                geminiKey = newKey
                storage.geminiApiKey = newKey
            }
            CardAiProvider.OPENAI -> {
                openAiKey = newKey
                storage.openAiApiKey = newKey
            }
            CardAiProvider.CLAUDE -> {
                claudeKey = newKey
                storage.claudeApiKey = newKey
            }
        }
    }

    fun updateCards(newList: List<ScannedCard>) {
        stagedCards = newList
        storage.saveStagedCards(newList)
    }

    fun refreshAccounts() {
        val found = ContactsSyncHelper.getAvailableGoogleAccounts(appContext)
        availableAccounts = found
        if (isPro && targetGmail.isBlank() && found.isNotEmpty()) {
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
            val effectiveGmail = if (isPro) targetGmail else ""
            val (result, syncedIds) = ContactsSyncHelper.syncBatchToGoogleContacts(
                context = appContext,
                cards = cardsToSync,
                gmailAccount = effectiveGmail
            )
            val syncedSet = syncedIds.toSet()
            val remaining = stagedCards.filterNot { it.id in syncedSet }
            updateCards(remaining)
            val targetLabel = effectiveGmail.ifBlank {
                uiText(activeLanguage, "Phone Contacts", "端末の連絡先")
            }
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
                    if (isPro && twoSidedMode && pages.size >= 2 && pendingBackUri == null) {
                        pendingBackUri = pages[1].imageUri
                    }
                }

                ScanIntentTarget.BACK_SIDE -> {
                    if (isPro) {
                        pendingBackUri = pages.first().imageUri
                    }
                }
            }
        }
    }

    fun launchScanner(target: ScanIntentTarget, pageLimit: Int = 1) {
        if (target == ScanIntentTarget.BACK_SIDE && !isPro) {
            promptJoinPro(uiText(activeLanguage, "Back-Side Scanning", "裏面スキャン"))
            return
        }
        activeScanTarget = target
        val effectiveLimit = if (isPro && twoSidedMode) pageLimit else 1
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(isPro)
            .setPageLimit(effectiveLimit)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_BASE)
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

    val contactImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            snackbarHostState.showSnackbar(
                uiText(
                    activeLanguage,
                    "Contact file selected: ${uri.lastPathSegment ?: "contacts"}. Ready for import.",
                    "連絡先ファイルを選択しました: ${uri.lastPathSegment ?: "contacts"}"
                )
            )
        }
    }

    fun extractFrontAndBackCard() {
        val front = pendingFrontUri ?: return
        val back = if (isPro && twoSidedMode) pendingBackUri else null
        val provider = if (isPro) selectedProvider else CardAiProvider.GEMINI
        val activeKey = keyForProvider(provider)

        scope.launch {
            isProcessingScan = true
            processingProgress = if (back != null) {
                uiText(
                    activeLanguage,
                    "Extracting Front + Back details (${provider.displayName})...",
                    "表面＋裏面のデータを抽出中（${provider.displayName}）..."
                )
            } else {
                uiText(
                    activeLanguage,
                    "Extracting Front side details (${provider.displayName})...",
                    "表面のデータを抽出中（${provider.displayName}）..."
                )
            }
            val extractionResult = extractCardWithProvider(
                context = appContext,
                provider = provider,
                frontUri = front,
                backUri = back,
                apiKey = activeKey
            )
            val card = extractionResult.card
            updateCards(listOf(card) + stagedCards)
            pendingFrontUri = null
            pendingBackUri = null
            isProcessingScan = false
            processingProgress = ""
            editingCard = card
            val message = if (extractionResult.cloudSuccess) {
                uiText(activeLanguage, "Card extracted and ready in Scan list.", "名刺データを抽出し、スキャン一覧に追加しました。")
            } else {
                uiText(activeLanguage, "Cloud extraction failed. Fell back to offline OCR.", "クラウド抽出に失敗しました。オフラインOCRにフォールバックしました。")
            }
            snackbarHostState.showSnackbar(message)
        }
    }

    val headerTitle = uiContext.getString(R.string.app_name)
    val headerCaption = if (isPro) {
        "${uiContext.getString(R.string.app_caption)} • PRO"
    } else {
        uiContext.getString(R.string.app_caption)
    }

    Scaffold(
        containerColor = CardSnapColors.ScreenBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            MeishiTopHeader(
                title = headerTitle,
                caption = headerCaption,
                trailingContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!isPro) {
                            Surface(
                                shape = PillShape,
                                color = CardSnapColors.TealContainer,
                                modifier = Modifier.clickable {
                                    promptJoinPro(uiText(activeLanguage, "Meishi Reader Pro", "Meishi Reader Pro"))
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = null,
                                        tint = CardSnapColors.TealDark,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "PRO",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CardSnapColors.TealDark
                                    )
                                }
                            }
                            Spacer(Modifier.width(4.dp))
                        }
                        TextButton(onClick = onToggleLanguage) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = "Language",
                                tint = CardSnapColors.TealPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (activeLanguage == "ja") "EN" else "日本語",
                                fontWeight = FontWeight.SemiBold,
                                color = CardSnapColors.NavyPrimary
                            )
                        }
                    }
                }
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
                    isPro = isPro,
                    cards = stagedCards,
                    twoSidedMode = isPro && twoSidedMode,
                    frontUri = pendingFrontUri,
                    backUri = if (isPro) pendingBackUri else null,
                    isProcessingScan = isProcessingScan,
                    processingProgress = processingProgress,
                    isSyncing = isSyncing,
                    syncingCardId = syncingCardId,
                    onManualAddClick = { editingCard = ScannedCard(extractionMethod = "Manual") },
                    onScanFrontClick = {
                        launchScanner(
                            ScanIntentTarget.FRONT_SIDE,
                            pageLimit = if (isPro && twoSidedMode) 2 else 1
                        )
                    },
                    onScanBackClick = {
                        if (!isPro) {
                            promptJoinPro(uiText(activeLanguage, "Back-Side Scanning", "裏面スキャン"))
                        } else {
                            launchScanner(ScanIntentTarget.BACK_SIDE, pageLimit = 1)
                        }
                    },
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
                    isPro = isPro,
                    activity = activity,
                    profile = userProfile,
                    onRequestJoinPro = {
                        promptJoinPro(uiText(activeLanguage, "Business QR Profile", "ビジネスQRプロフィール"))
                    },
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
                    isPro = isPro,
                    availableAccounts = availableAccounts,
                    currentGmail = if (isPro) targetGmail else "",
                    selectedProvider = if (isPro) selectedProvider else CardAiProvider.GEMINI,
                    currentProviderApiKey = keyForProvider(
                        if (isPro) selectedProvider else CardAiProvider.GEMINI
                    ),
                    twoSidedMode = isPro && twoSidedMode,
                    onRequestJoinPro = { feature -> promptJoinPro(feature) },
                    onImportContactsClick = {
                        if (!isPro) {
                            promptJoinPro(
                                uiText(
                                    activeLanguage,
                                    "Contact File Import (.vcf, .csv)",
                                    "連絡先ファイル読込（.vcf, .csv）"
                                )
                            )
                        } else {
                            contactImportLauncher.launch(
                                arrayOf(
                                    "text/vcard",
                                    "text/x-vcard",
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "*/*"
                                )
                            )
                        }
                    },
                    onToggleTwoSided = { enabled ->
                        if (!isPro) {
                            promptJoinPro(uiText(activeLanguage, "Back-Side Scanning", "裏面スキャン"))
                        } else {
                            twoSidedMode = enabled
                            storage.twoSidedMode = enabled
                        }
                    },
                    onRefreshAccounts = { refreshAccounts() },
                    onSaveSettings = { newProvider, newKey, newGmail ->
                        val effectiveProvider = if (isPro) newProvider else CardAiProvider.GEMINI
                        selectedProvider = effectiveProvider
                        storage.aiProvider = effectiveProvider
                        setKeyForProvider(effectiveProvider, newKey)
                        if (isPro) {
                            targetGmail = newGmail
                            storage.targetGmailAccount = newGmail
                        } else {
                            targetGmail = ""
                            storage.targetGmailAccount = ""
                        }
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

    val proAuthManager = remember { ProAuthManager(activity) }

    if (showProDialog) {
        JoinProDialog(
            lang = activeLanguage,
            featureName = proFeatureContext,
            proAuthManager = proAuthManager,
            activity = activity,
            onDismiss = { showProDialog = false },
            onJoinPro = { unlockPro() }
        )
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
fun JoinProDialog(
    lang: String,
    featureName: String,
    proAuthManager: ProAuthManager,
    activity: Activity,
    onDismiss: () -> Unit,
    onJoinPro: () -> Unit
) {
    var step by remember { mutableStateOf("choices") } // "choices", "email", "verify"
    var emailInput by remember { mutableStateOf("") }
    var codeInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSnapColors.CardSurface,
        shape = CardShape,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = null,
                    tint = CardSnapColors.TealPrimary
                )
                Text(
                    text = uiText(lang, "Join Meishi Reader Pro", "Meishi Reader Proに参加"),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = CardSnapColors.NavyPrimary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (featureName.isNotBlank() && step == "choices") {
                    Text(
                        text = uiText(
                            lang,
                            "$featureName is a Pro feature. Choose an option to unlock:",
                            "$featureName はPro機能です。以下の方法で解放:"
                        ),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CardSnapColors.NavyDark
                    )
                }

                when (step) {
                    "choices" -> {
                        Text(
                            text = proPriceLabel(lang, "dialog_offer"),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = CardSnapColors.TealDark
                        )
                        Text(
                            text = uiText(
                                lang,
                                "• Back-side scan & gallery upload\n• Full Business QR fields\n• Direct email sync & .vcf/.csv import\n• OpenAI & Claude AI extractors",
                                "• 裏面スキャン＆ギャラリー読込\n• ビジネスQRの全項目\n• 直接メール同期 & .vcf/.csv読込\n• OpenAI・Claude AI抽出に対応"
                            ),
                            fontSize = 12.sp,
                            color = CardSnapColors.TextSecondary
                        )

                        Spacer(Modifier.height(4.dp))

                        Button(
                            onClick = {
                                proAuthManager.launchPurchaseFlow(activity)
                            },
                            colors = tealButtonColors(),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) {
                            Text(
                                text = "Purchase Pro",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }

                        OutlinedButton(
                            onClick = { step = "email" },
                            border = navyTealBorder(CardSnapColors.NavyPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) {
                            Text(
                                text = "Already Have a Code?",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = CardSnapColors.NavyPrimary
                            )
                        }

                        TextButton(
                            onClick = {
                                scope.launch {
                                    isLoading = true
                                    val result = proAuthManager.restorePurchases()
                                    isLoading = false
                                    if (result.getOrDefault(false)) {
                                        onJoinPro()
                                    } else {
                                        errorMessage = "No eligible previous purchase found."
                                    }
                                }
                            },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(
                                text = "Restore Purchases",
                                fontSize = 12.sp,
                                color = CardSnapColors.TealDark,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    "email" -> {
                        Text(
                            text = "Enter your email address",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = CardSnapColors.NavyPrimary
                        )
                        OutlinedTextField(
                            value = emailInput,
                            onValueChange = { emailInput = it },
                            placeholder = { Text("Enter your email address") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (errorMessage.isNotBlank()) {
                            Text(
                                text = errorMessage,
                                fontSize = 12.sp,
                                color = Color.Red
                            )
                        }
                    }
                    "verify" -> {
                        Text(
                            text = "Enter the verification code sent to your email",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = CardSnapColors.NavyPrimary
                        )
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { codeInput = it },
                            placeholder = { Text("Enter the verification code sent to your email") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (errorMessage.isNotBlank()) {
                            Text(
                                text = errorMessage,
                                fontSize = 12.sp,
                                color = Color.Red
                            )
                        }
                    }
                }

                if (isLoading) {
                    CircularProgressIndicator(
                        color = CardSnapColors.TealPrimary,
                        modifier = Modifier.size(24.dp).align(Alignment.CenterHorizontally)
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    if (step != "choices") {
                        step = "choices"
                        errorMessage = ""
                    } else {
                        onDismiss()
                    }
                }
            ) {
                Text(
                    text = if (step != "choices") "Back" else uiText(lang, "Not Now", "あとで"),
                    color = CardSnapColors.TextSecondary
                )
            }
        },
        confirmButton = {
            when (step) {
                "email" -> {
                    Button(
                        onClick = {
                            scope.launch {
                                isLoading = true
                                errorMessage = ""
                                val result = proAuthManager.requestVerificationCode(emailInput)
                                isLoading = false
                                if (result.isSuccess) {
                                    step = "verify"
                                } else {
                                    errorMessage = result.exceptionOrNull()?.message ?: "This email is not eligible for code verification. Please purchase Pro."
                                }
                            }
                        },
                        colors = tealButtonColors(),
                        shape = RoundedCornerShape(10.dp),
                        enabled = emailInput.isNotBlank() && !isLoading
                    ) {
                        Text(text = "Send Code", fontWeight = FontWeight.SemiBold)
                    }
                }
                "verify" -> {
                    Button(
                        onClick = {
                            scope.launch {
                                isLoading = true
                                errorMessage = ""
                                val result = proAuthManager.verifyCode(emailInput, codeInput)
                                isLoading = false
                                if (result.isSuccess) {
                                    onJoinPro()
                                } else {
                                    errorMessage = result.exceptionOrNull()?.message ?: "Invalid or expired verification code. Please try again."
                                }
                            }
                        },
                        colors = tealButtonColors(),
                        shape = RoundedCornerShape(10.dp),
                        enabled = codeInput.isNotBlank() && !isLoading
                    ) {
                        Text(text = "Verify", fontWeight = FontWeight.SemiBold)
                    }
                }
                else -> {
                    // Handled inside choices view buttons
                }
            }
        }
    )
}

@Composable
fun QueueScreen(
    lang: String,
    isPro: Boolean,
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
    onScanBackClick: () -> Unit,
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
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Card(
                    shape = CardShape,
                    colors = navyTealCardColors(),
                    border = navyTealBorder(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = CardSnapColors.TealContainer,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.DocumentScanner,
                                            contentDescription = null,
                                            tint = CardSnapColors.TealPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = uiText(lang, "Business Card Capture", "名刺スキャン"),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CardSnapColors.NavyPrimary
                                    )
                                    Text(
                                        text = uiText(lang, "Scan & extract with AI", "AIでスキャンして自動抽出"),
                                        fontSize = 12.sp,
                                        color = CardSnapColors.TextSecondary
                                    )
                                }
                            }
                            if (frontUri != null || backUri != null) {
                                TextButton(
                                    onClick = onClearSidesClick,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (frontUri != null) CardSnapColors.TealContainer.copy(alpha = 0.4f) else CardSnapColors.CardSurface,
                                border = navyTealBorder(if (frontUri != null) CardSnapColors.TealPrimary else CardSnapColors.BorderOutline),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(110.dp)
                                    .clickable(enabled = !isProcessingScan) { onScanFrontClick() }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = if (frontUri != null) Icons.Default.CheckCircle else Icons.Default.CameraAlt,
                                        contentDescription = null,
                                        tint = if (frontUri != null) CardSnapColors.TealPrimary else CardSnapColors.NavyPrimary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = if (frontUri != null) uiText(lang, "Front Captured", "表面取得済み") else uiText(lang, "Scan Front", "表面スキャン"),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CardSnapColors.NavyPrimary,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = if (frontUri != null) uiText(lang, "Tap to Retake", "タップして再撮影") else uiText(lang, "Required", "必須"),
                                        fontSize = 10.sp,
                                        color = CardSnapColors.TextSecondary
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isPro && backUri != null) CardSnapColors.TealContainer.copy(alpha = 0.4f) else CardSnapColors.CardSurface,
                                border = navyTealBorder(if (isPro && backUri != null) CardSnapColors.TealPrimary else CardSnapColors.BorderOutline),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(110.dp)
                                    .clickable(enabled = !isProcessingScan) { onScanBackClick() }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    if (!isPro) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = null,
                                            tint = CardSnapColors.TealDark,
                                            modifier = Modifier.size(26.dp)
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = uiText(lang, "Scan Back", "裏面スキャン"),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = CardSnapColors.NavyPrimary,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "PRO",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = CardSnapColors.TealDark
                                        )
                                    } else if (backUri == null) {
                                        Icon(
                                            imageVector = Icons.Default.AddAPhoto,
                                            contentDescription = null,
                                            tint = CardSnapColors.TealPrimary,
                                            modifier = Modifier.size(26.dp)
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = uiText(lang, "Scan Back", "裏面スキャン"),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = CardSnapColors.NavyPrimary,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = uiText(lang, "Optional", "任意"),
                                            fontSize = 10.sp,
                                            color = CardSnapColors.TextSecondary
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = CardSnapColors.TealPrimary,
                                            modifier = Modifier.size(26.dp)
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = uiText(lang, "Back Captured", "裏面取得済み"),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = CardSnapColors.NavyPrimary,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = uiText(lang, "Tap to Retake", "タップして再撮影"),
                                            fontSize = 10.sp,
                                            color = CardSnapColors.TealDark
                                        )
                                    }
                                }
                            }
                        }

                        if (frontUri != null) {
                            Button(
                                onClick = onExtractCardClick,
                                enabled = !isProcessingScan,
                                colors = tealButtonColors(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = uiText(lang, "Extract Card with AI", "AIで名刺を抽出"),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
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

                OutlinedButton(
                    onClick = onManualAddClick,
                    enabled = !isProcessingScan && !isSyncing && syncingCardId == null,
                    border = navyTealBorder(CardSnapColors.NavyPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = CardSnapColors.NavyPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = uiText(lang, "Add Manually", "手動で入力"),
                        color = CardSnapColors.NavyPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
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

                            if (com.example.cardsnap.BuildConfig.DEBUG && card.rawOcrLines.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = CardSnapColors.SubtleSurface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text(
                                            text = "Raw OCR Lines (Debug Only):",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = CardSnapColors.NavyPrimary
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        card.rawOcrLines.forEachIndexed { idx, rawLine ->
                                            Text(
                                                text = "${idx + 1}. $rawLine",
                                                fontSize = 11.sp,
                                                color = CardSnapColors.TextSecondary
                                            )
                                        }
                                    }
                                }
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
    isPro: Boolean,
    activity: Activity,
    profile: UserProfile,
    onRequestJoinPro: () -> Unit,
    onSaveProfile: (UserProfile) -> Unit
) {
    var qrMode by remember(isPro) { mutableStateOf("Default") }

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
    val useBusinessFields = isPro && qrMode == "Business"

    val currentDraft = if (useBusinessFields) {
        UserProfile(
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
    } else {
        UserProfile(
            fullName = fullName.trim(),
            jobTitle = "",
            department = "",
            company = company.trim(),
            phone = "",
            mobile = "",
            email = email.trim(),
            website = "",
            address = ""
        )
    }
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilterChip(
                selected = qrMode == "Default",
                onClick = { qrMode = "Default" },
                label = {
                    Text(
                        text = uiText(lang, "Default", "デフォルト"),
                        fontWeight = FontWeight.SemiBold
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CardSnapColors.TealContainer,
                    selectedLabelColor = CardSnapColors.NavyPrimary
                ),
                modifier = Modifier.weight(1f)
            )

            FilterChip(
                selected = useBusinessFields,
                onClick = {
                    if (!isPro) {
                        onRequestJoinPro()
                    } else {
                        qrMode = "Business"
                    }
                },
                leadingIcon = if (!isPro) {
                    {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = CardSnapColors.TealDark,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else null,
                label = {
                    Text(
                        text = uiText(lang, "Business", "ビジネス"),
                        fontWeight = FontWeight.SemiBold
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CardSnapColors.TealContainer,
                    selectedLabelColor = CardSnapColors.NavyPrimary
                ),
                modifier = Modifier.weight(1f)
            )
        }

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
                val subtitle = if (useBusinessFields) {
                    listOf(jobTitle, department, company)
                        .filter { it.isNotBlank() }
                        .joinToString(" • ")
                } else {
                    company.trim()
                }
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
                Text(
                    text = if (useBusinessFields) {
                        uiText(lang, "Edit Business QR Fields (All)", "ビジネスQR項目（全項目）")
                    } else {
                        uiText(lang, "Edit Default QR Fields", "デフォルトQR項目")
                    },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = CardSnapColors.NavyPrimary
                )
                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text(uiText(lang, "Full Name", "氏名")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text(uiText(lang, "Company", "会社名")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text(uiText(lang, "Email", "メール")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())

                if (useBusinessFields) {
                    OutlinedTextField(value = jobTitle, onValueChange = { jobTitle = it }, label = { Text(uiText(lang, "Job Title", "役職")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = department, onValueChange = { department = it }, label = { Text(uiText(lang, "Department", "部署")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text(uiText(lang, "Mobile", "携帯番号")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(uiText(lang, "Work Phone", "勤務先電話")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = website, onValueChange = { website = it }, label = { Text(uiText(lang, "Website", "Webサイト")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(uiText(lang, "Address", "住所")) }, maxLines = 3, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                }

                Button(
                    onClick = {
                        val mergedToSave = if (useBusinessFields) {
                            currentDraft
                        } else {
                            profile.copy(
                                fullName = fullName.trim(),
                                company = company.trim(),
                                email = email.trim()
                            )
                        }
                        onSaveProfile(mergedToSave)
                    },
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

                if (com.example.cardsnap.BuildConfig.DEBUG && card.rawOcrLines.isNotEmpty()) {
                    Text("RAW OCR LINES", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CardSnapColors.TealDark)
                    Card(
                        shape = RoundedCornerShape(8.dp),
                        colors = navyTealCardColors(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            card.rawOcrLines.forEachIndexed { index, line ->
                                Text("${index + 1}: $line", fontSize = 12.sp, color = CardSnapColors.NavyPrimary)
                            }
                        }
                    }
                }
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
    isPro: Boolean,
    availableAccounts: List<String>,
    currentGmail: String,
    selectedProvider: CardAiProvider,
    currentProviderApiKey: String,
    twoSidedMode: Boolean,
    onRequestJoinPro: (String) -> Unit,
    onImportContactsClick: () -> Unit,
    onToggleTwoSided: (Boolean) -> Unit,
    onRefreshAccounts: () -> Unit,
    onSaveSettings: (CardAiProvider, String, String) -> Unit
) {
    val phoneDefaultLabel = uiText(lang, "Phone Contacts (Default)", "端末の連絡先（デフォルト）")
    var gmailInput by remember(currentGmail, isPro) {
        mutableStateOf(if (isPro && currentGmail.isNotBlank()) currentGmail else phoneDefaultLabel)
    }
    var providerInput by remember(selectedProvider, isPro) {
        mutableStateOf(if (isPro) selectedProvider else CardAiProvider.GEMINI)
    }
    var keyInput by remember(selectedProvider, currentProviderApiKey) { mutableStateOf(currentProviderApiKey) }
    var providerMenuExpanded by remember { mutableStateOf(false) }
    var accountMenuExpanded by remember { mutableStateOf(false) }
    val fieldColors = navyTealFieldColors()

    val keyLabel = when (providerInput) {
        CardAiProvider.GEMINI -> uiText(lang, "Gemini API Key", "Gemini APIキー")
        CardAiProvider.OPENAI -> uiText(lang, "OpenAI API Key", "OpenAI APIキー")
        CardAiProvider.CLAUDE -> uiText(lang, "Claude API Key", "Claude APIキー")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!isPro) {
            Card(
                shape = CardShape,
                colors = navyTealCardColors(),
                border = navyTealBorder(CardSnapColors.TealPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onRequestJoinPro(uiText(lang, "Meishi Reader Pro", "Meishi Reader Pro"))
                    }
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = proPriceLabel(lang, "card_title"),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = CardSnapColors.NavyPrimary
                        )
                        Surface(
                            shape = PillShape,
                            color = CardSnapColors.TealContainer
                        ) {
                            Text(
                                text = uiText(lang, "Early Offer", "早期オファー"),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = CardSnapColors.TealDark,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = uiText(
                            lang,
                            "Back-side scan & gallery, full Business QR, direct email sync, .vcf/.csv import, and OpenAI/Claude AI.",
                            "裏面スキャン＆ギャラリー、全ビジネスQR項目、直接メール同期、.vcf/.csv読込、OpenAI/Claude対応。"
                        ),
                        fontSize = 12.sp,
                        color = CardSnapColors.TextSecondary
                    )

                    Button(
                        onClick = {
                            onRequestJoinPro(uiText(lang, "Meishi Reader Pro", "Meishi Reader Pro"))
                        },
                        colors = tealButtonColors(),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = proPriceLabel(lang, "card_button"),
                            fontWeight = FontWeight.SemiBold
                        )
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
                            text = uiText(
                                lang,
                                "Phone contact is Default . Add to any email account contact with Pro",
                                "端末の連絡先がデフォルト . Proで任意のメールアカウント連絡先に追加"
                            ),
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
                    expanded = accountMenuExpanded,
                    onExpandedChange = { accountMenuExpanded = !accountMenuExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = gmailInput,
                        onValueChange = { typed ->
                            if (!isPro && typed != phoneDefaultLabel) {
                                onRequestJoinPro(uiText(lang, "Direct Email Integration", "直接メール連携"))
                            } else {
                                gmailInput = typed
                            }
                        },
                        readOnly = !isPro,
                        label = { Text(uiText(lang, "Select or Enter Account", "アカウントを選択または入力")) },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = accountMenuExpanded)
                        },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .menuAnchor(type = MenuAnchorType.PrimaryEditable, enabled = true)
                            .fillMaxWidth()
                    )

                    ExposedDropdownMenu(
                        expanded = accountMenuExpanded,
                        onDismissRequest = { accountMenuExpanded = false },
                        containerColor = CardSnapColors.CardSurface
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = phoneDefaultLabel,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = CardSnapColors.NavyPrimary
                                )
                            },
                            onClick = {
                                gmailInput = phoneDefaultLabel
                                accountMenuExpanded = false
                            }
                        )
                        availableAccounts.forEach { acc ->
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = acc,
                                            fontSize = 14.sp,
                                            color = CardSnapColors.NavyDark,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (!isPro) {
                                            Icon(
                                                imageVector = Icons.Default.Lock,
                                                contentDescription = null,
                                                tint = CardSnapColors.TealDark,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    accountMenuExpanded = false
                                    if (!isPro) {
                                        onRequestJoinPro(uiText(lang, "Direct Email Integration", "直接メール連携"))
                                    } else {
                                        gmailInput = acc
                                    }
                                }
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onImportContactsClick,
                    border = navyTealBorder(CardSnapColors.NavyPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = if (isPro) Icons.Default.FileOpen else Icons.Default.Lock,
                        contentDescription = null,
                        tint = CardSnapColors.NavyPrimary,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isPro) {
                            uiText(lang, "Import Contacts (.vcf, .csv)", "連絡先を読込（.vcf, .csv）")
                        } else {
                            uiText(lang, "Import Contacts (.vcf, .csv) • Pro", "連絡先を読込（.vcf, .csv）• Pro")
                        },
                        color = CardSnapColors.NavyPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = uiText(lang, "Two-Sided Mode", "両面モード"),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CardSnapColors.NavyDark
                            )
                            if (!isPro) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = CardSnapColors.TealDark,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Text(
                            text = if (isPro) {
                                uiText(lang, "Capture front and back sides before extraction", "抽出前に表面と裏面の両方をスキャンします")
                            } else {
                                uiText(lang, "Back-side scanning is a Pro feature", "裏面スキャンはPro機能です")
                            },
                            fontSize = 12.sp,
                            color = CardSnapColors.TextSecondary
                        )
                    }
                    Switch(
                        checked = isPro && twoSidedMode,
                        onCheckedChange = { checked ->
                            if (!isPro) {
                                onRequestJoinPro(uiText(lang, "Back-Side Scanning", "裏面スキャン"))
                            } else {
                                onToggleTwoSided(checked)
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = CardSnapColors.TealPrimary,
                            uncheckedThumbColor = CardSnapColors.NavyPrimary,
                            uncheckedTrackColor = CardSnapColors.NavyContainer
                        )
                    )
                }

                ExposedDropdownMenuBox(
                    expanded = providerMenuExpanded,
                    onExpandedChange = { providerMenuExpanded = !providerMenuExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = providerInput.displayName,
                        onValueChange = {},
                        readOnly = true,
                        label = {
                            Text(
                                if (isPro) {
                                    uiText(lang, "AI Provider", "AIプロバイダー")
                                } else {
                                    uiText(lang, "AI Provider (Gemini Default • OpenAI/Claude Pro)", "AIプロバイダー（Gemini標準 • 他はPro）")
                                }
                            )
                        },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = providerMenuExpanded)
                        },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .menuAnchor(type = MenuAnchorType.PrimaryEditable, enabled = true)
                            .fillMaxWidth()
                    )

                    ExposedDropdownMenu(
                        expanded = providerMenuExpanded,
                        onDismissRequest = { providerMenuExpanded = false },
                        containerColor = CardSnapColors.CardSurface
                    ) {
                        CardAiProvider.entries.forEach { provider ->
                            val locked = !isPro && provider != CardAiProvider.GEMINI
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = provider.displayName,
                                            fontSize = 14.sp,
                                            color = CardSnapColors.NavyDark,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (locked) {
                                            Icon(
                                                imageVector = Icons.Default.Lock,
                                                contentDescription = null,
                                                tint = CardSnapColors.TealDark,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    providerMenuExpanded = false
                                    if (locked) {
                                        onRequestJoinPro("${provider.displayName} AI")
                                    } else {
                                        providerInput = provider
                                    }
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    label = { Text(keyLabel) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Button(
            onClick = {
                val gmailToSave = if (isPro && gmailInput != phoneDefaultLabel) gmailInput.trim() else ""
                onSaveSettings(providerInput, keyInput.trim(), gmailToSave)
            },
            colors = navyButtonColors(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = uiText(lang, "Save Configuration", "設定を保存"),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}