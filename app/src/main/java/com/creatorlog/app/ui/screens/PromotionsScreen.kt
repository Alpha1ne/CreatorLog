package com.creatorlog.app.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.creatorlog.app.data.model.PaymentStatus
import com.creatorlog.app.data.model.Promotion
import com.creatorlog.app.ui.PromotionFilter
import com.creatorlog.app.ui.TrackerViewModel
import com.creatorlog.app.ui.ViewMode
import com.creatorlog.app.ui.theme.DesignSystem
import com.creatorlog.app.ui.theme.referencePalette
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PromotionsScreen(
    viewModel: TrackerViewModel,
    onNavigateToAddEdit: (Promotion?) -> Unit,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState
) {
    val dashboardStats by viewModel.statsState.collectAsState()
    val palette = referencePalette
    val promotions by viewModel.searchedPromotions.collectAsState()
    val searchQuery by viewModel.promotionSearchQuery.collectAsState()
    val viewMode by viewModel.promotionViewMode.collectAsState()
    val statusFilter by viewModel.promotionStatusFilter.collectAsState()
    
    val scope = rememberCoroutineScope()
    var showFiltersPanel by remember { mutableStateOf(false) }
    var promotionToDelete by remember { mutableStateOf<Promotion?>(null) }

    val filteredPromotions by remember(promotions, statusFilter) {
        derivedStateOf {
            when (statusFilter) {
                PromotionFilter.ALL -> promotions
                PromotionFilter.PAID -> promotions.filter { it.paymentStatus == PaymentStatus.PAID }
                PromotionFilter.PENDING -> promotions.filter { it.paymentStatus == PaymentStatus.PENDING }
                PromotionFilter.PARTIAL -> promotions.filter { it.paymentStatus == PaymentStatus.PARTIALLY_PAID }
            }
        }
    }

    val overview: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingSmall)) {
            dashboardStats?.let { stats ->
                PromotionsFinancialSummary(stats.promotionStats, Modifier.padding(horizontal = DesignSystem.ScreenPadding))
            }
            // Search Bar
            Box(modifier = Modifier.padding(DesignSystem.ScreenPadding)) {
                UnifiedSearchToolbar(
                    query = searchQuery,
                    onQueryChange = { viewModel.promotionSearchQuery.value = it },
                    placeholder = "Search promotions...",
                    showFiltersPanel = showFiltersPanel,
                    onFilterToggle = { showFiltersPanel = !showFiltersPanel },
                    viewMode = viewMode,
                    onViewModeToggle = { viewModel.promotionViewMode.value = it },
                    testTag = "promotion_search"
                )
            }

            // Filters Panel
            AnimatedVisibility(
                visible = showFiltersPanel,
                enter = expandVertically(animationSpec = tween(DesignSystem.AnimationDurationShort, easing = FastOutSlowInEasing)) + fadeIn(),
                exit = shrinkVertically(animationSpec = tween(DesignSystem.AnimationDurationShort, easing = FastOutSlowInEasing)) + fadeOut()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = DesignSystem.ScreenPadding, vertical = DesignSystem.SpacingTiny)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(DesignSystem.SpacingSmall)
                ) {
                    PromotionFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = statusFilter == filter,
                            onClick = { viewModel.promotionStatusFilter.value = filter },
                            label = {
                                Text(
                                    when (filter) {
                                        PromotionFilter.ALL -> "All"
                                        PromotionFilter.PAID -> "Paid"
                                        PromotionFilter.PENDING -> "Pending"
                                        PromotionFilter.PARTIAL -> "Partial"
                                    }
                                )
                            }
                        )
                    }
                }
            }

        }
    }

    MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(
        primary = palette.accent, onPrimary = palette.background,
        primaryContainer = palette.soft, onPrimaryContainer = palette.ink,
        background = palette.background, onBackground = palette.ink,
        surface = palette.surface, onSurface = palette.ink,
        surfaceVariant = palette.soft, onSurfaceVariant = palette.secondary,
        outline = palette.secondary, outlineVariant = palette.soft
    )) {
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = palette.background,
        topBar = {
            Column(Modifier.statusBarsPadding()) {
                LandscapeBackdrop(Modifier.fillMaxWidth().height(40.dp))
                TopAppBar(
                    windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.background),
                    title = { Text("Promotions", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(DesignSystem.IconSizeMedium))
                        }
                    },
                    actions = {
                        FilledIconButton(
                            onClick = { onNavigateToAddEdit(null) },
                            modifier = Modifier.padding(end = DesignSystem.SpacingSmall).size(48.dp).testTag("add_promotion_fab"),
                            shape = androidx.compose.foundation.shape.CircleShape
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add Promotion")
                        }
                    }
                )
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding()) {

            if (filteredPromotions.isEmpty()) {
                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 116.dp)) {
                    item(key = "promotion_overview") { overview() }
                    item(key = "promotion_empty") {
                Box(modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp).padding(DesignSystem.ScreenPadding), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (searchQuery.isBlank() && statusFilter == PromotionFilter.ALL) "No promotions recorded yet" else "No matches found",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                    }
                }
            } else {
                if (viewMode == ViewMode.LIST) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 0.dp, 
                            top = 0.dp, 
                            end = 0.dp, 
                            bottom = 116.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(DesignSystem.CardSpacing)
                    ) {
                        item(key = "promotion_overview") { overview() }
                        items(filteredPromotions, key = { it.id }, contentType = { "promotion_item" }) { promo ->
                            Box(Modifier.padding(horizontal = DesignSystem.ScreenPadding)) {
                            PromotionItem(
                                referenceStyle = true,
                                promotion = promo,
                                onClick = { onNavigateToAddEdit(promo) },
                                onDelete = { promotionToDelete = promo }
                            )
                            }
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(152.dp * LocalDensity.current.fontScale),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 0.dp, 
                            top = 0.dp, 
                            end = 0.dp, 
                            bottom = 116.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(DesignSystem.CardSpacing),
                        verticalArrangement = Arrangement.spacedBy(DesignSystem.CardSpacing)
                    ) {
                        item(key = "promotion_overview", span = { GridItemSpan(maxLineSpan) }) { overview() }
                        items(filteredPromotions, key = { it.id }, contentType = { "promotion_grid_item" }) { promo ->
                            Box(Modifier.padding(horizontal = DesignSystem.SpacingSmall)) {
                            PromotionGridItem(
                                referenceStyle = true,
                                promotion = promo,
                                onClick = { onNavigateToAddEdit(promo) },
                                onDelete = { promotionToDelete = promo }
                            )
                            }
                        }
                    }
                }
            }
        }
    }

    if (promotionToDelete != null) {
        AlertDialog(
            onDismissRequest = { promotionToDelete = null },
            title = { Text("Delete Promotion?") },
            text = { Text("Are you sure you want to permanently delete this promotion record?") },
            confirmButton = {
                Button(
                    onClick = {
                        val promo = promotionToDelete!!
                        viewModel.deletePromotion(promo)
                        promotionToDelete = null
                        scope.launch {
                            val result = snackbarHostState.showSnackbar(
                                message = "Promotion deleted",
                                actionLabel = "Undo",
                                duration = SnackbarDuration.Short
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                viewModel.undoDeletePromotion()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { promotionToDelete = null }) { Text("Cancel") }
            }
        )
    }
    }
}
