package com.creatorlog.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.creatorlog.app.ui.ViewMode
import com.creatorlog.app.ui.theme.DesignSystem

@Composable
fun Modifier.workspacePressAnimation() = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) DesignSystem.PressScale else 1f,
        animationSpec = tween(DesignSystem.AnimationDurationShort, easing = FastOutSlowInEasing),
        label = "press_scale"
    )
    this.scale(scale)
}

fun Modifier.shimmerEffect(): Modifier = composed {
    val base = MaterialTheme.colorScheme.surfaceVariant
    val highlight = MaterialTheme.colorScheme.surface
    val durationScale = rememberCoroutineScope().coroutineContext[MotionDurationScale]
    if (durationScale?.scaleFactor == 0f) {
        background(base)
    } else {
        val transition = rememberInfiniteTransition(label = "loading_shimmer")
        val progress = transition.animateFloat(
            initialValue = -1f,
            targetValue = 2f,
            animationSpec = infiniteRepeatable(
                animation = tween(DesignSystem.ShimmerDuration, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "shimmer_position"
        )
        drawBehind {
            // Read animation in the draw phase, avoiding per-frame recomposition.
            val bandWidth = size.width.coerceAtLeast(1f)
            val x = bandWidth * progress.value
            drawRect(base)
            drawRect(
                Brush.linearGradient(
                    colors = listOf(base, highlight.copy(alpha = 0.65f), base),
                    start = Offset(x - bandWidth, 0f),
                    end = Offset(x, size.height)
                )
            )
        }
    }
}

@Composable
fun PremiumEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val scrollModifier = if (constraints.hasBoundedHeight) {
            Modifier.verticalScroll(rememberScrollState())
        } else Modifier
        Column(
            modifier = scrollModifier
                .widthIn(max = 400.dp)
                .fillMaxWidth()
                .padding(DesignSystem.SpacingXLarge),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingMedium)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(DesignSystem.IconSizeLarge)
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingSmall)
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            if (actionLabel != null && onAction != null) {
                Button(
                    onClick = onAction,
                    modifier = Modifier.heightIn(min = DesignSystem.MinimumTouchTarget),
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(
                        horizontal = DesignSystem.SpacingLarge,
                        vertical = DesignSystem.SpacingNormal
                    )
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(DesignSystem.SpacingSmall))
                    Text(actionLabel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun ShimmerCard(
    modifier: Modifier = Modifier,
    height: androidx.compose.ui.unit.Dp = 120.dp
) {
    Surface(
        modifier = modifier.fillMaxWidth().height(height),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Box(Modifier.fillMaxSize().shimmerEffect())
    }
}

@Composable
fun UnifiedSearchToolbar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    showFiltersPanel: Boolean,
    onFilterToggle: () -> Unit,
    viewMode: ViewMode,
    onViewModeToggle: (ViewMode) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth()
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
    ) {
        // Keep the text field usable alongside three full-size controls. Use a second
        // row on phones or at large font scales instead of shrinking tap targets.
        if (maxWidth < DesignSystem.SearchToolbarInlineWidth || fontScale > 1.3f) {
            Column(verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingTiny)) {
                SearchField(query, onQueryChange, placeholder, Modifier.fillMaxWidth())
                SearchActions(
                    showFiltersPanel, onFilterToggle, viewMode, onViewModeToggle,
                    Modifier.align(Alignment.End)
                )
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DesignSystem.SpacingSmall)
            ) {
                SearchField(query, onQueryChange, placeholder, Modifier.weight(1f))
                SearchActions(showFiltersPanel, onFilterToggle, viewMode, onViewModeToggle)
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = if (focused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        animationSpec = tween(DesignSystem.AnimationDurationShort),
        label = "search_focus"
    )
    Surface(
        modifier = modifier.heightIn(min = DesignSystem.MinimumTouchTarget),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(DesignSystem.BorderThickness, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(start = DesignSystem.SpacingNormal),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(DesignSystem.IconSizeSmall)
            )
            Spacer(Modifier.width(DesignSystem.SpacingSmall))
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.weight(1f)
                    .onFocusChanged { focused = it.isFocused }
                    .semantics { contentDescription = placeholder }
                    .padding(vertical = DesignSystem.SpacingNormal),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                placeholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    }
                }
            )
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(DesignSystem.MinimumTouchTarget)
                ) {
                    Icon(Icons.Default.Clear, contentDescription = "Clear", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else Spacer(Modifier.width(DesignSystem.SpacingNormal))
        }
    }
}

@Composable
private fun SearchActions(
    showFiltersPanel: Boolean,
    onFilterToggle: () -> Unit,
    viewMode: ViewMode,
    onViewModeToggle: (ViewMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val filterColor by animateColorAsState(
        targetValue = if (showFiltersPanel) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        animationSpec = tween(DesignSystem.AnimationDurationShort),
        label = "filter_selection"
    )
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = onFilterToggle,
            modifier = Modifier.size(DesignSystem.MinimumTouchTarget)
                .background(filterColor, MaterialTheme.shapes.small)
                .semantics { stateDescription = if (showFiltersPanel) "Expanded" else "Collapsed" }
        ) {
            Icon(
                if (showFiltersPanel) Icons.Default.FilterListOff else Icons.Default.FilterList,
                contentDescription = "Toggle Filters",
                tint = if (showFiltersPanel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(DesignSystem.IconSizeMedium)
            )
        }
        Spacer(Modifier.width(DesignSystem.SpacingSmall))
        Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceVariant) {
            Row {
                ViewModeIcon(Icons.AutoMirrored.Filled.List, "List view", viewMode == ViewMode.LIST) {
                    onViewModeToggle(ViewMode.LIST)
                }
                ViewModeIcon(Icons.Default.GridView, "Grid view", viewMode == ViewMode.GRID) {
                    onViewModeToggle(ViewMode.GRID)
                }
            }
        }
    }
}

@Composable
private fun ViewModeIcon(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        animationSpec = tween(DesignSystem.AnimationDurationShort),
        label = "view_selection"
    )
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(DesignSystem.MinimumTouchTarget)
            .background(containerColor, MaterialTheme.shapes.small)
            .semantics { selected = isSelected }
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(DesignSystem.IconSizeMedium)
        )
    }
}

@Composable
fun CreatorLogFAB(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Default.Add,
    contentDescription: String? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) DesignSystem.PressScale else 1f,
        animationSpec = tween(DesignSystem.AnimationDurationShort, easing = FastOutSlowInEasing),
        label = "fab_icon_scale"
    )
    Surface(
        onClick = onClick,
        modifier = modifier.size(DesignSystem.FABSize),
        shape = RoundedCornerShape(DesignSystem.CornerRadiusMedium),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        tonalElevation = 0.dp,
        shadowElevation = DesignSystem.FloatingElevation,
        interactionSource = interactionSource
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(DesignSystem.IconSizeMedium).scale(scale)
            )
        }
    }
}

fun localDayStartToPickerUtc(millis: Long): Long {
    val localCal = java.util.Calendar.getInstance().apply { timeInMillis = millis }
    val utcCal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(
            localCal.get(java.util.Calendar.YEAR),
            localCal.get(java.util.Calendar.MONTH),
            localCal.get(java.util.Calendar.DAY_OF_MONTH)
        )
    }
    return utcCal.timeInMillis
}

fun pickerUtcToLocalDayStart(utcMillis: Long): Long {
    val utcCal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
    val localCal = java.util.Calendar.getInstance().apply {
        set(java.util.Calendar.YEAR, utcCal.get(java.util.Calendar.YEAR))
        set(java.util.Calendar.MONTH, utcCal.get(java.util.Calendar.MONTH))
        set(java.util.Calendar.DAY_OF_MONTH, utcCal.get(java.util.Calendar.DAY_OF_MONTH))
        set(java.util.Calendar.HOUR_OF_DAY, 0)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }
    return localCal.timeInMillis
}
