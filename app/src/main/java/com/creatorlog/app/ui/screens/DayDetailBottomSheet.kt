package com.creatorlog.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creatorlog.app.data.model.Reminder
import com.creatorlog.app.data.model.SongPost
import com.creatorlog.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayDetailBottomSheet(
    selectedDate: Long,
    songs: List<SongPost>,
    reminders: List<Reminder>,
    onDismiss: () -> Unit,
    onAddReminder: () -> Unit,
    onEditReminder: (Reminder) -> Unit,
    onDeleteReminder: (Reminder) -> Unit,
    onOpenSong: (SongPost) -> Unit,
    referenceStyle: Boolean = false
) {
    val dateStr = remember(selectedDate) {
        SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(Date(selectedDate))
    }

    val palette = referencePalette

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = if (referenceStyle) 28.dp else DesignSystem.CornerRadiusLarge, topEnd = if (referenceStyle) 28.dp else DesignSystem.CornerRadiusLarge),
        containerColor = if (referenceStyle) palette.background else MaterialTheme.colorScheme.surface,
        contentColor = if (referenceStyle) palette.ink else contentColorFor(MaterialTheme.colorScheme.surface),
        tonalElevation = DesignSystem.CardElevation
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = DesignSystem.CardPadding)
                .padding(bottom = 116.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingXLarge)
        ) {
            HeaderSection(dateStr, onAddReminder, referenceStyle)

            if (songs.isNotEmpty()) {
                EventSection(title = "Content", icon = Icons.Default.AutoAwesome, color = if (referenceStyle) palette.accent else MaterialTheme.colorScheme.primary) {
                    songs.forEach { song ->
                        SongItem(song, onOpenSong, referenceStyle)
                    }
                }
            }

            if (reminders.isNotEmpty()) {
                val remindersOnDay = reminders.filter { it.isOccurringOn(selectedDate) }
                if (remindersOnDay.isNotEmpty()) {
                    EventSection(title = "Reminders", icon = Icons.Default.NotificationImportant, color = StatusReminder) {
                        remindersOnDay.forEach { reminder ->
                            ReminderItem(reminder, onEditReminder, onDeleteReminder, referenceStyle)
                        }
                    }
                }
            }

            if (songs.isEmpty() && reminders.isEmpty()) {
                EmptyDayState(referenceStyle)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HeaderSection(dateStr: String, onAddReminder: () -> Unit, referenceStyle: Boolean = false) {
    val palette = referencePalette
    val haptic = LocalHapticFeedback.current
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingNormal)
    ) {
        Column {
            Text(text = "Daily Hub", style = MaterialTheme.typography.labelMedium, color = if (referenceStyle) palette.accent else MaterialTheme.colorScheme.primary)
            Text(text = dateStr, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        FilledTonalButton(
            onClick = { 
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onAddReminder() 
            },
            shape = if (referenceStyle) CircleShape else RoundedCornerShape(DesignSystem.CornerRadiusSmall),
            colors = if (referenceStyle) ButtonDefaults.filledTonalButtonColors(containerColor = palette.soft, contentColor = palette.ink) else ButtonDefaults.filledTonalButtonColors(),
            contentPadding = PaddingValues(horizontal = DesignSystem.SpacingMedium, vertical = DesignSystem.SpacingSmall)
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(DesignSystem.IconSizeSmall))
            Spacer(modifier = Modifier.width(DesignSystem.SpacingSmall))
            Text("Reminder", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun EventSection(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}

@Composable
fun SongItem(song: SongPost, onOpenSong: (SongPost) -> Unit, referenceStyle: Boolean = false) {
    val palette = referencePalette
    val haptic = LocalHapticFeedback.current
    Card(
        onClick = { 
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onOpenSong(song) 
        },
        shape = RoundedCornerShape(if (referenceStyle) DesignSystem.CornerRadiusLarge else DesignSystem.CornerRadiusMedium),
        elevation = if (referenceStyle) CardDefaults.cardElevation(defaultElevation = 2.dp) else CardDefaults.cardElevation(),
        colors = if (referenceStyle) CardDefaults.cardColors(containerColor = palette.surface, contentColor = palette.ink) else CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(DesignSystem.BorderThickness, if (referenceStyle) palette.edge else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(DesignSystem.SpacingMedium),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(36.dp).background(if (referenceStyle) palette.soft else MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = if (referenceStyle) palette.accent else MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(DesignSystem.SpacingNormal))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = song.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(text = song.movieName, style = MaterialTheme.typography.bodySmall, color = if (referenceStyle) palette.secondary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = if (referenceStyle) palette.secondary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
        }
    }
}

@Composable
fun ReminderItem(reminder: Reminder, onEdit: (Reminder) -> Unit, onDelete: (Reminder) -> Unit, referenceStyle: Boolean = false) {
    val palette = referencePalette
    val haptic = LocalHapticFeedback.current
    Card(
        shape = RoundedCornerShape(if (referenceStyle) DesignSystem.CornerRadiusLarge else DesignSystem.CornerRadiusMedium),
        elevation = if (referenceStyle) CardDefaults.cardElevation(defaultElevation = 2.dp) else CardDefaults.cardElevation(),
        colors = if (referenceStyle) CardDefaults.cardColors(containerColor = palette.surface, contentColor = palette.ink) else CardDefaults.cardColors(containerColor = StatusReminder.copy(alpha = 0.05f)),
        border = androidx.compose.foundation.BorderStroke(DesignSystem.BorderThickness, if (referenceStyle) palette.edge else StatusReminder.copy(alpha = 0.1f))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(DesignSystem.SpacingMedium),
            verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingSmall)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(36.dp).background(StatusReminder.copy(alpha = 0.1f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Notifications, contentDescription = null, tint = StatusReminder, modifier = Modifier.size(20.dp))
                }
                Spacer(modifier = Modifier.width(DesignSystem.SpacingNormal))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = reminder.title, style = MaterialTheme.typography.titleSmall)
                    if (reminder.note.isNotBlank()) {
                        Text(text = reminder.note, style = MaterialTheme.typography.bodySmall, color = if (referenceStyle) palette.secondary else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (reminder.reminderTime != null) {
                        val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(reminder.reminderDate + reminder.reminderTime))
                        Text(text = timeStr, style = MaterialTheme.typography.labelSmall, color = StatusReminder, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Row(modifier = Modifier.align(Alignment.End)) {
                IconButton(modifier = Modifier.size(DesignSystem.MinimumTouchTarget), onClick = { onEdit(reminder) }) { Icon(Icons.Default.Edit, contentDescription = "Edit reminder: ${reminder.title}", modifier = Modifier.size(20.dp)) }
                IconButton(modifier = Modifier.size(DesignSystem.MinimumTouchTarget), onClick = { 
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onDelete(reminder) 
                }) { Icon(Icons.Default.Delete, contentDescription = "Delete reminder: ${reminder.title}", modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
fun EmptyDayState(referenceStyle: Boolean = false) {
    val palette = referencePalette
    Column(
        modifier = Modifier.fillMaxWidth()
            .background(if (referenceStyle) palette.soft else Color.Transparent, RoundedCornerShape(DesignSystem.CornerRadiusLarge))
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(48.dp), tint = if (referenceStyle) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f))
        Text(text = "Nothing scheduled today.", style = MaterialTheme.typography.bodyMedium, color = if (referenceStyle) palette.secondary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
