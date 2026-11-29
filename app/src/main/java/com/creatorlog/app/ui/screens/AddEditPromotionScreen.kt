package com.creatorlog.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import com.creatorlog.app.ui.theme.creatorLogStatusColors
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.creatorlog.app.data.model.PaymentStatus
import com.creatorlog.app.data.model.Promotion
import com.creatorlog.app.ui.TrackerViewModel
import com.creatorlog.app.ui.theme.DesignSystem
import com.creatorlog.app.ui.theme.referencePalette
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditPromotionScreen(
    viewModel: TrackerViewModel,
    editingPromotion: Promotion? = null,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState
) {
    var title by rememberSaveable { mutableStateOf(editingPromotion?.promotionTitle ?: "") }
    var amountText by rememberSaveable { mutableStateOf(editingPromotion?.amount?.toString() ?: "") }
    var status by rememberSaveable { mutableStateOf(editingPromotion?.paymentStatus ?: PaymentStatus.PENDING) }
    var client by rememberSaveable { mutableStateOf(editingPromotion?.client ?: "") }
    var contentLink by rememberSaveable { mutableStateOf(editingPromotion?.contentLink ?: "") }
    var notes by rememberSaveable { mutableStateOf(editingPromotion?.notes ?: "") }
    var paymentDate by rememberSaveable { mutableStateOf(editingPromotion?.paymentDate) }

    var showDiscardDialog by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = localDayStartToPickerUtc(paymentDate ?: System.currentTimeMillis())
    )

    val scope = rememberCoroutineScope()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    val amount = amountText.toDoubleOrNull() ?: 0.0
    // FIX: Amount is optional for Pending/Partial, but mandatory for Paid
    val isAmountValid = if (status == PaymentStatus.PAID) amount > 0.0 else (amountText.isBlank() || amount >= 0.0)
    val isLinkValid = contentLink.isBlank() || android.util.Patterns.WEB_URL.matcher(contentLink).matches()
    val canSave = title.isNotBlank() && isAmountValid && isLinkValid

    val hasChanges = remember(title, amountText, status, client, contentLink, notes, paymentDate) {
        title != (editingPromotion?.promotionTitle ?: "") ||
        amountText != (editingPromotion?.amount?.toString() ?: "") ||
        status != (editingPromotion?.paymentStatus ?: PaymentStatus.PENDING) ||
        client != (editingPromotion?.client ?: "") ||
        contentLink != (editingPromotion?.contentLink ?: "") ||
        notes != (editingPromotion?.notes ?: "") ||
        paymentDate != editingPromotion?.paymentDate
    }

    BackHandler {
        if (hasChanges) showDiscardDialog = true else onBack()
    }

    val palette = referencePalette
    MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(
        primary = palette.accent, onPrimary = palette.background,
        primaryContainer = palette.soft, onPrimaryContainer = palette.ink,
        background = palette.background, onBackground = palette.ink,
        surface = palette.surface, onSurface = palette.ink,
        surfaceVariant = palette.soft, onSurfaceVariant = palette.secondary,
        outline = palette.secondary, outlineVariant = palette.soft
    )) {
    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.background),
                title = { Text(if (editingPromotion == null) "Add Promotion" else "Edit Promotion", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = { if (hasChanges) showDiscardDialog = true else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(DesignSystem.IconSizeMedium))
                    }
                },
                actions = {
                    IconButton(onClick = { 
                        if (canSave) {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            savePromotion(viewModel, editingPromotion, title, amount, status, client, contentLink, notes, paymentDate, onBack)
                            scope.launch { snackbarHostState.showSnackbar("Promotion saved successfully") }
                        }
                    }, enabled = canSave) {
                        Icon(Icons.Default.Save, contentDescription = "Save", modifier = Modifier.size(DesignSystem.IconSizeMedium))
                    }
                }
            )
        },
        bottomBar = {
            Surface(modifier = Modifier.imePadding(), shadowElevation = 4.dp, tonalElevation = 0.dp, color = palette.surface) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(DesignSystem.SpacingMedium),
                    horizontalArrangement = Arrangement.spacedBy(DesignSystem.SpacingNormal),
                    verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingSmall)
                ) {
                    OutlinedButton(
                        onClick = onBack, 
                        modifier = Modifier.weight(1f).widthIn(min = 140.dp * LocalDensity.current.fontScale).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Cancel", style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = { 
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            savePromotion(viewModel, editingPromotion, title, amount, status, client, contentLink, notes, paymentDate, onBack)
                            scope.launch { snackbarHostState.showSnackbar("Promotion saved successfully") }
                        },
                        enabled = canSave,
                        modifier = Modifier.weight(1f).widthIn(min = 140.dp * LocalDensity.current.fontScale).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Save Promotion", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = maxOf(DesignSystem.ScreenPadding, (LocalConfiguration.current.screenWidthDp.dp - 720.dp) / 2), vertical = DesignSystem.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(DesignSystem.CardSpacing)
        ) {
            Column(modifier = Modifier.fillMaxWidth().background(palette.surface, RoundedCornerShape(24.dp)).padding(horizontal = DesignSystem.SpacingMedium)) {
                Column(modifier = Modifier.padding(vertical = DesignSystem.SpacingMedium), verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingMedium)) {
                    Text("Promotion Details", style = MaterialTheme.typography.titleLarge, color = palette.ink, fontWeight = FontWeight.SemiBold)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Promotion Title *") }, placeholder = { Text("e.g., Summer Campaign") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
                    
                    OutlinedTextField(
                        value = amountText, 
                        onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) amountText = it }, 
                        label = { Text(if (status == PaymentStatus.PAID) "Amount *" else "Amount (Optional)") }, 
                        placeholder = { Text("e.g., 5000") }, 
                        prefix = { Text("₹") },
                        modifier = Modifier.fillMaxWidth(), 
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                        supportingText = if (status == PaymentStatus.PAID && amountText.isBlank()) {
                            { Text("Amount is required for Paid status") }
                        } else if (status != PaymentStatus.PAID) {
                            { Text("Add when payment amount is known") }
                        } else null,
                        isError = status == PaymentStatus.PAID && amountText.isBlank()
                    )

                    Text("Payment Status *", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(DesignSystem.SpacingSmall), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PaymentStatus.entries.forEach { s ->
                            val isSelected = status == s
                            val color = when(s) {
                                PaymentStatus.PAID -> creatorLogStatusColors.success
                                else -> creatorLogStatusColors.warning
                            }
                            FilterChip(
                                shape = RoundedCornerShape(16.dp),
                                selected = isSelected,
                                onClick = { status = s },
                                label = { 
                                    Text(
                                        when(s) {
                                            PaymentStatus.PAID -> "Paid"
                                            PaymentStatus.PENDING -> "Pending"
                                            PaymentStatus.PARTIALLY_PAID -> "Partial"
                                        }
                                    ) 
                                },
                                modifier = Modifier.weight(1f).widthIn(min = 88.dp * LocalDensity.current.fontScale).heightIn(min = 48.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = color.copy(alpha = 0.2f),
                                    selectedLabelColor = color
                                )
                            )
                        }
                    }

                    OutlinedTextField(value = client, onValueChange = { client = it }, label = { Text("Client") }, placeholder = { Text("e.g., Brand Name") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
                    
                    OutlinedTextField(
                        value = contentLink, 
                        onValueChange = { contentLink = it }, 
                        label = { Text("Content Link") }, 
                        placeholder = { Text("https://www.instagram.com/...") }, 
                        modifier = Modifier.fillMaxWidth(), 
                        shape = RoundedCornerShape(16.dp),
                        isError = contentLink.isNotBlank() && !isLinkValid,
                        supportingText = if (contentLink.isNotBlank() && !isLinkValid) { { Text("Please enter a valid URL") } } else null
                    )

                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth(), minLines = 3, shape = RoundedCornerShape(16.dp))

                    Spacer(modifier = Modifier.height(DesignSystem.SpacingSmall))
                    
                    Text("Payment Date (Optional)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    OutlinedCard(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.outlinedCardColors(containerColor = palette.background),
                        border = androidx.compose.foundation.BorderStroke(DesignSystem.BorderThickness, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(modifier = Modifier.align(Alignment.CenterVertically), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = if (paymentDate != null) {
                                        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(paymentDate!!))
                                    } else "Not Set",
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                            if (paymentDate != null) {
                                IconButton(
                                    onClick = { 
                                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                        paymentDate = null 
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear Date", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(DesignSystem.SpacingLarge))
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard Changes?") },
            text = { Text("Are you sure you want to discard your changes?") },
            confirmButton = {
                TextButton(onClick = onBack) { Text("Discard") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("Keep Editing") }
            }
        )
    }

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { paymentDate = pickerUtcToLocalDayStart(it) }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = datePickerState) }
    }
    }
}

private fun savePromotion(
    viewModel: TrackerViewModel,
    editingPromotion: Promotion?,
    title: String,
    amount: Double,
    status: PaymentStatus,
    client: String?,
    link: String?,
    notes: String?,
    paymentDate: Long?,
    onSuccess: () -> Unit
) {
    if (editingPromotion == null) {
        viewModel.addPromotion(title, amount, status, client, link, notes, paymentDate)
    } else {
        viewModel.updatePromotion(editingPromotion.id, title, amount, status, client, link, notes, editingPromotion.createdAt, paymentDate)
    }
    onSuccess()
}
