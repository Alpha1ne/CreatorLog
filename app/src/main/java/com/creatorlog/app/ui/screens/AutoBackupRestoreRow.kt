package com.creatorlog.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.creatorlog.app.ui.TrackerViewModel
import com.creatorlog.app.ui.theme.DesignSystem
import com.creatorlog.app.util.AutomaticBackupEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AutoBackupRestoreRow(viewModel: TrackerViewModel, snackbarHostState: SnackbarHostState) {
    var showListDialog by remember { mutableStateOf(false) }
    var backupFiles by remember { mutableStateOf<List<File>?>(null) }
    var selectedFile by remember { mutableStateOf<File?>(null) }
    var showConfirmDialog by remember { mutableStateOf(false) }
    var isRestoring by remember { mutableStateOf(false) }
    var restoreError by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    ActionItem(
        label = "Restore from automatic backup",
        description = "Choose one of the backups saved on this device",
        icon = Icons.Default.Restore,
        onClick = { showListDialog = true }
    )

    if (showListDialog) {
        LaunchedEffect(Unit) {
            backupFiles = null
            withContext(Dispatchers.IO) {
                try {
                    val files = AutomaticBackupEngine.getAutomaticBackupFiles(context)
                    backupFiles = files
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    backupFiles = emptyList()
                }
            }
        }

        AlertDialog(
            onDismissRequest = { if (!isRestoring) showListDialog = false },
            title = { Text("Automatic backups") },
            text = {
                val files = backupFiles
                if (files == null) {
                    CircularProgressIndicator()
                } else if (files.isEmpty()) {
                    Text("No automatic backups yet.")
                } else {
                    LazyColumn {
                        items(files) { file ->
                            val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(file.lastModified()))
                            val sizeKb = file.length() / 1024
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = DesignSystem.MinimumTouchTarget)
                                    .clickable(enabled = !isRestoring) {
                                        selectedFile = file
                                        showConfirmDialog = true
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(dateStr, style = MaterialTheme.typography.bodyLarge)
                                    Text("$sizeKb KB", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showListDialog = false }, enabled = !isRestoring) {
                    Text("Close")
                }
            }
        )
    }

    if (showConfirmDialog && selectedFile != null) {
        val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(selectedFile!!.lastModified()))
        AlertDialog(
            onDismissRequest = { if (!isRestoring) showConfirmDialog = false },
            title = { Text("Restore this backup?") },
            text = { Text("Entries from the backup made on $dateStr will be added to your app. Existing items are kept, and duplicates are handled the same way as Restore Backup above. Proceed?") },
            confirmButton = {
                TextButton(onClick = {
                    isRestoring = true
                    scope.launch {
                        val fileToRestore = selectedFile!!
                        var success = false
                        var errorMsg: String? = null
                        try {
                            val text = withContext(Dispatchers.IO) {
                                fileToRestore.readText(Charsets.UTF_8)
                            }
                            success = viewModel.importBackupJson(text)
                            if (!success) {
                                errorMsg = "This backup could not be restored."
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            errorMsg = "Could not read the selected backup."
                        } finally {
                            isRestoring = false
                            if (success) {
                                showConfirmDialog = false
                                showListDialog = false
                                snackbarHostState.showSnackbar("Backup restored successfully")
                            } else {
                                showConfirmDialog = false
                                restoreError = errorMsg
                            }
                        }
                    }
                }, enabled = !isRestoring) {
                    if (isRestoring) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = MaterialTheme.colorScheme.primary, strokeWidth = 2.dp)
                    } else {
                        Text("Restore")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }, enabled = !isRestoring) {
                    Text("Cancel")
                }
            }
        )
    }

    if (restoreError != null) {
        AlertDialog(
            onDismissRequest = { restoreError = null },
            title = { Text("Restore Error") },
            text = { Text(restoreError!!) },
            confirmButton = {
                TextButton(onClick = { restoreError = null }) {
                    Text("OK")
                }
            }
        )
    }
}
