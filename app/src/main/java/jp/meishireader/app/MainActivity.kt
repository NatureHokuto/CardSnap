package jp.meishireader.app

import jp.meishireader.app.R
import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import kotlinx.coroutines.Dispatchers
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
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
            MeishiReaderTheme {
                MeishiReaderApp(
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
fun MeishiReaderApp(
    activity: Activity,
    uiContext: Context,
    storage: LocalStorage,
    activeLanguage: String,
    onToggleLanguage: () -> Unit
) {
    val appContext = uiContext.applicationContext
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var isRealProUnlocked by remember { mutableStateOf(storage.isProUnlocked) }
    var debugForceProState by remember { mutableStateOf(storage.debugForcePro) }

    val isPro = isProActive(
        hasRealProPurchase = isRealProUnlocked,
        debugForcePro = debugForceProState,
        isDebugBuild = BuildConfig.DEBUG
    )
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

    var batchSelectedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var showBatchPreview by remember { mutableStateOf(false) }
    var batchProcessedResults by remember { mutableStateOf<List<ScannedCard>>(emptyList()) }
    var showBatchReviewScreen by remember { mutableStateOf(false) }

    val batchGalleryPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            batchSelectedUris = uris
            showBatchPreview = true
        }
    }

    fun promptJoinPro(featureName: String) {
        proFeatureContext = featureName
        showProDialog = true
    }

    fun unlockPro() {
        isRealProUnlocked = true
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

    fun startBatchProcessing(uris: List<Uri>) {
        if (uris.isEmpty()) return
        android.util.Log.d("MeishiReaderBatch", "BATCH_SELECTED_COUNT: Selected ${uris.size} images from gallery")
        scope.launch {
            isProcessingScan = true
            showBatchPreview = false
            val provider = if (isPro) selectedProvider else CardAiProvider.GEMINI
            val activeKey = keyForProvider(provider)
            val processedList = mutableListOf<ScannedCard>()
            var successCount = 0
            var failCount = 0

            for ((idx, uri) in uris.withIndex()) {
                val imgNum = idx + 1
                android.util.Log.d("MeishiReaderBatch", "BATCH_PROCESSING_START: Processing image $imgNum of ${uris.size} (URI: $uri)")
                processingProgress = "${uris.size} images selected | $imgNum of ${uris.size} processed | $successCount successful | $failCount failed"
                try {
                    val localFile = File(appContext.cacheDir, "batch_card_${System.currentTimeMillis()}_$idx.jpg")
                    val inputStream = appContext.contentResolver.openInputStream(uri)
                    if (inputStream == null) throw IllegalStateException("Could not open input stream")
                    inputStream.use { input ->
                        localFile.outputStream().use { output -> input.copyTo(output) }
                    }
                    android.util.Log.d("MeishiReaderBatch", "BATCH_CACHED_COUNT: Image $imgNum cached to ${localFile.absolutePath}")

                    val localUri = Uri.fromFile(localFile)
                    val res = extractCardWithProvider(
                        context = appContext,
                        provider = provider,
                        frontUri = localUri,
                        backUri = null,
                        apiKey = activeKey
                    )
                    val extractedCard = res.card.copy(imagePath = localFile.absolutePath)
                    android.util.Log.d("MeishiReaderBatch", "BATCH_EXTRACTION_SUCCESS: Image $imgNum extracted method=${extractedCard.extractionMethod}, Name=${extractedCard.fullName}")
                    processedList.add(extractedCard)
                    successCount++
                } catch (e: Exception) {
                    failCount++
                    android.util.Log.e("MeishiReaderBatch", "BATCH_EXTRACTION_FAILED: Image $imgNum failed: ${e.localizedMessage}", e)
                    processedList.add(
                        ScannedCard(
                            extractionMethod = "Gallery Batch (Failed)",
                            notes = "Failed to process image: ${e.localizedMessage}. Tap edit to retry.",
                            imagePath = uri.toString()
                        )
                    )
                }
            }

            isProcessingScan = false
            processingProgress = ""
            android.util.Log.d("MeishiReaderBatch", "BATCH_RECORDS_RETURNED: Processed ${processedList.size} records")
            batchProcessedResults = processedList
            android.util.Log.d("MeishiReaderBatch", "BATCH_SESSION_STORED: Stored ${processedList.size} records in batch session")
            showBatchReviewScreen = true
            android.util.Log.d("MeishiReaderBatch", "BATCH_NAVIGATE_REVIEW: Triggered navigate to Batch Review Screen (showBatchReviewScreen=true)")
            snackbarHostState.showSnackbar("Batch processed ${successCount} of ${uris.size} images successfully (${failCount} failed).")
        }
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

    val isOnlyDebugPro = !isRealProUnlocked && BuildConfig.DEBUG && debugForceProState
    val headerTitle = uiContext.getString(R.string.app_name)
    val headerCaption = when {
        isOnlyDebugPro -> "${uiContext.getString(R.string.app_caption)} • DEBUG PRO"
        isPro -> "${uiContext.getString(R.string.app_caption)} • PRO"
        else -> uiContext.getString(R.string.app_caption)
    }

    Scaffold(
        containerColor = MeishiReaderColors.ScreenBackground,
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
                                color = MeishiReaderColors.TealContainer,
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
                                        tint = MeishiReaderColors.TealDark,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "PRO",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MeishiReaderColors.TealDark
                                    )
                                }
                            }
                            Spacer(Modifier.width(4.dp))
                        } else if (isOnlyDebugPro) {
                            Surface(
                                shape = PillShape,
                                color = MeishiReaderColors.TealContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.BugReport,
                                        contentDescription = null,
                                        tint = MeishiReaderColors.TealDark,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "DEBUG PRO",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MeishiReaderColors.TealDark
                                    )
                                }
                            }
                            Spacer(Modifier.width(4.dp))
                        }
                        TextButton(onClick = onToggleLanguage) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = "Language",
                                tint = MeishiReaderColors.TealPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (activeLanguage == "ja") "EN" else "日本語",
                                fontWeight = FontWeight.SemiBold,
                                color = MeishiReaderColors.NavyPrimary
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = MeishiElevation.medium,
                windowInsets = NavigationBarDefaults.windowInsets
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    alwaysShowLabel = true,
                    icon = {
                        BadgedBox(
                            badge = {
                                if (stagedCards.isNotEmpty()) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                        contentColor = Color.White
                                    ) {
                                        Text("${stagedCards.size}")
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Outlined.Style, contentDescription = uiText(activeLanguage, "Scan", "スキャン"))
                        }
                    },
                    label = {
                        Text(
                            text = uiText(activeLanguage, "Scan", "スキャン"),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    alwaysShowLabel = true,
                    icon = { Icon(Icons.Outlined.QrCode2, contentDescription = uiText(activeLanguage, "My QR", "マイQR")) },
                    label = {
                        Text(
                            text = uiText(activeLanguage, "My QR", "マイQR"),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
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
                    alwaysShowLabel = true,
                    icon = { Icon(Icons.Outlined.Settings, contentDescription = uiText(activeLanguage, "Settings", "設定")) },
                    label = {
                        Text(
                            text = uiText(activeLanguage, "Settings", "設定"),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MeishiReaderColors.ScreenBackground)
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
                    onBatchScanClick = {
                        if (!isPro) {
                            promptJoinPro("Batch Scan")
                        } else {
                            batchGalleryPickerLauncher.launch("image/*")
                        }
                    },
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
                    debugForcePro = debugForceProState,
                    onToggleDebugForcePro = { enabled ->
                        storage.debugForcePro = enabled
                        debugForceProState = enabled
                    },
                    availableAccounts = availableAccounts,
                    currentGmail = if (isPro) targetGmail else "",
                    selectedProvider = if (isPro) selectedProvider else CardAiProvider.GEMINI,
                    currentProviderApiKey = keyForProvider(
                        if (isPro) selectedProvider else CardAiProvider.GEMINI
                    ),
                    keyForProvider = { keyForProvider(it) },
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
    androidx.compose.runtime.DisposableEffect(proAuthManager) {
        onDispose {
            proAuthManager.endConnection()
        }
    }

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

    if (showBatchPreview) {
        BatchPreviewDialog(
            uris = batchSelectedUris,
            onDismiss = { showBatchPreview = false },
            onRemoveUri = { uriToRemove ->
                batchSelectedUris = batchSelectedUris.filterNot { it == uriToRemove }
            },
            onStartProcessing = { startBatchProcessing(it) }
        )
    }

    if (showBatchReviewScreen) {
        BackHandler(enabled = true) {
            batchProcessedResults = emptyList()
            showBatchReviewScreen = false
        }
        BatchReviewScreen(
            lang = activeLanguage,
            processedCards = batchProcessedResults,
            onDismiss = {
                batchProcessedResults = emptyList()
                showBatchReviewScreen = false
            },
            onRemoveCard = { cardIdToRemove ->
                batchProcessedResults = batchProcessedResults.filterNot { it.id == cardIdToRemove }
            },
            onEditCard = { cardToEdit ->
                editingCard = cardToEdit
            },
            onSaveSelected = { cardsToSave ->
                updateCards(cardsToSave + stagedCards)
                showBatchReviewScreen = false
            },
            onRetryCard = { cardToRetry ->
                // TODO: Retry extraction for cardToRetry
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
    var errorMessage by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val priceText = proAuthManager.formattedPrice ?: activity.getString(R.string.billing_one_time_purchase)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MeishiReaderColors.CardSurface,
        shape = CardShape,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = null,
                    tint = MeishiReaderColors.TealPrimary
                )
                Text(
                    text = activity.getString(R.string.pro_dialog_title),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = MeishiReaderColors.NavyPrimary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (featureName.isNotBlank()) {
                    Text(
                        text = activity.getString(R.string.pro_dialog_feature_is_pro, featureName),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MeishiReaderColors.NavyDark
                    )
                }

                Text(
                    text = activity.getString(R.string.pro_dialog_bullet_list),
                    fontSize = 12.sp,
                    color = MeishiReaderColors.TextSecondary
                )

                HorizontalDivider(color = MeishiReaderColors.BorderOutline)

                Text(
                    text = activity.getString(R.string.pro_dialog_option_purchase, priceText),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MeishiReaderColors.NavyPrimary
                )

                Button(
                    onClick = {
                        proAuthManager.launchPurchaseFlow(activity)
                    },
                    colors = tealButtonColors(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) {
                    Text(
                        text = activity.getString(R.string.pro_dialog_upgrade_button),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }

                TextButton(
                    onClick = {
                        scope.launch {
                            isLoading = true
                            errorMessage = ""
                            val restoreResult = proAuthManager.restorePurchases()
                            isLoading = false
                            if (restoreResult == RestoreResult.RESTORED) {
                                onJoinPro()
                            } else {
                                errorMessage = activity.getString(mapRestoreResultToMessageKey(restoreResult))
                            }
                        }
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        text = activity.getString(R.string.pro_dialog_restore_button),
                        fontSize = 12.sp,
                        color = MeishiReaderColors.TealDark,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                HorizontalDivider(color = MeishiReaderColors.BorderOutline)

                Text(
                    text = activity.getString(R.string.pro_dialog_option_promo),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MeishiReaderColors.NavyPrimary
                )
                Text(
                    text = activity.getString(R.string.pro_dialog_promo_desc),
                    fontSize = 12.sp,
                    color = MeishiReaderColors.TextSecondary
                )

                OutlinedButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/redeem"))
                        try {
                            activity.startActivity(intent)
                        } catch (_: Exception) {
                            Toast.makeText(
                                activity,
                                activity.getString(R.string.billing_could_not_open_play),
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    border = navyTealBorder(MeishiReaderColors.NavyPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) {
                    Text(
                        text = activity.getString(R.string.pro_dialog_redeem_button),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MeishiReaderColors.NavyPrimary
                    )
                }

                if (errorMessage.isNotBlank()) {
                    Text(
                        text = errorMessage,
                        fontSize = 12.sp,
                        color = Color.Red
                    )
                }

                if (isLoading) {
                    CircularProgressIndicator(
                        color = MeishiReaderColors.TealPrimary,
                        modifier = Modifier.size(24.dp).align(Alignment.CenterHorizontally)
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = activity.getString(R.string.pro_dialog_close),
                    color = MeishiReaderColors.TextSecondary
                )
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
    onBatchScanClick: () -> Unit,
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
                                    color = MeishiReaderColors.TealContainer,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.DocumentScanner,
                                            contentDescription = null,
                                            tint = MeishiReaderColors.TealPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = uiText(lang, "Business Card Capture", "名刺スキャン"),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MeishiReaderColors.NavyPrimary
                                    )
                                    Text(
                                        text = uiText(lang, "Scan & extract with AI", "AIでスキャンして自動抽出"),
                                        fontSize = 12.sp,
                                        color = MeishiReaderColors.TextSecondary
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
                                        color = MeishiReaderColors.TealDark,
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
                                color = if (frontUri != null) MeishiReaderColors.TealContainer.copy(alpha = 0.4f) else MeishiReaderColors.CardSurface,
                                border = navyTealBorder(if (frontUri != null) MeishiReaderColors.TealPrimary else MeishiReaderColors.BorderOutline),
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
                                        tint = if (frontUri != null) MeishiReaderColors.TealPrimary else MeishiReaderColors.NavyPrimary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = if (frontUri != null) uiText(lang, "Front Captured", "表面取得済み") else uiText(lang, "Scan Front", "表面スキャン"),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MeishiReaderColors.NavyPrimary,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = if (frontUri != null) uiText(lang, "Tap to Retake", "タップして再撮影") else uiText(lang, "Required", "必須"),
                                        fontSize = 10.sp,
                                        color = MeishiReaderColors.TextSecondary
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isPro && backUri != null) MeishiReaderColors.TealContainer.copy(alpha = 0.4f) else MeishiReaderColors.CardSurface,
                                border = navyTealBorder(if (isPro && backUri != null) MeishiReaderColors.TealPrimary else MeishiReaderColors.BorderOutline),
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
                                            tint = MeishiReaderColors.TealDark,
                                            modifier = Modifier.size(26.dp)
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = uiText(lang, "Scan Back", "裏面スキャン"),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MeishiReaderColors.NavyPrimary,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "PRO",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MeishiReaderColors.TealDark
                                        )
                                    } else if (backUri == null) {
                                        Icon(
                                            imageVector = Icons.Default.AddAPhoto,
                                            contentDescription = null,
                                            tint = MeishiReaderColors.TealPrimary,
                                            modifier = Modifier.size(26.dp)
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = uiText(lang, "Scan Back", "裏面スキャン"),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MeishiReaderColors.NavyPrimary,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = uiText(lang, "Optional", "任意"),
                                            fontSize = 10.sp,
                                            color = MeishiReaderColors.TextSecondary
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = MeishiReaderColors.TealPrimary,
                                            modifier = Modifier.size(26.dp)
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = uiText(lang, "Back Captured", "裏面取得済み"),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MeishiReaderColors.NavyPrimary,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = uiText(lang, "Tap to Retake", "タップして再撮影"),
                                            fontSize = 10.sp,
                                            color = MeishiReaderColors.TealDark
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
                                    color = MeishiReaderColors.TealPrimary,
                                    trackColor = MeishiReaderColors.TealContainer,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (processingProgress.isNotBlank()) {
                                    Text(
                                        text = processingProgress,
                                        fontSize = 12.sp,
                                        color = MeishiReaderColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onBatchScanClick,
                    enabled = !isProcessingScan,
                    border = navyTealBorder(MeishiReaderColors.TealPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        tint = MeishiReaderColors.TealPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = uiText(lang, "Batch Scan from Gallery", "ギャラリーから一括スキャン"),
                        color = MeishiReaderColors.TealDark,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!isPro) {
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = PillShape,
                            color = MeishiReaderColors.TealContainer
                        ) {
                            Text(
                                text = "PRO",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MeishiReaderColors.TealDark,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onManualAddClick,
                    enabled = !isProcessingScan && !isSyncing && syncingCardId == null,
                    border = navyTealBorder(MeishiReaderColors.NavyPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = MeishiReaderColors.NavyPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = uiText(lang, "Add Manually", "手動で入力"),
                        color = MeishiReaderColors.NavyPrimary,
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
                        color = MeishiReaderColors.NavyDark,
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
                            border = navyTealBorder(MeishiReaderColors.NavyPrimary),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = null,
                                tint = MeishiReaderColors.NavyPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = uiText(lang, "Clear All", "すべて削除"),
                                color = MeishiReaderColors.NavyPrimary,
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
                            color = MeishiReaderColors.NavyContainer,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = card.fullName.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = MeishiReaderColors.NavyPrimary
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
                                    color = MeishiReaderColors.NavyPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (card.extractionMethod.isNotBlank()) {
                                    Surface(
                                        shape = PillShape,
                                        color = MeishiReaderColors.TealContainer
                                    ) {
                                        Text(
                                            text = card.extractionMethod,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MeishiReaderColors.TealDark,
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
                                    color = MeishiReaderColors.TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (card.email.isNotBlank()) {
                                Text(
                                    text = card.email,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MeishiReaderColors.TealDark,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            val phone = card.mobilePhone.ifBlank { card.workPhone }
                            if (phone.isNotBlank()) {
                                Text(
                                    text = phone,
                                    fontSize = 13.sp,
                                    color = MeishiReaderColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                        }
                    }

                    HorizontalDivider(color = MeishiReaderColors.BorderOutline.copy(alpha = 0.7f))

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
                                tint = MeishiReaderColors.NavyPrimary
                            )
                        }

                        IconButton(
                            onClick = { onSyncCard(card) },
                            enabled = !isSyncing && syncingCardId == null && !isProcessingScan
                        ) {
                            if (isThisCardSyncing) {
                                CircularProgressIndicator(
                                    color = MeishiReaderColors.TealPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = null,
                                    tint = MeishiReaderColors.TealPrimary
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
                                tint = MeishiReaderColors.TextSecondary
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
                    selectedContainerColor = MeishiReaderColors.TealContainer,
                    selectedLabelColor = MeishiReaderColors.NavyPrimary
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
                            tint = MeishiReaderColors.TealDark,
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
                    selectedContainerColor = MeishiReaderColors.TealContainer,
                    selectedLabelColor = MeishiReaderColors.NavyPrimary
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
                    border = navyTealBorder(MeishiReaderColors.NavyPrimary.copy(alpha = 0.25f))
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
                    color = MeishiReaderColors.NavyPrimary
                )
                val subtitle = if (useBusinessFields) {
                    listOf(jobTitle, department, company)
                        .filter { it.isNotBlank() }
                        .joinToString(" • ")
                } else {
                    company.trim()
                }
                if (subtitle.isNotBlank()) {
                    Text(subtitle, fontSize = 13.sp, color = MeishiReaderColors.TextSecondary)
                }

                OutlinedButton(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/x-vcard"
                            putExtra(Intent.EXTRA_TEXT, vCardText)
                        }
                        activity.startActivity(Intent.createChooser(sendIntent, "Share vCard"))
                    },
                    border = navyTealBorder(MeishiReaderColors.TealPrimary),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, tint = MeishiReaderColors.TealPrimary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(uiText(lang, "Share vCard", "vCardを共有"), color = MeishiReaderColors.TealDark, fontWeight = FontWeight.SemiBold)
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
                    color = MeishiReaderColors.NavyPrimary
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
    var isFavorite by remember(card.id) { mutableStateOf(card.isFavorite) }

    val fieldColors = navyTealFieldColors()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MeishiReaderColors.CardSurface,
        shape = CardShape,
        title = {
            Column {
                Text(
                    text = uiText(lang, "Review & Edit Card", "名刺データの確認・編集"),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = MeishiReaderColors.NavyPrimary
                )
                Text(
                    text = uiText(lang, "Verify fields before syncing to destination", "同期する前に項目を確認してください"),
                    fontSize = 12.sp,
                    color = MeishiReaderColors.TealDark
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = uiText(lang, "Mark as Favourite", "お気に入りに追加"),
                        fontWeight = FontWeight.SemiBold,
                        color = MeishiReaderColors.NavyPrimary
                    )
                    IconButton(onClick = { isFavorite = !isFavorite }) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "Favourite",
                            tint = if (isFavorite) Color(0xFFFFB300) else MeishiReaderColors.TextSecondary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                HorizontalDivider(color = MeishiReaderColors.BorderOutline)
                Text("IDENTITY", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MeishiReaderColors.TealDark)
                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text(uiText(lang, "Full Name", "氏名")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phoneticName, onValueChange = { phoneticName = it }, label = { Text(uiText(lang, "Phonetic Name", "フリガナ")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())

                Text("ROLE & ORGANIZATION", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MeishiReaderColors.TealDark)
                OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text(uiText(lang, "Company", "会社名")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = department, onValueChange = { department = it }, label = { Text(uiText(lang, "Department", "部署")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = jobTitle, onValueChange = { jobTitle = it }, label = { Text(uiText(lang, "Job Title", "役職")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())

                Text("CONTACT", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MeishiReaderColors.TealDark)
                OutlinedTextField(value = email, onValueChange = { email = it.trim() }, label = { Text(uiText(lang, "Email", "メール")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = mobilePhone, onValueChange = { mobilePhone = it }, label = { Text(uiText(lang, "Mobile Phone", "携帯番号")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = workPhone, onValueChange = { workPhone = it }, label = { Text(uiText(lang, "Work Phone", "勤務先電話")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = fax, onValueChange = { fax = it }, label = { Text(uiText(lang, "Fax", "FAX")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = website, onValueChange = { website = it.trim() }, label = { Text(uiText(lang, "Website", "Webサイト")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())

                Text("ADDRESS & NOTES", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MeishiReaderColors.TealDark)
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(uiText(lang, "Address", "住所")) }, maxLines = 3, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = japaneseAddress, onValueChange = { japaneseAddress = it }, label = { Text(uiText(lang, "Japanese Address", "日本語住所")) }, maxLines = 3, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(uiText(lang, "Notes", "メモ")) }, maxLines = 3, colors = fieldColors, modifier = Modifier.fillMaxWidth())
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(uiText(lang, "Cancel", "キャンセル"), color = MeishiReaderColors.TextSecondary)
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
                            notes = notes.trim(),
                            isFavorite = isFavorite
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
    debugForcePro: Boolean = false,
    onToggleDebugForcePro: (Boolean) -> Unit = {},
    availableAccounts: List<String>,
    currentGmail: String,
    selectedProvider: CardAiProvider,
    currentProviderApiKey: String,
    keyForProvider: (CardAiProvider) -> String = { currentProviderApiKey },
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
    var keyInput by remember(providerInput, currentProviderApiKey) {
        mutableStateOf(keyForProvider(providerInput))
    }
    var providerMenuExpanded by remember { mutableStateOf(false) }
    var accountMenuExpanded by remember { mutableStateOf(false) }
    var showSavedNote by remember { mutableStateOf(false) }
    val fieldColors = navyTealFieldColors()

    fun triggerSave(p: CardAiProvider, k: String, g: String) {
        val resolvedGmail = if (g == phoneDefaultLabel) "" else g
        onSaveSettings(p, k, resolvedGmail)
        showSavedNote = true
    }

    LaunchedEffect(showSavedNote) {
        if (showSavedNote) {
            kotlinx.coroutines.delay(2000L)
            showSavedNote = false
        }
    }

    var isInitialKeyRender by remember { mutableStateOf(true) }
    LaunchedEffect(keyInput) {
        if (isInitialKeyRender) {
            isInitialKeyRender = false
            return@LaunchedEffect
        }
        kotlinx.coroutines.delay(600L)
        triggerSave(providerInput, keyInput, gmailInput)
    }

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
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (showSavedNote) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = uiText(lang, "Saved", "保存しました"),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MeishiReaderColors.TealPrimary
                )
            }
        }

        Card(
            shape = CardShape,
            colors = navyTealCardColors(),
            border = navyTealBorder(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiText(lang, "Meishi Reader Pro", "Meishi Reader Pro"),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MeishiReaderColors.NavyPrimary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (isPro) {
                                uiText(lang, "Pro Status Active • All Features Unlocked", "Pro版有効 • 全機能が解放されています")
                            } else {
                                uiText(lang, "Free Tier • Upgrade to unlock Pro features", "フリー版 • アップグレードして全機能を解放")
                            },
                            fontSize = 12.sp,
                            color = if (isPro) MeishiReaderColors.TealPrimary else MeishiReaderColors.TextSecondary
                        )
                    }

                    if (!isPro) {
                        Button(
                            onClick = { onRequestJoinPro("Meishi Reader Pro") },
                            colors = tealButtonColors(),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Upgrade",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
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
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = uiText(lang, "AI Extraction Engine", "AI抽出エンジン"),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MeishiReaderColors.NavyPrimary
                )

                ExposedDropdownMenuBox(
                    expanded = providerMenuExpanded,
                    onExpandedChange = {
                        if (isPro) {
                            providerMenuExpanded = !providerMenuExpanded
                        } else {
                            onRequestJoinPro("AI Engine Selection")
                        }
                    }
                ) {
                    OutlinedTextField(
                        value = providerInput.displayName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(uiText(lang, "AI Provider", "AIプロバイダ")) },
                        trailingIcon = {
                            if (!isPro) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = MeishiReaderColors.TealDark)
                            } else {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = providerMenuExpanded)
                            }
                        },
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                    )
                    ExposedDropdownMenu(
                        expanded = providerMenuExpanded,
                        onDismissRequest = { providerMenuExpanded = false }
                    ) {
                        CardAiProvider.entries.forEach { provider ->
                            DropdownMenuItem(
                                text = { Text(provider.displayName) },
                                onClick = {
                                    providerInput = provider
                                    providerMenuExpanded = false
                                    val newKey = keyForProvider(provider)
                                    keyInput = newKey
                                    isInitialKeyRender = true
                                    triggerSave(provider, newKey, gmailInput)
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

                Text(
                    text = when (providerInput) {
                        CardAiProvider.GEMINI -> uiText(lang, "Powered by Gemini ($GEMINI_MODEL_NAME). Free API key available in Google AI Studio.", "Gemini ($GEMINI_MODEL_NAME) を使用します。Google AI Studioで無料キーを取得できます。")
                        CardAiProvider.OPENAI -> uiText(lang, "Powered by OpenAI ($OPENAI_MODEL_NAME) vision model.", "OpenAI ($OPENAI_MODEL_NAME) ビジョンモデルを使用します。")
                        CardAiProvider.CLAUDE -> uiText(lang, "Powered by Anthropic ($CLAUDE_MODEL_NAME) vision model.", "Anthropic ($CLAUDE_MODEL_NAME) ビジョンモデルを使用します。")
                    },
                    fontSize = 11.sp,
                    color = MeishiReaderColors.TextSecondary
                )
            }
        }

        Card(
            shape = CardShape,
            colors = navyTealCardColors(),
            border = navyTealBorder(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = uiText(lang, "Google Contacts Sync", "Google連絡先同期"),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MeishiReaderColors.NavyPrimary
                )

                ExposedDropdownMenuBox(
                    expanded = accountMenuExpanded,
                    onExpandedChange = {
                        if (isPro) {
                            accountMenuExpanded = !accountMenuExpanded
                        } else {
                            onRequestJoinPro("Google Contacts Sync")
                        }
                    }
                ) {
                    OutlinedTextField(
                        value = gmailInput,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(uiText(lang, "Target Sync Account", "同期先アカウント")) },
                        trailingIcon = {
                            if (!isPro) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = MeishiReaderColors.TealDark)
                            } else {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = accountMenuExpanded)
                            }
                        },
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                    )
                    ExposedDropdownMenu(
                        expanded = accountMenuExpanded,
                        onDismissRequest = { accountMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(uiText(lang, "Phone Contacts (Default)", "端末の連絡先（デフォルト）")) },
                            onClick = {
                                gmailInput = phoneDefaultLabel
                                accountMenuExpanded = false
                                triggerSave(providerInput, keyInput, phoneDefaultLabel)
                            }
                        )
                        availableAccounts.forEach { acc ->
                            DropdownMenuItem(
                                text = { Text(acc) },
                                onClick = {
                                    gmailInput = acc
                                    accountMenuExpanded = false
                                    triggerSave(providerInput, keyInput, acc)
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = uiText(lang, "Refresh Account List", "アカウント一覧を更新"),
                        fontSize = 13.sp,
                        color = MeishiReaderColors.TextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    IconButton(
                        onClick = {
                            if (isPro) {
                                onRefreshAccounts()
                            } else {
                                onRequestJoinPro("Google Contacts Sync")
                            }
                        }
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = MeishiReaderColors.TealPrimary)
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
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = uiText(lang, "Advanced Features", "高度な機能"),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MeishiReaderColors.NavyPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiText(lang, "Two-Sided Card Scanning", "名刺の両面スキャン"),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MeishiReaderColors.NavyPrimary
                        )
                        Text(
                            text = uiText(lang, "Capture both front and back sides", "表面と裏面の両方を撮影して結合"),
                            fontSize = 11.sp,
                            color = MeishiReaderColors.TextSecondary
                        )
                    }
                    Switch(
                        checked = twoSidedMode,
                        onCheckedChange = { onToggleTwoSided(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = MeishiReaderColors.TealPrimary
                        )
                    )
                }

                HorizontalDivider(color = MeishiReaderColors.BorderOutline)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiText(lang, "Import Contacts (.vcf, .csv)", "連絡先ファイルの読込（.vcf, .csv）"),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MeishiReaderColors.NavyPrimary
                        )
                        Text(
                            text = uiText(lang, "Bulk import from vCard or CSV files", "vCardまたはCSVファイルから一括インポート"),
                            fontSize = 11.sp,
                            color = MeishiReaderColors.TextSecondary
                        )
                    }
                    IconButton(onClick = onImportContactsClick) {
                        Icon(
                            imageVector = if (isPro) Icons.Default.FileOpen else Icons.Default.Lock,
                            contentDescription = null,
                            tint = if (isPro) MeishiReaderColors.TealPrimary else MeishiReaderColors.TealDark
                        )
                    }
                }
            }
        }

        if (BuildConfig.DEBUG) {
            Card(
                shape = CardShape,
                colors = navyTealCardColors(),
                border = navyTealBorder(MeishiReaderColors.TealPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = uiText(lang, "Developer: force Pro", "開発者: Proを強制"),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MeishiReaderColors.NavyPrimary
                            )
                            Text(
                                text = uiText(
                                    lang,
                                    "Debug override only. Real Pro status remains untouched.",
                                    "デバッグ用の強制有効化。実際の購入状態は変更されません。"
                                ),
                                fontSize = 11.sp,
                                color = MeishiReaderColors.TextSecondary
                            )
                        }
                        Switch(
                            checked = debugForcePro,
                            onCheckedChange = { onToggleDebugForcePro(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = MeishiReaderColors.TealPrimary
                            )
                        )
                    }

                    var showBenchmarkDialog by remember { mutableStateOf(false) }
                    OutlinedButton(
                        onClick = { showBenchmarkDialog = true },
                        border = navyTealBorder(MeishiReaderColors.NavyPrimary),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Run OCR Engine Benchmark", fontSize = 12.sp, color = MeishiReaderColors.NavyPrimary)
                    }

                    if (showBenchmarkDialog) {
                        OcrBenchmarkDialog(
                            lang = lang,
                            onDismiss = { showBenchmarkDialog = false },
                            storage = LocalStorage(LocalContext.current)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BatchPreviewDialog(
    uris: List<Uri>,
    onDismiss: () -> Unit,
    onRemoveUri: (Uri) -> Unit,
    onStartProcessing: (List<Uri>) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MeishiReaderColors.CardSurface,
        shape = CardShape,
        title = {
            Column {
                Text("Batch Scan Preview", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("${uris.size} images selected (Support 50+ cards)", fontSize = 12.sp, color = MeishiReaderColors.TealDark)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(350.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uris, key = { it.toString() }) { uri ->
                        Box(
                            modifier = Modifier
                                .size(90.dp)
                                .background(MeishiReaderColors.SubtleSurface, RoundedCornerShape(8.dp))
                                .border(1.dp, MeishiReaderColors.BorderOutline, RoundedCornerShape(8.dp))
                        ) {
                            val context = LocalContext.current
                            val bitmap = remember(uri) {
                                runCatching {
                                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                                }.getOrNull()
                            }
                            if (bitmap != null) {
                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            IconButton(
                                onClick = { onRemoveUri(uri) },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(24.dp)
                                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onStartProcessing(uris) },
                colors = tealButtonColors(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Start Processing (${uris.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun BatchReviewScreen(
    lang: String,
    processedCards: List<ScannedCard>,
    onDismiss: () -> Unit,
    onSaveSelected: (List<ScannedCard>) -> Unit,
    onRetryCard: (ScannedCard) -> Unit,
    onEditCard: (ScannedCard) -> Unit,
    onRemoveCard: (String) -> Unit
) {
    var selectedIds by remember(processedCards) { mutableStateOf(processedCards.map { it.id }.toSet()) }
    var showDiscardConfirm by remember { mutableStateOf(false) }

    val approvedCount = processedCards.count { it.id in selectedIds }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text(uiText(lang, "Discard Unsaved Batch?", "保存されていないバッチを破棄しますか？")) },
            text = { Text(uiText(lang, "You have unsaved scanned cards. Are you sure you want to discard this batch?", "保存されていないスキャン名刺があります。このバッチを破棄してもよろしいですか？")) },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardConfirm = false
                        onDismiss()
                    },
                    colors = tealButtonColors()
                ) {
                    Text("Discard")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        containerColor = MeishiReaderColors.ScreenBackground,
        topBar = {
            MeishiTopHeader(
                title = uiText(lang, "Batch Scan Review", "一括スキャンレビュー"),
                caption = "${processedCards.size} cards processed | ${selectedIds.size} selected",
                trailingContent = {
                    TextButton(onClick = { showDiscardConfirm = true }) {
                        Text(uiText(lang, "Exit", "終了"), color = Color.Red, fontWeight = FontWeight.Bold)
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = MeishiReaderColors.CardSurface,
                tonalElevation = 4.dp
            ) {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Button(
                        onClick = {
                            val approved = processedCards.filter { it.id in selectedIds }
                            onSaveSelected(approved)
                        },
                        enabled = selectedIds.isNotEmpty(),
                        colors = tealButtonColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Text(
                            text = uiText(lang, "Save Selected Contacts ($approvedCount)", "選択した連絡先を保存 ($approvedCount)"),
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(processedCards, key = { it.id }) { card ->
                val isSelected = card.id in selectedIds
                val isFailed = (card.fullName.isBlank() && card.email.isBlank() && card.company.isBlank()) || card.extractionMethod.contains("Gallery Batch (Failed)", true)

                Card(
                    shape = CardShape,
                    colors = navyTealCardColors(),
                    border = navyTealBorder(if (isFailed) Color.Red else MeishiReaderColors.BorderOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (card.imagePath.isNotBlank()) {
                                    val context = LocalContext.current
                                    val bitmap = remember(card.imagePath) {
                                        runCatching {
                                            val file = File(card.imagePath)
                                            if (file.exists()) BitmapFactory.decodeFile(card.imagePath)
                                            else context.contentResolver.openInputStream(Uri.parse(card.imagePath))?.use { BitmapFactory.decodeStream(it) }
                                        }.getOrNull()
                                    }
                                    if (bitmap != null) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.size(42.dp)
                                        ) {
                                            Image(
                                                bitmap = bitmap.asImageBitmap(),
                                                contentDescription = null,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = card.fullName.ifBlank { uiText(lang, "Unnamed Contact", "名称未設定") },
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = if (isFailed) Color.Red else MeishiReaderColors.NavyPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val subtitle = listOf(card.company, card.jobTitle).filter { it.isNotBlank() }.joinToString(" • ")
                                    if (subtitle.isNotBlank()) {
                                        Text(
                                            text = subtitle,
                                            fontSize = 13.sp,
                                            color = MeishiReaderColors.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Switch(
                                checked = isSelected,
                                onCheckedChange = { checked ->
                                    selectedIds = if (checked) selectedIds + card.id else selectedIds - card.id
                                }
                            )
                        }

                        if (card.email.isNotBlank()) {
                            Text("Email: ${card.email}", fontSize = 12.sp, color = MeishiReaderColors.TealDark)
                        }
                        val phone = card.mobilePhone.ifBlank { card.workPhone }
                        if (phone.isNotBlank()) {
                            Text("Phone: $phone", fontSize = 12.sp, color = MeishiReaderColors.TextPrimary)
                        }
                        if (card.address.isNotBlank()) {
                            Text("Address: ${card.address}", fontSize = 12.sp, color = MeishiReaderColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (isFailed) {
                            Text("Extraction Status: Failed", fontSize = 11.sp, color = Color.Red, fontWeight = FontWeight.Bold)
                        }

                        HorizontalDivider(color = MeishiReaderColors.BorderOutline.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isFailed) {
                                TextButton(onClick = { onRetryCard(card) }) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, tint = MeishiReaderColors.TealPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Retry", fontSize = 12.sp, color = MeishiReaderColors.TealPrimary)
                                }
                            } else {
                                TextButton(onClick = { onEditCard(card) }) {
                                    Icon(Icons.Default.Edit, contentDescription = null, tint = MeishiReaderColors.NavyPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(uiText(lang, "Edit Contact", "連絡先を編集"), fontSize = 12.sp, color = MeishiReaderColors.NavyPrimary)
                                }
                            }

                            IconButton(onClick = { onRemoveCard(card.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove", tint = MeishiReaderColors.TextSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

data class BenchmarkEntry(
    val timingMs: Long = 0L,
    val card: ScannedCard? = null,
    val error: String = ""
)

@Composable
fun OcrBenchmarkDialog(
    lang: String,
    onDismiss: () -> Unit,
    storage: LocalStorage
) {
    if (!BuildConfig.DEBUG) return
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var isRunning by remember { mutableStateOf(false) }
    var offlineResult by remember { mutableStateOf<BenchmarkEntry?>(null) }
    var mlKitStats by remember { mutableStateOf<String?>(null) }
    var geminiResult by remember { mutableStateOf<BenchmarkEntry?>(null) }
    var openAiResult by remember { mutableStateOf<BenchmarkEntry?>(null) }
    var claudeResult by remember { mutableStateOf<BenchmarkEntry?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val imagePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedUri = uri
            isRunning = true
            offlineResult = null
            mlKitStats = null
            geminiResult = null
            openAiResult = null
            claudeResult = null

            scope.launch(Dispatchers.IO) {
                val tempFile = File(context.cacheDir, "benchmark_temp_${System.currentTimeMillis()}.jpg")
                try {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        tempFile.outputStream().use { output -> input.copyTo(output) }
                    }

                    val bitmap = BitmapFactory.decodeFile(tempFile.absolutePath)

                    if (bitmap != null) {
                        // 1. ML Kit Offline isolated
                        val t0 = System.currentTimeMillis()
                        val offCard = CardExtractor.extractOfflineCombined(
                            context = context,
                            frontBitmap = bitmap,
                            backBitmap = null,
                            frontPath = tempFile.absolutePath,
                            backPath = ""
                        )
                        val t1 = System.currentTimeMillis()
                        offlineResult = BenchmarkEntry(timingMs = t1 - t0, card = offCard)

                        val mlConfs = CardExtractor.consumeLastMlKitConfidences()
                        val totalCount = mlConfs.size
                        val nullCount = mlConfs.count { it == null }
                        val validConfs = mlConfs.filterNotNull().sorted()
                        val minConf = validConfs.firstOrNull()
                        val maxConf = validConfs.lastOrNull()
                        val medianConf = if (validConfs.isNotEmpty()) validConfs[validConfs.size / 2] else null

                        val minStr = if (minConf != null) String.format("%.2f", minConf) else "null"
                        val medStr = if (medianConf != null) String.format("%.2f", medianConf) else "null"
                        val maxStr = if (maxConf != null) String.format("%.2f", maxConf) else "null"

                        mlKitStats = "Lines: $totalCount | Min: $minStr | Med: $medStr | Max: $maxStr | Nulls: $nullCount"

                        // 2. Gemini AI isolated (no fallback)
                        val t2 = System.currentTimeMillis()
                        val gemRes = runCatching {
                            CardExtractor.extractWithGemini(
                                frontBitmap = bitmap,
                                backBitmap = null,
                                apiKey = storage.geminiApiKey
                            )
                        }
                        val t3 = System.currentTimeMillis()
                        geminiResult = if (gemRes.isSuccess && gemRes.getOrNull() != null) {
                            BenchmarkEntry(timingMs = t3 - t2, card = gemRes.getOrNull())
                        } else {
                            val err = gemRes.exceptionOrNull()?.message ?: "Failed"
                            BenchmarkEntry(timingMs = t3 - t2, error = err)
                        }

                        // 3. OpenAI isolated (no fallback)
                        val t4 = System.currentTimeMillis()
                        val openRes = runCatching {
                            extractWithOpenAi(
                                context = context,
                                frontUri = Uri.fromFile(tempFile),
                                backUri = null,
                                apiKey = storage.openAiApiKey
                            ).getOrThrow()
                        }
                        val t5 = System.currentTimeMillis()
                        openAiResult = if (openRes.isSuccess) {
                            BenchmarkEntry(timingMs = t5 - t4, card = openRes.getOrNull())
                        } else {
                            val err = openRes.exceptionOrNull()?.message ?: "Failed"
                            BenchmarkEntry(timingMs = t5 - t4, error = err)
                        }

                        // 4. Claude AI isolated (no fallback)
                        val t6 = System.currentTimeMillis()
                        val claudeRes = runCatching {
                            extractWithClaude(
                                context = context,
                                frontUri = Uri.fromFile(tempFile),
                                backUri = null,
                                apiKey = storage.claudeApiKey
                            ).getOrThrow()
                        }
                        val t7 = System.currentTimeMillis()
                        claudeResult = if (claudeRes.isSuccess) {
                            BenchmarkEntry(timingMs = t7 - t6, card = claudeRes.getOrNull())
                        } else {
                            val err = claudeRes.exceptionOrNull()?.message ?: "Failed"
                            BenchmarkEntry(timingMs = t7 - t6, error = err)
                        }
                    }
                } finally {
                    if (tempFile.exists()) {
                        runCatching { tempFile.delete() }
                    }
                    isRunning = false
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MeishiReaderColors.CardSurface,
        shape = CardShape,
        title = {
            Text("Debug Benchmark (OCR Comparison)", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { imagePickerLauncher.launch("image/*") },
                    colors = tealButtonColors(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isRunning) "Running Benchmark..." else "Select Test Card Image")
                }

                if (isRunning) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = MeishiReaderColors.TealPrimary)
                }

                listOf(
                    "ML Kit Offline" to offlineResult,
                    "Gemini AI ($GEMINI_MODEL_NAME)" to geminiResult,
                    "OpenAI ($OPENAI_MODEL_NAME)" to openAiResult,
                    "Claude AI ($CLAUDE_MODEL_NAME)" to claudeResult
                ).forEach { (engineName, res) ->
                    Card(
                        shape = RoundedCornerShape(8.dp),
                        colors = navyTealCardColors(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(engineName, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MeishiReaderColors.NavyPrimary)
                                Text(
                                    text = when {
                                        res != null && res.card != null -> "${res.timingMs} ms"
                                        res != null -> "Failed (${res.error.take(20)})"
                                        isRunning -> "Processing..."
                                        else -> "N/A"
                                    },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (res?.card != null) MeishiReaderColors.TealDark else Color.Red
                                )
                            }
                            if (engineName.startsWith("ML Kit Offline") && mlKitStats != null) {
                                Text(mlKitStats!!, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MeishiReaderColors.TealDark)
                            }
                            if (res?.card != null) {
                                val c = res.card
                                Text("Name: ${c.fullName}", fontSize = 12.sp)
                                Text("Company: ${c.company}", fontSize = 12.sp)
                                Text("Title: ${c.jobTitle}", fontSize = 12.sp)
                                Text("Email: ${c.email}", fontSize = 12.sp)
                                Text("Phone: ${c.mobilePhone.ifBlank { c.workPhone }}", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
