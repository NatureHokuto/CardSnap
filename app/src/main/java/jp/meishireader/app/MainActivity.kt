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
import android.accounts.AccountManager
import androidx.lifecycle.ViewModelProvider
import androidx.compose.runtime.saveable.rememberSaveable
import android.nfc.NfcAdapter
import androidx.compose.foundation.BorderStroke
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.provider.Settings
import android.widget.Toast
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.res.stringResource
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import kotlinx.coroutines.Dispatchers
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.window.Dialog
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

fun uiText(lang: String, en: String, ja: String): String =
    if (lang.equals("ja", ignoreCase = true)) ja else en

fun needsCloudNotice(cloudWillBeUsed: Boolean, alreadyAcknowledged: Boolean): Boolean =
    cloudWillBeUsed && !alreadyAcknowledged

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
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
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

    val viewModel: MainViewModel = remember(activity) {
        ViewModelProvider(activity as androidx.lifecycle.ViewModelStoreOwner)[MainViewModel::class.java].apply {
            initialize(storage)
        }
    }
    val stagedCards = viewModel.stagedCards

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var userProfile by remember { mutableStateOf(storage.getUserProfile()) }
    var twoSidedMode by remember { mutableStateOf(isPro && storage.twoSidedMode) }
    var nfcSharingState by remember { mutableStateOf(storage.isNfcSharingEnabled) }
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

    var batchProcessedResults by remember { mutableStateOf<List<ScannedCard>>(emptyList()) }
    var showBatchReviewScreen by remember { mutableStateOf(false) }

    var batchTotalCount by remember { mutableIntStateOf(0) }
    var batchCurrentIndex by remember { mutableIntStateOf(0) }
    var isBatchCancelled by remember { mutableStateOf(false) }
    var batchEngineName by remember { mutableStateOf("") }
    var showBatchProgressDialog by remember { mutableStateOf(false) }
    var showCloudNoticeDialog by remember { mutableStateOf(false) }
    var pendingCloudNoticeUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var pendingCloudAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var batchJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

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



    fun cloudNoticeRequired(provider: CardAiProvider): Boolean =
        needsCloudNotice(
            cloudWillBeUsed = provider != CardAiProvider.GEMINI || keyForProvider(provider).isNotBlank(),
            alreadyAcknowledged = storage.hasAcknowledgedCloudNotice
        )

    fun updateCards(newList: List<ScannedCard>) {
        viewModel.updateCards(newList, storage)
    }

    fun startBatchProcessing(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val provider = if (isPro) selectedProvider else CardAiProvider.GEMINI
        batchEngineName = provider.displayName
        batchTotalCount = uris.size
        batchCurrentIndex = 0
        isBatchCancelled = false
        showBatchProgressDialog = true
        isProcessingScan = true

        batchJob?.cancel()
        batchJob = scope.launch {
            val activeKey = keyForProvider(provider)
            val processedList = mutableListOf<ScannedCard>()
            val processedImageHashes = mutableSetOf<String>()
            var successCount = 0
            var failCount = 0

            for ((idx, uri) in uris.withIndex()) {
                if (isBatchCancelled) {
                    break
                }
                batchCurrentIndex = idx + 1
                try {
                    val localFile = File(appContext.cacheDir, "batch_card_${System.currentTimeMillis()}_$idx.jpg")
                    val inputStream = appContext.contentResolver.openInputStream(uri)
                    if (inputStream == null) throw IllegalStateException("Could not open input stream")
                    inputStream.use { input ->
                        localFile.outputStream().use { output -> input.copyTo(output) }
                    }

                    val imageDupKey = "${localFile.name}_${localFile.length()}"
                    if (processedImageHashes.contains(imageDupKey)) {
                        localFile.delete()
                        continue
                    }
                    processedImageHashes.add(imageDupKey)

                    val localUri = Uri.fromFile(localFile)
                    val res = extractCardWithProvider(
                        context = appContext,
                        provider = provider,
                        frontUri = localUri,
                        backUri = null,
                        apiKey = activeKey
                    )
                    val extractedCard = res.card.copy(imagePath = localFile.absolutePath)
                    processedList.add(extractedCard)
                    successCount++
                } catch (e: Exception) {
                    failCount++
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
            showBatchProgressDialog = false

            if (processedList.isNotEmpty()) {
                val batchCardIds = processedList.map { it.id }.toSet()
                val batchImagePaths = processedList.flatMap { listOf(it.imagePath, it.backImagePath) }.filter { it.isNotBlank() }

                updateCards(processedList + stagedCards)

                val snackbarMessage = if (failCount > 0) {
                    contextForLanguage(appContext, activeLanguage).getString(
                        R.string.batch_added_with_failed_snackbar, successCount, failCount
                    )
                } else {
                    contextForLanguage(appContext, activeLanguage).getString(
                        R.string.batch_added_snackbar, successCount
                    )
                }
                val undoActionLabel = contextForLanguage(appContext, activeLanguage).getString(R.string.batch_undo_action)

                val result = snackbarHostState.showSnackbar(
                    message = snackbarMessage,
                    actionLabel = undoActionLabel,
                    duration = SnackbarDuration.Long
                )

                if (result == SnackbarResult.ActionPerformed) {
                    updateCards(stagedCards.filterNot { it.id in batchCardIds })
                    batchImagePaths.forEach { path ->
                        runCatching { File(path).delete() }
                    }
                    val undoConfirmedMsg = contextForLanguage(appContext, activeLanguage).getString(R.string.batch_undo_confirmed)
                    snackbarHostState.showSnackbar(undoConfirmedMsg)
                }
            }
        }
    }

    val batchGalleryPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            val provider = if (isPro) selectedProvider else CardAiProvider.GEMINI
            
            if (cloudNoticeRequired(provider)) {
                pendingCloudNoticeUris = uris
                showCloudNoticeDialog = true
            } else {
                startBatchProcessing(uris)
            }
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





    fun retryFailedCardNow(card: ScannedCard) {
        if (card.imagePath.isBlank()) return
        scope.launch {
            val provider = if (isPro) selectedProvider else CardAiProvider.GEMINI
            val activeKey = keyForProvider(provider)
            try {
                val file = File(card.imagePath)
                val uri = if (file.exists()) Uri.fromFile(file) else Uri.parse(card.imagePath)
                val res = extractCardWithProvider(
                    context = appContext,
                    provider = provider,
                    frontUri = uri,
                    backUri = null,
                    apiKey = activeKey
                )
                val retriedCard = res.card.copy(id = card.id, imagePath = card.imagePath)
                updateCards(stagedCards.map { if (it.id == card.id) retriedCard else it })
                snackbarHostState.showSnackbar(uiText(activeLanguage, "Card re-processed successfully.", "名刺を再処理しました。"))
            } catch (e: Exception) {
                snackbarHostState.showSnackbar(uiText(activeLanguage, "Retry failed: ${e.localizedMessage}", "再試行失敗: ${e.localizedMessage}"))
            }
        }
    }



    fun retryFailedCard(card: ScannedCard) {
        if (card.imagePath.isBlank()) return
        val noticeProvider = if (isPro) selectedProvider else CardAiProvider.GEMINI
        if (cloudNoticeRequired(noticeProvider)) {
            pendingCloudAction = { retryFailedCardNow(card) }
            showCloudNoticeDialog = true
            return
        }
        retryFailedCardNow(card)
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
                gmailAccount = effectiveGmail,
                accountType = storage.targetAccountType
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
    var contactsPermissionDenied by remember { mutableStateOf(false) }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.READ_CONTACTS] == true
        if (granted) {
            contactsPermissionDenied = false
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
            contactsPermissionDenied = true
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

    fun extractFrontAndBackCardNow() {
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

    fun extractFrontAndBackCard() {
        if (pendingFrontUri == null) return
        val noticeProvider = if (isPro) selectedProvider else CardAiProvider.GEMINI
        if (cloudNoticeRequired(noticeProvider)) {
            pendingCloudAction = { extractFrontAndBackCardNow() }
            showCloudNoticeDialog = true
            return
        }
        extractFrontAndBackCardNow()
    }

    val isOnlyDebugPro = !isRealProUnlocked && BuildConfig.DEBUG && debugForceProState
    val headerTitle = uiText(activeLanguage, "Meishi Reader", "名刺リーダー")
    val headerCaption = uiText(activeLanguage, "Bilingual Business Card Scanner", "日英対応 名刺スキャナー")

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            GradientHeader(
                title = headerTitle,
                caption = headerCaption,
                trailingContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isPro) {
                            Surface(
                                shape = PillShape,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isOnlyDebugPro) Icons.Default.BugReport else Icons.Default.Star,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = if (isOnlyDebugPro) "DEBUG PRO" else "PRO",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                            Spacer(Modifier.width(4.dp))
                        }
                        TextButton(
                            onClick = onToggleLanguage,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (activeLanguage == "ja") "EN" else "日本語",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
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
                            Icon(Icons.Outlined.Style, contentDescription = null)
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
                        selectedIconColor = MaterialTheme.colorScheme.onSurface,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        indicatorColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.70f),
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    alwaysShowLabel = true,
                    icon = { Icon(Icons.Outlined.QrCode2, contentDescription = null) },
                    label = {
                        Text(
                            text = uiText(activeLanguage, "My QR", "マイQR"),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onSurface,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        indicatorColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.70f),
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
                    icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                    label = {
                        Text(
                            text = uiText(activeLanguage, "Settings", "設定"),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onSurface,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        indicatorColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.70f),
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
                    },
                    onRetryCard = { card -> retryFailedCard(card) }
                )

                1 -> MyQrCardScreen(
                    lang = activeLanguage,
                    isPro = isPro,
                    activity = activity,
                    profile = userProfile,
                    nfcSharingMode = isPro && nfcSharingState,
                    nfcHardwareAvailable = NfcAdapter.getDefaultAdapter(activity) != null,
                    nfcAdapterEnabled = NfcAdapter.getDefaultAdapter(activity)?.isEnabled == true,
                    onRequestJoinPro = {
                        promptJoinPro(uiText(activeLanguage, "NFC Sharing", "NFCタッチで名刺を共有"))
                    },
                    onToggleNfcSharing = { enabled ->
                        if (!isPro) {
                            promptJoinPro(uiText(activeLanguage, "NFC Sharing", "NFCタッチで名刺を共有"))
                        } else {
                            nfcSharingState = enabled
                            storage.isNfcSharingEnabled = enabled
                        }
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
                    nfcSharingMode = isPro && nfcSharingState,
                    nfcHardwareAvailable = NfcAdapter.getDefaultAdapter(activity) != null,
                    nfcAdapterEnabled = NfcAdapter.getDefaultAdapter(activity)?.isEnabled == true,
                    onToggleNfcSharing = { enabled ->
                        if (!isPro) {
                            promptJoinPro(uiText(activeLanguage, "NFC Sharing", "NFCタッチで名刺を共有"))
                        } else {
                            nfcSharingState = enabled
                            storage.isNfcSharingEnabled = enabled
                        }
                    },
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
                    onRefreshAccounts = {
                        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
                            contactsPermissionDenied = false
                            refreshAccounts()
                        } else {
                            contactsPermissionLauncher.launch(
                                arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS)
                            )
                        }
                    },
                    isPermissionDenied = contactsPermissionDenied,
                    activity = activity,
                    onSaveSettings = { newProvider, newKey, newGmail, newType ->
                        val effectiveProvider = if (isPro) newProvider else CardAiProvider.GEMINI
                        selectedProvider = effectiveProvider
                        storage.aiProvider = effectiveProvider
                        setKeyForProvider(effectiveProvider, newKey)
                        if (isPro) {
                            targetGmail = newGmail
                            storage.targetGmailAccount = newGmail
                            if (newType != null) {
                                storage.targetAccountType = newType
                            }
                        } else {
                            targetGmail = ""
                            storage.targetGmailAccount = ""
                            storage.targetAccountType = ""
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

    if (showBatchProgressDialog) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = MaterialTheme.colorScheme.surface,
            shape = CardShape,
            title = {
                Text(
                    text = uiText(activeLanguage, "Batch Scanning", "一括スキャン"),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(id = R.string.batch_progress_counter, batchCurrentIndex, batchTotalCount),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(id = R.string.batch_progress_engine, batchEngineName),
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LinearProgressIndicator(
                        progress = { if (batchTotalCount > 0) batchCurrentIndex.toFloat() / batchTotalCount.toFloat() else 0f },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = {
                        isBatchCancelled = true
                        batchJob?.cancel()
                    }
                ) {
                    Text(uiText(activeLanguage, "Cancel", "キャンセル"), color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }

    if (showCloudNoticeDialog) {
        val provider = if (isPro) selectedProvider else CardAiProvider.GEMINI
        AlertDialog(
            onDismissRequest = { showCloudNoticeDialog = false; pendingCloudAction = null; pendingCloudNoticeUris = emptyList() },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = CardShape,
            title = {
                Text(
                    text = stringResource(id = R.string.cloud_notice_title),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Text(
                    text = stringResource(id = R.string.cloud_notice_message, provider.displayName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            dismissButton = { TextButton(onClick = { showCloudNoticeDialog = false; pendingCloudAction = null; pendingCloudNoticeUris = emptyList() }) { Text(uiText(activeLanguage, "Cancel", "キャンセル")) } },
            confirmButton = {
                Button(
                    onClick = {
                        storage.hasAcknowledgedCloudNotice = true
                        val actionAfterNotice = pendingCloudAction
                        pendingCloudAction = null
                        actionAfterNotice?.invoke()
                        showCloudNoticeDialog = false
                        if (pendingCloudNoticeUris.isNotEmpty()) {
                            startBatchProcessing(pendingCloudNoticeUris)
                            pendingCloudNoticeUris = emptyList()
                        }
                    },
                    colors = tealButtonColors()
                ) {
                    Text(stringResource(id = R.string.cloud_notice_ok))
                }
            }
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
    onClearAll: () -> Unit,
    onRetryCard: (ScannedCard) -> Unit = {}
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                shape = CardShape,
                colors = navyTealCardColors(),
                border = navyTealBorder(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(MeishiSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(MeishiSpacing.md)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(id = R.string.scan_card_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(id = R.string.scan_card_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (frontUri != null || backUri != null) {
                            TextButton(onClick = onClearSidesClick) {
                                Text(
                                    text = uiText(lang, "Reset", "リセット"),
                                    color = MaterialTheme.colorScheme.secondary,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(MeishiSpacing.sm)
                    ) {
                        ActionTile(
                            icon = if (frontUri != null) Icons.Default.CheckCircle else Icons.Default.CameraAlt,
                            label = if (frontUri != null) uiText(lang, "Front Captured", "表面取得済み") else uiText(lang, "Front Side", "表面"),
                            onClick = onScanFrontClick,
                            enabled = !isProcessingScan,
                            badgeText = if (frontUri != null) uiText(lang, "Tap to retake", "タップして再撮影") else uiText(lang, "Required", "必須"),
                            modifier = Modifier.weight(1f)
                        )

                        ActionTile(
                            icon = if (!isPro) Icons.Default.Lock else if (backUri != null) Icons.Default.CheckCircle else Icons.Default.AddAPhoto,
                            label = if (backUri != null) uiText(lang, "Back Captured", "裏面取得済み") else uiText(lang, "Back Side", "裏面"),
                            onClick = onScanBackClick,
                            enabled = !isProcessingScan,
                            badgeText = if (!isPro) "PRO" else if (backUri != null) uiText(lang, "Tap to retake", "タップして再撮影") else uiText(lang, "Optional", "任意"),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    PrimaryGradientButton(
                        text = uiText(lang, "Extract details", "データを抽出"),
                        onClick = onExtractCardClick,
                        enabled = frontUri != null && !isProcessingScan,
                        icon = Icons.Default.Star,
                        showChevron = true
                    )

                    if (isProcessingScan) {
                        MeishiLoadingState(message = processingProgress)
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(MeishiSpacing.sm)
            ) {
                MeishiSecondaryButton(
                    text = uiText(lang, "Batch Scan from Gallery", "ギャラリーから一括スキャン"),
                    onClick = onBatchScanClick,
                    enabled = !isProcessingScan,
                    icon = if (!isPro) Icons.Default.Lock else Icons.Default.PhotoLibrary
                )

                MeishiSecondaryButton(
                    text = uiText(lang, "Add Manually", "手動で入力"),
                    onClick = onManualAddClick,
                    enabled = !isProcessingScan && !isSyncing && syncingCardId == null,
                    icon = Icons.Default.Edit
                )
            }
        }

        if (cards.isEmpty()) {
            item {
                MeishiEmptyState(
                    title = stringResource(id = R.string.scan_empty_title),
                    subtitle = stringResource(id = R.string.scan_empty_subtitle),
                    icon = Icons.Outlined.Style
                )
            }
        } else {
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
                                            text = formatExtractionMethodLabel(card.extractionMethod, lang),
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

                            if (card.linkedin.isNotBlank()) {
                                Text(
                                    text = card.linkedin,
                                    fontSize = 12.sp,
                                    color = MeishiReaderColors.TealPrimary,
                                    maxLines = 1,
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
                        if (card.extractionMethod.contains("Failed", ignoreCase = true)) {
                            TextButton(onClick = { onRetryCard(card) }, enabled = canEdit) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = MeishiReaderColors.TealPrimary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(id = R.string.card_retry_button), fontSize = 12.sp, color = MeishiReaderColors.TealPrimary)
                            }
                        }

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
    nfcSharingMode: Boolean = false,
    nfcHardwareAvailable: Boolean = true,
    nfcAdapterEnabled: Boolean = true,
    onRequestJoinPro: () -> Unit,
    onToggleNfcSharing: (Boolean) -> Unit = {},
    onSaveProfile: (UserProfile) -> Unit
) {
    var qrMode by remember(isPro) { mutableStateOf("Default") }
    var showNfcDialog by remember { mutableStateOf(false) }

    var fullName by remember(profile) { mutableStateOf(profile.fullName) }
    var jobTitle by remember(profile) { mutableStateOf(profile.jobTitle) }
    var department by remember(profile) { mutableStateOf(profile.department) }
    var company by remember(profile) { mutableStateOf(profile.company) }
    var phone by remember(profile) { mutableStateOf(profile.phone) }
    var mobile by remember(profile) { mutableStateOf(profile.mobile) }
    var email by remember(profile) { mutableStateOf(profile.email) }
    var website by remember(profile) { mutableStateOf(profile.website) }
    var address by remember(profile) { mutableStateOf(profile.address) }
    var linkedin by remember(profile) { mutableStateOf(profile.linkedin) }

    val fieldColors = navyTealFieldColors()
    val useBusinessFields = isPro && qrMode == "Business"
    val isLinkedInInvalid = useBusinessFields && linkedin.isNotBlank() && !isValidLinkedInInput(linkedin)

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
            address = address.trim(),
            linkedin = linkedinForExport(linkedin)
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
            address = "",
            linkedin = linkedinForExport(linkedin)
        )
    }
    val vCardText = remember(currentDraft) { currentDraft.toVCard() }
    val qrBitmap = remember(vCardText) { generateQrBitmap(vCardText, size = 420) }

    if (showNfcDialog) {
        NfcWriteDialog(
            lang = lang,
            profile = currentDraft,
            activity = activity,
            onDismiss = { showNfcDialog = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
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
                val isProfileBlank = fullName.isBlank() && company.isBlank() && email.isBlank()

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = navyTealBorder(MeishiReaderColors.NavyPrimary.copy(alpha = 0.25f)),
                    modifier = Modifier.size(190.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(12.dp)) {
                        when {
                            isProfileBlank -> {
                                Text(
                                    text = stringResource(id = R.string.qr_blank_profile_prompt),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontSize = 12.sp,
                                    color = MeishiReaderColors.TextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                            qrBitmap != null -> {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = stringResource(id = R.string.qr_code_desc),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            else -> {
                                Text(
                                    text = stringResource(id = R.string.qr_generation_failed),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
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

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(MeishiSpacing.sm)
                ) {
                    OutlinedButton(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/x-vcard"
                                putExtra(Intent.EXTRA_TEXT, vCardText)
                            }
                            activity.startActivity(Intent.createChooser(sendIntent, "Share vCard"))
                        },
                        border = navyTealBorder(MaterialTheme.colorScheme.secondary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(uiText(lang, "Share vCard", "vCardを共有"), color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold)
                    }

                    HorizontalDivider(color = MeishiReaderColors.BorderOutline)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (!isPro) Icons.Default.Lock else Icons.Default.Nfc,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = stringResource(id = R.string.settings_nfc_share_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (!isPro) {
                                        Text(
                                            text = "PRO",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                                Text(
                                    text = stringResource(id = R.string.settings_nfc_share_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = isPro && nfcSharingMode && nfcHardwareAvailable,
                            enabled = nfcHardwareAvailable,
                            onCheckedChange = { enabled ->
                                if (!isPro) {
                                    onRequestJoinPro()
                                } else {
                                    onToggleNfcSharing(enabled)
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = MeishiReaderColors.TealPrimary
                            )
                        )
                    }

                    Text(
                        text = stringResource(id = R.string.settings_nfc_privacy_note),
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (!nfcHardwareAvailable) {
                        Text(
                            text = stringResource(id = R.string.nfc_state_no_hardware),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else if (!nfcAdapterEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(id = R.string.nfc_state_off),
                                style = MaterialTheme.typography.bodyMedium,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = {
                                    try {
                                        activity.startActivity(Intent(Settings.ACTION_NFC_SETTINGS))
                                    } catch (_: Exception) {}
                                }
                            ) {
                                Text(stringResource(id = R.string.nfc_open_settings), fontSize = 11.sp)
                            }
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
                    val isLinkedInInvalid = linkedin.isNotBlank() && !isValidLinkedInInput(linkedin)
                    OutlinedTextField(
                        value = linkedin,
                        onValueChange = { linkedin = it },
                        label = { Text("LinkedIn") },
                        isError = isLinkedInInvalid,
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isLinkedInInvalid) {
                        Text(
                            text = stringResource(id = R.string.linkedin_invalid_error),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(uiText(lang, "Address", "住所")) }, maxLines = 3, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                }

                Button(
                    onClick = {
                        val mergedToSave = if (useBusinessFields) {
                            currentDraft.copy(linkedin = linkedin.trim())
                        } else {
                            profile.copy(
                                fullName = fullName.trim(),
                                company = company.trim(),
                                email = email.trim()
                            )
                        }
                        onSaveProfile(mergedToSave)
                    },
                    enabled = !isLinkedInInvalid,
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

fun generateQrMatrix(content: String, size: Int = 420): com.google.zxing.common.BitMatrix? {
    if (content.isBlank()) return null
    return try {
        QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
    } catch (_: Exception) {
        null
    }
}

private fun generateQrBitmap(content: String, size: Int): Bitmap? {
    val bitMatrix = generateQrMatrix(content, size) ?: return null
    return try {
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
    var linkedin by remember(card.id) { mutableStateOf(card.linkedin) }
    var isFavorite by remember(card.id) { mutableStateOf(card.isFavorite) }

    val isLinkedInInvalid = linkedin.isNotBlank() && !isValidLinkedInInput(linkedin)
    val fieldColors = navyTealFieldColors()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MeishiReaderColors.CardSurface
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(uiText(lang, "Cancel", "キャンセル"), color = MeishiReaderColors.TextSecondary)
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                    ) {
                        Text(
                            text = uiText(lang, "Review & Edit Card", "名刺データの確認・編集"),
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = MeishiReaderColors.NavyPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = uiText(lang, "Verify fields before syncing to destination", "同期する前に項目を確認してください"),
                            fontSize = 12.sp,
                            color = MeishiReaderColors.TealDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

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
                                    linkedin = linkedin.trim(),
                                    address = address.trim(),
                                    japaneseAddress = japaneseAddress.trim(),
                                    notes = notes.trim(),
                                    isFavorite = isFavorite
                                )
                            )
                        },
                        enabled = !isLinkedInInvalid,
                        colors = navyButtonColors(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(uiText(lang, "Save", "保存"), fontWeight = FontWeight.SemiBold)
                    }
                }

                HorizontalDivider(color = MeishiReaderColors.BorderOutline)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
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
                    val isLinkedInInvalid = linkedin.isNotBlank() && !isValidLinkedInInput(linkedin)
                    OutlinedTextField(
                        value = linkedin,
                        onValueChange = { linkedin = it },
                        label = { Text("LinkedIn") },
                        isError = isLinkedInInvalid,
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isLinkedInInvalid) {
                        Text(
                            text = stringResource(id = R.string.linkedin_invalid_error),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Text("ADDRESS & NOTES", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MeishiReaderColors.TealDark)
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(uiText(lang, "Address", "住所")) }, maxLines = 3, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = japaneseAddress, onValueChange = { japaneseAddress = it }, label = { Text(uiText(lang, "Japanese Address", "日本語住所")) }, maxLines = 3, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text(uiText(lang, "Notes / Reference", "メモ / 備考")) },
                        placeholder = { Text(uiText(lang, "Where did you get this card? e.g. event, meeting", "この名刺をどこで受け取りましたか？ 例: イベント、打ち合わせ")) },
                        maxLines = 3,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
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
    nfcSharingMode: Boolean = false,
    nfcHardwareAvailable: Boolean = true,
    nfcAdapterEnabled: Boolean = true,
    isPermissionDenied: Boolean = false,
    onRequestJoinPro: (String) -> Unit,
    onImportContactsClick: () -> Unit,
    onToggleTwoSided: (Boolean) -> Unit,
    onToggleNfcSharing: (Boolean) -> Unit = {},
    onRefreshAccounts: () -> Unit,
    onSaveSettings: (CardAiProvider, String, String, String?) -> Unit,
    activity: Activity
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
    var keyVisible by remember { mutableStateOf(false) }
    var providerMenuExpanded by remember { mutableStateOf(false) }
    var accountMenuExpanded by remember { mutableStateOf(false) }
    var showSavedNote by remember { mutableStateOf(false) }
    var localAvailableAccounts by remember(availableAccounts, currentGmail) {
        mutableStateOf((availableAccounts + currentGmail).filter { it.isNotBlank() }.distinct())
    }
    val fieldColors = navyTealFieldColors()

    val accountPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val accountName = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
            val accountType = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_TYPE)
            if (!accountName.isNullOrBlank()) {
                gmailInput = accountName
                if (accountName !in localAvailableAccounts) {
                    localAvailableAccounts = (localAvailableAccounts + accountName).distinct()
                }
                onSaveSettings(providerInput, keyInput, accountName, accountType)
                showSavedNote = true
            }
        }
    }

    fun triggerSave(p: CardAiProvider, k: String, g: String, t: String? = null) {
        val resolvedGmail = if (g == phoneDefaultLabel) "" else g
        onSaveSettings(p, k, resolvedGmail, t)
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
            .imePadding()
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
                                uiText(lang, "Pro active", "Pro有効")
                            } else {
                                uiText(lang, "Free version", "無料版")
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
                                text = uiText(lang, "Upgrade", "アップグレード"),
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
                    visualTransformation = if (keyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { keyVisible = !keyVisible }) {
                            Icon(
                                imageVector = if (keyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (keyVisible) uiText(lang, "Hide key", "キーを隠す") else uiText(lang, "Show key", "キーを表示"),
                                tint = MeishiReaderColors.TealDark
                            )
                        }
                    },
                    label = { Text(keyLabel) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = uiText(lang, "Optional. Improves accuracy.", "任意。精度が向上します。"),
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
                    text = uiText(lang, "Contacts Sync", "連絡先の同期"),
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
                            onRequestJoinPro("Contacts Sync")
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
                        localAvailableAccounts.forEach { acc ->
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

                MeishiSecondaryButton(
                    text = stringResource(id = R.string.settings_choose_account),
                    onClick = {
                        if (!isPro) {
                            onRequestJoinPro("Contacts Sync")
                        } else {
                            val contactTypes = ContactsSyncHelper.getContactSyncAccountTypes().toTypedArray()
                            val intent = AccountManager.newChooseAccountIntent(
                                null,
                                null,
                                if (contactTypes.isNotEmpty()) contactTypes else arrayOf("com.google"),
                                null,
                                null,
                                null,
                                null
                            )
                            try {
                                accountPickerLauncher.launch(intent)
                            } catch (_: Exception) {
                                Toast.makeText(activity, uiText(lang, "Account picker unavailable", "アカウント選択を利用できません"), Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    icon = if (!isPro) Icons.Default.Lock else Icons.Default.AccountCircle
                )

                MeishiSecondaryButton(
                    text = stringResource(id = R.string.settings_add_account),
                    onClick = {
                        if (!isPro) {
                            onRequestJoinPro("Contacts Sync")
                        } else {
                            val intent = Intent(Settings.ACTION_ADD_ACCOUNT)
                            try {
                                activity.startActivity(intent)
                            } catch (_: Exception) {
                                Toast.makeText(activity, uiText(lang, "Add account settings unavailable", "アカウント追加の設定を開けません"), Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    icon = if (!isPro) Icons.Default.Lock else Icons.Default.PersonAdd
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = uiText(lang, "Refresh Account List", "アカウント一覧を更新"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = {
                            if (isPro) {
                                onRefreshAccounts()
                            } else {
                                onRequestJoinPro("Contacts Sync")
                            }
                        }
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = uiText(lang, "Refresh Account List", "アカウント一覧を更新"),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                if (isPermissionDenied) {
                    Text(
                        text = stringResource(id = R.string.settings_contacts_permission_denied),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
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

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(id = R.string.settings_nfc_share_title),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MeishiReaderColors.NavyPrimary
                            )
                            Text(
                                text = stringResource(id = R.string.settings_nfc_share_subtitle),
                                fontSize = 11.sp,
                                color = MeishiReaderColors.TextSecondary
                            )
                        }
                        Switch(
                            checked = isPro && nfcSharingMode && nfcHardwareAvailable,
                            enabled = nfcHardwareAvailable,
                            onCheckedChange = { enabled ->
                                if (!isPro) {
                                    onRequestJoinPro(uiText(lang, "NFC Sharing", "NFCタッチで名刺を共有"))
                                } else {
                                    onToggleNfcSharing(enabled)
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = MeishiReaderColors.TealPrimary
                            )
                        )
                    }

                    Text(
                        text = stringResource(id = R.string.settings_nfc_privacy_note),
                        fontSize = 11.sp,
                        color = MeishiReaderColors.TextSecondary
                    )

                    if (!nfcHardwareAvailable) {
                        Text(
                            text = stringResource(id = R.string.nfc_state_no_hardware),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else if (!nfcAdapterEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(id = R.string.nfc_state_off),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = {
                                    try {
                                        activity.startActivity(Intent(Settings.ACTION_NFC_SETTINGS))
                                    } catch (_: Exception) {}
                                }
                            ) {
                                Text(stringResource(id = R.string.nfc_open_settings), fontSize = 11.sp)
                            }
                        }
                    }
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

        Text(
            text = formatBuildLabel(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE, BuildConfig.BUILD_TIME),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
        )
    }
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
                    .verticalScroll(rememberScrollState())
                    .imePadding(),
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

@Composable
fun NfcWriteDialog(
    lang: String,
    profile: UserProfile,
    activity: Activity,
    onDismiss: () -> Unit
) {
    var includeName by remember { mutableStateOf(true) }
    var includeOrg by remember { mutableStateOf(true) }
    var includeTitle by remember { mutableStateOf(true) }
    var includePhone by remember { mutableStateOf(true) }
    var includeEmail by remember { mutableStateOf(true) }
    var includeWebsite by remember { mutableStateOf(true) }
    var includeAddress by remember { mutableStateOf(true) }

    val activeDraft = remember(
        profile, includeName, includeOrg, includeTitle, includePhone, includeEmail, includeWebsite, includeAddress
    ) {
        UserProfile(
            fullName = if (includeName) profile.fullName else "",
            company = if (includeOrg) profile.company else "",
            department = if (includeOrg) profile.department else "",
            jobTitle = if (includeTitle) profile.jobTitle else "",
            phone = if (includePhone) profile.phone else "",
            mobile = if (includePhone) profile.mobile else "",
            email = if (includeEmail) profile.email else "",
            website = if (includeWebsite) profile.website else "",
            address = if (includeAddress) profile.address else ""
        )
    }

    val vCardText = remember(activeDraft) { activeDraft.toVCard() }
    val requiredBytes = remember(vCardText) { NfcUtils.calculateVCardMessageSize(vCardText) }

    var nfcState by remember { mutableStateOf<NfcWriteResult>(NfcWriteResult.Success) }
    var isWritingActive by remember { mutableStateOf(false) }
    var tagMaxBytes by remember { mutableStateOf(504) }
    var pendingTagForOverwrite by remember { mutableStateOf<Tag?>(null) }

    val nfcWriter = remember(activity) { NfcTagWriter(activity.applicationContext) }

    androidx.compose.runtime.DisposableEffect(isWritingActive) {
        if (isWritingActive) {
            nfcWriter.enableReaderMode(activity) { discoveredTag ->
                val tagNdef = Ndef.get(discoveredTag)
                if (tagNdef != null) {
                    tagMaxBytes = tagNdef.maxSize
                }
                val res = nfcWriter.writeVCardToTag(discoveredTag, vCardText, userConfirmedOverwrite = false)
                if (res is NfcWriteResult.OverwriteNeedsConfirm) {
                    pendingTagForOverwrite = discoveredTag
                }
                nfcState = res
            }
        }
        onDispose {
            nfcWriter.disableReaderMode(activity)
        }
    }

    AlertDialog(
        onDismissRequest = {
            isWritingActive = false
            onDismiss()
        },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = CardShape,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Nfc,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = stringResource(id = R.string.nfc_dialog_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(id = R.string.nfc_warning_text),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = uiText(lang, "Message Size:", "データ容量:"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(id = R.string.nfc_size_meter, requiredBytes, tagMaxBytes),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (requiredBytes > tagMaxBytes) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                    )
                }

                Text(
                    text = uiText(lang, "Fields to Write:", "書き込む項目:"),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                if (profile.fullName.isNotBlank()) {
                    NfcFieldSwitchRow(label = uiText(lang, "Full Name", "氏名"), checked = includeName, onCheckedChange = { includeName = it })
                }
                if (profile.company.isNotBlank() || profile.department.isNotBlank()) {
                    NfcFieldSwitchRow(label = uiText(lang, "Company & Dept", "会社・部署名"), checked = includeOrg, onCheckedChange = { includeOrg = it })
                }
                if (profile.jobTitle.isNotBlank()) {
                    NfcFieldSwitchRow(label = uiText(lang, "Job Title", "役職"), checked = includeTitle, onCheckedChange = { includeTitle = it })
                }
                if (profile.mobile.isNotBlank() || profile.phone.isNotBlank()) {
                    NfcFieldSwitchRow(label = uiText(lang, "Phone Numbers", "電話番号"), checked = includePhone, onCheckedChange = { includePhone = it })
                }
                if (profile.email.isNotBlank()) {
                    NfcFieldSwitchRow(label = uiText(lang, "Email Address", "メールアドレス"), checked = includeEmail, onCheckedChange = { includeEmail = it })
                }
                if (profile.website.isNotBlank()) {
                    NfcFieldSwitchRow(label = uiText(lang, "Website", "Webサイト"), checked = includeWebsite, onCheckedChange = { includeWebsite = it })
                }
                if (profile.address.isNotBlank()) {
                    NfcFieldSwitchRow(label = uiText(lang, "Address", "住所"), checked = includeAddress, onCheckedChange = { includeAddress = it })
                }

                Spacer(Modifier.height(8.dp))

                when (nfcState) {
                    is NfcWriteResult.Success -> {
                        if (isWritingActive) {
                            Text(
                                text = stringResource(id = R.string.nfc_state_ready),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Text(
                                text = stringResource(id = R.string.nfc_state_success),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    is NfcWriteResult.NfcDisabled -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(text = stringResource(id = R.string.nfc_state_off), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                            OutlinedButton(
                                onClick = {
                                    try {
                                        activity.startActivity(Intent(Settings.ACTION_NFC_SETTINGS))
                                    } catch (_: Exception) {}
                                }
                            ) {
                                Text(stringResource(id = R.string.nfc_open_settings))
                            }
                        }
                    }
                    is NfcWriteResult.NfcUnavailable -> {
                        Text(text = stringResource(id = R.string.nfc_state_no_hardware), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                    is NfcWriteResult.TagReadOnly -> {
                        Text(text = stringResource(id = R.string.nfc_state_readonly), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                    is NfcWriteResult.TooSmall -> {
                        val ts = nfcState as NfcWriteResult.TooSmall
                        Text(text = stringResource(id = R.string.nfc_state_too_small, ts.maxBytes, ts.requiredBytes), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                    is NfcWriteResult.OverwriteNeedsConfirm -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(text = stringResource(id = R.string.nfc_state_confirm_overwrite), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                            Button(
                                onClick = {
                                    pendingTagForOverwrite?.let { tag ->
                                        nfcState = nfcWriter.writeVCardToTag(tag, vCardText, userConfirmedOverwrite = true)
                                    }
                                }
                            ) {
                                Text(stringResource(id = R.string.nfc_confirm_overwrite))
                            }
                        }
                    }
                    else -> {
                        Text(text = stringResource(id = R.string.nfc_state_failed), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val state = nfcWriter.checkNfcState()
                    nfcState = state
                    if (state == NfcWriteResult.Success) {
                        isWritingActive = true
                    }
                },
                colors = tealButtonColors()
            ) {
                Text(if (isWritingActive) uiText(lang, "Scanning...", "スキャン中...") else uiText(lang, "Write", "書き込み"))
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    isWritingActive = false
                    onDismiss()
                }
            ) {
                Text(stringResource(id = R.string.pro_dialog_close))
            }
        }
    )
}

@Composable
fun NfcFieldSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
