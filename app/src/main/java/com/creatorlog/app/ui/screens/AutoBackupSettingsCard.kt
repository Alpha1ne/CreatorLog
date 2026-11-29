package com.creatorlog.app.ui.screens

import android.content.Context
import android.content.SharedPreferences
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
import com.creatorlog.app.util.AutomaticBackupScheduler
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AutoBackupSettingsCard() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("vof_settings", Context.MODE_PRIVATE) }

    var isEnabled by remember { mutableStateOf(prefs.getBoolean("auto_backup_enabled", false)) }
    var lastStatus by remember { mutableStateOf(prefs.getString("auto_backup_last_status", "") ?: "") }
    var lastTime by remember { mutableStateOf(prefs.getLong("auto_backup_last_time", 0L)) }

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
    }
}
