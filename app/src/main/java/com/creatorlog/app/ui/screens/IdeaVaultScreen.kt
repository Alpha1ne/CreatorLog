package com.creatorlog.app.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.*
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.creatorlog.app.TrackerTab
import com.creatorlog.app.data.model.IdeaVaultEntry
import com.creatorlog.app.ui.IdeaFilter
import com.creatorlog.app.ui.TrackerViewModel
import com.creatorlog.app.ui.ViewMode
import com.creatorlog.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

val IdeaLabelColors = listOf(
    Color.Transparent, // No color
    StatusReminder, // Red
    StatusScheduled, // Orange
    Color(0xFFFDD835), // Yellow
    StatusPosted, // Green
    AccentAzure, // Cyan/Blue
    SecondaryPurple, // Purple
    StatusDuplicate, // Pink -> Duplicate color
    Color(0xFF64748B), // Gray -> Standard Secondary Text
)

val IdeaCategories = listOf(
    "Reel",
    "Post",
    "Story",
    "Caption",
    "Track",
    "Content Plan",
    "Random Idea"
)

@Composable
private fun getCategoryIcon(category: String?): androidx.compose.ui.graphics.vector.ImageVector {
    return when (category) {
        "Reel" -> Icons.Default.Movie
        "Post" -> Icons.Default.Photo
        "Story" -> Icons.Default.AutoAwesome
        "Caption" -> Icons.AutoMirrored.Filled.Article
        "Track" -> Icons.Default.MusicNote
        "Content Plan" -> Icons.Default.CalendarMonth
        "Random Idea" -> Icons.Default.Lightbulb
        else -> Icons.Default.Lightbulb
    }
}

@Composable
private fun PlannerPresentation(enabled: Boolean = true, content: @Composable () -> Unit) {
    if (!enabled) {
        content()
        return
    }
    val palette = referencePalette
    MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(
        primary = palette.accent, onPrimary = palette.background,
        primaryContainer = palette.soft, onPrimaryContainer = palette.ink,
        background = palette.background, onBackground = palette.ink,
        surface = palette.surface, onSurface = palette.ink,
        surfaceVariant = palette.soft, onSurfaceVariant = palette.secondary,
        outline = palette.secondary, outlineVariant = palette.edge
    ), content = content)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun IdeaVaultScreen(
    viewModel: TrackerViewModel, 
    onTabSelected: (TrackerTab) -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val ideas by viewModel.searchedIdeas.collectAsState()
    val allIdeas by viewModel.allIdeas.collectAsState()
    val searchQuery by viewModel.ideasSearchQuery.collectAsState()
    val currentFilter by viewModel.ideasFilter.collectAsState()
    val haptic = LocalHapticFeedback.current
    
    val context = LocalContext.current
    val sharedPrefs = remember { context.getSharedPreferences("vof_settings", android.content.Context.MODE_PRIVATE) }
    var viewMode by rememberSaveable { 
        mutableStateOf(ViewMode.entries[sharedPrefs.getInt("planner_view_mode", 0)]) 
    }
    var showFiltersPanel by rememberSaveable { mutableStateOf(true) }

    val lazyStaggeredGridState = rememberLazyStaggeredGridState()

    var isInitialLoading by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        if (isInitialLoading) {
            isInitialLoading = false
        }
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var ideaToEdit by remember { mutableStateOf<IdeaVaultEntry?>(null) }
    var ideaToDelete by remember { mutableStateOf<IdeaVaultEntry?>(null) }

    PlannerPresentation {
    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            // Unified Search Toolbar Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = DesignSystem.ScreenPadding, end = DesignSystem.ScreenPadding, top = DesignSystem.ScreenPadding, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UnifiedSearchToolbar(
                    query = searchQuery,
                    onQueryChange = { viewModel.ideasSearchQuery.value = it },
                    placeholder = "Search ideas, categories...",
                    showFiltersPanel = showFiltersPanel,
                    onFilterToggle = { showFiltersPanel = !showFiltersPanel },
                    viewMode = viewMode,
                    onViewModeToggle = { newMode ->
                        viewMode = newMode
                        sharedPrefs.edit { putInt("planner_view_mode", newMode.ordinal) }
                    },
                    testTag = "ideas_search_input"
                )
            }

            // Controls Row (Filter Chips & View Mode Toggle)
            AnimatedVisibility(visible = showFiltersPanel) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = DesignSystem.ScreenPadding),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Filter Chips (Scrollable)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(DesignSystem.SpacingSmall),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IdeaFilter.entries.forEach { filter ->
                            val count by produceState<Int>(initialValue = 0, allIdeas, filter) {
                                value = withContext(Dispatchers.Default) {
                                    when (filter) {
                                        IdeaFilter.ALL -> allIdeas?.size ?: 0
                                        IdeaFilter.PENDING -> allIdeas?.count { !it.isPosted } ?: 0
                                        IdeaFilter.POSTED -> allIdeas?.count { it.isPosted } ?: 0
                                    }
                                }
                            }
                            FilterChip(
                                selected = currentFilter == filter,
                                onClick = { viewModel.ideasFilter.value = filter },
                                label = { 
                                    Text(
                                        text = "${filter.name.lowercase().replaceFirstChar { it.uppercase() }} ($count)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (currentFilter == filter) FontWeight.Bold else FontWeight.Medium
                                    ) 
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                shape = RoundedCornerShape(DesignSystem.CornerRadiusChip),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = currentFilter == filter,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                    selectedBorderColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(DesignSystem.SpacingNormal))

            if (allIdeas == null && isInitialLoading) {
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Adaptive(152.dp * LocalDensity.current.fontScale),
                    contentPadding = PaddingValues(DesignSystem.ScreenPadding, DesignSystem.SpacingSmall, DesignSystem.ScreenPadding, 120.dp),
                    horizontalArrangement = Arrangement.spacedBy(DesignSystem.CardSpacing),
                    verticalItemSpacing = DesignSystem.CardSpacing
                ) {
                    items(6, key = { it }, contentType = { "shimmer" }) { ShimmerCard(height = (150..250).random().dp) }
                }
            } else {
                val isActive by remember { derivedStateOf { searchQuery.isNotEmpty() || currentFilter != IdeaFilter.ALL } }
                if (ideas.isEmpty()) {
                    EmptyIdeasState(
                        isSearchActive = isActive,
                        onAddFirst = { showAddDialog = true }
                    )
                } else {
                    if (viewMode == ViewMode.LIST) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(DesignSystem.ScreenPadding, DesignSystem.SpacingSmall, DesignSystem.ScreenPadding, 120.dp),
                            verticalArrangement = Arrangement.spacedBy(DesignSystem.CardSpacing)
                        ) {
                            items(
                                items = ideas,
                                key = { it.id },
                                contentType = { "idea_card" }
                            ) { idea ->
                                IdeaCard(
                                    idea = idea,
                                    onClick = { ideaToEdit = idea },
                                    onPinToggle = { 
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.togglePin(idea) 
                                    },
                                    onDelete = { ideaToDelete = idea }
                                )
                            }
                        }
                    } else {
                        LazyVerticalStaggeredGrid(
                            columns = StaggeredGridCells.Adaptive(152.dp * LocalDensity.current.fontScale),
                            state = lazyStaggeredGridState,
                            modifier = Modifier.fillMaxSize().testTag("planner_grid"),
                            contentPadding = PaddingValues(DesignSystem.ScreenPadding, DesignSystem.SpacingSmall, DesignSystem.ScreenPadding, 120.dp),
                            horizontalArrangement = Arrangement.spacedBy(DesignSystem.CardSpacing),
                            verticalItemSpacing = DesignSystem.CardSpacing
                        ) {
                            items(
                                items = ideas,
                                key = { it.id },
                                contentType = { "idea_grid_card" }
                            ) { idea ->
                                IdeaGridCard(
                                    idea = idea,
                                    onClick = { ideaToEdit = idea },
                                    onPinToggle = { 
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.togglePin(idea) 
                                    },
                                    onDelete = { ideaToDelete = idea }
                                )
                            }
                        }
                    }
                }
            }
        }

        CreatorLogFAB(
            onClick = { showAddDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding() // Account for system navigation bar
                .padding(end = 20.dp, bottom = 116.dp) // Clear the Floating Nav Bar (95dp) + visual gap (21dp)
                .testTag("add_idea_fab"),
            contentDescription = "Add Idea"
        )
    }

    if (showAddDialog) {
        val scope = rememberCoroutineScope()
        IdeaFormDialog(
            referenceStyle = true,
            onDismiss = { showAddDialog = false },
            onSave = { title, content, category, color, isPosted ->
                viewModel.addIdea(title, content, category, color, isPosted)
                showAddDialog = false
                scope.launch { snackbarHostState.showSnackbar("Idea created") }
            }
        )
    }

    if (ideaToEdit != null) {
        val scope = rememberCoroutineScope()
        IdeaFormDialog(
            referenceStyle = true,
            editingIdea = ideaToEdit,
            onDismiss = { ideaToEdit = null },
            onSave = { title, content, category, color, isPosted ->
                ideaToEdit?.let {
                    viewModel.updateIdea(it.id, title, content, category, color, isPosted, it.isPinned, it.createdAt)
                }
                ideaToEdit = null
                scope.launch { snackbarHostState.showSnackbar("Idea updated") }
            }
        )
    }

    if (ideaToDelete != null) {
        val scope = rememberCoroutineScope()
        AlertDialog(
            onDismissRequest = { ideaToDelete = null },
            title = { Text("Delete Idea?") },
            text = { Text("Are you sure you want to permanently delete this idea from your planner?") },
            confirmButton = {
                Button(
                    onClick = {
                        val idea = ideaToDelete!!
                        viewModel.deleteIdea(idea)
                        ideaToDelete = null
                        scope.launch {
                            val result = snackbarHostState.showSnackbar(
                                message = "Idea deleted",
                                actionLabel = "Undo",
                                duration = SnackbarDuration.Short
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                viewModel.undoDeleteIdea()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { ideaToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun IdeaCard(
    idea: IdeaVaultEntry,
    onClick: () -> Unit,
    onPinToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val dateText = remember(idea.updatedAt) {
        val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
        sdf.format(Date(idea.updatedAt))
    }

    val palette = referencePalette
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("idea_card_${idea.id}"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        border = BorderStroke(
            width = DesignSystem.BorderThickness,
            color = palette.edge
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Left Accent Strip
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(
                        if (idea.color != null) Color(idea.color) 
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                    )
            )

            Column(modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 16.dp)) {
                // Top Row: Category & Status & Pin
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(DesignSystem.SpacingSmall),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        CategoryBadge(category = idea.category, color = idea.color)
                        StatusBadge(isPosted = idea.isPosted)
                    }
                    
                    IconButton(
                        onClick = onPinToggle,
                        modifier = Modifier.size(48.dp).semantics { stateDescription = if (idea.isPinned) "Pinned" else "Not pinned" }
                    ) {
                        Icon(
                            imageVector = if (idea.isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                            contentDescription = "Pin",
                            tint = if (idea.isPinned) MaterialTheme.colorScheme.primary else palette.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Middle: Title & Description
                Text(
                    text = idea.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (idea.isPosted) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (idea.isPosted) palette.secondary else palette.ink
                )

                if (idea.content.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = idea.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.secondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Bottom: Metadata & Actions
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Modified $dateText",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondary
                    )
                    
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun IdeaGridCard(
    idea: IdeaVaultEntry,
    onClick: () -> Unit,
    onPinToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val dateText = remember(idea.updatedAt) {
        val sdf = SimpleDateFormat("dd MMM", Locale.getDefault())
        sdf.format(Date(idea.updatedAt))
    }

    val palette = referencePalette
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("idea_grid_card_${idea.id}"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        border = BorderStroke(
            width = DesignSystem.BorderThickness,
            color = palette.edge
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Left Accent Strip
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(
                        if (idea.color != null) Color(idea.color) 
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                    )
            )

            Column(modifier = Modifier.padding(16.dp)) {
                // Top Row: Icon & Pin
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(
                                color = if (idea.color != null) Color(idea.color).copy(alpha = 0.1f) 
                                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            getCategoryIcon(idea.category),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (idea.color != null) Color(idea.color) else MaterialTheme.colorScheme.primary
                        )
                    }
                    
                    IconButton(
                        onClick = onPinToggle,
                        modifier = Modifier.size(48.dp).semantics { stateDescription = if (idea.isPinned) "Pinned" else "Not pinned" }
                    ) {
                        Icon(
                            imageVector = if (idea.isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                            contentDescription = "Pin",
                            tint = if (idea.isPinned) MaterialTheme.colorScheme.primary else palette.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Middle: Title
                Text(
                    text = idea.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (idea.isPosted) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (idea.isPosted) palette.secondary else palette.ink
                )

                if (idea.content.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = idea.content,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondary,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Bottom: Status & Date
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(if (idea.isPosted) StatusPosted else StatusScheduled, CircleShape)
                        )
                        Text(
                            text = dateText,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondary
                        )
                    }
                    
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryBadge(category: String?, color: Long?) {
    Surface(
        color = if (color != null) Color(color).copy(alpha = 0.1f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(DesignSystem.CornerRadiusBadge),
        modifier = Modifier.heightIn(min = 28.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                getCategoryIcon(category),
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = if (color != null) Color(color) else MaterialTheme.colorScheme.primary
            )
            Text(
                text = category ?: "Idea",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun StatusBadge(isPosted: Boolean) {
    val color = if (isPosted) creatorLogStatusColors.success else creatorLogStatusColors.warning
    Surface(
        color = color.copy(alpha = 0.1f),
        shape = RoundedCornerShape(DesignSystem.CornerRadiusBadge),
        modifier = Modifier.heightIn(min = 28.dp)
    ) {
        Text(
            text = if (isPosted) "Posted" else "Pending",
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = color
        )
    }
}

@Composable
fun EmptyIdeasState(isSearchActive: Boolean, onAddFirst: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().padding(DesignSystem.SpacingXXLarge), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingLarge)
        ) {
            Surface(
                modifier = Modifier.size(80.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.05f),
                shape = CircleShape
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isSearchActive) Icons.Default.SearchOff else Icons.Outlined.Lightbulb,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    )
                }
            }
            
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingTiny)) {
                Text(
                    text = if (isSearchActive) "No ideas found" else "Workspace Empty",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (isSearchActive) "Try different keywords or reset filters." 
                           else "Capture your next big idea. Start planning your creative journey here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = DesignSystem.SpacingMedium)
                )
            }
            
            if (!isSearchActive) {
                Spacer(modifier = Modifier.height(DesignSystem.SpacingSmall))
                Button(
                    onClick = onAddFirst,
                    shape = RoundedCornerShape(DesignSystem.CornerRadiusMedium)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(DesignSystem.SpacingSmall))
                    Text("New Idea")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun IdeaFormDialog(
    editingIdea: IdeaVaultEntry? = null,
    onDismiss: () -> Unit,
    onSave: (title: String, content: String, category: String?, color: Long?, isPosted: Boolean) -> Unit,
    referenceStyle: Boolean = false
) {
    var title by remember { mutableStateOf(editingIdea?.title ?: "") }
    var content by remember { mutableStateOf(editingIdea?.content ?: "") }
    var category by remember { mutableStateOf(editingIdea?.category ?: IdeaCategories.first()) }
    var isCustomCategory by remember { mutableStateOf(editingIdea?.category != null && editingIdea.category !in IdeaCategories) }
    var customCategory by remember { mutableStateOf(if (isCustomCategory) editingIdea?.category ?: "" else "") }
    var selectedColor by remember { mutableStateOf(editingIdea?.color?.let { Color(it) } ?: IdeaLabelColors.first()) }
    var isPosted by remember { mutableStateOf(editingIdea?.isPosted ?: false) }

    val createdDateText = remember(editingIdea) {
        editingIdea?.let {
            SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(it.createdAt))
        }
    }

    PlannerPresentation(enabled = referenceStyle) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (referenceStyle) MaterialTheme.colorScheme.surface else AlertDialogDefaults.containerColor,
        tonalElevation = if (referenceStyle) 0.dp else AlertDialogDefaults.TonalElevation,
        title = {
            Text(
                text = if (editingIdea == null) "New Idea" else "Edit Idea",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = if (referenceStyle) FontWeight.SemiBold else FontWeight.Bold
            )
        },
        shape = RoundedCornerShape(DesignSystem.CornerRadiusLarge),
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingLarge)
            ) {
                if (createdDateText != null) {
                    Text(
                        text = "Created on $createdDateText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // UI FIX: Guaranteed visible borders using onSurfaceVariant for high contrast
                val textFieldColors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    errorBorderColor = MaterialTheme.colorScheme.error,
                    focusedLabelColor = MaterialTheme.colorScheme.primary,
                    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(if (referenceStyle) 16.dp else DesignSystem.CornerRadiusSmall),
                    colors = textFieldColors
                )

                Column(verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingTiny)) {
                    OutlinedTextField(
                        value = content,
                        onValueChange = { if (it.length <= 1000) content = it },
                        label = { Text("Idea details...") },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                        shape = RoundedCornerShape(if (referenceStyle) 16.dp else DesignSystem.CornerRadiusSmall),
                        colors = textFieldColors
                    )
                    Text(
                        text = "${content.length}/1000",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.align(Alignment.End).padding(top = 2.dp),
                        color = if (content.length > 900) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Category Selection
                Column(verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingSmall)) {
                    Text("Category", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    var categoryExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(
                        expanded = categoryExpanded,
                        onExpandedChange = { categoryExpanded = !categoryExpanded }
                    ) {
                        OutlinedTextField(
                            value = if (isCustomCategory) "Custom: $customCategory" else category,
                            onValueChange = {},
                            readOnly = true,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                            shape = RoundedCornerShape(if (referenceStyle) 16.dp else DesignSystem.CornerRadiusSmall),
                            colors = textFieldColors
                        )
                        ExposedDropdownMenu(
                            expanded = categoryExpanded,
                            onDismissRequest = { categoryExpanded = false }
                        ) {
                            IdeaCategories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { 
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(getCategoryIcon(cat), contentDescription = null, modifier = Modifier.size(DesignSystem.IconSizeSmall), tint = MaterialTheme.colorScheme.primary)
                                            Spacer(modifier = Modifier.width(DesignSystem.SpacingNormal))
                                            Text(cat)
                                        }
                                    },
                                    onClick = {
                                        category = cat
                                        isCustomCategory = false
                                        categoryExpanded = false
                                    }
                                )
                            }
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                                text = { Text("Custom...") },
                                onClick = {
                                    isCustomCategory = true
                                    categoryExpanded = false
                                }
                            )
                        }
                    }

                    if (isCustomCategory) {
                        val density = LocalDensity.current
                        var labelHeightPx by remember { mutableIntStateOf(0) }
                        // Material3 reserves 8sp above the outline; wrapped labels need more room.
                        val labelOverflow = with(density) {
                            (labelHeightPx / 2f - 8.sp.toPx()).coerceAtLeast(0f).toDp()
                        }
                        OutlinedTextField(
                            value = customCategory,
                            onValueChange = { customCategory = it },
                            label = {
                                Text("Custom Category Name", onTextLayout = { labelHeightPx = it.size.height })
                            },
                            modifier = Modifier.fillMaxWidth().padding(top = labelOverflow),
                            singleLine = true,
                            shape = RoundedCornerShape(if (referenceStyle) 16.dp else DesignSystem.CornerRadiusSmall),
                            colors = textFieldColors
                        )
                    }
                }

                // Color Selection
                Column(verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingSmall)) {
                    Text("Color Label", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        IdeaLabelColors.chunked(3).forEach { swatchRow ->
                            Row(horizontalArrangement = Arrangement.spacedBy(DesignSystem.SpacingSmall)) {
                                swatchRow.forEach { color ->
                                    val isSelected = selectedColor == color
                                    val label = listOf("No colour", "Red", "Orange", "Yellow", "Green", "Blue", "Purple", "Pink", "Gray")[IdeaLabelColors.indexOf(color)]
                                    val foreground = if (color == Color.Transparent) MaterialTheme.colorScheme.onSurface else if (color.luminance() > 0.45f) Color.Black else Color.White
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .semantics { contentDescription = label; selected = isSelected; role = Role.Button }
                                            .clip(CircleShape)
                                            .background(if (color == Color.Transparent) MaterialTheme.colorScheme.surfaceVariant else color)
                                            .border(
                                                width = if (isSelected) 3.dp else 0.dp,
                                                color = if (isSelected) foreground else Color.Transparent,
                                                shape = CircleShape
                                            )
                                            .clickable { selectedColor = color },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = foreground
                                            )
                                        } else if (color == Color.Transparent) {
                                            Icon(
                                                imageVector = Icons.Default.Block,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Posted Checkbox
                val haptic = LocalHapticFeedback.current
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = DesignSystem.SpacingSmall)
                        .clickable { 
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            isPosted = !isPosted 
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isPosted,
                        onCheckedChange = { isPosted = it }
                    )
                    Spacer(modifier = Modifier.width(DesignSystem.SpacingSmall))
                    Text("Posted to Instagram", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                }
            }
        },
        confirmButton = {
            val haptic = LocalHapticFeedback.current
            Button(
                onClick = { 
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val finalCategory = if (isCustomCategory) customCategory.ifBlank { "Custom" } else category
                    onSave(title, content, finalCategory, if (selectedColor == Color.Transparent) null else selectedColor.toArgb().toLong(), isPosted) 
                },
                enabled = title.isNotBlank() && content.isNotBlank(),
                shape = RoundedCornerShape(if (referenceStyle) 16.dp else DesignSystem.CornerRadiusSmall)
            ) {
                Text("Save to Workspace")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
    }
}
