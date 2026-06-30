package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent
import android.speech.RecognizerIntent
import android.app.Activity
import java.util.Locale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.CitizenProfile
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.Bitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.example.data.model.IssueReport
import com.example.ui.CivicViewModel
import com.example.ui.CommunityPost
import com.example.ui.CommunityComment
import com.example.ui.SoundPlayer
import com.example.ui.theme.*

// Mock data presets for photo uploads
data class PhotoItem(
    val name: String,
    val resId: Int = 0,
    val isPreset: Boolean = true,
    val bitmap: android.graphics.Bitmap? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainContainerScreen(
    viewModel: CivicViewModel,
    issues: List<IssueReport>,
    profile: CitizenProfile?,
    onIssueSelected: (IssueReport) -> Unit,
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }

    var showNotificationsDialog by remember { mutableStateOf(false) }
    var issueDescription by remember { mutableStateOf("") }
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    var isGeolocationActive by remember { mutableStateOf(false) }
    var userLat by remember { mutableStateOf(37.7749) }
    var userLng by remember { mutableStateOf(-122.4194) }

    // Search and voice states on Home Screen
    var homeSearchQuery by remember { mutableStateOf("") }
    val homeSpeechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val spokenText = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
                if (!spokenText.isNullOrBlank()) {
                    homeSearchQuery = spokenText
                    SoundPlayer.playSuccessSound()
                }
            }
        }
    )

    // Interactive Poll state
    var hasVoted by remember { mutableStateOf(false) }
    var selectedPollOption by remember { mutableStateOf(-1) }
    var roadsVotes by remember { mutableIntStateOf(145) }
    var garbageVotes by remember { mutableIntStateOf(98) }
    var waterVotes by remember { mutableIntStateOf(49) }
    var lightsVotes by remember { mutableIntStateOf(32) }

    // Selected Language state
    var selectedLanguage by remember { mutableStateOf("English") }
    var showLanguageDialog by remember { mutableStateOf(false) }

    // Settings state variables
    var enableNotificationsSetting by remember { mutableStateOf(true) }
    var soundEffectsEnabledSetting by remember { mutableStateOf(true) }
    var locationModeSetting by remember { mutableStateOf("High Precision") }
    val themePreferenceSetting by viewModel.themePreference.collectAsStateWithLifecycle()
    var showSettingsDialog by remember { mutableStateOf(false) }

    // Spin Wheel State
    var wheelRotationAngle by remember { mutableFloatStateOf(0f) }
    var isSpinning by remember { mutableStateOf(false) }
    var selectedTaskIndex by remember { mutableIntStateOf(-1) }
    var showTaskResult by remember { mutableStateOf(false) }
    var taskCompleted by remember { mutableStateOf(false) }

    // Scan vs Manual mode state
    var isScanIssueMode by remember { mutableStateOf(true) }

    LaunchedEffect(soundEffectsEnabledSetting) {
        com.example.ui.SoundPlayer.isMuted = !soundEffectsEnabledSetting
    }

    LaunchedEffect(selectedTab, showNotificationsDialog) {
        if (selectedTab == 3 || showNotificationsDialog) {
            viewModel.markAllNotificationsRead()
        }
    }

    // Dynamic simulated upload images
    val defaultUploadedPhotos = remember {
        mutableStateListOf(
            PhotoItem("Road Pothole Near Gate", R.drawable.img_civic_onboarding_1),
            PhotoItem("Pothole Closeup", R.drawable.img_civic_onboarding_2)
        )
    }

    val speechRecognizerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val spokenText = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
                if (!spokenText.isNullOrBlank()) {
                    issueDescription = spokenText
                }
            }
        }
    )

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview(),
        onResult = { bitmap ->
            if (bitmap != null) {
                defaultUploadedPhotos.add(
                    PhotoItem(
                        name = "Live Capture ${defaultUploadedPhotos.size + 1}",
                        isPreset = false,
                        bitmap = bitmap
                    )
                )
            } else {
                // If user cancels or if in head-less emulator, provide a simulated captured photo
                val simulatedBitmap = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).apply {
                    val canvas = android.graphics.Canvas(this)
                    canvas.drawARGB(255, 13, 148, 136) // Civic Teal
                    val paint = android.graphics.Paint().apply {
                        color = android.graphics.Color.WHITE
                        textSize = 20f
                        isAntiAlias = true
                        isFakeBoldText = true
                    }
                    canvas.drawText("CAM CAPTURE", 25f, 110f, paint)
                }
                defaultUploadedPhotos.add(
                    PhotoItem(
                        name = "Live Capture ${defaultUploadedPhotos.size + 1} (Simulated)",
                        isPreset = false,
                        bitmap = simulatedBitmap
                    )
                )
            }
        }
    )

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { isGranted ->
            if (isGranted) {
                Toast.makeText(context, "Camera permission granted! Launching camera...", Toast.LENGTH_SHORT).show()
                try {
                    cameraLauncher.launch(null)
                } catch (e: Exception) {
                    val simulatedBitmap = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).apply {
                        val canvas = android.graphics.Canvas(this)
                        canvas.drawARGB(255, 13, 148, 136)
                        val paint = android.graphics.Paint().apply {
                            color = android.graphics.Color.WHITE
                            textSize = 20f
                            isAntiAlias = true
                            isFakeBoldText = true
                        }
                        canvas.drawText("CAM CAPTURE", 25f, 110f, paint)
                    }
                    defaultUploadedPhotos.add(
                        PhotoItem(
                            name = "Live Capture ${defaultUploadedPhotos.size + 1} (Simulated)",
                            isPreset = false,
                            bitmap = simulatedBitmap
                        )
                    )
                    Toast.makeText(context, "Failed to launch camera. Added simulated photo.", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(context, "Camera permission is required to capture photos.", Toast.LENGTH_LONG).show()
            }
        }
    )

    // Multi-step report flow state hosted in container to persist across fast tab switches
    var reportStep by remember { mutableIntStateOf(1) } // 1 = Details, 2 = Location, 3 = Upload, 4 = Review, 5 = Success
    var selectedCategory by remember { mutableStateOf("Roads") }
    var searchAddressQuery by remember { mutableStateOf("Koramangala 4th Block, Bengaluru") }
    var finalAddressSelected by remember { mutableStateOf("Koramangala 4th Block, Bengaluru, Karnataka 560034") }
    var showPhotoUploadDialog by remember { mutableStateOf(false) }
    var showChatAssistantDialog by remember { mutableStateOf(false) }
    var receiveUpdatesChecked by remember { mutableStateOf(true) }

    LaunchedEffect(viewModel.draftCategory) {
        if (viewModel.draftCategory.isNotBlank() && viewModel.draftCategory != "Other" && viewModel.draftCategory != "Others") {
            val mappedCategory = when (viewModel.draftCategory) {
                "Pothole" -> "Roads"
                "Water Leak" -> "Water"
                "Damaged Light" -> "Streetlights"
                "Waste Management" -> "Waste"
                "Public Infra" -> "Public Facility"
                else -> viewModel.draftCategory
            }
            selectedCategory = mappedCategory
        }
    }

    // Search query on the Map screen
    var mapSearchQuery by remember { mutableStateOf("") }

    // Dialog sheets for profile sub-features
    var showMyReportsDialog by remember { mutableStateOf(false) }
    var showBadgesDialog by remember { mutableStateOf(false) }
    var showLeaderboardDialog by remember { mutableStateOf(false) }
    var showSubmitConfirmationDialog by remember { mutableStateOf(false) }
    var activitySubTab by remember { mutableIntStateOf(0) } // 0 = Timelines, 1 = Impact Dashboard

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .testTag("main_bottom_nav_bar")
            ) {
                // Tab 0: Home
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = {
                        SoundPlayer.playClickSound()
                        selectedTab = 0
                    },
                    icon = { Icon(if (selectedTab == 0) Icons.Filled.Home else Icons.Outlined.Home, contentDescription = "Home") },
                    label = { Text(localize("home", selectedLanguage), style = MaterialTheme.typography.labelSmall) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CivicGreenPrimary,
                        selectedTextColor = CivicGreenPrimary,
                        indicatorColor = CivicGreenPrimary.copy(alpha = 0.15f)
                    ),
                    modifier = Modifier.testTag("nav_home_tab")
                )

                // Tab 1: Map
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = {
                        SoundPlayer.playClickSound()
                        selectedTab = 1
                    },
                    icon = { Icon(if (selectedTab == 1) Icons.Filled.Map else Icons.Outlined.Map, contentDescription = "Map") },
                    label = { Text(localize("map", selectedLanguage), style = MaterialTheme.typography.labelSmall) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CivicGreenPrimary,
                        selectedTextColor = CivicGreenPrimary,
                        indicatorColor = CivicGreenPrimary.copy(alpha = 0.15f)
                    ),
                    modifier = Modifier.testTag("nav_map_tab")
                )

                // Tab 2: Report (+) FAB style
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = {
                        SoundPlayer.playClickSound()
                        selectedTab = 2
                    },
                    icon = {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(CivicGreenPrimary)
                                .testTag("nav_report_fab"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Report", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    },
                    label = { Text(localize("report", selectedLanguage), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = CivicGreenPrimary) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.White,
                        selectedTextColor = CivicGreenPrimary,
                        indicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.testTag("nav_report_tab")
                )

                // Tab 3: Activity
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = {
                        SoundPlayer.playClickSound()
                        selectedTab = 3
                    },
                    icon = { Icon(if (selectedTab == 3) Icons.Filled.Notifications else Icons.Outlined.Notifications, contentDescription = "Activity") },
                    label = { Text(localize("activity", selectedLanguage), style = MaterialTheme.typography.labelSmall) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CivicGreenPrimary,
                        selectedTextColor = CivicGreenPrimary,
                        indicatorColor = CivicGreenPrimary.copy(alpha = 0.15f)
                    ),
                    modifier = Modifier.testTag("nav_activity_tab")
                )

                // Tab 4: Profile
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = {
                        SoundPlayer.playClickSound()
                        selectedTab = 4
                    },
                    icon = { Icon(if (selectedTab == 4) Icons.Filled.Person else Icons.Outlined.Person, contentDescription = "Profile") },
                    label = { Text(localize("profile", selectedLanguage), style = MaterialTheme.typography.labelSmall) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CivicGreenPrimary,
                        selectedTextColor = CivicGreenPrimary,
                        indicatorColor = CivicGreenPrimary.copy(alpha = 0.15f)
                    ),
                    modifier = Modifier.testTag("nav_profile_tab")
                )
            }
        },
        floatingActionButton = {
            if (selectedTab != 2) {
                FloatingActionButton(
                    onClick = {
                        SoundPlayer.playClickSound()
                        showChatAssistantDialog = true
                    },
                    containerColor = CivicGreenPrimary,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("gemini_chat_fab")
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "Ask Gemini City Assistant",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        },
        contentWindowInsets = WindowInsets.safeDrawing,
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    if (targetState > initialState) {
                        (slideInHorizontally { width -> width / 4 } + fadeIn()).togetherWith(
                            slideOutHorizontally { width -> -width / 4 } + fadeOut()
                        )
                    } else {
                        (slideInHorizontally { width -> -width / 4 } + fadeIn()).togetherWith(
                            slideOutHorizontally { width -> width / 4 } + fadeOut()
                        )
                    }.using(SizeTransform(clip = false))
                },
                label = "TabTransition"
            ) { targetTab ->
                when (targetTab) {
                0 -> {
                    // --- TAB 0: HOME SCREEN ---
                    val filteredIssues = remember(issues, homeSearchQuery) {
                        if (homeSearchQuery.isBlank()) {
                            issues
                        } else {
                            issues.filter {
                                it.title.contains(homeSearchQuery, ignoreCase = true) ||
                                it.description.contains(homeSearchQuery, ignoreCase = true) ||
                                it.category.contains(homeSearchQuery, ignoreCase = true) ||
                                it.address.contains(homeSearchQuery, ignoreCase = true)
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("home_screen_content"),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        // Header with greeting & profile card
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "Hello, ${profile?.name?.substringBefore(" ") ?: "Vansh"} 👋",
                                            style = MaterialTheme.typography.titleLarge.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 22.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                    Text(
                                        text = "Let's make our city better",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                val unreadCount = notifications.count { !it.isRead }
                                Box {
                                    IconButton(
                                        onClick = {
                                            SoundPlayer.playClickSound()
                                            showNotificationsDialog = true
                                        },
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surface)
                                            .testTag("notification_bell_button")
                                    ) {
                                        Icon(Icons.Outlined.Notifications, contentDescription = "Notifications", tint = CivicGreenPrimary)
                                    }
                                    if (unreadCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(2.dp)
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(CivicAlertRed),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "$unreadCount",
                                                color = Color.White,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Top Search Bar with Mic Voice Button
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = homeSearchQuery,
                                    onValueChange = { homeSearchQuery = it },
                                    placeholder = { Text("Search issues, places, categories...") },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = CivicGreenPrimary) },
                                    trailingIcon = {
                                        if (homeSearchQuery.isNotEmpty()) {
                                            IconButton(onClick = { homeSearchQuery = "" }) {
                                                Icon(Icons.Default.Close, contentDescription = "Clear", tint = MaterialTheme.colorScheme.outline)
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                        focusedBorderColor = CivicGreenPrimary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp)
                                        .testTag("home_search_input")
                                )

                                IconButton(
                                    onClick = {
                                        SoundPlayer.playClickSound()
                                        try {
                                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Search issues or categories...")
                                            }
                                            homeSpeechLauncher.launch(intent)
                                        } catch (e: Exception) {
                                            homeSearchQuery = "Pothole"
                                            SoundPlayer.playVerifySound()
                                        }
                                    },
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(CivicGreenPrimary)
                                        .testTag("home_voice_search_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Mic,
                                        contentDescription = "Voice Search",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }

                        // Auto-Sliding Hero Carousel with 3 dynamic visual themes
                        item {
                            AutoSlidingCarousel(
                                onReportClick = {
                                    reportStep = 1
                                    selectedTab = 2
                                },
                                onExploreMapClick = {
                                    selectedTab = 1
                                },
                                onViewInsightsClick = {
                                    activitySubTab = 1
                                    selectedTab = 3
                                }
                            )
                        }

                        // Categories Grid Header
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Categories",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "View all",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = CivicGreenPrimary,
                                    modifier = Modifier.clickable { /* Future expansion */ }
                                )
                            }
                        }

                        // Categories Horizontal Row
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val homeCategories = listOf(
                                    CategoryItemData("Roads", Icons.Default.Warning, CivicGreenPrimary),
                                    CategoryItemData("Water", Icons.Default.Opacity, Color(0xFF3B82F6)),
                                    CategoryItemData("Waste", Icons.Default.DeleteOutline, Color(0xFFEF4444)),
                                    CategoryItemData("Lights", Icons.Default.LightMode, Color(0xFFF59E0B)),
                                    CategoryItemData("Others", Icons.Default.MoreHoriz, Color(0xFF8B5CF6))
                                )
                                homeCategories.forEach { category ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                selectedCategory = category.name
                                                reportStep = 1
                                                selectedTab = 2
                                            }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(category.color.copy(alpha = 0.12f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = category.icon,
                                                contentDescription = category.name,
                                                tint = category.color,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = category.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                }
                            }
                        }

                        // Recent Reports Header
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Recent Reports",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "View all",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = CivicGreenPrimary,
                                    modifier = Modifier.clickable { showMyReportsDialog = true }
                                )
                            }
                        }

                        // Filtered vertical list of recent reports
                        if (filteredIssues.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No reports found matching \"$homeSearchQuery\".",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.outline
                                    )
                                }
                            }
                        } else {
                            items(filteredIssues.take(6)) { issue ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onIssueSelected(issue) }
                                        .shadow(1.dp, RoundedCornerShape(12.dp)),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Dynamic preset thumbnail matching category
                                        val thumbnailRes = when (issue.category) {
                                            "Roads" -> R.drawable.img_civic_onboarding_1
                                            "Water" -> R.drawable.img_civic_onboarding_2
                                            "Waste" -> R.drawable.img_civic_onboarding_3
                                            else -> R.drawable.img_civic_onboarding_4
                                        }

                                        Image(
                                            painter = painterResource(id = thumbnailRes),
                                            contentDescription = issue.category,
                                            modifier = Modifier
                                                .size(72.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                            contentScale = ContentScale.Crop
                                        )

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = issue.category,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = CivicGreenPrimary
                                                )

                                                // Status bubble
                                                val statusColor = when (issue.status) {
                                                    "Resolved" -> CivicSuccessGreen
                                                    "In Progress" -> CivicWarningYellow
                                                    else -> CivicGreenPrimary
                                                }
                                                Card(
                                                    colors = CardDefaults.cardColors(containerColor = statusColor.copy(alpha = 0.1f)),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = issue.status,
                                                        color = statusColor,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = issue.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = issue.address,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Interactive Poll of the Day Section
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .shadow(2.dp, RoundedCornerShape(16.dp))
                                    .testTag("poll_of_the_day_card"),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(CivicGreenPrimary.copy(alpha = 0.12f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Campaign,
                                                    contentDescription = null,
                                                    tint = CivicGreenPrimary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Column {
                                                Text(
                                                    text = "Poll of the Day",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${roadsVotes + garbageVotes + waterVotes + lightsVotes} citizens voted",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.outline
                                                )
                                            }
                                        }

                                        if (hasVoted) {
                                            Card(
                                                colors = CardDefaults.cardColors(containerColor = CivicSuccessGreen.copy(alpha = 0.15f)),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "Voted",
                                                    color = CivicSuccessGreen,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = "Which issue needs most attention in your neighborhood today?",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )

                                    val totalVotes = (roadsVotes + garbageVotes + waterVotes + lightsVotes).toFloat()
                                    val pollOptions = listOf(
                                        Triple("Roads & Potholes", roadsVotes, 0),
                                        Triple("Garbage Management", garbageVotes, 1),
                                        Triple("Water Leakage", waterVotes, 2),
                                        Triple("Streetlights Out", lightsVotes, 3)
                                    )

                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        pollOptions.forEach { (optionText, voteCount, index) ->
                                            val pct = if (totalVotes > 0) (voteCount / totalVotes) else 0f
                                            val isSelected = selectedPollOption == index

                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(
                                                        if (isSelected) CivicGreenPrimary.copy(alpha = 0.08f)
                                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                                    )
                                                    .clickable {
                                                        if (!hasVoted) {
                                                            selectedPollOption = index
                                                            hasVoted = true
                                                            SoundPlayer.playSuccessSound()
                                                            if (index == 0) roadsVotes++
                                                            if (index == 1) garbageVotes++
                                                            if (index == 2) waterVotes++
                                                            if (index == 3) lightsVotes++
                                                        }
                                                    }
                                                    .padding(horizontal = 12.dp),
                                                contentAlignment = Alignment.CenterStart
                                            ) {
                                                // Background fill percentage bar if voted
                                                if (hasVoted) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxHeight()
                                                            .fillMaxWidth(pct)
                                                            .background(
                                                                if (isSelected) CivicGreenPrimary.copy(alpha = 0.25f)
                                                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                                            )
                                                    )
                                                }

                                                Row(
                                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        RadioButton(
                                                            selected = isSelected,
                                                            onClick = null,
                                                            colors = RadioButtonDefaults.colors(
                                                                selectedColor = CivicGreenPrimary,
                                                                unselectedColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                                            )
                                                        )
                                                        Text(
                                                            text = optionText,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }

                                                    if (hasVoted) {
                                                        Text(
                                                            text = String.format(Locale.US, "%.0f%% (%d)", pct * 100, voteCount),
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = if (isSelected) CivicGreenPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (!hasVoted) {
                                        Button(
                                            onClick = {
                                                selectedPollOption = 0
                                                hasVoted = true
                                                roadsVotes++
                                                SoundPlayer.playSuccessSound()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = CivicGreenPrimary),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth().height(44.dp)
                                        ) {
                                            Text("Submit Vote", fontWeight = FontWeight.Bold, color = Color.White)
                                        }
                                    } else {
                                        Text(
                                            text = "Thank you for casting your vote! This poll aggregates local civic priorities.",
                                            style = MaterialTheme.typography.bodySmall,
                                            textAlign = TextAlign.Center,
                                            color = CivicGreenPrimary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // --- NEW: INTERACTIVE SPIN WHEEL CHALLENGE ---
                        item {
                            Spacer(modifier = Modifier.height(16.dp))
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .shadow(2.dp, RoundedCornerShape(16.dp))
                                    .testTag("civic_spin_wheel_card"),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp)
                                ) {
                                    // Header row
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Adjust,
                                                contentDescription = "Spin Wheel Icon",
                                                tint = CivicGreenPrimary,
                                                modifier = Modifier.size(24.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Civic Spin Challenge 🎯",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = CivicGreenPrimary.copy(alpha = 0.15f)),
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = "Daily Spin",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = CivicGreenPrimary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Spin the wheel to get a random daily community task! Perform it to earn Civic Points and boost your level.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Spacer(modifier = Modifier.height(20.dp))

                                    val spinTasks = listOf(
                                        com.example.ui.screens.SpinWheelTask("Verify Report", "Go to the map, find a report and validate it.", 30, Icons.Default.FactCheck),
                                        com.example.ui.screens.SpinWheelTask("Litter Patrol", "Spend 5 mins picking up trash in your area.", 40, Icons.Default.DeleteOutline),
                                        com.example.ui.screens.SpinWheelTask("Water Check", "Inspect local water hydrants/taps and report leaks.", 20, Icons.Default.WaterDrop),
                                        com.example.ui.screens.SpinWheelTask("Help Neighbor", "Help an elderly neighbor with their groceries or tasks.", 35, Icons.Default.FavoriteBorder),
                                        com.example.ui.screens.SpinWheelTask("File Report", "Report a pothole or broken streetlight with a photo.", 50, Icons.Default.AddLocation),
                                        com.example.ui.screens.SpinWheelTask("Waste Sort", "Separate wet compostables and dry recyclables at home.", 30, Icons.Default.Autorenew),
                                        com.example.ui.screens.SpinWheelTask("Clean Sign", "Wipe down a dusty street sign or report standard damages.", 25, Icons.Default.CleaningServices),
                                        com.example.ui.screens.SpinWheelTask("Green Commute", "Take the bus, cycle, or walk for your local travel today.", 35, Icons.Default.DirectionsBus)
                                    )

                                    val sectorColors = listOf(
                                        Color(0xFF0D9488), // Teal
                                        Color(0xFF0EA5E9), // Sky Blue
                                        Color(0xFFF59E0B), // Amber
                                        Color(0xFFEF4444), // Red
                                        Color(0xFF8B5CF6), // Purple
                                        Color(0xFF10B981), // Emerald
                                        Color(0xFFEC4899), // Pink
                                        Color(0xFF6366F1)  // Indigo
                                    )

                                    val scope = rememberCoroutineScope()
                                    val rotationAnim = remember { androidx.compose.animation.core.Animatable(wheelRotationAngle) }

                                    // Interactive Spin Wheel Canvas Container
                                    Box(
                                        modifier = Modifier
                                            .size(240.dp)
                                            .align(Alignment.CenterHorizontally),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Canvas(
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            val w = size.width
                                            val h = size.height
                                            val r = w / 2f
                                            val cX = w / 2f
                                            val cY = h / 2f

                                            // Draw 8 sectors
                                            for (i in 0..7) {
                                                val startAngle = i * 45f + rotationAnim.value
                                                drawArc(
                                                    color = sectorColors[i],
                                                    startAngle = startAngle,
                                                    sweepAngle = 45f,
                                                    useCenter = true
                                                )

                                                // Rotate Canvas native context to draw labels neatly
                                                val midAngle = startAngle + 22.5f
                                                
                                                val taskName = spinTasks[i].title
                                                val shortName = if (taskName.length > 10) taskName.substring(0, 8) + ".." else taskName
                                                
                                                rotate(degrees = midAngle, pivot = Offset(cX, cY)) {
                                                    drawContext.canvas.nativeCanvas.drawText(
                                                        shortName,
                                                        cX + r * 0.35f,
                                                        cY + 4f,
                                                        android.graphics.Paint().apply {
                                                            color = android.graphics.Color.WHITE
                                                            textSize = 10.sp.toPx()
                                                            textAlign = android.graphics.Paint.Align.LEFT
                                                            isFakeBoldText = true
                                                            isAntiAlias = true
                                                        }
                                                    )
                                                }
                                            }

                                            // Draw outer wheel rim border
                                            drawCircle(
                                                color = Color.White,
                                                radius = r,
                                                style = Stroke(width = 4.dp.toPx())
                                            )
                                            drawCircle(
                                                color = Color.Black.copy(alpha = 0.2f),
                                                radius = r + 2.dp.toPx(),
                                                style = Stroke(width = 1.dp.toPx())
                                            )

                                            // Draw shiny center hub
                                            drawCircle(
                                                color = Color.White,
                                                radius = 28.dp.toPx()
                                            )
                                            drawCircle(
                                                color = CivicGreenPrimary,
                                                radius = 24.dp.toPx()
                                            )
                                        }

                                        // Central interactive SPIN button
                                        IconButton(
                                            onClick = {
                                                if (!isSpinning) {
                                                    isSpinning = true
                                                    taskCompleted = false
                                                    showTaskResult = false
                                                    val wonIdx = (0..7).random()
                                                    selectedTaskIndex = wonIdx
                                                    SoundPlayer.playClickSound()

                                                    scope.launch {
                                                        val targetValue = rotationAnim.value + (360f * 5) + (270f - (wonIdx * 45f + 22.5f))
                                                        rotationAnim.animateTo(
                                                            targetValue = targetValue,
                                                            animationSpec = tween(
                                                                durationMillis = 3500,
                                                                easing = CubicBezierEasing(0.1f, 0.8f, 0.2f, 1.0f)
                                                            )
                                                        )
                                                        wheelRotationAngle = rotationAnim.value
                                                        isSpinning = false
                                                        showTaskResult = true
                                                        SoundPlayer.playSuccessSound()
                                                    }
                                                }
                                            },
                                            modifier = Modifier
                                                .size(54.dp)
                                                .shadow(4.dp, CircleShape)
                                                .background(Color.White, CircleShape)
                                        ) {
                                            Text(
                                                text = "SPIN",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = CivicGreenPrimary
                                            )
                                        }

                                        // Needle pointer at the top pointing down
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopCenter)
                                                .offset(y = (-14).dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ArrowDropDown,
                                                contentDescription = "Wheel Pointer",
                                                tint = CivicCoralAccent,
                                                modifier = Modifier.size(44.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(20.dp))

                                    // Display task selection popup inside card
                                    if (showTaskResult && selectedTaskIndex >= 0) {
                                        val task = spinTasks[selectedTaskIndex]
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)),
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(14.dp)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(
                                                            imageVector = task.icon,
                                                            contentDescription = null,
                                                            tint = CivicGreenPrimary,
                                                            modifier = Modifier.size(24.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(10.dp))
                                                        Text(
                                                            text = task.title,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                                        )
                                                    }
                                                    Card(
                                                        colors = CardDefaults.cardColors(containerColor = CivicCoralAccent),
                                                        shape = RoundedCornerShape(4.dp)
                                                    ) {
                                                        Text(
                                                            text = "+${task.points} XP",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color.White,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }

                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = task.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )

                                                Spacer(modifier = Modifier.height(14.dp))

                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    OutlinedButton(
                                                        onClick = {
                                                            if (!isSpinning) {
                                                                showTaskResult = false
                                                                selectedTaskIndex = -1
                                                            }
                                                        },
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Text("Dismiss")
                                                    }

                                                    Button(
                                                        onClick = {
                                                            viewModel.awardPointsForSpinWheelTask(task.points, task.title)
                                                            taskCompleted = true
                                                            showTaskResult = false
                                                            SoundPlayer.playSuccessSound()
                                                        },
                                                        colors = ButtonDefaults.buttonColors(containerColor = CivicGreenPrimary),
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.weight(1.5f)
                                                    ) {
                                                        Text("Perform Task", fontWeight = FontWeight.Bold, color = Color.White)
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (taskCompleted && selectedTaskIndex >= 0) {
                                        val task = spinTasks[selectedTaskIndex]
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = CivicSuccessGreen.copy(alpha = 0.12f)),
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, CivicSuccessGreen.copy(alpha = 0.3f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(14.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = "Success",
                                                    tint = CivicSuccessGreen,
                                                    modifier = Modifier.size(32.dp)
                                                )
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column {
                                                    Text(
                                                        text = "Mission Completed! 🎉",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = CivicSuccessGreen
                                                    )
                                                    Text(
                                                        text = "Awarded +${task.points} Civic XP to your profile. Thank you for making Indiranagar proud!",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // --- TAB 1: MAP SCREEN ---
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("map_screen_content")
                    ) {
                        // Top Search Bar Overlay
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = mapSearchQuery,
                                onValueChange = { mapSearchQuery = it },
                                placeholder = { Text("Search location or issue...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = CivicGreenPrimary) },
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp)
                            )
                        }

                        // Local Map display
                        Box(modifier = Modifier.weight(1f)) {
                            LocalRadarMap(
                                issues = if (mapSearchQuery.isEmpty()) issues else issues.filter {
                                    it.title.contains(mapSearchQuery, ignoreCase = true) ||
                                    it.category.contains(mapSearchQuery, ignoreCase = true)
                                },
                                userLatitude = userLat,
                                userLongitude = userLng,
                                onIssueSelected = { issue ->
                                    viewModel.selectIssue(issue.id)
                                    onIssueSelected(issue)
                                }
                            )

                            // Floating Geolocation Telemetry overlay
                            Card(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(16.dp)
                                    .width(220.dp)
                                    .shadow(6.dp, RoundedCornerShape(12.dp)),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(
                                                imageVector = if (isGeolocationActive) Icons.Default.GpsFixed else Icons.Default.GpsNotFixed,
                                                contentDescription = null,
                                                tint = if (isGeolocationActive) CivicGreenPrimary else MaterialTheme.colorScheme.outline,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = if (isGeolocationActive) "Live GPS" else "Static GPS",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isGeolocationActive) CivicGreenPrimary else MaterialTheme.colorScheme.onSurface
                                            )
                                        }

                                        Switch(
                                            checked = isGeolocationActive,
                                            onCheckedChange = { active ->
                                                SoundPlayer.playClickSound()
                                                isGeolocationActive = active
                                                if (active) {
                                                    // Simulate getting slightly offset current user location
                                                    userLat = 37.7749 + (Math.random() - 0.5) * 0.003
                                                    userLng = -122.4194 + (Math.random() - 0.5) * 0.003
                                                } else {
                                                    userLat = 37.7749
                                                    userLng = -122.4194
                                                }
                                            },
                                            modifier = Modifier.graphicsLayer(scaleX = 0.7f, scaleY = 0.7f)
                                        )
                                    }

                                    Divider(color = MaterialTheme.colorScheme.outlineVariant)

                                    Column {
                                        Text(
                                            text = "Accuracy: ${if (isGeolocationActive) "±3.8 meters" else "±15 meters"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = String.format("Lat: %.5f", userLat),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = String.format("Lng: %.5f", userLng),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    if (isGeolocationActive) {
                                        Button(
                                            onClick = {
                                                SoundPlayer.playClickSound()
                                                // Center map with slight offset perturbation
                                                userLat = 37.7749 + (Math.random() - 0.5) * 0.004
                                                userLng = -122.4194 + (Math.random() - 0.5) * 0.004
                                            },
                                            modifier = Modifier.fillMaxWidth().height(32.dp),
                                            contentPadding = PaddingValues(0.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = CivicGreenPrimary)
                                        ) {
                                            Text("Recalibrate Location", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // --- TAB 2: MULTI-STEP REPORT WIZARD ---
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                            .testTag("create_report_wizard"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (reportStep <= 4) {
                            // Steps Header (1 Details -> 2 Location -> 3 Upload -> 4 Review)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(4) { idx ->
                                    val stepNum = idx + 1
                                    val isCurrent = reportStep == stepNum
                                    val isDone = reportStep > stepNum
                                    val label = when (stepNum) {
                                        1 -> "Details"
                                        2 -> "Location"
                                        3 -> "Upload"
                                        else -> "Review"
                                    }

                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isCurrent) CivicGreenPrimary
                                                    else if (isDone) CivicGreenPrimary.copy(alpha = 0.2f)
                                                    else MaterialTheme.colorScheme.outlineVariant
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isDone) {
                                                Icon(Icons.Default.Check, contentDescription = null, tint = CivicGreenPrimary, modifier = Modifier.size(16.dp))
                                            } else {
                                                Text(
                                                    text = "$stepNum",
                                                    color = if (isCurrent) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isCurrent) CivicGreenPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }

                                    if (idx < 3) {
                                        Divider(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(horizontal = 4.dp),
                                            color = if (reportStep > stepNum) CivicGreenPrimary else MaterialTheme.colorScheme.outlineVariant
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        // Stepper body panels
                        Box(modifier = Modifier.weight(1f)) {
                            when (reportStep) {
                                1 -> {
                                    // Step 1: Details
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .verticalScroll(rememberScrollState()),
                                            verticalArrangement = Arrangement.spacedBy(16.dp)
                                        ) {
                                            Text(
                                                text = localize("select_category", selectedLanguage),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )

                                            val wizardCategories = listOf(
                                                CategoryItemData("Roads", Icons.Default.Warning, CivicGreenPrimary),
                                                CategoryItemData("Water", Icons.Default.Opacity, Color(0xFF3B82F6)),
                                                CategoryItemData("Waste", Icons.Default.DeleteOutline, Color(0xFFEF4444)),
                                                CategoryItemData("Streetlights", Icons.Default.LightMode, Color(0xFFF59E0B)),
                                                CategoryItemData("Public Facility", Icons.Default.HomeWork, Color(0xFF10B981)),
                                                CategoryItemData("Others", Icons.Default.MoreHoriz, Color(0xFF8B5CF6))
                                            )

                                            LazyVerticalGrid(
                                                columns = GridCells.Fixed(3),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.height(140.dp)
                                            ) {
                                                items(wizardCategories) { cat ->
                                                    val isSel = selectedCategory == cat.name
                                                    Card(
                                                        onClick = { selectedCategory = cat.name },
                                                        shape = RoundedCornerShape(12.dp),
                                                        colors = CardDefaults.cardColors(
                                                            containerColor = if (isSel) cat.color.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface
                                                        ),
                                                        modifier = Modifier.height(60.dp),
                                                        border = if (isSel) androidx.compose.foundation.BorderStroke(1.5.dp, cat.color) else null
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.fillMaxSize(),
                                                            horizontalAlignment = Alignment.CenterHorizontally,
                                                            verticalArrangement = Arrangement.Center
                                                        ) {
                                                            Icon(cat.icon, contentDescription = cat.name, tint = if (isSel) cat.color else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                                            Text(localize(cat.name, selectedLanguage), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        }
                                                    }
                                                }
                                            }

                                            // Camera button just above "Describe the issue"
                                            Card(
                                                onClick = {
                                                    SoundPlayer.playClickSound()
                                                    if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                                        try {
                                                            cameraLauncher.launch(null)
                                                        } catch (e: Exception) {
                                                            // Fallback simulation
                                                            val simulatedBitmap = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).apply {
                                                                val canvas = android.graphics.Canvas(this)
                                                                canvas.drawARGB(255, 13, 148, 136)
                                                                val paint = android.graphics.Paint().apply {
                                                                    color = android.graphics.Color.WHITE
                                                                    textSize = 20f
                                                                    isAntiAlias = true
                                                                    isFakeBoldText = true
                                                                }
                                                                canvas.drawText("CAM CAPTURE", 25f, 110f, paint)
                                                            }
                                                            defaultUploadedPhotos.add(
                                                                PhotoItem(
                                                                    name = "Live Capture ${defaultUploadedPhotos.size + 1} (Simulated)",
                                                                    isPreset = false,
                                                                    bitmap = simulatedBitmap
                                                                )
                                                            )
                                                            Toast.makeText(context, "Simulated Camera Capture Successful!", Toast.LENGTH_SHORT).show()
                                                        }
                                                    } else {
                                                        cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
                                                    }
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("report_camera_button"),
                                                shape = RoundedCornerShape(12.dp),
                                                colors = CardDefaults.cardColors(
                                                    containerColor = CivicGreenPrimary.copy(alpha = 0.08f)
                                                ),
                                                border = androidx.compose.foundation.BorderStroke(1.dp, CivicGreenPrimary.copy(alpha = 0.3f))
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.PhotoCamera,
                                                        contentDescription = "Capture Photo",
                                                        tint = CivicGreenPrimary,
                                                        modifier = Modifier.size(24.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Column {
                                                        Text(
                                                            text = localize("capture_live_photo", selectedLanguage),
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = CivicGreenPrimary
                                                        )
                                                        if (defaultUploadedPhotos.isNotEmpty()) {
                                                            Text(
                                                                text = "${defaultUploadedPhotos.size} photo(s) attached",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        } else {
                                                            Text(
                                                                text = localize("use_device_camera", selectedLanguage),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.outline
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            // Show captured images right here on Step 1 as requested!
                                            if (defaultUploadedPhotos.isNotEmpty()) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .horizontalScroll(rememberScrollState()),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    defaultUploadedPhotos.forEachIndexed { idx, photo ->
                                                        Box(
                                                            modifier = Modifier
                                                                .size(72.dp)
                                                                .clip(RoundedCornerShape(8.dp))
                                                        ) {
                                                            if (photo.bitmap != null) {
                                                                Image(
                                                                    bitmap = photo.bitmap.asImageBitmap(),
                                                                    contentDescription = null,
                                                                    contentScale = ContentScale.Crop,
                                                                    modifier = Modifier.fillMaxSize()
                                                                )
                                                            } else {
                                                                Image(
                                                                    painter = painterResource(id = photo.resId),
                                                                    contentDescription = null,
                                                                    contentScale = ContentScale.Crop,
                                                                    modifier = Modifier.fillMaxSize()
                                                                )
                                                            }

                                                            // Delete badge
                                                            IconButton(
                                                                onClick = { defaultUploadedPhotos.removeAt(idx) },
                                                                modifier = Modifier
                                                                    .size(20.dp)
                                                                    .align(Alignment.TopEnd)
                                                                    .padding(2.dp)
                                                                    .clip(CircleShape)
                                                                    .background(Color.Black.copy(alpha = 0.5f))
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Default.Close,
                                                                    contentDescription = "Remove",
                                                                    tint = Color.White,
                                                                    modifier = Modifier.size(10.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(4.dp))

                                            Text(
                                                text = localize("describe_issue", selectedLanguage),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )

                                            OutlinedTextField(
                                                value = issueDescription,
                                                onValueChange = { issueDescription = it },
                                                placeholder = { Text(localize("describe_placeholder", selectedLanguage)) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(180.dp)
                                                    .testTag("issue_description_input"),
                                                shape = RoundedCornerShape(12.dp),
                                                trailingIcon = {
                                                    IconButton(
                                                        onClick = {
                                                            SoundPlayer.playClickSound()
                                                            try {
                                                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Describe the community issue...")
                                                                }
                                                                speechRecognizerLauncher.launch(intent)
                                                            } catch (e: Exception) {
                                                                issueDescription = "Clogged storm drain has caused severe water logging and stagnant water accumulation across the entire street corner."
                                                            }
                                                        },
                                                        modifier = Modifier.testTag("voice_to_text_button")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Mic,
                                                            contentDescription = "Voice Input",
                                                            tint = CivicGreenPrimary
                                                        )
                                                    }
                                                }
                                            )

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Default.Info, contentDescription = null, tint = CivicGreenPrimary, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(localize("gemini_explain_auto", selectedLanguage), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                                                }

                                                TextButton(
                                                    onClick = {
                                                        if (issueDescription.isNotBlank() && !viewModel.isAIAnalyzingDraft) {
                                                            viewModel.draftDescription = issueDescription
                                                            viewModel.autoFillDraftWithAI()
                                                        }
                                                    },
                                                    enabled = !viewModel.isAIAnalyzingDraft,
                                                    modifier = Modifier.testTag("ai_assist_button")
                                                ) {
                                                    if (viewModel.isAIAnalyzingDraft) {
                                                        CircularProgressIndicator(
                                                            modifier = Modifier.size(16.dp),
                                                            color = CivicGreenPrimary,
                                                            strokeWidth = 2.dp
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(localize("ai_thinking", selectedLanguage), color = CivicGreenPrimary, fontWeight = FontWeight.Bold)
                                                    } else {
                                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = CivicGreenPrimary, modifier = Modifier.size(16.dp))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(localize("ai_autofill", selectedLanguage), color = CivicGreenPrimary, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(16.dp))

                                        Button(
                                            onClick = { reportStep = 2 },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(50.dp)
                                                .testTag("wizard_step_1_next"),
                                            colors = ButtonDefaults.buttonColors(containerColor = CivicGreenPrimary),
                                            shape = RoundedCornerShape(25.dp),
                                            enabled = issueDescription.isNotBlank()
                                        ) {
                                            Text(localize("next", selectedLanguage), fontWeight = FontWeight.Bold, color = Color.White)
                                        }
                                    }
                                }

                                2 -> {
                                    // Step 2: Location Selector
                                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                        Text(
                                            text = "Search Location",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )

                                        OutlinedTextField(
                                            value = searchAddressQuery,
                                            onValueChange = { searchAddressQuery = it },
                                            placeholder = { Text("Koramangala 4th Block, Bengaluru") },
                                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("location_search_input"),
                                            shape = RoundedCornerShape(12.dp)
                                        )

                                        // Mock Map view with selected pin
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(260.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                        ) {
                                            // Mock drawing map canvas
                                            LocalRadarMap(
                                                issues = emptyList(),
                                                onIssueSelected = {}
                                            )

                                            // Central pinpoint graphic
                                            Icon(
                                                imageVector = Icons.Default.LocationOn,
                                                contentDescription = "Selected Pin",
                                                tint = CivicCoralAccent,
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .align(Alignment.Center)
                                            )
                                        }

                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Default.LocationOn, contentDescription = null, tint = CivicGreenPrimary)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column {
                                                    Text("Selected Location", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                                                    Text(
                                                        text = if (searchAddressQuery.isBlank()) finalAddressSelected else searchAddressQuery,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.weight(1f))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { reportStep = 1 },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(50.dp),
                                                shape = RoundedCornerShape(25.dp)
                                            ) {
                                                Text("Back")
                                            }

                                            Button(
                                                onClick = {
                                                    finalAddressSelected = if (searchAddressQuery.isNotBlank()) searchAddressQuery else finalAddressSelected
                                                    reportStep = 3
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(50.dp)
                                                    .testTag("wizard_step_2_next"),
                                                colors = ButtonDefaults.buttonColors(containerColor = CivicGreenPrimary),
                                                shape = RoundedCornerShape(25.dp)
                                            ) {
                                                Text("Confirm Location", fontWeight = FontWeight.Bold, color = Color.White)
                                            }
                                        }
                                    }
                                }

                                3 -> {
                                    // Step 3: Upload Photos (With explicit Upload Button + preset picker)
                                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                        Text(
                                            text = "Add Photos / Videos",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )

                                        Text(
                                            text = "Uploading high-quality photos helps local officers confirm and resolve faster.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.outline
                                        )

                                        // Horizontal dynamic grid of uploaded images
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            defaultUploadedPhotos.forEachIndexed { idx, photo ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(90.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                ) {
                                                    if (photo.bitmap != null) {
                                                        Image(
                                                            bitmap = photo.bitmap.asImageBitmap(),
                                                            contentDescription = null,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier.fillMaxSize()
                                                        )
                                                    } else {
                                                        Image(
                                                            painter = painterResource(id = photo.resId),
                                                            contentDescription = null,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier.fillMaxSize()
                                                        )
                                                    }

                                                    // Cancel badge
                                                    IconButton(
                                                        onClick = { defaultUploadedPhotos.removeAt(idx) },
                                                        modifier = Modifier
                                                            .size(24.dp)
                                                            .align(Alignment.TopEnd)
                                                            .padding(4.dp)
                                                            .clip(CircleShape)
                                                            .background(Color.Black.copy(alpha = 0.5f))
                                                    ) {
                                                        Icon(Icons.Default.Close, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(12.dp))
                                                    }
                                                }
                                            }

                                            // Add More Box (explicit upload picker simulation)
                                            Card(
                                                onClick = { showPhotoUploadDialog = true },
                                                modifier = Modifier
                                                    .size(90.dp)
                                                    .testTag("add_photo_button"),
                                                shape = RoundedCornerShape(12.dp),
                                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                            ) {
                                                Column(
                                                    modifier = Modifier.fillMaxSize(),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    Icon(Icons.Default.AddAPhoto, contentDescription = "Add More", tint = CivicGreenPrimary)
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text("Upload", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }

                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = CardDefaults.cardColors(containerColor = CivicGreenPrimary.copy(alpha = 0.08f))
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Default.CloudUpload, contentDescription = null, tint = CivicGreenPrimary)
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column {
                                                    Text("Photos Upload Progress", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = CivicGreenPrimary)
                                                    Text("All ${defaultUploadedPhotos.size} files successfully attached", style = MaterialTheme.typography.bodySmall)
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.weight(1f))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { reportStep = 2 },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(50.dp),
                                                shape = RoundedCornerShape(25.dp)
                                            ) {
                                                Text("Back")
                                            }

                                            Button(
                                                onClick = { reportStep = 4 },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(50.dp)
                                                    .testTag("wizard_step_3_next"),
                                                colors = ButtonDefaults.buttonColors(containerColor = CivicGreenPrimary),
                                                shape = RoundedCornerShape(25.dp)
                                            ) {
                                                Text("Next", fontWeight = FontWeight.Bold, color = Color.White)
                                            }
                                        }
                                    }
                                }

                                4 -> {
                                    // Step 4: Review & Submit
                                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                        Text(
                                            text = "Review & Submit",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )

                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                        ) {
                                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                                    Text("Category", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                                                    Text(selectedCategory, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = CivicGreenPrimary)
                                                }
                                                Divider(color = MaterialTheme.colorScheme.outlineVariant)
                                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                                    Text("Title (AI Generated)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                                                    Text(
                                                        text = if (viewModel.draftTitle.isNotBlank()) viewModel.draftTitle else "$selectedCategory Issue",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.width(180.dp)
                                                    )
                                                }
                                                Divider(color = MaterialTheme.colorScheme.outlineVariant)
                                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                                    Text("Severity (AI Generated)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                                                    Card(
                                                        colors = CardDefaults.cardColors(
                                                            containerColor = when (viewModel.draftSeverity) {
                                                                "High" -> CivicAlertRed.copy(alpha = 0.15f)
                                                                "Medium" -> CivicWarningYellow.copy(alpha = 0.15f)
                                                                else -> CivicGreenPrimary.copy(alpha = 0.15f)
                                                            }
                                                        ),
                                                        shape = RoundedCornerShape(4.dp)
                                                    ) {
                                                        Text(
                                                            text = viewModel.draftSeverity,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = when (viewModel.draftSeverity) {
                                                                "High" -> CivicAlertRed
                                                                "Medium" -> CivicWarningYellow
                                                                else -> CivicGreenPrimary
                                                            },
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                Divider(color = MaterialTheme.colorScheme.outlineVariant)
                                                Column {
                                                    Text("Description", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(issueDescription, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                                }
                                                Divider(color = MaterialTheme.colorScheme.outlineVariant)
                                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                                    Text("Location", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                                                    Text(finalAddressSelected, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(180.dp))
                                                }
                                            }
                                        }

                                        // Toggle updates switch
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text("Receive Updates", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                                Text("Get real-time notification on resolution steps", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                                            }

                                            Switch(
                                                checked = receiveUpdatesChecked,
                                                onCheckedChange = { receiveUpdatesChecked = it },
                                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = CivicGreenPrimary)
                                            )
                                        }

                                        Spacer(modifier = Modifier.weight(1f))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { reportStep = 3 },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(50.dp),
                                                shape = RoundedCornerShape(25.dp)
                                            ) {
                                                Text("Back")
                                            }

                                            Button(
                                                onClick = {
                                                    SoundPlayer.playClickSound()
                                                    showSubmitConfirmationDialog = true
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(50.dp)
                                                    .testTag("submit_report_button"),
                                                colors = ButtonDefaults.buttonColors(containerColor = CivicGreenPrimary),
                                                shape = RoundedCornerShape(25.dp)
                                            ) {
                                                Text("Submit Report", fontWeight = FontWeight.Bold, color = Color.White)
                                            }
                                        }
                                    }
                                }

                                5 -> {
                                    // Step 5: Success ("Thank you!") screen
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(100.dp)
                                                .clip(CircleShape)
                                                .background(CivicGreenPrimary.copy(alpha = 0.12f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.TaskAlt,
                                                contentDescription = "Success",
                                                tint = CivicGreenPrimary,
                                                modifier = Modifier.size(64.dp)
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(24.dp))

                                        Text(
                                            text = "Thank you!",
                                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                                            color = CivicGreenPrimary
                                        )

                                        Spacer(modifier = Modifier.height(10.dp))

                                        Text(
                                            text = "Your report has been\nsubmitted successfully.",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            textAlign = TextAlign.Center
                                        )

                                        Spacer(modifier = Modifier.height(8.dp))

                                        Text(
                                            text = "We've received your report and will keep you updated. Review timelines under Activity logs.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.outline,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 24.dp)
                                        )

                                        Spacer(modifier = Modifier.height(32.dp))

                                        Button(
                                            onClick = {
                                                showMyReportsDialog = true
                                                selectedTab = 0
                                                reportStep = 1
                                                issueDescription = ""
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth(0.8f)
                                                .height(50.dp)
                                                .testTag("view_my_reports_button"),
                                            colors = ButtonDefaults.buttonColors(containerColor = CivicGreenPrimary),
                                            shape = RoundedCornerShape(25.dp)
                                        ) {
                                            Text("View My Reports", fontWeight = FontWeight.Bold, color = Color.White)
                                        }

                                        Spacer(modifier = Modifier.height(12.dp))

                                        TextButton(
                                            onClick = {
                                                selectedTab = 0
                                                reportStep = 1
                                                issueDescription = ""
                                            },
                                            modifier = Modifier.testTag("back_to_home_button")
                                        ) {
                                            Text("Back to Home", color = CivicGreenPrimary, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    // --- TAB 3: ACTIVITY FEED ---
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("activity_screen_content"),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item {
                            Text(
                                text = localize("activity_dashboard", selectedLanguage),
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = localize("live_timelines", selectedLanguage),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }

                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = activitySubTab == 0,
                                    onClick = {
                                        SoundPlayer.playClickSound()
                                        activitySubTab = 0
                                    },
                                    label = { Text(localize("timeline_feed", selectedLanguage)) },
                                    leadingIcon = { Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                )
                                FilterChip(
                                    selected = activitySubTab == 1,
                                    onClick = {
                                        SoundPlayer.playClickSound()
                                        activitySubTab = 1
                                    },
                                    label = { Text(localize("impact_metrics", selectedLanguage)) },
                                    leadingIcon = { Icon(Icons.Default.Leaderboard, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                )
                                FilterChip(
                                    selected = activitySubTab == 2,
                                    onClick = {
                                        SoundPlayer.playClickSound()
                                        activitySubTab = 2
                                    },
                                    label = { Text(localize("community_chat", selectedLanguage)) },
                                    leadingIcon = { Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                )
                            }
                        }

                        if (activitySubTab == 0) {
                            val notificationItems = notifications.map { notif ->
                                ActivityItemData(
                                    title = notif.title,
                                    desc = notif.desc,
                                    icon = when (notif.type) {
                                        "STATUS" -> Icons.Default.HourglassEmpty
                                        "UPVOTE" -> Icons.Default.ThumbUp
                                        "REWARD" -> Icons.Default.EmojiEvents
                                        else -> Icons.Default.Info
                                    },
                                    color = when (notif.type) {
                                        "STATUS" -> CivicWarningYellow
                                        "UPVOTE" -> CivicTealPrimary
                                        "REWARD" -> CivicCoralAccent
                                        else -> CivicGreenPrimary
                                    },
                                    time = "Just now"
                                )
                            }

                            val mockActivities = listOf(
                                ActivityItemData(
                                    title = "Your issue on 5th Main Road has been acknowledged",
                                    desc = "The municipal desk validated the potholes reported and scheduled road-repair crews.",
                                    icon = Icons.Default.ThumbUp,
                                    color = CivicGreenPrimary,
                                    time = "2h ago"
                                ),
                                ActivityItemData(
                                    title = "Your issue is now in progress",
                                    desc = "Crew 'BTM Service' has updated status of water pipe leakage to active repair.",
                                    icon = Icons.Default.HourglassEmpty,
                                    color = CivicWarningYellow,
                                    time = "5h ago"
                                ),
                                ActivityItemData(
                                    title = "New badge earned: Community Hero!",
                                    desc = "Congratulations! You earned this for successfully listing 5 community-validated issues.",
                                    icon = Icons.Default.EmojiEvents,
                                    color = CivicCoralAccent,
                                    time = "1d ago"
                                ),
                                ActivityItemData(
                                    title = "Water Leakage on Sector 3 Resolved",
                                    desc = "The pipeline crack has been successfully fixed and verified by the official desk.",
                                    icon = Icons.Default.TaskAlt,
                                    color = CivicSuccessGreen,
                                    time = "2d ago"
                                ),
                                ActivityItemData(
                                    title = "You're on the leaderboard!",
                                    desc = "You entered BTM Block's Top 10 Active citizens list for June.",
                                    icon = Icons.Default.Star,
                                    color = Color(0xFF8B5CF6),
                                    time = "3d ago"
                                )
                            )

                            val combinedFeed = notificationItems + mockActivities

                            items(combinedFeed) { act ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .shadow(0.5.dp, RoundedCornerShape(12.dp)),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(act.color.copy(alpha = 0.12f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(act.icon, contentDescription = null, tint = act.color, modifier = Modifier.size(20.dp))
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = act.title,
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                                    maxLines = 2,
                                                    modifier = Modifier.weight(1.8f)
                                                )
                                                Text(
                                                    text = act.time,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.outline,
                                                    modifier = Modifier.weight(0.5f),
                                                    textAlign = TextAlign.End
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = act.desc,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (activitySubTab == 1) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                    // Total Counts summary row
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Card(
                                            modifier = Modifier.weight(1f),
                                            colors = CardDefaults.cardColors(containerColor = CivicGreenPrimary.copy(alpha = 0.08f)),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                Icon(Icons.Default.Campaign, contentDescription = null, tint = CivicGreenPrimary)
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text("${issues.size}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                                                Text("Total Reports", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                                            }
                                        }

                                        Card(
                                            modifier = Modifier.weight(1f),
                                            colors = CardDefaults.cardColors(containerColor = CivicSuccessGreen.copy(alpha = 0.08f)),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                Icon(Icons.Default.TaskAlt, contentDescription = null, tint = CivicSuccessGreen)
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text("${issues.count { it.status == "Resolved" }}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = CivicSuccessGreen)
                                                Text("Resolved", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                                            }
                                        }
                                    }

                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Card(
                                            modifier = Modifier.weight(1f),
                                            colors = CardDefaults.cardColors(containerColor = CivicWarningYellow.copy(alpha = 0.08f)),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                Icon(Icons.Default.HourglassEmpty, contentDescription = null, tint = CivicWarningYellow)
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text("${issues.count { it.status == "In Progress" }}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = CivicWarningYellow)
                                                Text("In Progress", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                                            }
                                        }

                                        Card(
                                            modifier = Modifier.weight(1f),
                                            colors = CardDefaults.cardColors(containerColor = CivicCoralAccent.copy(alpha = 0.08f)),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = CivicCoralAccent)
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text("${issues.count { it.upvotes >= 3 }}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = CivicCoralAccent)
                                                Text("Escalated", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                                            }
                                        }
                                    }

                                    // Category Distribution Bar Chart
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        elevation = CardDefaults.cardElevation(1.dp),
                                        shape = RoundedCornerShape(16.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text("Issues by Category", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            
                                            val categoriesList = listOf("Roads", "Water Leakage", "Streetlights", "Waste Management", "Facility/Others")
                                            val countsList = categoriesList.map { cat -> issues.count { it.category == cat } }
                                            val totalSum = countsList.sum().coerceAtLeast(1)

                                            categoriesList.forEachIndexed { idx, cat ->
                                                val count = countsList[idx]
                                                val fraction = count.toFloat() / totalSum.toFloat()
                                                
                                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                                        Text(cat, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                                        Text("$count (${(fraction * 100).toInt()}%)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                    }
                                                    LinearProgressIndicator(
                                                        progress = fraction,
                                                        color = when (cat) {
                                                            "Roads" -> CivicGreenPrimary
                                                            "Water Leakage" -> Color(0xFF3B82F6)
                                                            "Streetlights" -> CivicWarningYellow
                                                            "Waste Management" -> CivicCoralAccent
                                                            else -> CivicTealPrimary
                                                        },
                                                        trackColor = MaterialTheme.colorScheme.outlineVariant,
                                                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Status Breakdown circular visual chart
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        elevation = CardDefaults.cardElevation(1.dp),
                                        shape = RoundedCornerShape(16.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text("Issues Status Breakdown", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Start))
                                            
                                            val reported = issues.count { it.status == "Reported" || it.status == "Verified" }
                                            val inProgress = issues.count { it.status == "In Progress" }
                                            val resolved = issues.count { it.status == "Resolved" }
                                            val totalBreakdown = (reported + inProgress + resolved).coerceAtLeast(1)

                                            // Draw beautiful custom visual indicator
                                            Box(modifier = Modifier.size(140.dp), contentAlignment = Alignment.Center) {
                                                CircularProgressIndicator(
                                                    progress = resolved.toFloat() / totalBreakdown.toFloat(),
                                                    color = CivicSuccessGreen,
                                                    strokeWidth = 14.dp,
                                                    modifier = Modifier.fillMaxSize(),
                                                    trackColor = MaterialTheme.colorScheme.outlineVariant
                                                )
                                                CircularProgressIndicator(
                                                    progress = inProgress.toFloat() / totalBreakdown.toFloat(),
                                                    color = CivicWarningYellow,
                                                    strokeWidth = 14.dp,
                                                    modifier = Modifier.padding(18.dp).fillMaxSize(),
                                                    trackColor = MaterialTheme.colorScheme.outlineVariant
                                                )
                                                CircularProgressIndicator(
                                                    progress = reported.toFloat() / totalBreakdown.toFloat(),
                                                    color = CivicCoralAccent,
                                                    strokeWidth = 14.dp,
                                                    modifier = Modifier.padding(36.dp).fillMaxSize(),
                                                    trackColor = MaterialTheme.colorScheme.outlineVariant
                                                )
                                            }

                                            // Legend Items
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceAround,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(CivicCoralAccent))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Reported", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                    }
                                                    Text("$reported", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = CivicCoralAccent)
                                                }

                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(CivicWarningYellow))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("In Progress", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                    }
                                                    Text("$inProgress", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = CivicWarningYellow)
                                                }

                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(CivicSuccessGreen))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Resolved", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                    }
                                                    Text("$resolved", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = CivicSuccessGreen)
                                                }
                                            }
                                        }
                                    }

                                    // Dynamic interactive trend insights visualization
                                    SubmissionTrendLineChart()
                                }
                            }
                        } else {
                            // --- SUB-TAB 2: COMMUNITY CHAT ---
                            // 1. Create Post UI
                            item {
                                var postInputText by remember { mutableStateOf("") }
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .shadow(1.dp, RoundedCornerShape(12.dp)),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = localize("share_with_neighbors", selectedLanguage),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = CivicGreenPrimary
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        OutlinedTextField(
                                            value = postInputText,
                                            onValueChange = { postInputText = it },
                                            placeholder = { Text(localize("whats_happening", selectedLanguage), style = MaterialTheme.typography.bodySmall) },
                                            modifier = Modifier.fillMaxWidth(),
                                            textStyle = MaterialTheme.typography.bodySmall,
                                            maxLines = 3,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = CivicGreenPrimary,
                                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                                            )
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Button(
                                            onClick = {
                                                if (postInputText.isNotBlank()) {
                                                    SoundPlayer.playSuccessSound()
                                                    viewModel.addCommunityPost(
                                                        userName = profile?.name ?: "Active Citizen",
                                                        text = postInputText
                                                    )
                                                    postInputText = ""
                                                }
                                            },
                                            modifier = Modifier.align(Alignment.End),
                                            colors = ButtonDefaults.buttonColors(containerColor = CivicGreenPrimary),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(localize("post", selectedLanguage), color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }

                            // 2. Posts List
                            items(viewModel.communityPosts) { post ->
                                var commentInputText by remember { mutableStateOf("") }
                                var showCommentsSection by remember { mutableStateOf(false) }

                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .shadow(0.5.dp, RoundedCornerShape(12.dp)),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        // Post Header
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(CivicGreenPrimary.copy(alpha = 0.12f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = post.userName.take(1).uppercase(),
                                                    fontWeight = FontWeight.Bold,
                                                    color = CivicGreenPrimary,
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    text = post.userName,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = post.timestamp,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.outline
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(10.dp))

                                        // Post Text
                                        Text(
                                            text = post.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )

                                        Spacer(modifier = Modifier.height(12.dp))
                                        Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                        Spacer(modifier = Modifier.height(6.dp))

                                        // Actions Row
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // Like Action
                                            IconButton(
                                                onClick = {
                                                    SoundPlayer.playClickSound()
                                                    viewModel.likeCommunityPost(post.id)
                                                }
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = if (post.isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                                        contentDescription = "Like",
                                                        tint = if (post.isLiked) CivicGreenPrimary else MaterialTheme.colorScheme.outline,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "${post.likes}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (post.isLiked) CivicGreenPrimary else MaterialTheme.colorScheme.outline,
                                                        fontWeight = if (post.isLiked) FontWeight.Bold else FontWeight.Normal
                                                    )
                                                }
                                            }

                                            // Comments Action Button
                                            IconButton(
                                                onClick = {
                                                    SoundPlayer.playClickSound()
                                                    showCommentsSection = !showCommentsSection
                                                }
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.ChatBubbleOutline,
                                                        contentDescription = "Comments",
                                                        tint = MaterialTheme.colorScheme.outline,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "${post.comments.size}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.outline
                                                    )
                                                }
                                            }
                                        }

                                        // Comments section
                                        if (showCommentsSection) {
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                                            Spacer(modifier = Modifier.height(10.dp))

                                            // List comments
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                post.comments.forEach { comment ->
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                                            .padding(8.dp)
                                                    ) {
                                                        Column {
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Text(
                                                                    text = comment.userName,
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = CivicGreenPrimary
                                                                )
                                                                Text(
                                                                    text = comment.timestamp,
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = MaterialTheme.colorScheme.outline
                                                                )
                                                            }
                                                            Spacer(modifier = Modifier.height(2.dp))
                                                            Text(
                                                                text = comment.text,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    }
                                                }

                                                // Write Comment input field
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(top = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    OutlinedTextField(
                                                        value = commentInputText,
                                                        onValueChange = { commentInputText = it },
                                                        placeholder = { Text("Write a comment...", style = MaterialTheme.typography.labelMedium) },
                                                        modifier = Modifier.weight(1f),
                                                        textStyle = MaterialTheme.typography.bodySmall,
                                                        singleLine = true,
                                                        colors = OutlinedTextFieldDefaults.colors(
                                                            focusedBorderColor = CivicGreenPrimary,
                                                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                                                        )
                                                    )
                                                    IconButton(
                                                        onClick = {
                                                            if (commentInputText.isNotBlank()) {
                                                                SoundPlayer.playSuccessSound()
                                                                viewModel.commentOnCommunityPost(
                                                                    postId = post.id,
                                                                    userName = profile?.name ?: "Active Citizen",
                                                                    text = commentInputText
                                                                )
                                                                commentInputText = ""
                                                            }
                                                        },
                                                        colors = IconButtonDefaults.iconButtonColors(contentColor = CivicGreenPrimary)
                                                    ) {
                                                        Icon(Icons.Default.Send, contentDescription = "Send Comment", modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                4 -> {
                    // --- TAB 4: PROFILE SCREEN ---
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                            .testTag("profile_screen_content"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        // Avatar graphic & User Info
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(96.dp)
                                    .clip(CircleShape)
                                    .background(CivicGreenPrimary.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Person, contentDescription = "Avatar", tint = CivicGreenPrimary, modifier = Modifier.size(64.dp))
                            }

                            Text(
                                text = "Sarah Johnson",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
                            )

                            Card(
                                colors = CardDefaults.cardColors(containerColor = CivicGreenPrimary.copy(alpha = 0.1f)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = "Level 4 • Community Champion",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = CivicGreenPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // Stats Row (Reports, Resolved, Badges, Points)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(2.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceAround
                            ) {
                                StatBox(value = "${issues.size}", label = "Reports")
                                StatBox(value = "${issues.count { it.status == "Resolved" } + 2}", label = "Resolved")
                                StatBox(value = "6", label = "Badges")
                                StatBox(value = "${profile?.points ?: 1250}", label = "Points")
                            }
                        }

                        // --- Global Leaderboard Component ---
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(2.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("🏆", fontSize = 20.sp)
                                        Column {
                                            Text(
                                                text = "Global Leaderboard",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Top contributors this month",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.outline
                                            )
                                        }
                                    }
                                    
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = CivicGreenPrimary.copy(alpha = 0.1f)),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "Rank #1",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = CivicGreenPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Divider(color = MaterialTheme.colorScheme.outlineVariant)

                                val leaders = listOf(
                                    Pair("Sarah Johnson", profile?.points ?: 1250),
                                    Pair("Rajesh Kumar", 1140),
                                    Pair("Amit Sharma", 980),
                                    Pair("Priya Patel", 920),
                                    Pair("Rohan Das", 850)
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    leaders.forEachIndexed { index, leader ->
                                        val rank = index + 1
                                        val name = leader.first
                                        val pointsValue = leader.second
                                        val isMe = name == "Sarah Johnson"

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isMe) CivicGreenPrimary.copy(alpha = 0.08f) else Color.Transparent)
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            when (rank) {
                                                                1 -> Color(0xFFFFD700)
                                                                2 -> Color(0xFFC0C0C0)
                                                                3 -> Color(0xFFCD7F32)
                                                                else -> MaterialTheme.colorScheme.outlineVariant
                                                            }
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = when (rank) {
                                                            1 -> "🥇"
                                                            2 -> "🥈"
                                                            3 -> "🥉"
                                                            else -> "$rank"
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (rank > 3) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified
                                                    )
                                                }

                                                Box(
                                                    modifier = Modifier
                                                        .size(32.dp)
                                                        .clip(CircleShape)
                                                        .background(CivicTealPrimary.copy(alpha = 0.15f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = name.split(" ").map { it.take(1) }.joinToString(""),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = CivicTealDark
                                                    )
                                                }

                                                Text(
                                                    text = if (isMe) "$name (You)" else name,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = if (isMe) FontWeight.Bold else FontWeight.Medium
                                                )
                                            }

                                            Text(
                                                text = "$pointsValue pts",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold,
                                                color = CivicCoralAccent
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Menu Links List
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(1.dp)
                        ) {
                            Column {
                                ProfileMenuItem(icon = Icons.Outlined.Campaign, title = "My Reports") { showMyReportsDialog = true }
                                Divider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                ProfileMenuItem(icon = Icons.Outlined.EmojiEvents, title = "My Badges") { showBadgesDialog = true }
                                Divider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                ProfileMenuItem(icon = Icons.Outlined.Star, title = "Leaderboard") { showLeaderboardDialog = true }
                                Divider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                ProfileMenuItem(icon = Icons.Default.Language, title = "Language ($selectedLanguage)") { showLanguageDialog = true }
                                Divider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                ProfileMenuItem(icon = Icons.Outlined.Settings, title = localize("settings", selectedLanguage)) {
                                    SoundPlayer.playClickSound()
                                    showSettingsDialog = true
                                }
                                Divider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                ProfileMenuItem(icon = Icons.Outlined.Help, title = "Help & Support") {}
                                Divider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                ProfileMenuItem(icon = Icons.Default.ExitToApp, title = "Logout") {
                                    SoundPlayer.playVerifySound()
                                    onLogout()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

    // --- LANGUAGE CHANGE DIALOG ---
    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text("Select App Language", fontWeight = FontWeight.Bold) },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text("Close", color = CivicGreenPrimary)
                }
            },
            text = {
                val languages = listOf("English", "Hindi (हिन्दी)", "Kannada (ಕನ್ನಡ)", "Tamil (தமிழ்)", "Spanish (Español)")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    languages.forEach { lang ->
                        val isSelected = selectedLanguage == lang.substringBefore(" ")
                        Card(
                            onClick = {
                                selectedLanguage = lang.substringBefore(" ")
                                SoundPlayer.playVerifySound()
                                showLanguageDialog = false
                            },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) CivicGreenPrimary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = lang, style = MaterialTheme.typography.bodyLarge, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                                if (isSelected) {
                                    Icon(Icons.Default.Check, contentDescription = "Selected", tint = CivicGreenPrimary)
                                }
                            }
                        }
                    }
                }
            }
        )
    }

    // --- APP SETTINGS DIALOG ---
    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            title = { Text(localize("settings", selectedLanguage), fontWeight = FontWeight.Bold) },
            confirmButton = {
                TextButton(onClick = { showSettingsDialog = false }) {
                    Text("Close", color = CivicGreenPrimary)
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    // Push Notifications Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Notifications, contentDescription = null, tint = CivicGreenPrimary, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Notifications", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                Text("Status and upvote alerts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                            }
                        }
                        Switch(
                            checked = enableNotificationsSetting,
                            onCheckedChange = {
                                SoundPlayer.playClickSound()
                                enableNotificationsSetting = it
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = CivicGreenPrimary)
                        )
                    }

                    Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    // Sound Effects Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(if (soundEffectsEnabledSetting) Icons.Outlined.VolumeUp else Icons.Outlined.VolumeOff, contentDescription = null, tint = CivicGreenPrimary, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Sound Effects", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                Text("Soothing tactile audio", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                            }
                        }
                        Switch(
                            checked = soundEffectsEnabledSetting,
                            onCheckedChange = {
                                soundEffectsEnabledSetting = it
                                if (it) {
                                    com.example.ui.SoundPlayer.isMuted = false
                                    SoundPlayer.playVerifySound()
                                }
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = CivicGreenPrimary)
                        )
                    }

                    Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    // Location Precision Mode Selection
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = CivicGreenPrimary, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Location Mode", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("High Precision", "Battery Saver").forEach { mode ->
                                val isSel = locationModeSetting == mode
                                FilterChip(
                                    selected = isSel,
                                    onClick = {
                                        SoundPlayer.playClickSound()
                                        locationModeSetting = mode
                                    },
                                    label = { Text(mode, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CivicGreenPrimary.copy(alpha = 0.15f),
                                        selectedLabelColor = CivicGreenPrimary
                                    )
                                )
                            }
                        }
                    }

                    Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    // Theme choices
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Palette, contentDescription = null, tint = CivicGreenPrimary, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Theme Preference", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Light", "Dark", "System").forEach { theme ->
                                val isSel = themePreferenceSetting == theme
                                FilterChip(
                                    selected = isSel,
                                    onClick = {
                                        SoundPlayer.playClickSound()
                                        viewModel.setThemePreference(theme)
                                    },
                                    label = { Text(theme, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CivicGreenPrimary.copy(alpha = 0.15f),
                                        selectedLabelColor = CivicGreenPrimary
                                    )
                                )
                            }
                        }
                    }

                    Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    // Clear Cache Action
                    var cacheClearedText by remember { mutableStateOf("Clear Cache (14.2 MB)") }
                    Button(
                        onClick = {
                            SoundPlayer.playSuccessSound()
                            cacheClearedText = "Cache Cleared! (0.0 B)"
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(cacheClearedText, color = MaterialTheme.colorScheme.onErrorContainer, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    }

                    // App Metadata Info
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    ) {
                        Text("Civic Pulse • Version 1.2.0", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.outline)
                        Text("Empowering citizens, securing neighborhoods.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                    }
                }
            }
        )
    }

    // --- PHOTO SELECT DIALOG SIMULATOR ---
    if (showPhotoUploadDialog) {
        AlertDialog(
            onDismissRequest = { showPhotoUploadDialog = false },
            confirmButton = {},
            title = { Text("Select Photo to Upload", fontWeight = FontWeight.Bold) },
            text = {
                val demoPhotos = listOf(
                    PhotoItem("Pothole Preset", R.drawable.img_civic_onboarding_1),
                    PhotoItem("Water Pipe Preset", R.drawable.img_civic_onboarding_2),
                    PhotoItem("Streetlight Preset", R.drawable.img_civic_onboarding_3),
                    PhotoItem("Waste Pile Preset", R.drawable.img_civic_onboarding_4)
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Camera Trigger Card
                    Card(
                        onClick = {
                            SoundPlayer.playClickSound()
                            if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                try {
                                    cameraLauncher.launch(null)
                                } catch (e: Exception) {
                                    // Fallback simulation
                                    val simulatedBitmap = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).apply {
                                        val canvas = android.graphics.Canvas(this)
                                        canvas.drawARGB(255, 13, 148, 136)
                                        val paint = android.graphics.Paint().apply {
                                            color = android.graphics.Color.WHITE
                                            textSize = 20f
                                            isAntiAlias = true
                                            isFakeBoldText = true
                                        }
                                        canvas.drawText("CAM CAPTURE", 25f, 110f, paint)
                                    }
                                    defaultUploadedPhotos.add(
                                        PhotoItem(
                                            name = "Live Capture ${defaultUploadedPhotos.size + 1} (Simulated)",
                                            isPreset = false,
                                            bitmap = simulatedBitmap
                                        )
                                    )
                                }
                            } else {
                                cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
                            }
                            showPhotoUploadDialog = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("camera_capture_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = CivicGreenPrimary.copy(alpha = 0.12f))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = "Camera", tint = CivicGreenPrimary, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Take Live Photo with Camera", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = CivicGreenPrimary)
                        }
                    }

                    Text(
                        text = "Or Choose a Local Preset:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                    )

                    demoPhotos.forEach { photo ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    defaultUploadedPhotos.add(photo)
                                    showPhotoUploadDialog = false
                                }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(id = photo.resId),
                                contentDescription = null,
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(photo.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Divider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        )
    }

    // --- MY REPORTS DIALOG OVERLAY ---
    if (showMyReportsDialog) {
        AlertDialog(
            onDismissRequest = { showMyReportsDialog = false },
            confirmButton = {
                Button(onClick = { showMyReportsDialog = false }) {
                    Text("Close")
                }
            },
            title = { Text("My Reports Feed", fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(issues) { issue ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onIssueSelected(issue)
                                    showMyReportsDialog = false
                                },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                        ) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Campaign, contentDescription = null, tint = CivicGreenPrimary)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(issue.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                    Text(issue.category + " • " + issue.status, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        )
    }

    // --- BADGES DIALOG OVERLAY ---
    if (showBadgesDialog) {
        AlertDialog(
            onDismissRequest = { showBadgesDialog = false },
            confirmButton = {
                Button(onClick = { showBadgesDialog = false }) {
                    Text("Awesome")
                }
            },
            title = { Text("My Badges", fontWeight = FontWeight.Bold, color = CivicGreenPrimary) },
            text = {
                val mockBadges = listOf(
                                                    BadgeData("Pothole Patrol", "Assigned for reporting 3 confirmed potholes.", Icons.Default.Warning, CivicGreenPrimary),
                                                    BadgeData("Water Guardian", "Assigned for identifying critical leakages.", Icons.Default.Opacity, Color(0xFF3B82F6)),
                    BadgeData("Civic Pioneer", "First report successfully verified.", Icons.Default.Verified, Color(0xFF8B5CF6)),
                    BadgeData("Community Hero", "10 upvotes or validations received.", Icons.Default.EmojiEvents, CivicCoralAccent),
                    BadgeData("Green Ranger", "Reports regarding public waste bins resolved.", Icons.Default.DeleteOutline, Color(0xFF10B981)),
                    BadgeData("Light Keeper", "3 broken streetlights resolved.", Icons.Default.LightMode, Color(0xFFF59E0B))
                )

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.height(240.dp)
                ) {
                    items(mockBadges) { badge ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = badge.color.copy(alpha = 0.1f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(badge.icon, contentDescription = null, tint = badge.color, modifier = Modifier.size(28.dp))
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(badge.name, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }
        )
    }

    // --- LEADERBOARD DIALOG OVERLAY ---
    if (showLeaderboardDialog) {
        AlertDialog(
            onDismissRequest = { showLeaderboardDialog = false },
            confirmButton = {
                Button(onClick = { showLeaderboardDialog = false }) {
                    Text("Close")
                }
            },
            title = { Text("BTM Block Leaderboard 🏆", fontWeight = FontWeight.Bold) },
            text = {
                val leaders = listOf(
                    LeaderData(1, "Sarah Johnson", "1,250 pts", true),
                    LeaderData(2, "Rajesh Kumar", "1,140 pts"),
                    LeaderData(3, "Amit Sharma", "980 pts"),
                    LeaderData(4, "Priya Patel", "920 pts"),
                    LeaderData(5, "Rohan Das", "850 pts")
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    leaders.forEach { leader ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (leader.isMe) CivicGreenPrimary.copy(alpha = 0.15f) else Color.Transparent)
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("#${leader.rank}", fontWeight = FontWeight.ExtraBold, color = CivicGreenPrimary, modifier = Modifier.width(30.dp))
                                Text(leader.name, fontWeight = if (leader.isMe) FontWeight.Bold else FontWeight.Normal)
                            }
                            Text(leader.points, fontWeight = FontWeight.Bold, color = CivicCoralAccent)
                        }
                    }
                }
            }
        )
    }

    // --- NEIGHBORHOOD ALERTS DIALOG OVERLAY ---
    if (showNotificationsDialog) {
        AlertDialog(
            onDismissRequest = { showNotificationsDialog = false },
            confirmButton = {
                Button(
                    onClick = { showNotificationsDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = CivicGreenPrimary)
                ) {
                    Text("Dismiss")
                }
            },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = CivicGreenPrimary)
                    Text("Neighborhood Alerts", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                if (notifications.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Outlined.NotificationsPaused, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(48.dp))
                        Text("All Quiet Here!", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("No new community alerts or status updates at this moment.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline, textAlign = TextAlign.Center)
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.heightIn(max = 350.dp)
                    ) {
                        items(notifications) { notif ->
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (!notif.isRead) CivicGreenPrimary.copy(alpha = 0.06f) else MaterialTheme.colorScheme.surface
                                ),
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when (notif.type) {
                                                    "STATUS" -> CivicWarningYellow.copy(alpha = 0.15f)
                                                    "UPVOTE" -> CivicTealPrimary.copy(alpha = 0.15f)
                                                    "REWARD" -> CivicCoralAccent.copy(alpha = 0.15f)
                                                    else -> CivicGreenPrimary.copy(alpha = 0.15f)
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = when (notif.type) {
                                                "STATUS" -> Icons.Default.HourglassEmpty
                                                "UPVOTE" -> Icons.Default.ThumbUp
                                                "REWARD" -> Icons.Default.EmojiEvents
                                                else -> Icons.Default.Info
                                            },
                                            contentDescription = null,
                                            tint = when (notif.type) {
                                                "STATUS" -> CivicWarningYellow
                                                "UPVOTE" -> CivicTealPrimary
                                                "REWARD" -> CivicCoralAccent
                                                else -> CivicGreenPrimary
                                            },
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(notif.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(notif.desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        )
    }

    if (showSubmitConfirmationDialog) {
        AlertDialog(
            onDismissRequest = { showSubmitConfirmationDialog = false },
            confirmButton = {
                Button(
                    onClick = {
                        if (viewModel.draftTitle.isBlank()) {
                            viewModel.draftTitle = "$selectedCategory reported near Block"
                        }
                        viewModel.draftDescription = issueDescription
                        viewModel.draftCategory = selectedCategory
                        viewModel.draftAddress = finalAddressSelected
                        viewModel.submitReport("Sarah Johnson") {
                            SoundPlayer.playSuccessSound()
                            reportStep = 5
                        }
                        showSubmitConfirmationDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CivicGreenPrimary)
                ) {
                    Text("Confirm Submit")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitConfirmationDialog = false }) {
                    Text("Cancel")
                }
            },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Campaign, contentDescription = null, tint = CivicGreenPrimary)
                    Text("Confirm Submission", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Are you sure you want to submit this community report? This action will file a real-time report onto the public ledger.")
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Category: $selectedCategory", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                            Text("Location: $finalAddressSelected", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        )
    }

    if (showChatAssistantDialog) {
        Dialog(
            onDismissRequest = { 
                showChatAssistantDialog = false 
                viewModel.stopVoiceAssistant()
            },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            CivicPulseAIAssistantContent(
                viewModel = viewModel,
                onDismiss = { 
                    showChatAssistantDialog = false 
                    viewModel.stopVoiceAssistant()
                }
            )
        }
    }
}

@Composable
fun StatBox(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = CivicGreenPrimary)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
    }
}

@Composable
fun ProfileMenuItem(icon: ImageVector, title: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(imageVector = icon, contentDescription = null, tint = CivicGreenPrimary, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
        Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.outlineVariant)
    }
}

data class CategoryItemData(val name: String, val icon: ImageVector, val color: Color)
data class ActivityItemData(val title: String, val desc: String, val icon: ImageVector, val color: Color, val time: String)
data class BadgeData(val name: String, val desc: String, val icon: ImageVector, val color: Color)
data class LeaderData(val rank: Int, val name: String, val points: String, val isMe: Boolean = false)

@Composable
fun AutoSlidingCarousel(
    onReportClick: () -> Unit,
    onExploreMapClick: () -> Unit,
    onViewInsightsClick: () -> Unit
) {
    var currentSlide by remember { mutableIntStateOf(0) }
    val totalSlides = 3
    
    // Auto-slide every 3.5 seconds
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(3500)
            currentSlide = (currentSlide + 1) % totalSlides
        }
    }
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .shadow(4.dp, RoundedCornerShape(16.dp))
            .testTag("auto_sliding_carousel"),
        shape = RoundedCornerShape(16.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Sliding background transition using Crossfade for smooth frame transitions
            Crossfade(
                targetState = currentSlide,
                animationSpec = androidx.compose.animation.core.tween(800),
                label = "CarouselCrossfade"
            ) { slide ->
                val imageRes = when (slide) {
                    0 -> R.drawable.img_slide1
                    1 -> R.drawable.img_slide2
                    else -> R.drawable.img_slide3
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = imageRes),
                        contentDescription = "Slide Background",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Full vignette gradient overlay
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)),
                                    startY = 50f
                                )
                            )
                    )
                }
            }

            // Carousel Slide overlay content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Sliders Indicator dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.align(Alignment.End)
                ) {
                    repeat(totalSlides) { idx ->
                        Box(
                            modifier = Modifier
                                .size(width = if (currentSlide == idx) 18.dp else 6.dp, height = 6.dp)
                                .clip(CircleShape)
                                .background(if (currentSlide == idx) CivicGreenPrimary else Color.White.copy(alpha = 0.5f))
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val title = when (currentSlide) {
                        0 -> "Empower Your Community 🤝"
                        1 -> "Clean & Safe Streets 🚦"
                        else -> "Instant Digital Reporting 📱"
                    }
                    val subtitle = when (currentSlide) {
                        0 -> "Spotted a pothole or a broken streetlight? Report it instantly with dynamic photo capture."
                        1 -> "Track progress as municipal departments resolve reported issues."
                        else -> "Join hands with neighbors to make Indiranagar beautiful."
                    }
                    val actionText = when (currentSlide) {
                        0 -> "File Report Now"
                        1 -> "Explore Radar Map"
                        else -> "View Activity Trends"
                    }
                    val onActionClick = when (currentSlide) {
                        0 -> onReportClick
                        1 -> onExploreMapClick
                        else -> onViewInsightsClick
                    }

                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(0.85f)
                    )
                    
                    Spacer(modifier = Modifier.height(4.dp))
                    
                    Button(
                        onClick = {
                            SoundPlayer.playClickSound()
                            onActionClick()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CivicGreenPrimary),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text(
                            text = actionText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SubmissionTrendLineChart() {
    // Generate trend data for the past 30 days (growing community submissions)
    // Starting with ~4 daily submissions, peaking at ~32 submissions
    val trendData = remember {
        listOf(
            4, 5, 3, 6, 8, 7, 9, 11, 10, 14, 13, 15, 12, 16, 18, 
            17, 19, 22, 21, 23, 20, 24, 26, 25, 28, 27, 29, 31, 30, 32
        )
    }
    
    var selectedIndex by remember { mutableStateOf(-1) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(1.dp, RoundedCornerShape(16.dp))
            .testTag("trend_insights_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column {
                Text(
                    text = "CivicPulse Activity Trends",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Daily reports registered over past 30 days (Interactive)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }

            // The beautiful, interactive line chart canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .pointerInput(trendData) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val width = size.width
                                val margin = 40f
                                val chartWidth = width - margin * 2
                                val stepX = chartWidth / (trendData.size - 1)
                                val index = ((offset.x - margin) / stepX).toInt().coerceIn(0, trendData.size - 1)
                                selectedIndex = index
                            },
                            onDragEnd = { selectedIndex = -1 },
                            onDragCancel = { selectedIndex = -1 },
                            onDrag = { change, _ ->
                                change.consume()
                                val width = size.width
                                val margin = 40f
                                val chartWidth = width - margin * 2
                                val stepX = chartWidth / (trendData.size - 1)
                                val index = ((change.position.x - margin) / stepX).toInt().coerceIn(0, trendData.size - 1)
                                selectedIndex = index
                            }
                        )
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val width = size.width
                    val height = size.height
                    
                    val marginX = 40f
                    val marginY = 30f
                    val chartWidth = width - marginX * 2
                    val chartHeight = height - marginY * 2
                    
                    val maxValue = trendData.maxOrNull()?.toFloat() ?: 40f
                    val minValue = 0f
                    val valueRange = maxValue - minValue
                    
                    // Draw horizontal grid lines
                    val gridLines = 4
                    for (i in 0..gridLines) {
                        val gridY = marginY + chartHeight * (1f - i.toFloat() / gridLines)
                        drawLine(
                            color = Color.LightGray.copy(alpha = 0.25f),
                            start = Offset(marginX, gridY),
                            end = Offset(width - marginX, gridY),
                            strokeWidth = 1f
                        )
                        // Grid Y text label
                        drawContext.canvas.nativeCanvas.drawText(
                            "${(minValue + valueRange * (i.toFloat() / gridLines)).toInt()}",
                            12f,
                            gridY + 8f,
                            android.graphics.Paint().apply {
                                color = android.graphics.Color.GRAY
                                textSize = 18f
                                isAntiAlias = true
                            }
                        )
                    }

                    // Build line coordinates
                    val points = trendData.mapIndexed { idx, value ->
                        val x = marginX + idx * (chartWidth / (trendData.size - 1))
                        val y = marginY + chartHeight * (1f - (value - minValue) / valueRange)
                        Offset(x, y)
                    }

                    // Draw Gradient Area fill under the trend line
                    val fillPath = androidx.compose.ui.graphics.Path().apply {
                        moveTo(marginX, height - marginY)
                        points.forEach { pt ->
                            lineTo(pt.x, pt.y)
                        }
                        lineTo(width - marginX, height - marginY)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                            colors = listOf(CivicGreenPrimary.copy(alpha = 0.35f), CivicGreenPrimary.copy(alpha = 0.01f)),
                            startY = marginY,
                            endY = height - marginY
                        )
                    )

                    // Draw Trend Line Path using smooth cubic Bezier
                    val linePath = androidx.compose.ui.graphics.Path().apply {
                        if (points.isNotEmpty()) {
                            moveTo(points[0].x, points[0].y)
                            for (i in 1 until points.size) {
                                val prev = points[i - 1]
                                val curr = points[i]
                                val cp1 = Offset(prev.x + (curr.x - prev.x) / 2f, prev.y)
                                val cp2 = Offset(prev.x + (curr.x - prev.x) / 2f, curr.y)
                                cubicTo(cp1.x, cp1.y, cp2.x, cp2.y, curr.x, curr.y)
                            }
                        }
                    }
                    drawPath(
                        path = linePath,
                        color = CivicGreenPrimary,
                        style = Stroke(width = 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    )

                    // Highlight critical points (markers) every 5 days
                    points.forEachIndexed { idx, point ->
                        if (idx % 5 == 0 || idx == trendData.size - 1) {
                            drawCircle(
                                color = Color.White,
                                radius = 4.dp.toPx(),
                                center = point
                            )
                            drawCircle(
                                color = CivicGreenPrimary,
                                radius = 2.5f.dp.toPx(),
                                center = point
                            )
                        }
                    }

                    // Draw pointer highlight details on touch drag
                    if (selectedIndex >= 0 && selectedIndex < points.size) {
                        val selPoint = points[selectedIndex]
                        
                        // Dashed projection line
                        drawLine(
                            color = CivicCoralAccent.copy(alpha = 0.5f),
                            start = Offset(selPoint.x, marginY),
                            end = Offset(selPoint.x, height - marginY),
                            strokeWidth = 1.5f.dp.toPx(),
                            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                        )

                        drawCircle(
                            color = CivicCoralAccent.copy(alpha = 0.25f),
                            radius = 10.dp.toPx(),
                            center = selPoint
                        )
                        drawCircle(
                            color = CivicCoralAccent,
                            radius = 5.dp.toPx(),
                            center = selPoint
                        )
                    }

                    // Draw X-axis day indicators
                    val xLabelIndices = listOf(0, 9, 19, 29)
                    xLabelIndices.forEach { idx ->
                        val point = points[idx]
                        val label = "Day ${idx + 1}"
                        drawContext.canvas.nativeCanvas.drawText(
                            label,
                            point.x - 24f,
                            height - 6f,
                            android.graphics.Paint().apply {
                                color = android.graphics.Color.GRAY
                                textSize = 18f
                                isAntiAlias = true
                            }
                        )
                    }
                }
            }

            // Dynamic Hover Details Tooltip Card
            AnimatedVisibility(
                visible = selectedIndex >= 0,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                if (selectedIndex >= 0 && selectedIndex < trendData.size) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CivicGreenPrimary.copy(alpha = 0.08f)),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.TrendingUp, contentDescription = null, tint = CivicGreenPrimary, modifier = Modifier.size(18.dp))
                                Column {
                                    Text("Day ${selectedIndex + 1} Growth", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = CivicGreenPrimary)
                                    Text("${trendData[selectedIndex]} total active submissions logged", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Text(
                                text = "Trend Upward",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = CivicGreenPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CivicPulseAIAssistantContent(
    viewModel: com.example.ui.CivicViewModel,
    onDismiss: () -> Unit
) {
    var assistantTab by remember { mutableStateOf(0) } // 0 = Chatbot, 1 = Voice Live
    val chatMessages = viewModel.chatMessages
    val isThinking = viewModel.isChatThinking
    val isVoiceActive = viewModel.isVoiceActive
    val voiceState = viewModel.voiceStateText

    // Voice animation phase
    val infiniteTransition = rememberInfiniteTransition()
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (voiceState == "Listening...") 1.3f else if (voiceState == "Speaking...") 1.15f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        )
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        // Top Navigation / Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceColorAtElevation(4.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = CivicGreenPrimary,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = "Gemini AI City Assistant",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = "Close Assistant")
            }
        }

        // Sub-Tabs row: Chat vs Voice
        TabRow(
            selectedTabIndex = assistantTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = CivicGreenPrimary,
            indicator = { tabPositions ->
                TabRowDefaults.Indicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[assistantTab]),
                    color = CivicGreenPrimary
                )
            }
        ) {
            Tab(
                selected = assistantTab == 0,
                onClick = { assistantTab = 0 },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("💬 AI Chatbot", fontWeight = FontWeight.Bold)
                    }
                }
            )
            Tab(
                selected = assistantTab == 1,
                onClick = { 
                    assistantTab = 1
                    if (!isVoiceActive) {
                        viewModel.startVoiceAssistant()
                    }
                },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("🎙️ Live Voice", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }

        if (assistantTab == 0) {
            // chatbot tab UI
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                // Settings Row: Model & Maps toggle
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Model selector
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "AI Model:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf("gemini-3.5-flash", "gemini-3.1-pro-preview", "gemini-3.1-flash-lite").forEach { model ->
                                    val isSelected = viewModel.selectedModel == model
                                    val label = when(model) {
                                        "gemini-3.5-flash" -> "General"
                                        "gemini-3.1-pro-preview" -> "Complex"
                                        else -> "Fast"
                                    }
                                    Card(
                                        modifier = Modifier.clickable { viewModel.selectedModel = model },
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (isSelected) CivicGreenPrimary else MaterialTheme.colorScheme.surface,
                                            contentColor = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                        ),
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Text(
                                            text = label,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        // Maps Grounding toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Place, contentDescription = null, tint = CivicGreenPrimary, modifier = Modifier.size(16.dp))
                                Column {
                                    Text("Maps Grounding (API)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Text("Verify city data via live Google Maps", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Switch(
                                checked = viewModel.useMapsGrounding,
                                onCheckedChange = { viewModel.useMapsGrounding = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = CivicGreenPrimary)
                            )
                        }
                    }
                }

                // Chat Messages Thread
                val listState = androidx.compose.foundation.lazy.rememberLazyListState()
                LaunchedEffect(chatMessages.size) {
                    if (chatMessages.isNotEmpty()) {
                        listState.animateScrollToItem(chatMessages.size - 1)
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(chatMessages) { message ->
                        when (message.sender) {
                            com.example.ui.ChatSender.SYSTEM -> {
                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = message.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                            com.example.ui.ChatSender.USER -> {
                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = CivicGreenPrimary),
                                        shape = RoundedCornerShape(16.dp, 16.dp, 2.dp, 16.dp),
                                        modifier = Modifier.widthIn(max = 280.dp)
                                    ) {
                                        Text(
                                            text = message.text,
                                            color = Color.White,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }
                            }
                            com.example.ui.ChatSender.GEMINI -> {
                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                                    Column(horizontalAlignment = Alignment.Start) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = CivicGreenPrimary, modifier = Modifier.size(12.dp))
                                            Text("Gemini AI", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = CivicGreenPrimary)
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                                            shape = RoundedCornerShape(16.dp, 16.dp, 16.dp, 2.dp),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.widthIn(max = 280.dp)
                                        ) {
                                            Text(
                                                text = message.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.padding(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (isThinking) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(8.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = CivicGreenPrimary, strokeWidth = 2.dp)
                                    Text("AI is typing...", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                                }
                            }
                        }
                    }
                }

                // Input Row
                var textInput by remember { mutableStateOf("") }
                Surface(
                    tonalElevation = 4.dp,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = {
                            viewModel.chatMessages.clear()
                            viewModel.chatMessages.add(com.example.ui.ChatMessage(sender = com.example.ui.ChatSender.SYSTEM, text = "Conversation cleared. Feel free to start a new chat!"))
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Clear Conversation", tint = Color.Gray)
                        }

                        TextField(
                            value = textInput,
                            onValueChange = { textInput = it },
                            placeholder = { Text("Ask about city rules, reports...") },
                            modifier = Modifier.weight(1f),
                            maxLines = 3,
                            singleLine = false,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            )
                        )

                        IconButton(
                            onClick = {
                                if (textInput.isNotBlank()) {
                                    viewModel.sendChatMessage(textInput)
                                    textInput = ""
                                }
                            },
                            enabled = textInput.isNotBlank() && !isThinking
                        ) {
                            Icon(
                                imageVector = Icons.Default.Send,
                                contentDescription = "Send Message",
                                tint = if (textInput.isNotBlank()) CivicGreenPrimary else Color.Gray
                            )
                        }
                    }
                }
            }
        } else {
            // Voice live tab UI
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Gemini Live Voice Companion",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.outline
                )

                // Voice Wave visualizer circle
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(220.dp)
                ) {
                    if (isVoiceActive) {
                        Box(
                            modifier = Modifier
                                .size(200.dp * pulseScale)
                                .background(CivicGreenPrimary.copy(alpha = 0.15f), shape = CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .size(150.dp * pulseScale)
                                .background(CivicGreenPrimary.copy(alpha = 0.25f), shape = CircleShape)
                        )
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(110.dp)
                            .background(
                                color = if (isVoiceActive) CivicGreenPrimary else MaterialTheme.colorScheme.surfaceVariant,
                                shape = CircleShape
                            )
                            .clickable {
                                if (isVoiceActive) {
                                    viewModel.stopVoiceAssistant()
                                } else {
                                    viewModel.startVoiceAssistant()
                                }
                            }
                    ) {
                        Icon(
                            imageVector = if (isVoiceActive) Icons.Default.Mic else Icons.Default.MicOff,
                            contentDescription = "Toggle Voice",
                            tint = if (isVoiceActive) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }

                // Voice Status State
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = when(voiceState) {
                            "Listening..." -> "🎙️ Listening to you..."
                            "Speaking..." -> "🔊 AI is responding..."
                            else -> "💤 Standby Mode"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (isVoiceActive) CivicGreenPrimary else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isVoiceActive) "Speak now. Live model gemini-3.1-flash-live-preview will listen and talk back." else "Tap the mic to start real-time conversational voice mode.",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                // Assistant spoken output bubble
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val lastGeminiResponse = chatMessages.lastOrNull { it.sender == com.example.ui.ChatSender.GEMINI }?.text
                        Text(
                            text = lastGeminiResponse ?: "No active spoken context. Ask a question to begin live vocal loop!",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private val translations = mapOf(
    "English" to mapOf(
        "home" to "Home",
        "map" to "Map",
        "report" to "Report",
        "activity" to "Activity",
        "profile" to "Profile",
        "nearby_issues" to "Nearby Issues",
        "view_map" to "View map",
        "ai_insights" to "AI Insights",
        "community_impact" to "Community Impact",
        "pothole_warning" to "Pothole reports are 32% higher in your area this week.",
        "pothole_of_day" to "Poll of the Day",
        "select_category" to "Select Category",
        "scan_issue" to "Scan Issue",
        "report_manually" to "Report Manually",
        "settings" to "Settings",
        "assistant" to "Gemini AI City Assistant",
        
        "hello_prefix" to "Hello, ",
        "make_city_better" to "Let's make our city better",
        "search_placeholder" to "Search issues, places, categories...",
        "categories" to "Categories",
        "view_all" to "View all",
        "recent_reports" to "Recent Reports",
        "slide0_title" to "Empower Your Community 🤝",
        "slide0_sub" to "Spotted a pothole or a broken streetlight? Report it instantly with dynamic photo capture.",
        "slide0_action" to "File Report Now",
        "slide1_title" to "Clean & Safe Streets 🚦",
        "slide1_sub" to "Track progress as municipal departments resolve reported issues.",
        "slide1_action" to "Explore Radar Map",
        "slide2_title" to "Instant Digital Reporting 📱",
        "slide2_sub" to "Join hands with neighbors to make Indiranagar beautiful.",
        "slide2_action" to "View Activity Trends",
        
        "capture_live_photo" to "Capture & Attach Live Photo",
        "use_device_camera" to "Use device camera to snap proof",
        "describe_issue" to "Describe the issue",
        "describe_placeholder" to "Large pothole causing traffic and vehicle damage. Please help fix it near Koramangala block.",
        "ai_autofill" to "AI Autofill",
        "ai_thinking" to "AI Thinking...",
        "gemini_explain_auto" to "Gemini AI can auto-analyze fields",
        "next" to "Next",
        
        "activity_dashboard" to "Activity & Dashboard",
        "live_timelines" to "Live timelines and neighborhood impact metrics",
        "timeline_feed" to "Timeline Feed",
        "impact_metrics" to "Impact Metrics",
        "community_chat" to "Community Chat",
        "share_with_neighbors" to "Share with your neighbors 📣",
        "whats_happening" to "What's happening in your neighborhood?",
        "post" to "Post",
        
        "Roads" to "Roads",
        "Water" to "Water Leakage",
        "Waste" to "Waste",
        "Streetlights" to "Streetlights",
        "Public Facility" to "Public Facility",
        "Others" to "Others",
        
        "my_reports" to "My Reports",
        "my_badges" to "My Badges",
        "leaderboard" to "Leaderboard",
        "language" to "Language",
        "help_support" to "Help & Support",
        "logout" to "Logout"
    ),
    "Hindi" to mapOf(
        "home" to "होम",
        "map" to "मानचित्र",
        "report" to "रिपोर्ट",
        "activity" to "गतिविधि",
        "profile" to "प्रोफ़ाइल",
        "nearby_issues" to "आस-पास की समस्याएं",
        "view_map" to "मानचित्र देखें",
        "ai_insights" to "एआई अंतर्दृष्टि",
        "community_impact" to "सामुदायिक प्रभाव",
        "pothole_warning" to "इस सप्ताह आपके क्षेत्र में गड्ढों की रिपोर्ट 32% अधिक है।",
        "pothole_of_day" to "आज का जनमत संग्रह",
        "select_category" to "श्रेणी चुनें",
        "scan_issue" to "समस्या स्कैन करें",
        "report_manually" to "मैन्युअल रिपोर्ट करें",
        "settings" to "सेटिंग्स",
        "assistant" to "जेमिनी एआई सिटी असिस्टेंट",
        
        "hello_prefix" to "नमस्ते, ",
        "make_city_better" to "आइए अपने शहर को बेहतर बनाएं",
        "search_placeholder" to "मुद्दे, स्थान, श्रेणियां खोजें...",
        "categories" to "श्रेणियां",
        "view_all" to "सभी देखें",
        "recent_reports" to "हालिया रिपोर्ट",
        "slide0_title" to "अपने समुदाय को सशक्त बनाएं 🤝",
        "slide0_sub" to "गड्ढा या टूटी हुई स्ट्रीटलाइट दिखी? डायनेमिक फोटो कैप्चर के साथ तुरंत रिपोर्ट करें।",
        "slide0_action" to "अभी रिपोर्ट दर्ज करें",
        "slide1_title" to "स्वच्छ और सुरक्षित सड़कें 🚦",
        "slide1_sub" to "नगरपालिका विभागों द्वारा रिपोर्ट किए गए मुद्दों को हल करने की प्रगति को ट्रैक करें।",
        "slide1_action" to "रडार मानचित्र देखें",
        "slide2_title" to "त्वरित डिजिटल रिपोर्टिंग 📱",
        "slide2_sub" to "इंदिरानगर को सुंदर बनाने के लिए पड़ोसियों से हाथ मिलाएं।",
        "slide2_action" to "गतिविधि रुझान देखें",
        
        "capture_live_photo" to "लाइव फोटो कैप्चर और अटैच करें",
        "use_device_camera" to "प्रमाण लेने के लिए डिवाइस कैमरे का उपयोग करें",
        "describe_issue" to "समस्या का वर्णन करें",
        "describe_placeholder" to "बड़ा गड्ढा जिसके कारण यातायात और वाहनों को नुकसान हो रहा है। कृपया इसे कोरमंगला ब्लॉक के पास ठीक करने में मदद करें।",
        "ai_autofill" to "एआई ऑटोफिल",
        "ai_thinking" to "एआई सोच रहा है...",
        "gemini_explain_auto" to "जेमिनी एआई क्षेत्रों का विश्लेषण कर सकता है",
        "next" to "अगला",
        
        "activity_dashboard" to "गतिविधि और डैशबोर्ड",
        "live_timelines" to "लाइव समयरेखा और सामुदायिक प्रभाव मीट्रिक",
        "timeline_feed" to "समयरेखा फ़ीड",
        "impact_metrics" to "प्रभाव मेट्रिक्स",
        "community_chat" to "सामुदायिक चैट",
        "share_with_neighbors" to "अपने पड़ोसियों के साथ साझा करें 📣",
        "whats_happening" to "आपके पड़ोस में क्या हो रहा है?",
        "post" to "पोस्ट करें",
        
        "Roads" to "सड़कें",
        "Water" to "जल रिसाव",
        "Waste" to "कचरा",
        "Streetlights" to "स्ट्रीटलाइट्स",
        "Public Facility" to "सार्वजनिक सुविधा",
        "Others" to "अन्य",
        
        "my_reports" to "मेरी रिपोर्ट",
        "my_badges" to "मेरे बैज",
        "leaderboard" to "लीडरबोर्ड",
        "language" to "भाषा",
        "help_support" to "सहायता एवं समर्थन",
        "logout" to "लॉगआउट"
    ),
    "Kannada" to mapOf(
        "home" to "ಮನೆ",
        "map" to "ನಕ್ಷೆ",
        "report" to "ವರದಿ",
        "activity" to "ಚಟುವಟಿಕೆ",
        "profile" to "ಪ್ರೊಫೈಲ್",
        "nearby_issues" to "ಹತ್ತಿರದ ಸಮಸ್ಯೆಗಳು",
        "view_map" to "ನಕ್ಷೆ ನೋಡಿ",
        "ai_insights" to "ಎಐ ಒಳನೋಟಗಳು",
        "community_impact" to "ಸಮುದಾಯದ ಪ್ರಭಾವ",
        "pothole_warning" to "ನಿಮ್ಮ ಪ್ರದೇಶದಲ್ಲಿ ಈ ವಾರ ಗುಂಡಿಗಳ ವರದಿಗಳು ಶೇಕಡಾ 32 ರಷ್ಟು ಹೆಚ್ಚಾಗಿದೆ.",
        "pothole_of_day" to "ಇಂದಿನ ಮತದಾನ",
        "select_category" to "ವರ್ಗವನ್ನು ಆಯ್ಕೆಮಾಡಿ",
        "scan_issue" to "ಸಮಸ್ಯೆಯನ್ನು ಸ್ಕ್ಯಾನ್ ಮಾಡಿ",
        "report_manually" to "ಹಸ್ತಚಾಲಿತವಾಗಿ ವರದಿ ಮಾಡಿ",
        "settings" to "ಸಂಯೋಜನೆಗಳು",
        "assistant" to "ಜೀಮಿನಿ ಎಐ ಸಿಟಿ ಅಸಿಸ್ಟೆಂಟ್",
        
        "hello_prefix" to "ನಮಸ್ಕಾರ, ",
        "make_city_better" to "ನಮ್ಮ ನಗರವನ್ನು ಉತ್ತಮಗೊಳಿಸೋಣ",
        "search_placeholder" to "ಸಮಸ್ಯೆಗಳು, ಸ್ಥಳಗಳು, ವರ್ಗಗಳನ್ನು ಹುಡುಕಿ...",
        "categories" to "ವರ್ಗಗಳು",
        "view_all" to "ಎಲ್ಲವನ್ನೂ ವೀಕ್ಷಿಸಿ",
        "recent_reports" to "ಇತ್ತೀಚಿನ ವರದಿಗಳು",
        "slide0_title" to "ನಿಮ್ಮ ಸಮುದಾಯವನ್ನು ಸಬಲಗೊಳಿಸಿ 🤝",
        "slide0_sub" to "ರಸ್ತೆಯ ಗುಂಡಿ ಅಥವಾ ಒಡೆದ ಬೀದಿ ದೀಪ ಕಂಡುಬಂದಿದೆಯೇ? ಡೈನಾಮಿಕ್ ಫೋಟೋ ಕ್ಯಾಪ್ಚರ್‌ನೊಂದಿಗೆ ತಕ್ಷಣವೇ ವರದಿ ಮಾಡಿ.",
        "slide0_action" to "ಈಗಲೇ ವರದಿ ಸಲ್ಲಿಸಿ",
        "slide1_title" to "ಸ್ಚ್ಛ ಮತ್ತು ಸುರಕ್ಷಿತ ರಸ್ತೆಗಳು 🚦",
        "slide1_sub" to "ವರದಿಯಾದ ಸಮಸ್ಯೆಗಳನ್ನು ಪುರಸಭೆಯ ಇಲಾಖೆಗಳು ಪರಿಹರಿಸುವಂತೆ ಪ್ರಗತಿಯನ್ನು ಟ್ರ್ಯಾಕ್ ಮಾಡಿ.",
        "slide1_action" to "ರಾಡಾರ್ ನಕ್ಷೆಯನ್ನು ಅನ್ವೇಷಿಸಿ",
        "slide2_title" to "ತ್ವರಿತ ಡಿಜಿಟಲ್ ವರದಿ 📱",
        "slide2_sub" to "ಇಂದಿರಾನಗರವನ್ನು ಸುಂದರಗೊಳಿಸಲು ನೆರೆಹೊರೆಯವರೊಂದಿಗೆ ಕೈಜೋಡಿಸಿ.",
        "slide2_action" to "ಚಟುವಟಿಕೆಯ ಪ್ರವೃತ್ತಿಗಳನ್ನು ವೀಕ್ಷಿಸಿ",
        
        "capture_live_photo" to "ಲೈವ್ ಫೋಟೋವನ್ನು ಸೆರೆಹಿಡಿಯಿರಿ ಮತ್ತು ಲಗತ್ತಿಸಿ",
        "use_device_camera" to "ಪುರಾವೆಗಾಗಿ ಸಾಧನದ ಕ್ಯಾಮೆರಾ ಬಳಸಿ",
        "describe_issue" to "ಸಮಸ್ಯೆಯನ್ನು ವಿವರಿಸಿ",
        "describe_placeholder" to "ದೊಡ್ಡ ರಸ್ತೆ ಗುಂಡಿ ಸಂಚಾರ ಮತ್ತು ವಾಹನ ಹಾನಿಗೆ ಕಾರಣವಾಗುತ್ತಿದೆ. ದಯವಿಟ್ಟು ಕೋರಮಂಗಲ ಬ್ಲಾಕ್ ಹತ್ತಿರ ಸರಿಪಡಿಸಲು ಸಹಾಯ ಮಾಡಿ.",
        "ai_autofill" to "ಎಐ ಸ್ವಯಂ ಭರ್ತಿ",
        "ai_thinking" to "ಎಐ ಚಿಂತಿಸುತ್ತಿದೆ...",
        "gemini_explain_auto" to "ಕ್ಷೇತ್ರಗಳನ್ನು ಜೆಮಿನಿ ಎಐ ಸ್ವಯಂಚಾಲಿತವಾಗಿ ವಿಶ್ಲೇಷಿಸುತ್ತದೆ",
        "next" to "ಮುಂದೆ",
        
        "activity_dashboard" to "ಚಟುವಟಿಕೆ ಮತ್ತು ಡ್ಯಾಶ್‌ಬೋರ್ಡ್",
        "live_timelines" to "ಲೈವ್ ಟೈಮ್‌ಲೈನ್‌ಗಳು ಮತ್ತು ನೆರೆಹೊರೆಯ ಪ್ರಭಾವದ ಮೆಟ್ರಿಕ್‌ಗಳು",
        "timeline_feed" to "ಟೈಮ್‌ಲೈನ್ ಫೀಡ್",
        "impact_metrics" to "ಪ್ರಭಾವದ ಮೆಟ್ರಿಕ್ಸ್",
        "community_chat" to "ಸಮುದಾಯ ಚಾಟ್",
        "share_with_neighbors" to "ನಿಮ್ಮ ನೆರೆಹೊರೆಯವರೊಂದಿಗೆ ಹಂಚಿಕೊಳ್ಳಿ 📣",
        "whats_happening" to "ನಿಮ್ಮ ನೆರೆಹೊರೆಯಲ್ಲಿ ಏನು ನಡೆಯುತ್ತಿದೆ?",
        "post" to "ಪೋಸ್ಟ್ ಮಾಡಿ",
        
        "Roads" to "ರಸ್ತೆಗಳು",
        "Water" to "ನೀರಿನ ಸೋರಿಕೆ",
        "Waste" to "ತ್ಯಾಜ್ಯ",
        "Streetlights" to "ಬೀದಿ ದೀಪಗಳು",
        "Public Facility" to "ಸಾರ್ವಜನಿಕ ಸೌಲಭ್ಯ",
        "Others" to "ಇತರರು",
        
        "my_reports" to "ನನ್ನ ವರದಿಗಳು",
        "my_badges" to "ನನ್ನ ಬ್ಯಾಡ್ಜ್‌ಗಳು",
        "leaderboard" to "ಲೀಡರ್‌ಬೋರ್ಡ್",
        "language" to "ಭಾಷೆ",
        "help_support" to "ಸಹಾಯ ಮತ್ತು ಬೆಂಬಲ",
        "logout" to "ಲಾಗ್ ಔಟ್"
    ),
    "Tamil" to mapOf(
        "home" to "முகப்பு",
        "map" to "வரைபடம்",
        "report" to "அறிக்கை",
        "activity" to "செயல்பாடு",
        "profile" to "சுயவிவரம்",
        "nearby_issues" to "அருகிலுள்ள பிரச்சினைகள்",
        "view_map" to "வரைபடத்தைக் காண்க",
        "ai_insights" to "AI நுண்ணறிவுக்",
        "community_impact" to "சமூக தாக்கம்",
        "pothole_warning" to "இந்த வாரம் உங்கள் பகுதியில் குழி அறிக்கைகள் 32% அதிகமாக உள்ளன.",
        "pothole_of_day" to "இன்றைய வாக்கெடுப்பு",
        "select_category" to "வகையைத் தேர்ந்தெடுக்கவும்",
        "scan_issue" to "பிரச்சினையை ஸகேன் செய்",
        "report_manually" to "கைமுறையாக புகாரளிக்கவும்",
        "settings" to "அமைப்புகள்",
        "assistant" to "ஜெமினி AI நகர உதவியாளர்",
        
        "hello_prefix" to "வணக்கம், ",
        "make_city_better" to "நம் நகரத்தை சிறந்ததாக்குவோம்",
        "search_placeholder" to "பிரச்சினைகள், இடங்கள், வகைகளைத் தேடுங்கள்...",
        "categories" to "வகைகள்",
        "view_all" to "அனைத்தையும் பார்",
        "recent_reports" to "சமீபத்திய அறிக்கைகள்",
        "slide0_title" to "உங்கள் சமூகத்தை மேம்படுத்துங்கள் 🤝",
        "slide0_sub" to "ஒரு குழி அல்லது உடைந்த தெருவிளக்கைக் கண்டீர்களா? டைனமிக் புகைப்படப் பிடிப்புடன் உடனடியாகப் புகாரளிக்கவும்.",
        "slide0_action" to "இப்போது புகாரளிக்கவும்",
        "slide1_title" to "சுத்தமான & பாதுகாப்பான தெருக்கள் 🚦",
        "slide1_sub" to "நகராட்சி துறைகள் புகாரளிக்கப்பட்ட சிக்கல்களைத் தீர்ப்பதால் முன்னேற்றத்தைக் கண்காணிக்கவும்.",
        "slide1_action" to "ரேடார் வரைபடத்தை ஆராயுங்கள்",
        "slide2_title" to "உடனடி டிஜிட்டல் அறிக்கை 📱",
        "slide2_sub" to "இந்திராநகரை அழகாக்க அண்டை வீட்டாருடன் கைகோர்க்கவும்.",
        "slide2_action" to "செயல்பாட்டு போக்குகளைக் காண்க",
        
        "capture_live_photo" to "நேரடி புகைப்படத்தை எடுத்து இணைக்கவும்",
        "use_device_camera" to "சான்றுகளைப் பிடிக்க சாதன கேமராவைப் பயன்படுத்தவும்",
        "describe_issue" to "பிரச்சினையை விவரிக்கவும்",
        "describe_placeholder" to "பெரிய குழி போக்குவரத்து மற்றும் வாகன சேதத்தை ஏற்படுத்துகிறது. கோரமங்களா தொகுதி அருகே அதை சரிசெய்ய உதவுங்கள்.",
        "ai_autofill" to "AI தானியங்கு நிரப்புதல்",
        "ai_thinking" to "AI யோசிக்கிறது...",
        "gemini_explain_auto" to "ஜெமினி AI புலங்களை பகுப்பாய்வு செய்ய முடியும்",
        "next" to "அடுத்து",
        
        "activity_dashboard" to "செயல்பாடு மற்றும் டாஷ்போர்டு",
        "live_timelines" to "நேரடி காலக்கெடு மற்றும் சமூக தாக்க அளவீடுகள்",
        "timeline_feed" to "காலவரிசை ஊட்டம்",
        "impact_metrics" to "தாக்க அளவீடுகள்",
        "community_chat" to "சமூக அரட்டை",
        "share_with_neighbors" to "உங்கள் அண்டை வீட்டாருடன் பகிர்ந்து கொள்ளுங்கள் 📣",
        "whats_happening" to "உங்கள் அக்கம் பக்கத்தில் என்ன நடக்கிறது?",
        "post" to "பதிவு செய்",
        
        "Roads" to "சாலைகள்",
        "Water" to "நீர் கசிவு",
        "Waste" to "கழிவுகள்",
        "Streetlights" to "தெரு விளக்குகள்",
        "Public Facility" to "பொது வசதி",
        "Others" to "மற்றவை",
        
        "my_reports" to "எனது அறிக்கைகள்",
        "my_badges" to "எனது பேட்ஜ்கள்",
        "leaderboard" to "லீடர்போர்டு",
        "language" to "மொழி",
        "help_support" to "உதவி & ஆதரவு",
        "logout" to "வெளியேறு"
    ),
    "Spanish" to mapOf(
        "home" to "Inicio",
        "map" to "Mapa",
        "report" to "Reportar",
        "activity" to "Actividad",
        "profile" to "Perfil",
        "nearby_issues" to "Problemas Cercanos",
        "view_map" to "Ver mapa",
        "ai_insights" to "Perspectivas de IA",
        "community_impact" to "Impacto Comunitario",
        "pothole_warning" to "Los informes de baches son un 32% más altos en su área esta semana.",
        "pothole_of_day" to "Encuesta del Día",
        "select_category" to "Seleccionar Categoría",
        "scan_issue" to "Escanear Problema",
        "report_manually" to "Reportar Manualmente",
        "settings" to "Ajustes",
        "assistant" to "Asistente de Ciudad de Gemini",
        
        "hello_prefix" to "Hola, ",
        "make_city_better" to "Hagamos nuestra ciudad mejor",
        "search_placeholder" to "Buscar problemas, lugares, categorías...",
        "categories" to "Categorías",
        "view_all" to "Ver todo",
        "recent_reports" to "Informes Recientes",
        "slide0_title" to "Empotera a Tu Comunidad 🤝",
        "slide0_sub" to "¿Vio un bache o una farola rota? Infórmelo instantáneamente con captura de fotos dinámica.",
        "slide0_action" to "Presentar Informe Ahora",
        "slide1_title" to "Calles Limpias y Seguras 🚦",
        "slide1_sub" to "Siga el progreso a medida que los departamentos municipales resuelven los problemas informados.",
        "slide1_action" to "Explorar Mapa de Radar",
        "slide2_title" to "Informes Digitales Instantáneos 📱",
        "slide2_sub" to "Únase a los vecinos para embellecer Indiranagar.",
        "slide2_action" to "Ver Tendencias de Actividad",
        
        "capture_live_photo" to "Capturar y Adjuntar Foto en Vivo",
        "use_device_camera" to "Use la cámara del dispositivo para capturar pruebas",
        "describe_issue" to "Describir el problema",
        "describe_placeholder" to "Gran bache que causa tráfico y daños a los vehículos. Por favor, ayude a solucionarlo cerca del bloque Koramangala.",
        "ai_autofill" to "Relleno Automático de IA",
        "ai_thinking" to "IA Pensando...",
        "gemini_explain_auto" to "Gemini AI puede autoanalizar campos",
        "next" to "Siguiente",
        
        "activity_dashboard" to "Actividad y Tablero de Control",
        "live_timelines" to "Líneas de tiempo en vivo y métricas de impacto vecinal",
        "timeline_feed" to "Feed de Línea de Tiempo",
        "impact_metrics" to "Métricas de Impacto",
        "community_chat" to "Chat de la Comunidad",
        "share_with_neighbors" to "Compartir con tus vecinos 📣",
        "whats_happening" to "¿Qué está pasando en tu vecindario?",
        "post" to "Publicar",
        
        "Roads" to "Calles",
        "Water" to "Fuga de Agua",
        "Waste" to "Residuos",
        "Streetlights" to "Farolas",
        "Public Facility" to "Instalación Pública",
        "Others" to "Otros",
        
        "my_reports" to "Mis Reportes",
        "my_badges" to "Mis Insignias",
        "leaderboard" to "Tabla de Clasificación",
        "language" to "Idioma",
        "help_support" to "Ayuda y Soporte",
        "logout" to "Cerrar sesión"
    )
)

private fun localize(key: String, selectedLanguage: String): String {
    val langMap = translations[selectedLanguage] ?: translations["English"]!!
    return langMap[key] ?: key
}

data class QuizQuestion(
    val text: String,
    val options: List<String>,
    val correctIdx: Int,
    val explanation: String
)

data class SpinWheelTask(
    val title: String,
    val description: String,
    val points: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)
