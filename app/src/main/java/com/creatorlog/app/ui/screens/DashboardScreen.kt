package com.creatorlog.app.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creatorlog.app.TrackerTab
import com.creatorlog.app.data.model.IdeaVaultEntry
import com.creatorlog.app.data.model.Reminder
import com.creatorlog.app.data.model.SongPost
import com.creatorlog.app.data.model.Promotion
import com.creatorlog.app.ui.DashboardStats
import com.creatorlog.app.ui.TrackerViewModel
import com.creatorlog.app.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    viewModel: TrackerViewModel, 
    onNavigateToAddEdit: (SongPost?) -> Unit,
    onNavigateToPromotions: () -> Unit,
    onNavigateToAddEditPromotion: (Promotion?) -> Unit,
    onNavigateToDailyStreak: () -> Unit,
    onNavigateToCalendar: () -> Unit,
    onTabSelected: (TrackerTab) -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    onReady: () -> Unit = {}
) {
    val stats by viewModel.statsState.collectAsState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(stats) {
        if (stats != null) {
            onReady()
        }
    }

    val lazyListState = rememberLazyListState()
    val density = LocalDensity.current
    val fadeAlpha by remember {
        derivedStateOf {
            if (lazyListState.firstVisibleItemIndex > 0) 1f
            else (lazyListState.firstVisibleItemScrollOffset / with(density) { 56.dp.toPx() }).coerceIn(0f, 1f)
        }
    }

    var selectedDateHub by remember { mutableStateOf<Long?>(null) }
    var hubSongs by remember { mutableStateOf<List<SongPost>>(emptyList()) }
    var hubReminders by remember { mutableStateOf<List<Reminder>>(emptyList()) }
    
    var reminderToEdit by remember { mutableStateOf<Reminder?>(null) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var showIdeaDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize().background(referencePalette.background)) {
        LazyColumn(
            state = lazyListState,
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        contentPadding = PaddingValues(
            start = DesignSystem.ScreenPadding,
            top = DesignSystem.SpacingSmall,
            end = DesignSystem.ScreenPadding,
            bottom = 140.dp // Clear the Floating Nav Bar (increased from 116dp to fix calendar button overlap)
        ),
        verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingMedium)
    ) {
        if (stats == null) {
            item {
                DashboardShimmerSkeleton()
            }
        } else if (stats!!.isLibraryEmpty) {
            item {
                WelcomeCard(onQuickAddClicked = { onNavigateToAddEdit(null) })
            }
        } else {
            val dashboardStats = stats!!
            
            // Secondary state collections moved inside LazyColumn scopes where needed
            
            // 1. Premium Hero Header
            item {
                DashboardPremiumHeroCard(
                    stats = dashboardStats,
                    onStreakClick = onNavigateToDailyStreak
                )
            }

            // 2. Productivity Summary
            item {
                ProductivitySummaryGrid(stats = dashboardStats)
            }

            // 3. Creator Calendar is removed from here

            // 4. Promotion Earnings Insight
            item {
                PromotionStatsCard(
                    stats = dashboardStats.promotionStats,
                    hasPromotions = dashboardStats.promotionStats.totalEarnings > 0,
                    onViewAll = onNavigateToPromotions,
                    onAddPromotion = { onNavigateToAddEditPromotion(null) }
                )
            }

            // 5. Quick Actions
            item {
                QuickActionsHub(
                    onAddSong = { onNavigateToAddEdit(null) },
                    onAddIdea = { showIdeaDialog = true },
                    onAddReminder = {
                        reminderToEdit = null
                        selectedDateHub = System.currentTimeMillis()
                        showReminderDialog = true
                    },
                    onOpenCalendar = onNavigateToCalendar
                )
            }
            
            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }


    // Hub Bottom Sheet
    if (selectedDateHub != null) {
        DayDetailBottomSheet(
            selectedDate = selectedDateHub!!,
            songs = hubSongs,
            reminders = hubReminders,
            onDismiss = { selectedDateHub = null },
            onAddReminder = { 
                reminderToEdit = null
                showReminderDialog = true 
            },
            onEditReminder = { 
                reminderToEdit = it
                showReminderDialog = true 
            },
            onDeleteReminder = { reminder ->
                viewModel.deleteReminder(reminder)
                selectedDateHub = null
                scope.launch {
                    val result = snackbarHostState.showSnackbar(
                        message = "Reminder deleted",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoDeleteReminder()
                    }
                }
            },
            onOpenSong = { onNavigateToAddEdit(it); selectedDateHub = null }
        )
    }

    // Reminder Edit Dialog
    if (showReminderDialog) {
        ReminderEditDialog(
            reminder = reminderToEdit,
            initialDate = selectedDateHub ?: System.currentTimeMillis(),
            onDismiss = { showReminderDialog = false },
            onSave = { title, note, time, notify, repeat ->
                if (reminderToEdit == null) {
                    viewModel.addReminder(title, note, selectedDateHub!!, time, notify, null, repeat)
                    scope.launch { snackbarHostState.showSnackbar("Reminder created") }
                } else {
                    viewModel.updateReminder(reminderToEdit!!.id, title, note, selectedDateHub!!, time, notify, null, reminderToEdit!!.createdAt, repeat)
                    scope.launch { snackbarHostState.showSnackbar("Reminder updated") }
                }
                showReminderDialog = false
                selectedDateHub = null // Close hub to refresh
            }
        )
    }

    // Idea Dialog
    if (showIdeaDialog) {
        IdeaFormDialog(
            onDismiss = { showIdeaDialog = false },
            onSave = { title, content, category, color, isPosted ->
                viewModel.addIdea(title, content, category, color, isPosted)
                showIdeaDialog = false
                scope.launch { snackbarHostState.showSnackbar("Idea created") }
            }
        )
    }

    // Soft fade overlay at top edge of Dashboard content area (fades in as user scrolls)
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .alpha(fadeAlpha)
            .background(
                brush = Brush.verticalGradient(
                    0f to referencePalette.background,
                    0.45f to referencePalette.background.copy(alpha = 0.85f),
                    1f to referencePalette.background.copy(alpha = 0f)
                )
            )
    )
    }
}

@Composable
fun WelcomeCard(onQuickAddClicked: () -> Unit) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("welcome_card"),
        shape = RoundedCornerShape(DesignSystem.CornerRadiusLarge),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.1f)
        )
    ) {
        Column(
            modifier = Modifier.padding(DesignSystem.CardPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingMedium)
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(DesignSystem.IconSizeExtraLarge)
            )
            Text(
                text = "Welcome to CreatorLog",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Start by recording your first piece of content to see your library grow!",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onQuickAddClicked,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(DesignSystem.CornerRadiusSmall)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(DesignSystem.SpacingSmall))
                Text("Add First Content")
            }
        }
    }
}

@Composable
fun DashboardShimmerSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingMedium)) {
        ShimmerCard(height = 140.dp) // Hero
        Row(horizontalArrangement = Arrangement.spacedBy(DesignSystem.SpacingMedium)) {
            ShimmerCard(modifier = Modifier.weight(1f), height = 70.dp)
            ShimmerCard(modifier = Modifier.weight(1f), height = 70.dp)
            ShimmerCard(modifier = Modifier.weight(1f), height = 70.dp)
        }
        ShimmerCard(height = 240.dp) // Promotion Earnings
        ShimmerCard(height = 120.dp) // Quick Actions
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardPremiumHeroCard(stats: DashboardStats, onStreakClick: () -> Unit) {
    val palette = referencePalette
    val minimumCardWidth = 140.dp * LocalDensity.current.fontScale
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(getTimeGreeting(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, color = palette.ink)
            Text("Keep creating, keep growing! ✨", style = MaterialTheme.typography.bodyMedium, color = palette.secondary)
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), maxItemsInEachRow = 2) {
            Surface(Modifier.weight(1f).widthIn(min = minimumCardWidth).heightIn(min = 94.dp), shape = RoundedCornerShape(24.dp), color = palette.surface, contentColor = palette.ink, shadowElevation = 3.dp, border = BorderStroke(1.dp, palette.edge)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Default.PlayArrow, null, Modifier.size(36.dp).background(palette.soft, CircleShape).padding(7.dp), tint = palette.accent)
                    Column {
                        AnimatedContent(
                            targetState = stats.postedSongsCount,
                            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                            label = "published_count"
                        ) { count -> Text(count.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
                        Text("Posts Published", style = MaterialTheme.typography.labelMedium, color = palette.secondary)
                    }
                }
            }
            Surface(onClick = onStreakClick, modifier = Modifier.weight(1f).widthIn(min = minimumCardWidth).heightIn(min = 94.dp), shape = RoundedCornerShape(24.dp), color = palette.surface, contentColor = palette.ink, shadowElevation = 3.dp, border = BorderStroke(1.dp, palette.edge)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Default.Whatshot, null, Modifier.size(36.dp).background(palette.soft, CircleShape).padding(7.dp), tint = palette.accent)
                    Text("${stats.currentStreak} Day Streak", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

private fun getTimeGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 0..11 -> "Good Morning"
        in 12..16 -> "Good Afternoon"
        else -> "Good Evening"
    }
}

@Composable
fun SectionTitle(title: String, icon: ImageVector) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DesignSystem.SpacingSmall),
        modifier = Modifier.padding(vertical = DesignSystem.SpacingTiny)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductivitySummaryGrid(stats: DashboardStats) {
    val metrics = remember(stats) {
        listOf(
            "Total Content" to stats.totalSongs,
            "Ideas" to (stats.postedIdeasCount + stats.pendingIdeasCount),
            "Tasks" to stats.totalReminders,
            "Posted" to stats.postedSongsCount,
            "Scheduled" to stats.scheduledSongsCount,
            "Duplicates" to stats.duplicateSongsCount
        )
    }

    val palette = referencePalette
    val icons = listOf(Icons.Default.Layers, Icons.Default.Lightbulb, Icons.Default.Done, Icons.Default.PlayArrow, Icons.Default.CalendarMonth, Icons.Default.ContentCopy)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Daily Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = palette.ink)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
        val minimumCell = 94.dp * LocalDensity.current.fontScale
        val columns = if (maxWidth >= minimumCell * 3 + 16.dp) 3 else if (maxWidth >= minimumCell * 2 + 8.dp) 2 else 1
        val cellWidth = (maxWidth - 8.dp * (columns - 1)) / columns
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = columns
        ) {
            metrics.forEachIndexed { index, (label, value) ->
                Surface(Modifier.width(cellWidth).heightIn(min = 72.dp), shape = RoundedCornerShape(18.dp), color = palette.surface, contentColor = palette.ink, shadowElevation = 2.dp, border = BorderStroke(1.dp, palette.edge)) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Icon(icons[index], null, Modifier.size(28.dp).background(palette.soft, CircleShape).padding(5.dp), tint = palette.accent)
                            AnimatedContent(
                                targetState = value,
                                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                                label = "summary_value"
                            ) { number -> Text(number.toString(), style = MaterialTheme.typography.titleMedium) }
                        }
                        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.secondary)
                    }
                }
            }
        }
    }
}
}

@Composable
fun TodayAgendaSection(
    todaySongs: List<SongPost>,
    todayReminders: List<Reminder>,
    pendingIdeasCount: Int,
    ideas: List<IdeaVaultEntry>,
    onOpenSong: (SongPost) -> Unit,
    onOpenReminders: () -> Unit,
    onOpenPlanner: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingMedium)) {
        SectionTitle(title = "Today's Agenda", icon = Icons.AutoMirrored.Filled.EventNote)

        if (todaySongs.isEmpty() && todayReminders.isEmpty() && pendingIdeasCount == 0) {
            PremiumEmptyState(
                icon = Icons.Default.DoneAll,
                title = "All clear for today!",
                subtitle = "Enjoy your free time or start planning your next post."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingSmall)) {
                // Today's Songs
                todaySongs.forEach { song ->
                    AgendaItem(
                        title = song.title,
                        subtitle = "Scheduled Content",
                        icon = Icons.Default.AutoAwesome,
                        color = StatusPosted,
                        onClick = { onOpenSong(song) }
                    )
                }

                // Today's Reminders
                todayReminders.forEach { reminder ->
                    AgendaItem(
                        title = reminder.title,
                        subtitle = "Reminder",
                        icon = Icons.Default.Notifications,
                        color = StatusReminder,
                        onClick = onOpenReminders
                    )
                }

                // Pending Ideas
                if (pendingIdeasCount > 0) {
                    val displayIdeas = ideas.filter { !it.isPosted }.take(3)
                    displayIdeas.forEach { idea ->
                        AgendaItem(
                            title = idea.title,
                            subtitle = "Idea in Workspace",
                            icon = Icons.Default.Lightbulb,
                            color = MaterialTheme.colorScheme.primary,
                            onClick = onOpenPlanner
                        )
                    }
                    if (pendingIdeasCount > 3) {
                        TextButton(
                            onClick = onOpenPlanner,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text("View all ${pendingIdeasCount} ideas")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AgendaItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(DesignSystem.CornerRadiusLarge),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(DesignSystem.BorderThickness, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(DesignSystem.CardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DesignSystem.SpacingLarge)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(color.copy(alpha = 0.1f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(text = subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickActionsHub(
    onAddSong: () -> Unit,
    onAddIdea: () -> Unit,
    onAddReminder: () -> Unit,
    onOpenCalendar: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Quick Actions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = referencePalette.ink)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 4) {
            ActionCard("Add Content", Icons.Default.AddCircle, referencePalette.accent, onAddSong, Modifier.weight(1f).widthIn(min = 72.dp * LocalDensity.current.fontScale))
            ActionCard("New Idea", Icons.Default.Lightbulb, referencePalette.accent, onAddIdea, Modifier.weight(1f).widthIn(min = 72.dp * LocalDensity.current.fontScale))
            ActionCard("Reminder", Icons.Default.NotificationsActive, referencePalette.accent, onAddReminder, Modifier.weight(1f).widthIn(min = 72.dp * LocalDensity.current.fontScale))
            ActionCard("Calendar", Icons.Default.CalendarMonth, referencePalette.accent, onOpenCalendar, Modifier.weight(1f).widthIn(min = 72.dp * LocalDensity.current.fontScale))
        }
    }
}

@Composable
fun ActionCard(title: String, icon: ImageVector, color: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val container by animateColorAsState(
        if (isPressed) referencePalette.soft else referencePalette.surface,
        tween(DesignSystem.AnimationDurationShort), label = "quick_action_press"
    )
    Surface(
        onClick = onClick, modifier = modifier.heightIn(min = 80.dp),
        shape = RoundedCornerShape(22.dp), color = container, contentColor = referencePalette.ink, shadowElevation = 3.dp, border = BorderStroke(1.dp, referencePalette.edge), interactionSource = interactionSource
    ) {
        Column(Modifier.padding(horizontal = 6.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(26.dp))
            Text(title, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
        }
    }
}
