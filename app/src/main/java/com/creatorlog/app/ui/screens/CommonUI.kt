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
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.unit.dp
import com.creatorlog.app.ui.ViewMode
import com.creatorlog.app.ui.theme.DesignSystem
import com.creatorlog.app.ui.theme.referencePalette
import com.creatorlog.app.ui.theme.ReferencePalette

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
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val palette = referencePalette
    val barShape = RoundedCornerShape(26.dp)
    val sheen = if (dark) 0.30f else 0.13f
    Box(
        modifier = modifier.fillMaxWidth()
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .shadow(if (dark) 6.dp else 4.dp, barShape, clip = false)
                .background(palette.surface, barShape)
                .background(
                    Brush.horizontalGradient(listOf(Color.Transparent, palette.accent.copy(alpha = sheen), Color.Transparent)),
                    barShape
                )
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (dark) 0.09f else 0.55f),
                            Color.White.copy(alpha = if (dark) 0.02f else 0.10f)
                        )
                    ),
                    barShape
                )
                .border(1.dp, if (dark) Color.White.copy(alpha = 0.20f) else palette.ink.copy(alpha = 0.14f), barShape)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SearchField(query, onQueryChange, placeholder, dark, palette, Modifier.weight(1f))
            SearchActions(showFiltersPanel, onFilterToggle, viewMode, onViewModeToggle, dark, palette)
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    dark: Boolean,
    palette: ReferencePalette,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val idleBorder = if (dark) Color.White.copy(alpha = 0.24f) else palette.ink.copy(alpha = 0.18f)
    val borderColor by animateColorAsState(
        targetValue = if (focused) palette.accent else idleBorder,
        animationSpec = tween(DesignSystem.AnimationDurationShort),
        label = "search_focus"
    )
    val hint = palette.ink.copy(alpha = 0.55f)
    Surface(
        modifier = modifier.heightIn(min = 40.dp),
        shape = RoundedCornerShape(20.dp),
        color = if (dark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.75f),
        border = BorderStroke(DesignSystem.BorderThickness, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(start = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Search,
                contentDescription = null,
                tint = palette.ink.copy(alpha = 0.85f),
                modifier = Modifier.size(DesignSystem.IconSizeSmall)
            )
            Spacer(Modifier.width(DesignSystem.SpacingSmall))
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.ink),
                cursorBrush = SolidColor(palette.accent),
                modifier = Modifier.weight(1f)
                    .onFocusChanged { focused = it.isFocused }
                    .semantics { contentDescription = placeholder }
                    .padding(vertical = 8.dp),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                placeholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = hint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    }
                }
            )
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.Clear, contentDescription = "Clear", tint = palette.ink.copy(alpha = 0.85f))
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
    dark: Boolean,
    palette: ReferencePalette,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        GlassIconButton(
            icon = if (showFiltersPanel) Icons.Default.FilterListOff else Icons.Default.FilterList,
            description = "Toggle Filters",
            active = showFiltersPanel,
            dark = dark,
            palette = palette,
            semanticsBlock = { stateDescription = if (showFiltersPanel) "Expanded" else "Collapsed" },
            onClick = onFilterToggle
        )
        Box(Modifier.width(1.dp).height(24.dp).background(palette.ink.copy(alpha = 0.16f)))
        GlassIconButton(
            icon = Icons.AutoMirrored.Filled.List,
            description = "List view",
            active = viewMode == ViewMode.LIST,
            dark = dark,
            palette = palette,
            semanticsBlock = { selected = viewMode == ViewMode.LIST },
            onClick = { onViewModeToggle(ViewMode.LIST) }
        )
        GlassIconButton(
            icon = Icons.Default.GridView,
            description = "Grid view",
            active = viewMode == ViewMode.GRID,
            dark = dark,
            palette = palette,
            semanticsBlock = { selected = viewMode == ViewMode.GRID },
            onClick = { onViewModeToggle(ViewMode.GRID) }
        )
    }
}

@Composable
private fun GlassIconButton(
    icon: ImageVector,
    description: String,
    active: Boolean,
    dark: Boolean,
    palette: ReferencePalette,
    semanticsBlock: SemanticsPropertyReceiver.() -> Unit,
    onClick: () -> Unit
) {
    val circle by animateColorAsState(
        targetValue = if (active) palette.accent else Color.Transparent,
        animationSpec = tween(DesignSystem.AnimationDurationShort),
        label = "glass_button"
    )
    val tint by animateColorAsState(
        targetValue = if (active) (if (dark) Color(0xFF163F36) else Color(0xFFFFFCF7)) else palette.ink.copy(alpha = 0.85f),
        animationSpec = tween(DesignSystem.AnimationDurationShort),
        label = "glass_icon"
    )
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(DesignSystem.MinimumTouchTarget).semantics(properties = semanticsBlock)
    ) {
        Box(Modifier.size(34.dp).background(circle, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(20.dp))
        }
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
