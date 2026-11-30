package com.creatorlog.app.ui.screens

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.creatorlog.app.ui.theme.DesignSystem
import com.creatorlog.app.ui.theme.referencePalette
import com.creatorlog.app.util.AutomaticBackupEngine
import com.creatorlog.app.util.AutomaticBackupScheduler
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun releasePersistablePermission(context: Context, uriString: String) {
    if (uriString.isEmpty()) return
    try {
        val uri = android.net.Uri.parse(uriString)
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        context.contentResolver.releasePersistableUriPermission(uri, flags)
    } catch (e: Exception) {
        android.util.Log.w("AutoBackupSettingsCard", "Failed to release persistable URI permission", e)
    }
}

@Composable
fun AutoBackupSettingsCard() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("vof_settings", Context.MODE_PRIVATE) }

    var isEnabled by remember { mutableStateOf(prefs.getBoolean("auto_backup_enabled", false)) }
    var lastStatus by remember { mutableStateOf(prefs.getString("auto_backup_last_status", "") ?: "") }
    var lastTime by remember { mutableStateOf(prefs.getLong("auto_backup_last_time", 0L)) }

    var folderUri by remember { mutableStateOf(prefs.getString("auto_backup_folder_uri", "") ?: "") }
    var folderName by remember { mutableStateOf(prefs.getString("auto_backup_folder_name", "") ?: "") }
    var folderError by remember { mutableStateOf(prefs.getString("auto_backup_folder_error", "") ?: "") }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, flags)

                val oldUri = prefs.getString("auto_backup_folder_uri", "") ?: ""
                if (oldUri.isNotEmpty() && oldUri != uri.toString()) {
                    releasePersistablePermission(context, oldUri)
                }

                val displayName = AutomaticBackupEngine.getFolderDisplayName(context, uri.toString())

                prefs.edit()
                    .putString("auto_backup_folder_uri", uri.toString())
                    .putString("auto_backup_folder_name", displayName)
                    .putString("auto_backup_folder_error", "")
                    .apply()

                if (isEnabled) {
                    AutomaticBackupScheduler.enable(context)
                }
            } catch (e: Exception) {
                android.util.Log.e("AutoBackupSettingsCard", "Failed taking folder permission", e)
            }
        }
    }

    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { sharedPreferences, key ->
            when (key) {
                "auto_backup_enabled" -> {
                    isEnabled = sharedPreferences.getBoolean("auto_backup_enabled", false)
                }
                "auto_backup_last_status" -> {
                    lastStatus = sharedPreferences.getString("auto_backup_last_status", "") ?: ""
                }
                "auto_backup_last_time" -> {
                    lastTime = sharedPreferences.getLong("auto_backup_last_time", 0L)
                }
                "auto_backup_folder_uri" -> {
                    folderUri = sharedPreferences.getString("auto_backup_folder_uri", "") ?: ""
                }
                "auto_backup_folder_name" -> {
                    folderName = sharedPreferences.getString("auto_backup_folder_name", "") ?: ""
                }
                "auto_backup_folder_error" -> {
                    folderError = sharedPreferences.getString("auto_backup_folder_error", "") ?: ""
                }
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = DesignSystem.MinimumTouchTarget),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Automatic daily backup",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = referencePalette.ink
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Saves a backup on this device once a day. Keeps the last 7.",
                    style = MaterialTheme.typography.bodySmall,
                    color = referencePalette.secondary
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Switch(
                checked = isEnabled,
                onCheckedChange = { checked ->
                    if (checked) {
                        AutomaticBackupScheduler.enable(context)
                    } else {
                        AutomaticBackupScheduler.disable(context)
                    }
                    isEnabled = checked
                },
                modifier = Modifier
                    .sizeIn(minWidth = DesignSystem.MinimumTouchTarget, minHeight = DesignSystem.MinimumTouchTarget)
                    .semantics { contentDescription = "Automatic daily backup" }
            )
        }

        if (isEnabled) {
            val statusText = when {
                lastStatus == "SUCCESS" && lastTime > 0L -> {
                    val formattedDate = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(lastTime))
                    "Last backup: $formattedDate"
                }
                lastStatus == "FAILED" -> {
                    "Last backup failed. Will retry."
                }
                else -> {
                    "No backup yet"
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = if (lastStatus == "FAILED") MaterialTheme.colorScheme.error else referencePalette.secondary
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = referencePalette.soft)
        Spacer(modifier = Modifier.height(12.dp))

        // Backup folder section
        Text(
            text = "Backup folder",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = referencePalette.ink
        )
        Spacer(modifier = Modifier.height(2.dp))
        val subtitle = if (folderUri.isEmpty()) "App storage only (default)" else folderName
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = referencePalette.secondary
        )

        if (folderError.isNotEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = folderError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Also saves a copy in a folder you choose, such as Documents or Google Drive. Copies in your own folder stay even if you uninstall the app.",
            style = MaterialTheme.typography.bodySmall,
            color = referencePalette.secondary
        )

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val buttonText = if (folderUri.isEmpty()) "Choose folder" else "Change folder"
            TextButton(
                onClick = { folderPickerLauncher.launch(null) },
                modifier = Modifier
                    .heightIn(min = DesignSystem.MinimumTouchTarget)
                    .semantics { contentDescription = "Choose backup folder" },
                colors = ButtonDefaults.textButtonColors(
                    contentColor = referencePalette.accent
                )
            ) {
                Text(buttonText)
            }

            if (folderUri.isNotEmpty()) {
                TextButton(
                    onClick = {
                        val currentUri = prefs.getString("auto_backup_folder_uri", "") ?: ""
                        releasePersistablePermission(context, currentUri)

                        prefs.edit()
                            .putString("auto_backup_folder_uri", "")
                            .putString("auto_backup_folder_name", "")
                            .putString("auto_backup_folder_error", "")
                            .apply()
                    },
                    modifier = Modifier
                        .heightIn(min = DesignSystem.MinimumTouchTarget)
                        .semantics { contentDescription = "Use default backup folder" },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = referencePalette.secondary
                    )
                ) {
                    Text("Use default")
                }
            }
        }
    }
}
