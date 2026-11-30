package com.creatorlog.app.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creatorlog.app.data.model.PaymentStatus
import com.creatorlog.app.data.model.Promotion
import com.creatorlog.app.ui.PromotionStats
import com.creatorlog.app.ui.theme.*
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

@Composable
private fun pendingColor(): Color = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) creatorLogStatusColors.warning else Color(0xFFC9A04E)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PromotionStatsCard(stats: PromotionStats, hasPromotions: Boolean, onViewAll: () -> Unit, onAddPromotion: () -> Unit) {
    val palette = referencePalette
    val pendingCol = pendingColor()
    MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(primary = palette.accent, surface = palette.surface, onSurface = palette.ink, onSurfaceVariant = palette.secondary, outlineVariant = palette.soft)) {
    Surface(shape = RoundedCornerShape(24.dp), color = palette.surface, contentColor = palette.ink, shadowElevation = 4.dp, border = androidx.compose.foundation.BorderStroke(1.dp, palette.edge), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Promotion Earnings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
                if (hasPromotions) TextButton(onClick = onViewAll, colors = ButtonDefaults.textButtonColors(containerColor = palette.soft, contentColor = palette.ink)) {
                    Text("View All")
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
            if (!hasPromotions) {
                Text("No promotions yet", style = MaterialTheme.typography.titleSmall)
                Text("Start tracking your promotion income.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text("Total Earnings", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatCurrency(stats.totalEarnings), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                if (stats.monthlyEarnings.isNotEmpty()) MonthlyEarningsChart(stats.monthlyEarnings)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                val summaryWidth = 84.dp * LocalDensity.current.fontScale
                FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), maxItemsInEachRow = 3) {
                    EarningSummaryItem("Paid", stats.paidEarnings, creatorLogStatusColors.success, Modifier.weight(1f).widthIn(min = summaryWidth))
                    EarningSummaryItem("Pending", stats.pendingEarnings, pendingCol, Modifier.weight(1f).widthIn(min = summaryWidth))
                    EarningSummaryItem("Partial", stats.partiallyPaidEarnings, creatorLogStatusColors.warning, Modifier.weight(1f).widthIn(min = summaryWidth))
                }
            }
            OutlinedButton(onClick = onAddPromotion, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = MaterialTheme.shapes.medium) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Add Promotion")
            }
        }
    }
}
}

@Composable
fun MonthlyEarningsChart(earnings: List<com.creatorlog.app.ui.MonthlyEarning>) {
    if (earnings.isEmpty()) return
    val maxVal = earnings.maxOfOrNull { it.amount + it.pendingAmount }?.coerceAtLeast(1.0) ?: 1.0
    val maxBarHeight = 85.dp
    val pendingCol = pendingColor()
    val amounts = earnings.map {
        val total = it.amount + it.pendingAmount
        if (total == 0.0) "₹0" else formatCurrency(total).removeSuffix(".00")
    }
    val textStyle = MaterialTheme.typography.labelSmall
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val minimumColumn = with(density) {
        (earnings.indices.maxOf { index ->
            maxOf(
                measurer.measure(AnnotatedString(amounts[index]), textStyle).size.width,
                measurer.measure(AnnotatedString(earnings[index].monthYear), textStyle).size.width
            )
        }).toDp() + 12.dp
    }.coerceAtLeast(40.dp)

    var revealed by rememberSaveable(earnings) { mutableStateOf(false) }
    val progressMs = remember(earnings) { Animatable(if (revealed) 1600f else 0f) }
    LaunchedEffect(earnings) {
        if (!revealed) {
            progressMs.animateTo(1600f, tween(1600, easing = LinearEasing))
            revealed = true
        }
    }

    BoxWithConstraints(Modifier.fillMaxWidth().testTag("monthly_earnings_chart")) {
        val columnWidth = maxOf(minimumColumn, (this.maxWidth - 8.dp * (earnings.size - 1)) / earnings.size)
        val needsScroll = columnWidth * earnings.size + 8.dp * (earnings.size - 1) > this.maxWidth
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Legend Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.Start),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Text(
                        text = "Paid",
                        style = textStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(pendingCol)
                    )
                    Text(
                        text = "Pending",
                        style = textStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom
            ) {
                earnings.forEachIndexed { index, earning ->
                    val currTime = progressMs.value
                    val paidDelay = index * 120f
                    val paidProgressRaw = ((currTime - paidDelay).coerceIn(0f, 600f) / 600f)
                    val paidProgress = FastOutSlowInEasing.transform(paidProgressRaw)

                    val pendingDelay = index * 120f + 400f
                    val pendingProgressRaw = ((currTime - pendingDelay).coerceIn(0f, 550f) / 550f)
                    val pendingProgress = FastOutSlowInEasing.transform(pendingProgressRaw)

                    val labelDelay = index * 120f + 750f
                    val labelAlpha = (currTime - labelDelay).coerceIn(0f, 250f) / 250f

                    val paidAmt = earning.amount
                    val pendingAmt = earning.pendingAmount
                    val totalAmt = paidAmt + pendingAmt
                    val totalBarHeight = maxBarHeight * (totalAmt / maxVal).toFloat().coerceIn(0f, 1f)
                    val hasBoth = paidAmt > 0.0 && pendingAmt > 0.0
                    val gapDp = if (hasBoth) 2.dp else 0.dp
                    val availableHeight = (totalBarHeight - gapDp).coerceAtLeast(0.dp)

                    val paidTargetHeight = if (totalAmt > 0.0) availableHeight * (paidAmt / totalAmt).toFloat() else 0.dp
                    val pendingTargetHeight = if (totalAmt > 0.0) availableHeight * (pendingAmt / totalAmt).toFloat() else 0.dp

                    val paidCurrentHeight = paidTargetHeight * paidProgress
                    val pendingCurrentHeight = pendingTargetHeight * pendingProgress

                    Column(
                        Modifier.width(columnWidth).semantics(mergeDescendants = true) {
                            contentDescription = "${earning.monthYear} Paid ${formatCurrency(paidAmt)}, Pending ${formatCurrency(pendingAmt)}"
                        }, horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(Modifier.height((maxBarHeight - totalBarHeight).coerceAtLeast(0.dp)))
                        Text(
                            text = amounts[index],
                            style = textStyle,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            modifier = Modifier.alpha(if (revealed) 1f else labelAlpha)
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.fillMaxWidth().height(totalBarHeight), contentAlignment = Alignment.BottomCenter) {
                            Column(
                                modifier = Modifier.width(24.dp).fillMaxHeight(),
                                verticalArrangement = Arrangement.Bottom,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (pendingAmt > 0.0 && pendingCurrentHeight > 0.dp) {
                                    val pendingShape = RoundedCornerShape(topStart = 9.dp, topEnd = 9.dp, bottomStart = 3.dp, bottomEnd = 3.dp)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(pendingCurrentHeight)
                                            .clip(pendingShape)
                                            .background(pendingCol)
                                    )
                                }
                                if (hasBoth && pendingCurrentHeight > 0.dp && paidCurrentHeight > 0.dp) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                }
                                if (paidAmt > 0.0 && paidCurrentHeight > 0.dp) {
                                    val paidShape = if (pendingAmt > 0.0) {
                                        RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp, bottomStart = 3.dp, bottomEnd = 3.dp)
                                    } else {
                                        RoundedCornerShape(topStart = 9.dp, topEnd = 9.dp, bottomStart = 3.dp, bottomEnd = 3.dp)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(paidCurrentHeight)
                                            .clip(paidShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(Modifier.width(24.dp), color = MaterialTheme.colorScheme.outline)
                        Spacer(Modifier.height(6.dp))
                        Text(earning.monthYear, style = textStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
            }
            if (needsScroll) {
                Text("Swipe to see all months", style = textStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun EarningSummaryItem(label: String, amount: Double, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(modifier = Modifier.size(8.dp).background(color, CircleShape))
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            text = if (amount == 0.0) "₹0" else formatCurrency(amount), 
            style = MaterialTheme.typography.bodyLarge, 
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun PromotionGridItem(
    promotion: Promotion,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    referenceStyle: Boolean = false
) {
    val palette = referencePalette
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val context = androidx.compose.ui.platform.LocalContext.current

    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 180.dp),
        shape = RoundedCornerShape(if (referenceStyle) 24.dp else DesignSystem.CornerRadiusLarge),
        colors = if (referenceStyle) CardDefaults.cardColors(containerColor = palette.surface, contentColor = palette.ink) else CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = if (referenceStyle) CardDefaults.cardElevation(defaultElevation = 3.dp) else CardDefaults.cardElevation(),
        border = androidx.compose.foundation.BorderStroke(
            DesignSystem.BorderThickness,
            if (referenceStyle) palette.edge else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(modifier = Modifier.padding(DesignSystem.SpacingMedium)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                if (referenceStyle) {
                    Icon(Icons.Default.Campaign, contentDescription = null, tint = palette.accent,
                        modifier = Modifier.size(40.dp).background(palette.soft, RoundedCornerShape(12.dp)).padding(8.dp))
                }
                PaymentStatusBadge(status = promotion.paymentStatus)
            }

            Spacer(modifier = Modifier.height(DesignSystem.SpacingSmall))

            Text(
                text = promotion.promotionTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (!promotion.client.isNullOrBlank()) {
                Text(
                    text = promotion.client,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (referenceStyle) palette.accent else MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(DesignSystem.SpacingNormal))

            Text(
                text = if (promotion.amount == 0.0) "Amount TBD" else formatCurrency(promotion.amount),
                style = if (referenceStyle) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )

            if (promotion.paymentDate != null) {
                Text(
                    text = "${if (promotion.paymentStatus == PaymentStatus.PAID) "Paid on" else "Payment date:"} ${SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(promotion.paymentDate))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (referenceStyle) palette.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!promotion.contentLink.isNullOrBlank()) {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            com.creatorlog.app.util.openContentLink(context, promotion.contentLink)
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open Link",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onDelete()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PromotionItem(
    promotion: Promotion,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    referenceStyle: Boolean = false
) {
    val palette = referencePalette
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val context = androidx.compose.ui.platform.LocalContext.current

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (referenceStyle) 24.dp else DesignSystem.CornerRadiusMedium),
        colors = if (referenceStyle) CardDefaults.cardColors(containerColor = palette.surface, contentColor = palette.ink) else CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = if (referenceStyle) CardDefaults.cardElevation(defaultElevation = 3.dp) else CardDefaults.cardElevation(),
        border = androidx.compose.foundation.BorderStroke(DesignSystem.BorderThickness, if (referenceStyle) palette.edge else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        FlowRow(
            modifier = Modifier.padding(DesignSystem.SpacingMedium),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f).widthIn(min = 180.dp * LocalDensity.current.fontScale)) {
                if (referenceStyle) {
                    Icon(Icons.Default.Campaign, contentDescription = null, tint = palette.accent,
                        modifier = Modifier.padding(bottom = 8.dp).size(32.dp))
                }
                Text(promotion.promotionTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!promotion.client.isNullOrBlank()) {
                    Text(promotion.client, style = MaterialTheme.typography.bodySmall, color = if (referenceStyle) palette.accent else MaterialTheme.colorScheme.primary)
                }
                if (promotion.paymentDate != null) {
                    Text(
                        text = "${if (promotion.paymentStatus == PaymentStatus.PAID) "Paid on" else "Payment date:"} ${SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(promotion.paymentDate))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (referenceStyle) palette.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (promotion.amount == 0.0) "Amount TBD" else formatCurrency(promotion.amount), 
                    style = if (referenceStyle) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge, 
                    fontWeight = FontWeight.SemiBold
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                PaymentStatusBadge(status = promotion.paymentStatus)
                
                Row {
                    if (!promotion.contentLink.isNullOrBlank()) {
                        IconButton(onClick = { 
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            com.creatorlog.app.util.openContentLink(context, promotion.contentLink) 
                        }) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open Link", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        }
                    }
                    IconButton(onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onDelete()
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun PaymentStatusBadge(status: PaymentStatus) {
    val (color, label) = when (status) {
        PaymentStatus.PAID -> creatorLogStatusColors.success to "Paid"
        PaymentStatus.PENDING -> creatorLogStatusColors.warning to "Pending"
        PaymentStatus.PARTIALLY_PAID -> creatorLogStatusColors.warning to "Partial"
    }

    Surface(
        color = color.copy(alpha = 0.1f),
        shape = RoundedCornerShape(DesignSystem.CornerRadiusBadge),
        border = androidx.compose.foundation.BorderStroke(DesignSystem.BorderThickness, color.copy(alpha = 0.5f))
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

private val currencyFormatterThreadLocal = object : ThreadLocal<NumberFormat>() {
    override fun initialValue(): NumberFormat {
        return NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    }
}

fun formatCurrency(amount: Double): String {
    return try {
        val format = currencyFormatterThreadLocal.get()
        format?.format(amount) ?: "₹${String.format(Locale.getDefault(), "%.2f", amount)}"
    } catch (_: Exception) {
        "₹${String.format(Locale.getDefault(), "%.2f", amount)}"
    }
}

/** Read-only overview for Promotions. Dashboard's earnings card remains independent. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PromotionsFinancialSummary(stats: PromotionStats, modifier: Modifier = Modifier) {
    val palette = referencePalette
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Surface(
            shape = RoundedCornerShape(24.dp), color = palette.surface, contentColor = palette.ink,
            shadowElevation = 3.dp, border = androidx.compose.foundation.BorderStroke(1.dp, palette.edge)
        ) {
            Box(Modifier.fillMaxWidth()) {
                LandscapeBackdrop(Modifier.matchParentSize().alpha(0.12f))
                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Icon(Icons.Default.TrendingUp, contentDescription = null, tint = palette.accent,
                        modifier = Modifier.size(48.dp).background(palette.soft, CircleShape).padding(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Total Earnings", style = MaterialTheme.typography.labelLarge, color = palette.secondary)
                        Text(formatCurrency(stats.totalEarnings), style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), maxItemsInEachRow = 3) {
            val minimumWidth = 88.dp * LocalDensity.current.fontScale
            PromotionPaymentSummary("Paid", stats.paidEarnings, creatorLogStatusColors.success, Modifier.weight(1f).widthIn(min = minimumWidth))
            PromotionPaymentSummary("Pending", stats.pendingEarnings, creatorLogStatusColors.warning, Modifier.weight(1f).widthIn(min = minimumWidth))
            PromotionPaymentSummary("Partial", stats.partiallyPaidEarnings, creatorLogStatusColors.warning, Modifier.weight(1f).widthIn(min = minimumWidth))
        }
    }
}

@Composable
private fun PromotionPaymentSummary(label: String, amount: Double, color: Color, modifier: Modifier) {
    val palette = referencePalette
    Surface(modifier, shape = RoundedCornerShape(20.dp), color = palette.surface,
        contentColor = palette.ink, shadowElevation = 2.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, palette.edge)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(8.dp).background(color, CircleShape))
                Text(label, style = MaterialTheme.typography.labelMedium, color = palette.secondary)
            }
            Text(if (amount == 0.0) "₹0" else formatCurrency(amount),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}
