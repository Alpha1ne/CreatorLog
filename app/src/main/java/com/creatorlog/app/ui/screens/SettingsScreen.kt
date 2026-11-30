package com.creatorlog.app.ui.screens

import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.creatorlog.app.ui.TrackerViewModel
import com.creatorlog.app.ui.theme.DesignSystem
import com.creatorlog.app.ui.theme.referencePalette
import com.creatorlog.app.util.sendFeedbackEmail
import androidx.compose.ui.platform.LocalContext

@Composable
private fun SettingsReferenceTheme(content: @Composable () -> Unit) {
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
fun SettingsScreen(
    onBack: () -> Unit,
    themeMode: Int,
    onThemeModeChanged: (Int) -> Unit,
    viewModel: TrackerViewModel,
    snackbarHostState: SnackbarHostState
) {
    val context = LocalContext.current
    val packageInfo = remember {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
        } catch (_: Exception) {
            null
        }
    }
    val versionName = packageInfo?.versionName ?: "1.8.1"
    val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        packageInfo?.longVersionCode?.toString() ?: "10"
    } else {
        @Suppress("DEPRECATION")
        packageInfo?.versionCode?.toString() ?: "10"
    }

    var showWhatsNew by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }

    SettingsReferenceTheme {
    Scaffold(
        containerColor = referencePalette.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = referencePalette.background),
                title = { Text("Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.size(DesignSystem.MinimumTouchTarget)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(DesignSystem.IconSizeMedium))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = DesignSystem.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(DesignSystem.SectionSpacing)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // Appearance Section
            SettingsSection(title = "Appearance") {
                val themeLabel = when (themeMode) {
                    0 -> "System Default"
                    1 -> "Light Mode"
                    else -> "Dark Mode"
                }
                ActionItem(
                    label = "Theme",
                    description = themeLabel,
                    icon = Icons.Default.Palette,
                    onClick = { showThemeDialog = true }
                )
            }

            // Backup & Restore Section
            SettingsSection(title = "Backup & Restore") {
                BackupSection(viewModel = viewModel, snackbarHostState = snackbarHostState)
                AutoBackupSettingsCard()
                AutoBackupRestoreRow(viewModel = viewModel, snackbarHostState = snackbarHostState)
            }

            // What's New Section
            SettingsSection(title = "Updates") {
                ActionItem(
                    label = "What's New",
                    description = "CreatorLog v$versionName",
                    icon = Icons.Default.NewReleases,
                    onClick = { showWhatsNew = true }
                )
            }

            // About Section
            SettingsSection(title = "About") {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(DesignSystem.CardPadding),
                    horizontalArrangement = Arrangement.spacedBy(DesignSystem.SpacingMedium),
                    verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingSmall)
                ) {
                    Column(modifier = Modifier.widthIn(max = 320.dp)) {
                        Text(
                            text = "CreatorLog",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = referencePalette.accent
                        )
                        Text(
                            text = "Content management for creators",
                            style = MaterialTheme.typography.bodySmall,
                            color = referencePalette.secondary
                        )
                    }
                    Text(
                        text = "v$versionName",
                        style = MaterialTheme.typography.labelLarge,
                        color = referencePalette.accent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = referencePalette.edge)
                
                InfoItem(label = "Build", value = versionCode)
                InfoItem(label = "Developer", value = "Alpha1ne")
                
                Text(
                    text = "© 2026 Alpha1ne. All rights reserved.",
                    style = MaterialTheme.typography.labelSmall,
                    color = referencePalette.secondary,
                    modifier = Modifier.padding(horizontal = DesignSystem.CardPadding, vertical = DesignSystem.SpacingNormal)
                )
            }

            // Support
            SettingsSection(title = "Support & Feedback") {
                val context = LocalContext.current
                ActionItem(
                    label = "Feedback & Bug Reports",
                    icon = Icons.Default.Feedback,
                    onClick = { sendFeedbackEmail(context) }
                )
                ActionItem(label = "Rate Application", icon = Icons.Default.Star)
            }
            
            Spacer(modifier = Modifier.height(116.dp))
        }
    }

    if (showWhatsNew) {
        WhatsNewDialog(
            versionName = versionName,
            versionCode = versionCode,
            onDismiss = { showWhatsNew = false }
        )
    }

    if (showThemeDialog) {
        ThemeSelectionDialog(
            currentMode = themeMode,
            onDismiss = { showThemeDialog = false },
            onSelect = { 
                onThemeModeChanged(it)
                showThemeDialog = false
            }
        )
    }
    }
}

@Composable
fun ThemeSelectionDialog(currentMode: Int, onDismiss: () -> Unit, onSelect: (Int) -> Unit) {
    SettingsReferenceTheme {
    AlertDialog(
        containerColor = referencePalette.surface,
        tonalElevation = 0.dp,
        onDismissRequest = onDismiss,
        title = { Text("Select Theme", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("System Default" to 0, "Light Mode" to 1, "Dark Mode" to 2).forEach { (label, value) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = DesignSystem.MinimumTouchTarget)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (currentMode == value) referencePalette.soft else referencePalette.surface)
                            .selectable(selected = currentMode == value, role = Role.RadioButton, onClick = { onSelect(value) })
                            .padding(vertical = DesignSystem.SpacingNormal)
                    ) {
                        RadioButton(selected = currentMode == value, onClick = null)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = DesignSystem.MinimumTouchTarget)) { Text("Cancel") }
        },
        shape = RoundedCornerShape(DesignSystem.CornerRadiusLarge)
    )
    }
}

@Composable
fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title, 
            style = MaterialTheme.typography.titleSmall, 
            fontWeight = FontWeight.SemiBold,
            color = referencePalette.accent,
            modifier = Modifier.padding(start = DesignSystem.SpacingSmall).semantics { heading() }
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = referencePalette.surface),
            border = androidx.compose.foundation.BorderStroke(DesignSystem.BorderThickness, referencePalette.edge),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                content()
            }
        }
    }
}

@Composable
fun ActionItem(label: String, description: String? = null, icon: ImageVector, onClick: () -> Unit = {}) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = DesignSystem.MinimumTouchTarget)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(36.dp),
            color = referencePalette.soft,
            shape = RoundedCornerShape(12.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = referencePalette.accent, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = referencePalette.ink)
            if (description != null) {
                Text(description, style = MaterialTheme.typography.bodySmall, color = referencePalette.secondary)
            }
        }
        Icon(
            Icons.Default.ChevronRight, 
            contentDescription = null, 
            tint = referencePalette.secondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InfoItem(label: String, value: String) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(DesignSystem.SpacingMedium),
        verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingTiny)
    ) {
        Text(label, modifier = Modifier.widthIn(min = 96.dp), style = MaterialTheme.typography.bodyMedium, color = referencePalette.secondary)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = referencePalette.ink)
    }
}

@Composable
fun WhatsNewDialog(versionName: String, versionCode: String, onDismiss: () -> Unit) {
    SettingsReferenceTheme {
    AlertDialog(
        containerColor = referencePalette.surface,
        tonalElevation = 0.dp,
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = DesignSystem.MinimumTouchTarget)) {
                Text("Got it")
            }
        },
        title = {
            Column {
                Text("What's New", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text("CreatorLog $versionName", style = MaterialTheme.typography.labelMedium, color = referencePalette.accent)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingLarge)
            ) {
                WhatsNewSection(
                    title = "NEW IN V1.8.1",
                    items = listOf(
                        "New navigation bar" to "The bottom bar has a fresh look: a raised circle follows the tab you are on.",
                        "New search bar" to "Search, filter and list/grid view now sit together in one slim bar.",
                        "Promotion chart" to "Each month now shows Paid and Pending together in one bar, with a smooth animation.",
                        "Choose your backup folder" to "In Settings > Backup & Restore you can pick a folder for automatic backups. A copy is saved there too, and it stays even if you uninstall the app.",
                        "Smoother screens" to "Tighter header spacing, and the Dashboard now fades softly as you scroll."
                    )
                )

                WhatsNewSection(
                    title = "PREVIOUSLY IN V1.8.0",
                    items = listOf(
                        "Automatic daily backup" to "Turn it on in Settings > Backup & Restore. CreatorLog saves a backup on your device once a day and keeps the last 7. You can restore any of them from the same screen."
                    )
                )

                WhatsNewSection(
                    title = "PREVIOUSLY IN V1.7.1",
                    items = listOf(
                        "Backup & Restore Reliability" to "• Promotions with a zero amount are now restored.\n• Restoring the same backup again no longer creates duplicates.\n• Spreadsheet (CSV) files with multi-line notes now restore correctly.\n• A clear message now appears when a file cannot be read.",
                        "Reminders" to "• Monthly and yearly repeats now stay on the correct day.\n• Reminders without a set time now notify at 9:00 AM.\n• Repeating reminders are more reliable after a restart.\n• New notification icon.",
                        "Date Picker" to "• Editing an existing date no longer shifts it back by one day."
                    )
                )

                WhatsNewSection(
                    title = "PREVIOUSLY IN V1.7.0",
                    items = listOf(
                        "Promotion Earnings Chart Improvements" to "• View the exact earnings amount displayed above each month's bar.\n• Quickly compare monthly promotion earnings at a glance.\n• Improved chart readability while keeping the existing design."
                    )
                )

                WhatsNewSection(
                    title = "PREVIOUSLY IN V1.6.0",
                    items = listOf(
                        "Complete CreatorLog Rebranding" to "The application has been fully transitioned from its original identity to CreatorLog, including the new technical package identity com.creatorlog.app.",
                        "Daily Streak" to "Added a dedicated Daily Streak experience with current streak, longest streak, total active days, weekly activity, milestones, and achievement tracking.",
                        "Permanent Streak History" to "Earned streak days remain recorded even if the original content is later deleted or edited.",
                        "Streak Activation" to "Streak calculations only begin from the date the Daily Streak feature was activated and do not retroactively count older content.",
                        "Floating Navigation Bar" to "Redesigned the main navigation experience with a compact floating navigation bar, animated active circle, concave notch, and improved alignment.",
                        "Navigation & Back Behavior" to "Improved Android Back navigation so secondary screens return to the Dashboard instead of unexpectedly closing the application.",
                        "Content & Planner UI Improvements" to "Improved search-bar design, Planner cards, form-field visibility, spacing, and floating Add (+) button positioning.",
                        "Settings UI Improvements" to "Redesigned Settings into a more compact and organized layout with cleaner grouped sections.",
                        "Feedback & Bug Reports" to "Added a functional \"Feedback & Bug Reports\" action that opens the user's email application addressed to creatorlogsupport@gmail.com.",
                        "Backup & Restore Improvements" to "Preserved existing backup/restore compatibility while maintaining Planner completion state and existing user data behavior.",
                        "Light & Dark Mode Improvements" to "Improved theme-aware navigation and interface visibility across both Light and Dark modes."
                    )
                )

                WhatsNewSection(
                    title = "VERSION INFORMATION",
                    items = listOf(
                        "CreatorLog $versionName" to "Build $versionCode"
                    )
                )
            }
        },
        shape = RoundedCornerShape(DesignSystem.CornerRadiusLarge)
    )
    }
}

@Composable
private fun WhatsNewSection(title: String, items: List<Pair<String, String>>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = referencePalette.accent
        )
        items.forEach { (header, description) ->
            Column {
                Text(text = "• $header", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = referencePalette.secondary,
                    modifier = Modifier.padding(start = 12.dp)
                )
            }
        }
    }
}
