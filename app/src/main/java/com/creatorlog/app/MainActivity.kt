package com.creatorlog.app

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import com.creatorlog.app.ui.theme.referencePalette
import com.creatorlog.app.ui.screens.LandscapeBackdrop
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.creatorlog.app.ui.TrackerViewModel
import com.creatorlog.app.ui.TrackerViewModelFactory
import com.creatorlog.app.ui.screens.DashboardScreen
import com.creatorlog.app.ui.screens.DashboardShimmerSkeleton
import com.creatorlog.app.ui.screens.IdeaVaultScreen
import com.creatorlog.app.ui.screens.SettingsScreen
import com.creatorlog.app.ui.screens.SongsScreen
import com.creatorlog.app.ui.screens.AddEditSongScreen
import com.creatorlog.app.ui.screens.PromotionsScreen
import com.creatorlog.app.ui.screens.AddEditPromotionScreen
import com.creatorlog.app.ui.screens.DailyStreakScreen
import com.creatorlog.app.ui.theme.DesignSystem
import com.creatorlog.app.ui.theme.MyApplicationTheme
import com.creatorlog.app.ui.theme.PrimaryBlue
import com.creatorlog.app.util.openInstagramApp

class MainActivity : ComponentActivity() {

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        // Handle permission result if needed
    }

    private fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        
        splashScreen.setKeepOnScreenCondition { 
            false 
        }
        
        super.onCreate(savedInstanceState)
        
        // FIX 1A: Move legacy Preferences cleanup off the Main thread
        lifecycleScope.launch(Dispatchers.IO) {
            val prefs = getSharedPreferences("vof_settings", MODE_PRIVATE)
            prefs.edit().apply {
                remove("pin_enabled")
                remove("security_pin")
                apply()
            }
        }

        enableEdgeToEdge()
        setContent {
            
            SideEffect {
            }

            val context = LocalContext.current
            val sharedPrefs = remember { context.getSharedPreferences("vof_settings", Context.MODE_PRIVATE) }
            
            var themeMode by remember { mutableIntStateOf(sharedPrefs.getInt("theme_mode", 2)) }

            val systemTheme = androidx.compose.foundation.isSystemInDarkTheme()
            val useDarkTheme = when (themeMode) {
                0 -> systemTheme
                1 -> false
                else -> true
            }

            MyApplicationTheme(darkTheme = useDarkTheme) {
                MainAppContainer(
                    themeMode = themeMode,
                    onThemeModeChanged = { newMode ->
                        themeMode = newMode
                        sharedPrefs.edit { putInt("theme_mode", newMode) }
                    },
                    onCheckNotificationPermission = { checkNotificationPermission() }
                )
            }
        }
    }
}

sealed class AppDestination {
    object Main : AppDestination()
    object Settings : AppDestination()
    object Promotions : AppDestination()
    object DailyStreak : AppDestination()
    object CalendarFull : AppDestination()
    data class AddEditSong(val song: com.creatorlog.app.data.model.SongPost? = null) : AppDestination()
    data class AddEditPromotion(val promotion: com.creatorlog.app.data.model.Promotion? = null) : AppDestination()
}

enum class TrackerTab(
    val title: String,
    val selectedIconRes: Int,
    val unselectedIconRes: Int,
    val tag: String
) {
    DASHBOARD(
        title = "Dashboard",
        selectedIconRes = R.drawable.ic_nav_dashboard,
        unselectedIconRes = R.drawable.ic_nav_dashboard_outline,
        tag = "tab_dashboard"
    ),
    SONGS(
        title = "Content",
        selectedIconRes = R.drawable.ic_nav_content,
        unselectedIconRes = R.drawable.ic_nav_content,
        tag = "tab_songs"
    ),
    PLANNER(
        title = "Planner",
        selectedIconRes = R.drawable.ic_nav_planner,
        unselectedIconRes = R.drawable.ic_nav_planner_outline,
        tag = "tab_ideas"
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppContainer(
    themeMode: Int,
    onThemeModeChanged: (Int) -> Unit,
    onCheckNotificationPermission: () -> Unit
) {
    val appContext = LocalContext.current.applicationContext as android.app.Application
    val viewModel: TrackerViewModel = viewModel(
        factory = remember { TrackerViewModelFactory(appContext) }
    )

    LaunchedEffect(Unit) {
        onCheckNotificationPermission()
    }

    var currentDestination by rememberSaveable(saver = AppDestinationSaver) { mutableStateOf<AppDestination>(AppDestination.Main) }
    var currentTab by rememberSaveable { mutableStateOf(TrackerTab.DASHBOARD) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    // Navigation Back-Stack Logic
    // 1. Handle full-screen secondary destinations
    BackHandler(enabled = currentDestination != AppDestination.Main) {
        when (currentDestination) {
            is AppDestination.AddEditPromotion -> currentDestination = AppDestination.Promotions
            else -> currentDestination = AppDestination.Main
        }
    }

    // 2. Handle Settings and Tab navigation within Main destination
    // These only intercept back when currentDestination is Main
    if (currentDestination == AppDestination.Main) {
        BackHandler(enabled = showSettings) {
            showSettings = false
        }
        
        BackHandler(enabled = !showSettings && currentTab != TrackerTab.DASHBOARD) {
            currentTab = TrackerTab.DASHBOARD
        }
    }
    
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            // Main Content (Retained tabs and Settings)
            MainAppScreen(
                viewModel = viewModel,
                currentTab = currentTab,
                onTabSelected = { currentTab = it },
                showSettings = showSettings,
                onNavigateToSettings = { showSettings = true },
                onCloseSettings = { showSettings = false },
                onNavigateToAddEditSong = { currentDestination = AppDestination.AddEditSong(it) },
                onNavigateToPromotions = { currentDestination = AppDestination.Promotions },
                onNavigateToAddEditPromotion = { currentDestination = AppDestination.AddEditPromotion(it) },
                onNavigateToDailyStreak = { currentDestination = AppDestination.DailyStreak },
                onNavigateToCalendar = { currentDestination = AppDestination.CalendarFull },
                snackbarHostState = snackbarHostState,
                themeMode = themeMode,
                onThemeModeChanged = onThemeModeChanged,
                isVisible = currentDestination is AppDestination.Main || currentDestination is AppDestination.Promotions || currentDestination is AppDestination.DailyStreak || currentDestination is AppDestination.CalendarFull
            )

            // Promotions Screen (Full retained layer)
            if (currentDestination is AppDestination.Promotions) {
                PromotionsScreen(
                    viewModel = viewModel,
                    onNavigateToAddEdit = { currentDestination = AppDestination.AddEditPromotion(it) },
                    onBack = { currentDestination = AppDestination.Main },
                    snackbarHostState = snackbarHostState
                )
            }

            // Add/Edit Song (Temporary screen)
            if (currentDestination is AppDestination.AddEditSong) {
                AddEditSongScreen(
                    viewModel = viewModel,
                    editingSong = (currentDestination as AppDestination.AddEditSong).song,
                    onBack = { currentDestination = AppDestination.Main },
                    snackbarHostState = snackbarHostState
                )
            }

            // Add/Edit Promotion (Temporary screen)
            if (currentDestination is AppDestination.AddEditPromotion) {
                AddEditPromotionScreen(
                    viewModel = viewModel,
                    editingPromotion = (currentDestination as AppDestination.AddEditPromotion).promotion,
                    onBack = { currentDestination = AppDestination.Promotions },
                    snackbarHostState = snackbarHostState
                )
            }

            // Daily Streak Screen (Full retained layer)
            if (currentDestination is AppDestination.DailyStreak) {
                DailyStreakScreen(
                    viewModel = viewModel,
                    onBack = { currentDestination = AppDestination.Main }
                )
            }

            // Calendar Screen (Full retained layer)
            if (currentDestination is AppDestination.CalendarFull) {
                com.creatorlog.app.ui.screens.CalendarScreen(
                    viewModel = viewModel,
                    onNavigateToAddEdit = { currentDestination = AppDestination.AddEditSong(it) },
                    onBack = { currentDestination = AppDestination.Main },
                    snackbarHostState = snackbarHostState
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen(
    viewModel: TrackerViewModel,
    currentTab: TrackerTab,
    onTabSelected: (TrackerTab) -> Unit,
    showSettings: Boolean,
    onNavigateToSettings: () -> Unit,
    onCloseSettings: () -> Unit,
    onNavigateToAddEditSong: (com.creatorlog.app.data.model.SongPost?) -> Unit,
    onNavigateToPromotions: () -> Unit,
    onNavigateToAddEditPromotion: (com.creatorlog.app.data.model.Promotion?) -> Unit,
    onNavigateToDailyStreak: () -> Unit,
    onNavigateToCalendar: () -> Unit,
    snackbarHostState: SnackbarHostState,
    themeMode: Int,
    onThemeModeChanged: (Int) -> Unit,
    isVisible: Boolean
) {
    if (!isVisible) return
    
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // State holder to preserve scroll and UI state of uncomposed screens
    val tabStateHolder = rememberSaveableStateHolder()
    
    // Track if background tabs have been warmed up to eliminate first-visit hitch
    var isWarmedUp by rememberSaveable { mutableStateOf(false) }

    // FIRST-FRAME BRIDGE STATE: Initially show a lightweight shimmer box
    var showFullApp by remember { mutableStateOf(false) }

    if (!showFullApp) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            DashboardShimmerSkeleton()
        }
        LaunchedEffect(Unit) {
            // Signal First Bridge Frame complete and swap to full shell on the next frame
            withFrameNanos { }
            showFullApp = true
        }
        return
    }

    // Define movable content for each tab to preserve composition and avoid layout spikes during moves
    val dashboardTab = remember {
        movableContentOf {
            tabStateHolder.SaveableStateProvider(TrackerTab.DASHBOARD) {
                DashboardScreen(
                    viewModel = viewModel,
                    onNavigateToAddEdit = onNavigateToAddEditSong,
                    onNavigateToPromotions = onNavigateToPromotions,
                    onNavigateToAddEditPromotion = onNavigateToAddEditPromotion,
                    onNavigateToDailyStreak = onNavigateToDailyStreak,
                    onNavigateToCalendar = onNavigateToCalendar,
                    onTabSelected = onTabSelected,
                    snackbarHostState = snackbarHostState,
                    onReady = {
                        if (!isWarmedUp) {
                            scope.launch {
                                // Wait for two frames to ensure Dashboard settlement and UI idle
                                withFrameNanos { }
                                withFrameNanos { }
                                isWarmedUp = true
                            }
                        }
                    }
                )
            }
        }
    }

    // FIX 2: Lazy Lambda Registration. Defer creation until warming phase to speed up first frame.
    val songsTab = if (isWarmedUp || currentTab == TrackerTab.SONGS) {
        // We use a separate remember block for the lambda to ensure it's truly lazy.
        // It will only be created when the condition is first met.
        val songsContent = remember {
            movableContentOf {
                tabStateHolder.SaveableStateProvider(TrackerTab.SONGS) {
                    SongsScreen(
                        viewModel = viewModel,
                        onNavigateToAddEdit = onNavigateToAddEditSong,
                        onTabSelected = onTabSelected,
                        snackbarHostState = snackbarHostState
                    )
                }
            }
        }
        songsContent
    } else null

    val plannerTab = if (isWarmedUp || currentTab == TrackerTab.PLANNER) {
        val plannerContent = remember {
            movableContentOf {
                tabStateHolder.SaveableStateProvider(TrackerTab.PLANNER) {
                    IdeaVaultScreen(
                        viewModel = viewModel,
                        onTabSelected = onTabSelected,
                        snackbarHostState = snackbarHostState
                    )
                }
            }
        }
        plannerContent
    } else null

    Box(modifier = Modifier.fillMaxSize()) {
        // Main Tabs Layer
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (showSettings) 0f else 1f),
            topBar = {
                Box {
                    if (currentTab == TrackerTab.DASHBOARD) LandscapeBackdrop(Modifier.matchParentSize())
                    Column {
                        if (currentTab != TrackerTab.DASHBOARD) {
                            LandscapeBackdrop(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars))
                        }
                CenterAlignedTopAppBar(
                    windowInsets = if (currentTab == TrackerTab.DASHBOARD) TopAppBarDefaults.windowInsets else WindowInsets(0, 0, 0, 0),
                    title = {
                        Text(
                            text = if (currentTab == TrackerTab.SONGS) "Content Library" else "CreatorLog",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (currentTab == TrackerTab.DASHBOARD) Color(0xFFF5F5E9) else referencePalette.ink
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = { 
                                openInstagramApp(context) 
                            }
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_instagram),
                                contentDescription = "Open Instagram",
                                tint = if (currentTab == TrackerTab.DASHBOARD) Color(0xFFF5F5E9) else referencePalette.accent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = onNavigateToSettings, modifier = Modifier.testTag("settings_button")) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings",
                                tint = if (currentTab == TrackerTab.DASHBOARD) Color(0xFFF5F5E9) else referencePalette.accent
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = if (currentTab == TrackerTab.DASHBOARD) Color.Transparent else referencePalette.background
                    )
                )
                    if (currentTab == TrackerTab.DASHBOARD) Spacer(Modifier.height(32.dp))
                    }
                }
            },
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    // UI FIX: Remove bottom padding to allow content to span behind the floating nav bar
                    .padding(
                        top = innerPadding.calculateTopPadding(),
                        start = innerPadding.calculateStartPadding(LayoutDirection.Ltr),
                        end = innerPadding.calculateEndPadding(LayoutDirection.Ltr)
                    ),
                color = if (currentTab == TrackerTab.DASHBOARD) referencePalette.background else referencePalette.background
            ) {
                Box {
                    // 1. The Active Spot (Measured and Placed)
                    // This spot occupies the full screen and is responsible for the visible UI.
                    Box(Modifier.fillMaxSize()) {
                        when (currentTab) {
                            TrackerTab.DASHBOARD -> dashboardTab()
                            TrackerTab.SONGS -> songsTab?.invoke()
                            TrackerTab.PLANNER -> plannerTab?.invoke()
                        }
                    }
                    
                    // 2. The Warming/Storage Slot (Composed but NOT measured or placed)
                    // This ensures inactive screens stay in the composition tree (warmed)
                    // but contribute zero layout/measurement work to the active Dashboard.
                    if (isWarmedUp) {
                        Layout(
                            content = {
                                if (currentTab != TrackerTab.DASHBOARD) dashboardTab()
                                if (currentTab != TrackerTab.SONGS) songsTab?.invoke()
                                if (currentTab != TrackerTab.PLANNER) plannerTab?.invoke()
                            }
                        ) { _, _ ->
                            // Return 0 size and DO NOT measure children.
                            // This eliminates the 85ms transition spike from 0 to full size
                            // because hidden tabs have essentially no layout existence.
                            layout(0, 0) {}
                        }
                    }
                }
            }
        }

        // Overlay Navigation Bar
        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (showSettings) 0f else 1f),
            contentAlignment = Alignment.BottomCenter
        ) {
            FloatingNavigationBar(
                currentTab = currentTab,
                onTabSelected = onTabSelected
            )
        }

        // Settings Layer (Overlay/Retained)
        if (showSettings) {
            SettingsScreen(
                onBack = onCloseSettings,
                themeMode = themeMode,
                onThemeModeChanged = onThemeModeChanged,
                viewModel = viewModel,
                snackbarHostState = snackbarHostState
            )
        }
    }
}

@Composable
fun FloatingNavigationBar(
    currentTab: TrackerTab,
    onTabSelected: (TrackerTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = remember { TrackerTab.entries.toTypedArray() }
    val selectedIndex = tabs.indexOf(currentTab)

    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
        label = "navIndex"
    )

    val barColor = Color(0xFF163F36)
    val circleColor = Color(0xFFC8DECA)
    val activeIconColor = Color(0xFF163F36)
    val idleIconColor = Color(0xFFF5F5E9)

    val barHeight = 64.dp
    val bumpRise = 28.dp
    val bumpHalfWidth = 50.dp
    val circleRadius = 29.dp
    val circleCenterBelowBarTop = 7.dp
    val iconSize = 24.dp
    val iconLift = barHeight / 2 - circleCenterBelowBarTop
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(modifier = modifier.fillMaxWidth().height(bumpRise + barHeight + bottomInset)) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val slot = size.width / tabs.size
            val cx = animatedIndex * slot + slot / 2f
            val barTop = bumpRise.toPx()
            val half = bumpHalfWidth.toPx()
            val path = Path().apply {
                moveTo(0f, barTop)
                lineTo(cx - half, barTop)
                cubicTo(cx - half * 0.45f, barTop, cx - half * 0.55f, 0f, cx, 0f)
                cubicTo(cx + half * 0.55f, 0f, cx + half * 0.45f, barTop, cx + half, barTop)
                lineTo(size.width, barTop)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(path, barColor)
            drawCircle(circleColor, circleRadius.toPx(), Offset(cx, barTop + circleCenterBelowBarTop.toPx()))
        }

        Row(modifier = Modifier.fillMaxSize().padding(top = bumpRise, bottom = bottomInset)) {
            tabs.forEachIndexed { index, tab ->
                val active = selectedIndex == index
                val progress by animateFloatAsState(
                    targetValue = if (active) 1f else 0f,
                    animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
                    label = "navItem$index"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics {
                            selected = active
                            contentDescription = tab.title
                        }
                        .clickable(role = Role.Tab, onClick = { onTabSelected(tab) })
                        .testTag(tab.tag),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(tab.unselectedIconRes),
                        contentDescription = null,
                        tint = lerp(idleIconColor, activeIconColor, progress),
                        modifier = Modifier.size(iconSize).offset(y = -(iconLift * progress))
                    )
                }
            }
        }
    }
}

/**
 * A custom shape that creates a smooth rounded pill with a moving concave cutout (notch).
 * The notch is carefully curved to wrap around the lower part of the floating circle.
 */
class NotchedPillShape(private val animatedIndex: Float, private val tabCount: Int) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val path = Path().apply {
            val width = size.width
            val height = size.height
            val tabWidth = width / tabCount
            val centerX = (animatedIndex * tabWidth) + (tabWidth / 2f)
            
            val cornerRadius = with(density) { 26.dp.toPx() } // Slightly more rounded corners
            
            // Notch Geometry refined for 58dp circle
            val cutoutWidth = with(density) { 84.dp.toPx() }
            val cutoutDepth = with(density) { 34.dp.toPx() } 
            
            val cutoutStart = centerX - (cutoutWidth / 2f)
            val cutoutEnd = centerX + (cutoutWidth / 2f)

            // Start Path (Top Left Corner)
            moveTo(cornerRadius, 0f)
            
            // Top Edge -> Start of Notch
            lineTo(cutoutStart, 0f)
            
            // The Notch (Symmetrical Cubic Bezier for an organic "dip" look)
            cubicTo(
                x1 = cutoutStart + (cutoutWidth * 0.2f), y1 = 0f,
                x2 = centerX - (cutoutWidth * 0.25f), y2 = cutoutDepth,
                x3 = centerX, y3 = cutoutDepth
            )
            cubicTo(
                x1 = centerX + (cutoutWidth * 0.25f), y1 = cutoutDepth,
                x2 = cutoutEnd - (cutoutWidth * 0.2f), y2 = 0f,
                x3 = cutoutEnd, y3 = 0f
            )
            
            // Top Edge -> Top Right Corner
            lineTo(width - cornerRadius, 0f)
            
            // Right side
            arcTo(Rect(width - cornerRadius * 2, 0f, width, cornerRadius * 2), 270f, 90f, false)
            lineTo(width, height - cornerRadius)
            
            // Bottom edge
            arcTo(Rect(width - cornerRadius * 2, height - cornerRadius * 2, width, height), 0f, 90f, false)
            lineTo(cornerRadius, height)
            
            // Left side
            arcTo(Rect(0f, height - cornerRadius * 2, cornerRadius * 2, height), 90f, 90f, false)
            lineTo(0f, cornerRadius)
            arcTo(Rect(0f, 0f, cornerRadius * 2, cornerRadius * 2), 180f, 90f, false)
            
            close()
        }
        return Outline.Generic(path)
    }
}

val AppDestinationSaver = androidx.compose.runtime.saveable.Saver<MutableState<AppDestination>, String>(
    save = { 
        when (val dest = it.value) {
            is AppDestination.Main -> "main"
            is AppDestination.Settings -> "settings"
            is AppDestination.Promotions -> "promotions"
            is AppDestination.DailyStreak -> "streak"
            is AppDestination.CalendarFull -> "calendar_full"
            is AppDestination.AddEditSong -> "add_edit|${dest.song?.id ?: -1}"
            is AppDestination.AddEditPromotion -> "add_edit_promo|${dest.promotion?.id ?: -1}"
        }
    },
    restore = { savedString ->
        mutableStateOf(
            if (savedString == "main") AppDestination.Main 
            else if (savedString == "settings") AppDestination.Settings 
            else if (savedString == "promotions") AppDestination.Promotions
            else if (savedString == "streak") AppDestination.DailyStreak
            else if (savedString == "calendar_full") AppDestination.CalendarFull
            else if (savedString.startsWith("add_edit_promo")) AppDestination.Main 
            else if (savedString.startsWith("add_edit")) AppDestination.Main 
            else AppDestination.Main
        )
    }
)
