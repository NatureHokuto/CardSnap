package com.example.cardsnap

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

private val UnBluePrimary = Color(0xFF009EDB)
private val UnBlueDark = Color(0xFF0077A8)
private val UnBlueContainer = Color(0xFFE1F3FC)
private val UnBlueSecondary = Color(0xFF0284C7)
private val UnSurfaceBg = Color(0xFFF3F8FB)

private val CardSnapColorScheme = lightColorScheme(
    primary = UnBluePrimary,
    onPrimary = Color.White,
    primaryContainer = UnBlueContainer,
    onPrimaryContainer = UnBlueDark,
    secondary = UnBlueSecondary,
    onSecondary = Color.White,
    background = UnSurfaceBg,
    onBackground = Color(0xFF0F222D),
    surface = Color.White,
    onSurface = Color(0xFF0F222D)
)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val storage = LocalStorage(this)

        setContent {
            MaterialTheme(colorScheme = CardSnapColorScheme) {
                CardSnapProApp(
                    activity = this,
                    storage = storage
                )
            }
        }
    }
}

private enum class ScanIntentTarget {
    FRONT_SIDE,
    BACK_SIDE,
    BATCH_PAGES,
    QR_CODE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardSnapProApp(
    activity: ComponentActivity,
    storage: LocalStorage
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableIntStateOf(0) }
    var stagedCards by remember { mutableStateOf(storage.getStagedCards()) }
    var userProfile by remember { mutableStateOf(storage.getUserProfile()) }
    var apiKey by remember { mutableStateOf(storage.geminiApiKey) }
    var targetGmail by remember { mutableStateOf(storage.targetGmailAccount) }
    var availableAccounts by remember { mutableStateOf(emptyList<String>()) }

    // Explicit Front + Back card draft builder
    var pendingFrontUri by remember { mutableStateOf<Uri?>(null) }
    var pendingBackUri by remember { mutableStateOf<Uri?>(null) }
    var activeScanTarget by remember { mutableStateOf(ScanIntentTarget.FRONT_SIDE) }

    var isProcessingScan by remember { mutableStateOf(false) }
    var processingProgress by remember { mutableStateOf("") }
    var isSyncing by remember { mutableStateOf(false) }
    var editingCard by remember { mutableStateOf<ScannedCard?>(null) }

    fun updateCards(newList: List<ScannedCard>) {
        stagedCards = newList
        storage.saveStagedCards(newList)
    }

    fun refreshAccounts() {
        val found = ContactsSyncHelper.getAvailableGoogleAccounts(context)
        availableAccounts = found
        if (targetGmail.isBlank() && found.isNotEmpty()) {
            targetGmail = found.first()
            storage.targetGmailAccount = targetGmail
        }
    }

    var pendingSyncAfterPermission by remember { mutableStateOf(false) }
    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.READ_CONTACTS] == true &&
                perms[Manifest.permission.WRITE_CONTACTS] == true
        if (granted) {
            refreshAccounts()
            if (pendingSyncAfterPermission) {
                pendingSyncAfterPermission = false
                scope.launch {
                    isSyncing = true
                    val (result, syncedIds) = ContactsSyncHelper.syncBatchToGoogleContacts(
                        context = context,
                        cards = stagedCards,
                        gmailAccount = targetGmail
                    )
                    val remaining = stagedCards.filterNot { it.id in syncedIds.toSet() }
                    updateCards(remaining)
                    isSyncing = false
                    snackbarHostState.showSnackbar(
                        "Synced ${result.insertedCount} to Gmail (${result.skippedDuplicates} duplicates skipped)"
                    )
                }
            }
        } else {
            pendingSyncAfterPermission = false
            scope.launch {
                snackbarHostState.showSnackbar("Contacts permission is required to sync with Gmail.")
            }
        }
    }

    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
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
                    if (pages.size >= 2 && pendingBackUri == null) {
                        pendingBackUri = pages[1].imageUri
                    }
                }

                ScanIntentTarget.BACK_SIDE -> {
                    pendingBackUri = pages.first().imageUri
                }

                ScanIntentTarget.QR_CODE -> {
                    scope.launch {
                        isProcessingScan = true
                        processingProgress = "Reading QR contact code..."
                        val qrCard = CardExtractor.processQrImage(context, pages.first().imageUri)
                        updateCards(listOf(qrCard) + stagedCards)
                        isProcessingScan = false
                        processingProgress = ""
                        snackbarHostState.showSnackbar("QR contact added to queue for review.")
                    }
                }

                ScanIntentTarget.BATCH_PAGES -> {
                    scope.launch {
                        isProcessingScan = true
                        val extractedList = mutableListOf<ScannedCard>()
                        pages.forEachIndexed { idx, page ->
                            processingProgress = "Reading card ${idx + 1} of ${pages.size}..."
                            val card = CardExtractor.processCardSides(
                                context = context,
                                frontUri = page.imageUri,
                                backUri = null,
                                apiKey = apiKey
                            )
                            extractedList.add(card)
                        }
                        updateCards(extractedList + stagedCards)
                        isProcessingScan = false
                        processingProgress = ""
                        snackbarHostState.showSnackbar(
                            "Added ${extractedList.size} card(s) to queue."
                        )
                    }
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
                    context,
                    "Scanner unavailable: ${e.localizedMessage}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    fun extractFrontAndBackCard() {
        val front = pendingFrontUri ?: return
        val back = pendingBackUri
        scope.launch {
            isProcessingScan = true
            processingProgress = if (back != null) {
                "Extracting Front + Back (English preferred + JP preserved + QR)..."
            } else {
                "Extracting Front side (English preferred + JP preserved + QR)..."
            }
            val card = CardExtractor.processCardSides(
                context = context,
                frontUri = front,
                backUri = back,
                apiKey = apiKey
            )
            updateCards(listOf(card) + stagedCards)
            pendingFrontUri = null
            pendingBackUri = null
            isProcessingScan = false
            processingProgress = ""
            snackbarHostState.showSnackbar("Card extracted and added to queue.")
        }
    }

    fun triggerBulkSync() {
        if (stagedCards.isEmpty()) return
        val hasRead = ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        val hasWrite = ContextCompat.checkSelfPermission(
            context, Manifest.permission.WRITE_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasRead || !hasWrite) {
            pendingSyncAfterPermission = true
            contactsPermissionLauncher.launch(
                arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS)
            )
            return
        }

        scope.launch {
            isSyncing = true
            val (result, syncedIds) = ContactsSyncHelper.syncBatchToGoogleContacts(
                context = context,
                cards = stagedCards,
                gmailAccount = targetGmail
            )
            val remaining = stagedCards.filterNot { it.id in syncedIds.toSet() }
            updateCards(remaining)
            isSyncing = false
            val targetLabel = targetGmail.ifBlank { "Phone Contacts" }
            snackbarHostState.showSnackbar(
                "Saved ${result.insertedCount} to $targetLabel • ${result.skippedDuplicates} duplicates skipped"
            )
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "CardSnap AI",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                        Text(
                            text = when (selectedTab) {
                                0 -> "${stagedCards.size} card(s) ready for bulk Gmail sync"
                                1 -> "Persistent QR business card (vCard)"
                                else -> "Gmail destination & AI extraction setup"
                            },
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                },
                actions = {
                    if (selectedTab == 0) {
                        TextButton(
                            onClick = { editingCard = ScannedCard(extractionMethod = "Manual") },
                            colors = ButtonDefaults.textButtonColors(contentColor = Color.White)
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Manual")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = UnBluePrimary,
                    titleContentColor = Color.White
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (stagedCards.isNotEmpty()) {
                                    Badge { Text("${stagedCards.size}") }
                                }
                            }
                        ) {
                            Icon(Icons.Outlined.Style, contentDescription = "Scan Queue")
                        }
                    },
                    label = { Text("Scan Queue") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Outlined.QrCode2, contentDescription = "My QR") },
                    label = { Text("My QR Card") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = {
                        selectedTab = 2
                        if (ContextCompat.checkSelfPermission(
                                context, Manifest.permission.READ_CONTACTS
                            ) == PackageManager.PERMISSION_GRANTED
                        ) {
                            refreshAccounts()
                        }
                    },
                    icon = { Icon(Icons.Outlined.Settings, contentDescription = "Settings") },
                    label = { Text("Settings") }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(UnSurfaceBg)
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> QueueScreen(
                    cards = stagedCards,
                    targetGmail = targetGmail,
                    apiKeyConfigured = apiKey.isNotBlank(),
                    frontUri = pendingFrontUri,
                    backUri = pendingBackUri,
                    isProcessingScan = isProcessingScan,
                    processingProgress = processingProgress,
                    isSyncing = isSyncing,
                    onScanFrontClick = { launchScanner(ScanIntentTarget.FRONT_SIDE, pageLimit = 2) },
                    onScanBackClick = { launchScanner(ScanIntentTarget.BACK_SIDE, pageLimit = 1) },
                    onClearSidesClick = {
                        pendingFrontUri = null
                        pendingBackUri = null
                    },
                    onExtractCardClick = { extractFrontAndBackCard() },
                    onScanQrClick = { launchScanner(ScanIntentTarget.QR_CODE, pageLimit = 1) },
                    onBatchScanClick = { launchScanner(ScanIntentTarget.BATCH_PAGES, pageLimit = 30) },
                    onSyncAllClick = { triggerBulkSync() },
                    onSelectAccountClick = { selectedTab = 2 },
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
                    profile = userProfile,
                    onSaveProfile = { updated ->
                        userProfile = updated
                        storage.saveUserProfile(updated)
                        scope.launch { snackbarHostState.showSnackbar("My QR Card saved until you edit it.") }
                    }
                )

                2 -> SettingsScreen(
                    apiKey = apiKey,
                    targetGmail = targetGmail,
                    availableAccounts = availableAccounts,
                    onRequestAccountDiscovery = {
                        contactsPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.READ_CONTACTS,
                                Manifest.permission.WRITE_CONTACTS
                            )
                        )
                    },
                    onSaveSettings = { newKey, newGmail ->
                        apiKey = newKey.trim()
                        targetGmail = newGmail.trim()
                        storage.geminiApiKey = apiKey
                        storage.targetGmailAccount = targetGmail
                        scope.launch { snackbarHostState.showSnackbar("Settings saved.") }
                    }
                )
            }
        }
    }

    editingCard?.let { card ->
        EditCardDialog(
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

// ---------------------------------------------------------------------------
// TAB 1: TWO-SIDED CARD CAPTURE, QR READER & BULK GMAIL SYNC
// ---------------------------------------------------------------------------

@Composable
fun QueueScreen(
    cards: List<ScannedCard>,
    targetGmail: String,
    apiKeyConfigured: Boolean,
    frontUri: Uri?,
    backUri: Uri?,
    isProcessingScan: Boolean,
    processingProgress: String,
    isSyncing: Boolean,
    onScanFrontClick: () -> Unit,
    onScanBackClick: () -> Unit,
    onClearSidesClick: () -> Unit,
    onExtractCardClick: () -> Unit,
    onScanQrClick: () -> Unit,
    onBatchScanClick: () -> Unit,
    onSyncAllClick: () -> Unit,
    onSelectAccountClick: () -> Unit,
    onEditCard: (ScannedCard) -> Unit,
    onDeleteCard: (ScannedCard) -> Unit,
    onClearAll: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = Color.White,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                // Gmail & Mode Row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSelectAccountClick() }
                    ) {
                        Icon(
                            Icons.Default.CloudUpload,
                            contentDescription = null,
                            tint = UnBluePrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Gmail Destination", fontSize = 11.sp, color = Color.Gray)
                            Text(
                                text = targetGmail.ifBlank { "Tap to set @gmail.com" },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (targetGmail.isBlank()) UnBlueSecondary else Color(0xFF0F222D),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    AssistChip(
                        onClick = onSelectAccountClick,
                        label = {
                            Text(
                                if (apiKeyConfigured) "Gemini AI + OCR" else "Offline OCR + QR",
                                fontSize = 11.sp
                            )
                        },
                        leadingIcon = {
                            Icon(
                                if (apiKeyConfigured) Icons.Default.AutoAwesome else Icons.Default.OfflineBolt,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    )
                }

                Spacer(Modifier.height(10.dp))

                // Explicit Front Side & Back Side Capture Panel
                Surface(
                    color = UnSurfaceBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, UnBlueContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = onScanFrontClick,
                                enabled = !isProcessingScan && !isSyncing,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(
                                    if (frontUri != null) Icons.Default.CheckCircle else Icons.Default.CreditCard,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (frontUri != null) "Front Ready" else "Front Side", fontSize = 13.sp)
                            }

                            OutlinedButton(
                                onClick = onScanBackClick,
                                enabled = !isProcessingScan && !isSyncing,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(
                                    if (backUri != null) Icons.Default.CheckCircle else Icons.Default.Flip,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (backUri != null) "Back Ready" else "Back Side", fontSize = 13.sp)
                            }
                        }

                        if (frontUri != null || backUri != null) {
                            Spacer(Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = onExtractCardClick,
                                    enabled = frontUri != null && !isProcessingScan && !isSyncing,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (backUri != null) "Extract Front + Back" else "Extract Front Side",
                                        fontSize = 13.sp
                                    )
                                }

                                TextButton(onClick = onClearSidesClick) {
                                    Text("Reset")
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Secondary & Bulk Actions: QR Scan, Batch Pages, Sync All
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onScanQrClick,
                        enabled = !isProcessingScan && !isSyncing,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("QR Code", fontSize = 12.sp, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = onBatchScanClick,
                        enabled = !isProcessingScan && !isSyncing,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Batch Scan", fontSize = 12.sp, maxLines = 1)
                    }

                    Button(
                        onClick = onSyncAllClick,
                        enabled = cards.isNotEmpty() && !isSyncing && !isProcessingScan,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = UnBlueDark,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.weight(1.15f),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Syncing", fontSize = 12.sp)
                        } else {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Sync (${cards.size})", fontSize = 12.sp, maxLines = 1)
                        }
                    }

                    if (cards.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onClearAll,
                            enabled = !isSyncing,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Text("Clear", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        if (isProcessingScan) {
            Card(
                colors = CardDefaults.cardColors(containerColor = UnBlueContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(14.dp)
                ) {
                    CircularProgressIndicator(
                        color = UnBluePrimary,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = processingProgress.ifBlank { "Analyzing card & QR details..." },
                        fontWeight = FontWeight.SemiBold,
                        color = UnBlueDark,
                        fontSize = 13.sp
                    )
                }
            }
        }

        if (cards.isEmpty() && !isProcessingScan) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(UnBlueContainer)
                ) {
                    Icon(
                        Icons.Outlined.CreditCard,
                        contentDescription = null,
                        tint = UnBluePrimary,
                        modifier = Modifier.size(42.dp)
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "No Cards in Queue",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F222D)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Use Front Side and Back Side for bilingual cards, QR Code for contact QRs or cards with QRs, or Batch Scan for multiple cards.",
                    fontSize = 13.sp,
                    color = Color.Gray,
                    lineHeight = 19.sp
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(cards, key = { it.id }) { card ->
                    StagedCardItem(
                        card = card,
                        onClick = { onEditCard(card) },
                        onDelete = { onDeleteCard(card) }
                    )
                }
            }
        }
    }
}

@Composable
fun StagedCardItem(
    card: ScannedCard,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val thumbnail = remember(card.imagePath) {
        if (card.imagePath.isNotBlank() && File(card.imagePath).exists()) {
            BitmapFactory.decodeFile(card.imagePath)
        } else null
    }

    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            if (thumbnail != null) {
                Image(
                    bitmap = thumbnail.asImageBitmap(),
                    contentDescription = "Scanned Card",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(86.dp)
                        .height(56.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFE6EEF3))
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(86.dp)
                        .height(56.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(UnBlueContainer)
                ) {
                    Icon(Icons.Default.Badge, contentDescription = null, tint = UnBluePrimary)
                }
            }

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = card.fullName.ifBlank { "(Tap to verify name)" },
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = if (card.fullName.isBlank()) Color(0xFFB35C00) else Color(0xFF0F222D)
                )

                val roleLine = listOf(card.jobTitle, card.department)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                if (roleLine.isNotBlank()) {
                    Text(roleLine, fontSize = 13.sp, color = Color(0xFF435865), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (card.company.isNotBlank()) {
                    Text(
                        text = card.company,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = UnBlueDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.height(6.dp))

                val contactBits = listOf(
                    card.mobilePhone.ifBlank { card.workPhone },
                    card.email
                ).filter { it.isNotBlank() }.joinToString("  |  ")

                if (contactBits.isNotBlank()) {
                    Text(
                        text = contactBits,
                        fontSize = 12.sp,
                        color = Color.Gray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${card.extractionMethod} • Tap to review/edit",
                    fontSize = 11.sp,
                    color = UnBlueSecondary
                )
            }

            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = "Remove from queue",
                    tint = Color(0xFF9E3A3A)
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// CARD REVIEW / EDIT DIALOG
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditCardDialog(
    card: ScannedCard,
    onDismiss: () -> Unit,
    onSave: (ScannedCard) -> Unit
) {
    var fullName by remember { mutableStateOf(card.fullName) }
    var phoneticName by remember { mutableStateOf(card.phoneticName) }
    var jobTitle by remember { mutableStateOf(card.jobTitle) }
    var department by remember { mutableStateOf(card.department) }
    var company by remember { mutableStateOf(card.company) }
    var workPhone by remember { mutableStateOf(card.workPhone) }
    var mobilePhone by remember { mutableStateOf(card.mobilePhone) }
    var fax by remember { mutableStateOf(card.fax) }
    var email by remember { mutableStateOf(card.email) }
    var website by remember { mutableStateOf(card.website) }
    var address by remember { mutableStateOf(card.address) }
    var notes by remember { mutableStateOf(card.notes) }

    val frontBitmap = remember(card.imagePath) {
        if (card.imagePath.isNotBlank() && File(card.imagePath).exists()) {
            BitmapFactory.decodeFile(card.imagePath)
        } else null
    }
    val backBitmap = remember(card.backImagePath) {
        if (card.backImagePath.isNotBlank() && File(card.backImagePath).exists()) {
            BitmapFactory.decodeFile(card.backImagePath)
        } else null
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Review Contact Details", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Button(
                    onClick = {
                        onSave(
                            card.copy(
                                fullName = fullName.trim(),
                                phoneticName = phoneticName.trim(),
                                jobTitle = jobTitle.trim(),
                                department = department.trim(),
                                company = company.trim(),
                                workPhone = workPhone.trim(),
                                mobilePhone = mobilePhone.trim(),
                                fax = fax.trim(),
                                email = email.trim(),
                                website = website.trim(),
                                address = address.trim(),
                                notes = notes.trim()
                            )
                        )
                    }
                ) {
                    Text("Save")
                }
            }

            if (frontBitmap != null || backBitmap != null) {
                Spacer(Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (frontBitmap != null) {
                        Image(
                            bitmap = frontBitmap.asImageBitmap(),
                            contentDescription = "Front Side",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .weight(1f)
                                .height(120.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFEAF2F7))
                        )
                    }
                    if (backBitmap != null) {
                        Image(
                            bitmap = backBitmap.asImageBitmap(),
                            contentDescription = "Back Side",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .weight(1f)
                                .height(120.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFEAF2F7))
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            CompactField("Full Name (English preferred)", fullName) { fullName = it }
            CompactField("Phonetic / Furigana / Native Name", phoneticName) { phoneticName = it }
            CompactField("Job Title", jobTitle) { jobTitle = it }
            CompactField("Department / Division", department) { department = it }
            CompactField("Company / Organization", company) { company = it }
            CompactField("Mobile Phone", mobilePhone) { mobilePhone = it }
            CompactField("Work / Landline Phone", workPhone) { workPhone = it }
            CompactField("Fax", fax) { fax = it }
            CompactField("Email", email) { email = it }
            CompactField("Website", website) { website = it }
            CompactField("Address (English preferred)", address, singleLine = false) { address = it }
            CompactField("Notes (Japanese / Extra / Back side / QR)", notes, singleLine = false) { notes = it }
            Spacer(Modifier.height(32.dp))
        }
    }
}

// ---------------------------------------------------------------------------
// TAB 2: MY DIGITAL QR BUSINESS CARD (PERSISTENT + VCF READY)
// ---------------------------------------------------------------------------

@Composable
fun MyQrCardScreen(
    profile: UserProfile,
    onSaveProfile: (UserProfile) -> Unit
) {
    val context = LocalContext.current
    var isEditing by remember {
        mutableStateOf(profile.fullName.isBlank() && profile.email.isBlank() && profile.mobile.isBlank())
    }

    var fullName by remember(profile) { mutableStateOf(profile.fullName) }
    var jobTitle by remember(profile) { mutableStateOf(profile.jobTitle) }
    var department by remember(profile) { mutableStateOf(profile.department) }
    var company by remember(profile) { mutableStateOf(profile.company) }
    var mobile by remember(profile) { mutableStateOf(profile.mobile) }
    var phone by remember(profile) { mutableStateOf(profile.phone) }
    var email by remember(profile) { mutableStateOf(profile.email) }
    var website by remember(profile) { mutableStateOf(profile.website) }
    var address by remember(profile) { mutableStateOf(profile.address) }

    val vCardPayload = remember(profile) { profile.toVCard() }
    val qrBitmap = remember(vCardPayload) {
        if (profile.fullName.isNotBlank() || profile.email.isNotBlank() || profile.mobile.isNotBlank()) {
            QrGenerator.generateQrBitmap(vCardPayload)
        } else null
    }

    fun shareAsVcfFile() {
        try {
            val dir = File(context.cacheDir, "shared_vcards").apply { mkdirs() }
            val safeName = profile.fullName.ifBlank { "contact" }
                .replace(Regex("""[^A-Za-z0-9_-]"""), "_")
            val vcfFile = File(dir, "$safeName.vcf")
            FileOutputStream(vcfFile).use { out ->
                out.write(vCardPayload.toByteArray(Charsets.UTF_8))
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                vcfFile
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/vcard"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Contact (.vcf)"))
        } catch (_: Exception) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, vCardPayload)
            }
            context.startActivity(Intent.createChooser(fallback, "Share Contact"))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (!isEditing && qrBitmap != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    Text(
                        text = profile.fullName.ifBlank { "My Contact Card" },
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        color = UnBlueDark
                    )
                    val subtitle = listOf(profile.jobTitle, profile.department)
                        .filter { it.isNotBlank() }
                        .joinToString(" • ")
                    if (subtitle.isNotBlank()) {
                        Text(subtitle, fontSize = 14.sp, color = Color.DarkGray)
                    }
                    if (profile.company.isNotBlank()) {
                        Text(
                            text = profile.company,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = UnBluePrimary
                        )
                    }

                    Spacer(Modifier.height(20.dp))

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, UnBlueContainer),
                        color = Color.White,
                        modifier = Modifier.size(250.dp)
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "My Contact QR Code",
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp)
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Scan QR to open contact card • Saved until you edit",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )

                    Spacer(Modifier.height(20.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { isEditing = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Edit My Info")
                        }
                        Button(
                            onClick = { shareAsVcfFile() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share vCard")
                        }
                    }
                }
            }
        } else {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Your QR Business Card",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = UnBlueDark
                    )
                    Text(
                        text = "Saved permanently until you edit. Scanning the QR presents your vCard contact info.",
                        fontSize = 13.sp,
                        color = Color.Gray
                    )
                    Spacer(Modifier.height(14.dp))

                    CompactField("Full Name *", fullName) { fullName = it }
                    CompactField("Job Title", jobTitle) { jobTitle = it }
                    CompactField("Department", department) { department = it }
                    CompactField("Company / Organization", company) { company = it }
                    CompactField("Mobile Number", mobile) { mobile = it }
                    CompactField("Office Telephone", phone) { phone = it }
                    CompactField("Email Address", email) { email = it }
                    CompactField("Website", website) { website = it }
                    CompactField("Address", address, singleLine = false) { address = it }

                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (qrBitmap != null) {
                            OutlinedButton(
                                onClick = { isEditing = false },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cancel")
                            }
                        }
                        Button(
                            onClick = {
                                val updated = UserProfile(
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
                                onSaveProfile(updated)
                                isEditing = false
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Save QR Card")
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// TAB 3: GMAIL ACCOUNT & GEMINI AI SETTINGS
// ---------------------------------------------------------------------------

@Composable
fun SettingsScreen(
    apiKey: String,
    targetGmail: String,
    availableAccounts: List<String>,
    onRequestAccountDiscovery: () -> Unit,
    onSaveSettings: (String, String) -> Unit
) {
    var keyInput by remember(apiKey) { mutableStateOf(apiKey) }
    var gmailInput by remember(targetGmail) { mutableStateOf(targetGmail) }
    var showKey by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "1. Bulk Gmail Contacts Destination",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = UnBlueDark
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Choose the @gmail.com account on your phone where bulk-synced contacts should be saved.",
                    fontSize = 13.sp,
                    color = Color.Gray
                )
                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = gmailInput,
                    onValueChange = { gmailInput = it },
                    label = { Text("Target Gmail Address") },
                    placeholder = { Text("your.name@gmail.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(10.dp))

                if (availableAccounts.isNotEmpty()) {
                    Text("Detected Google accounts on device:", fontSize = 12.sp, color = Color.Gray)
                    Spacer(Modifier.height(6.dp))
                    availableAccounts.forEach { acc ->
                        AssistChip(
                            onClick = { gmailInput = acc },
                            label = { Text(acc) },
                            leadingIcon = {
                                Icon(
                                    if (gmailInput == acc) Icons.Default.CheckCircle else Icons.Default.AccountCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.padding(end = 6.dp)
                        )
                    }
                } else {
                    TextButton(onClick = onRequestAccountDiscovery) {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Detect Google Accounts from Contacts")
                    }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "2. Gemini 2.5 Flash AI Extraction",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = UnBlueDark
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Add a Gemini API key from Google AI Studio for best accuracy on two-sided English/Japanese cards. Without a key or internet, Offline OCR is used automatically.",
                    fontSize = 13.sp,
                    color = Color.Gray
                )
                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    label = { Text("Gemini API Key") },
                    placeholder = { Text("AIzaSy...") },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle Key Visibility"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Button(
            onClick = { onSaveSettings(keyInput, gmailInput) },
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(vertical = 14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Save, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Save Configuration", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun CompactField(
    label: String,
    value: String,
    singleLine: Boolean = true,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        trailingIcon = {
            if (value.isNotBlank()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Default.Clear, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                }
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    )
}