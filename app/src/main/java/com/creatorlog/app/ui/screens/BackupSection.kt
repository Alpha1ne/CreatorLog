package com.creatorlog.app.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creatorlog.app.ui.TrackerViewModel
import com.creatorlog.app.ui.theme.DesignSystem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupSection(
    viewModel: TrackerViewModel,
    snackbarHostState: SnackbarHostState,
    jsonSerializer: (suspend () -> String) = { viewModel.exportBackupJson() }
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    // Loading States
    var isOperating by remember { mutableStateOf(value = false) }

    // Dialog States
    var showRestoreConfirm by remember { mutableStateOf(value = false) }
    var restoreErrorMessage by remember { mutableStateOf<String?>(null) }
    var pendingRestoreAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    var showExportError by remember { mutableStateOf(false) }

    fun exportTo(uri: Uri, serialize: suspend () -> String, successMessage: String) {
        isOperating = true
        scope.launch {
            var writeJob: Job? = null
            try {
                val content = serialize()
                if (content.isBlank()) {
                    showExportError = true
                    return@launch
                }
                writeJob = viewModel.writeToFile(uri, content) { success ->
                    if (success) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        scope.launch { snackbarHostState.showSnackbar(successMessage) }
                    } else {
                        showExportError = true
                    }
                }
                writeJob.join()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showExportError = true
            } finally {
                writeJob?.cancel()
                isOperating = false
            }
        }
    }

    // --- SAF Launchers ---

    // JSON Export
    val createJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        uri?.let {
            exportTo(it, jsonSerializer, "Backup created successfully")
        }
    }

    // JSON Import
    val openJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            isOperating = true
            viewModel.readFromFile(it) { content ->
                if (content != null) {
                    scope.launch {
                        val success = viewModel.importBackupJson(content)
                        isOperating = false
                        if (success) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            snackbarHostState.showSnackbar("Backup restored successfully")
                        } else restoreErrorMessage = "The selected file is not a valid CreatorLog backup."
                    }
                } else {
                    isOperating = false
                    restoreErrorMessage = "Could not read the selected file."
                }
            }
        }
    }

    // Songs CSV Export
    val createSongsCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        uri?.let {
            exportTo(it, { viewModel.exportBackupCsvSongs() }, "Content Library exported successfully")
        }
    }

    // Songs CSV Import
    val openSongsCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            isOperating = true
            viewModel.readFromFile(it) { content ->
                if (content != null) {
                    scope.launch {
                        val success = viewModel.importBackupCsvSongs(content)
                        isOperating = false
                        if (success) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            snackbarHostState.showSnackbar("Content Library imported successfully")
                        } else restoreErrorMessage = "The selected file is not a valid Content Library CSV."
                    }
                } else {
                    isOperating = false
                    restoreErrorMessage = "Could not read the selected file."
                }
            }
        }
    }

    // Ideas CSV Export
    val createIdeasCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        uri?.let {
            exportTo(it, { viewModel.exportBackupCsvIdeas() }, "Planner exported successfully")
        }
    }

    // Ideas CSV Import
    val openIdeasCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            isOperating = true
            viewModel.readFromFile(it) { content ->
                if (content != null) {
                    scope.launch {
                        val success = viewModel.importBackupCsvIdeas(content)
                        isOperating = false
                        if (success) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            snackbarHostState.showSnackbar("Ideas imported successfully")
                        } else restoreErrorMessage = "The selected file is not a valid Ideas CSV."
                    }
                } else {
                    isOperating = false
                    restoreErrorMessage = "Could not read the selected file."
                }
            }
        }
    }

    // Promotions CSV Export
    val createPromotionsCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        uri?.let {
            exportTo(it, { viewModel.exportBackupCsvPromotions() }, "Promotions exported successfully")
        }
    }

    // Promotions CSV Import
    val openPromotionsCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            isOperating = true
            viewModel.readFromFile(it) { content ->
                if (content != null) {
                    scope.launch {
                        val success = viewModel.importBackupCsvPromotions(content)
                        isOperating = false
                        if (success) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            snackbarHostState.showSnackbar("Promotions imported successfully")
                        } else restoreErrorMessage = "The selected file is not a valid Promotions CSV."
                    }
                } else {
                    isOperating = false
                    restoreErrorMessage = "Could not read the selected file."
                }
            }
        }
    }

    // Reminders CSV Export
    val createRemindersCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        uri?.let {
            exportTo(it, { viewModel.exportBackupCsvReminders() }, "Reminders exported successfully")
        }
    }

    // Reminders CSV Import
    val openRemindersCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            isOperating = true
            viewModel.readFromFile(it) { content ->
                if (content != null) {
                    scope.launch {
                        val success = viewModel.importBackupCsvReminders(content)
                        isOperating = false
                        if (success) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            snackbarHostState.showSnackbar("Reminders imported successfully")
                        } else restoreErrorMessage = "The selected file is not a valid Reminders CSV."
                    }
                } else {
                    isOperating = false
                    restoreErrorMessage = "Could not read the selected file."
                }
            }
        }
    }

    Box {
        Column(
            verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingMedium)
        ) {
            if (isOperating) {
                BackupOperationStatus()
            }

            // JSON Section
            BackupCategoryCard(
                title = "JSON Backup",
                description = "Content, ideas, reminders (including repeats) and promotions. Excludes profile picture, theme and streak preferences.",
                icon = Icons.Default.Backup,
                onExport = {
                    val date = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.getDefault()).format(Date())
                    createJsonLauncher.launch("CreatorLog_Backup_$date.json")
                },
                onImport = {
                    pendingRestoreAction = { openJsonLauncher.launch(arrayOf("application/json")) }
                    showRestoreConfirm = true
                },
                exportLabel = "Create Backup",
                importLabel = "Restore Backup",
                isEnabled = !isOperating
            )

            // Songs CSV Section
            BackupCategoryCard(
                title = "Content Library (CSV)",
                description = "Export content history for Excel/Sheets",
                icon = Icons.Default.AutoAwesome,
                onExport = {
                    val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                    createSongsCsvLauncher.launch("CreatorLog_Content_$date.csv")
                },
                onImport = {
                    pendingRestoreAction = { openSongsCsvLauncher.launch(arrayOf("text/comma-separated-values", "text/csv")) }
                    showRestoreConfirm = true
                },
                isEnabled = !isOperating
            )

            // Ideas CSV Section
            BackupCategoryCard(
                title = "Planner Spreadsheet (CSV)",
                description = "Export your content ideas",
                icon = Icons.Default.Lightbulb,
                onExport = {
                    val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                    createIdeasCsvLauncher.launch("CreatorLog_IdeaPlanner_$date.csv")
                },
                onImport = {
                    pendingRestoreAction = { openIdeasCsvLauncher.launch(arrayOf("text/comma-separated-values", "text/csv")) }
                    showRestoreConfirm = true
                },
                isEnabled = !isOperating
            )

            // Reminders CSV Section
            BackupCategoryCard(
                title = "Reminders Spreadsheet (CSV)",
                description = "Export your tasks and reminders",
                icon = Icons.Default.Notifications,
                onExport = {
                    val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                    createRemindersCsvLauncher.launch("CreatorLog_Reminders_$date.csv")
                },
                onImport = {
                    pendingRestoreAction = { openRemindersCsvLauncher.launch(arrayOf("text/comma-separated-values", "text/csv")) }
                    showRestoreConfirm = true
                },
                isEnabled = !isOperating
            )

            BackupCategoryCard(
                title = "Promotions Spreadsheet (CSV)",
                description = "Export your earnings data",
                icon = Icons.Default.Payments,
                onExport = {
                    val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                    createPromotionsCsvLauncher.launch("CreatorLog_Promotions_$date.csv")
                },
                onImport = {
                    pendingRestoreAction = { openPromotionsCsvLauncher.launch(arrayOf("text/comma-separated-values", "text/csv")) }
                    showRestoreConfirm = true
                },
                isEnabled = !isOperating
            )
        }


    }

    // --- Dialogs ---

    if (showRestoreConfirm) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirm = false },
            title = { Text("Confirm Import") },
            text = { Text(modifier = Modifier.verticalScroll(rememberScrollState()), text = "This will add entries from the selected file into your app. Duplicate handling depends on the record type. Proceed?") },
            confirmButton = {
                Button(modifier = Modifier.heightIn(min = DesignSystem.MinimumTouchTarget), onClick = {
                    pendingRestoreAction?.invoke()
                    showRestoreConfirm = false
                }) { Text("Continue") }
            },
            dismissButton = {
                TextButton(modifier = Modifier.heightIn(min = DesignSystem.MinimumTouchTarget), onClick = { showRestoreConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showExportError) {
        AlertDialog(
            onDismissRequest = { showExportError = false },
            title = { Text("Export Error") },
            text = { Text("Could not save the export. Please try again.", modifier = Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = {
                Button(modifier = Modifier.heightIn(min = DesignSystem.MinimumTouchTarget), onClick = { showExportError = false }) { Text("OK") }
            }
        )
    }

    if (restoreErrorMessage != null) {
        AlertDialog(
            onDismissRequest = { restoreErrorMessage = null },
            title = { Text("Import Error") },
            text = { Text(restoreErrorMessage!!, modifier = Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = {
                Button(modifier = Modifier.heightIn(min = DesignSystem.MinimumTouchTarget), onClick = { restoreErrorMessage = null }) { Text("OK") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackupCategoryCard(
    title: String,
    description: String,
    icon: ImageVector,
    onExport: () -> Unit,
    onImport: () -> Unit,
    exportLabel: String = "Backup",
    importLabel: String = "Restore",
    isEnabled: Boolean = true
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(36.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(DesignSystem.SpacingNormal),
            verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingSmall)
        ) {
            TextButton(
                onClick = onExport,
                modifier = Modifier.heightIn(min = DesignSystem.MinimumTouchTarget).semantics { contentDescription = "$exportLabel: $title" },
                shape = RoundedCornerShape(8.dp),
                enabled = isEnabled,
                colors = ButtonDefaults.textButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.05f),
                    contentColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(exportLabel, style = MaterialTheme.typography.labelMedium)
            }
            TextButton(
                onClick = onImport,
                modifier = Modifier.heightIn(min = DesignSystem.MinimumTouchTarget).semantics { contentDescription = "$importLabel: $title" },
                shape = RoundedCornerShape(8.dp),
                enabled = isEnabled,
                colors = ButtonDefaults.textButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.05f),
                    contentColor = MaterialTheme.colorScheme.secondary
                )
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(importLabel, style = MaterialTheme.typography.labelMedium)
            }
        }
        
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

@Composable
fun BackupOperationStatus() {
    Column(
        Modifier.fillMaxWidth().padding(DesignSystem.CardPadding).semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingSmall)
    ) {
        Text("Backup or restore in progress", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        LinearProgressIndicator(Modifier.fillMaxWidth().semantics { contentDescription = "Backup or restore in progress" })
    }
}
