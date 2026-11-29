package com.creatorlog.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.creatorlog.app.data.model.Reminder
import com.creatorlog.app.data.model.SongPost
import com.creatorlog.app.ui.TrackerViewModel
import com.creatorlog.app.ui.theme.DesignSystem
import com.creatorlog.app.ui.theme.referencePalette
import kotlinx.coroutines.launch
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    viewModel: TrackerViewModel,
    onNavigateToAddEdit: (SongPost?) -> Unit,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState
) {
    val songPosts by viewModel.allSongPosts.collectAsState()
    val reminders by viewModel.allReminders.collectAsState()

    var selectedDateHub by remember { mutableStateOf<Long?>(null) }
    var hubSongs by remember { mutableStateOf<List<SongPost>>(emptyList()) }
    var hubReminders by remember { mutableStateOf<List<Reminder>>(emptyList()) }
    
    var reminderToEdit by remember { mutableStateOf<Reminder?>(null) }
    var showReminderDialog by remember { mutableStateOf(false) }
    
    val scope = rememberCoroutineScope()
    val palette = referencePalette

    Scaffold(
        containerColor = palette.background,
        contentColor = palette.ink,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column(Modifier.statusBarsPadding()) {
                LandscapeBackdrop(Modifier.fillMaxWidth().height(56.dp))
                TopAppBar(
                    windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = palette.background,
                        titleContentColor = palette.ink,
                        navigationIconContentColor = palette.ink
                    ),
                    title = { Text("Creator Calendar", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(DesignSystem.IconSizeMedium))
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = DesignSystem.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(DesignSystem.SectionSpacing)
        ) {
            Spacer(modifier = Modifier.height(DesignSystem.SpacingSmall))

            CreatorCalendar(
                songs = songPosts ?: emptyList(),
                reminders = reminders ?: emptyList(),
                now = System.currentTimeMillis(),
                selectedDate = selectedDateHub,
                onDateSelected = { date, songs, items ->
                    selectedDateHub = date
                    hubSongs = songs
                    hubReminders = items
                }
            )

            Spacer(modifier = Modifier.height(116.dp))
        }
    }

    if (selectedDateHub != null) {
        DayDetailBottomSheet(
            selectedDate = selectedDateHub!!,
            songs = hubSongs,
            reminders = hubReminders,
            referenceStyle = true,
            onDismiss = { selectedDateHub = null },
            onAddReminder = { 
                reminderToEdit = null
                showReminderDialog = true 
            },
            onEditReminder = { 
                reminderToEdit = it
                showReminderDialog = true 
            },
            onDeleteReminder = { reminder ->
                viewModel.deleteReminder(reminder)
                selectedDateHub = null
                scope.launch {
                    val result = snackbarHostState.showSnackbar(
                        message = "Reminder deleted",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoDeleteReminder()
                    }
                }
            },
            onOpenSong = { onNavigateToAddEdit(it); selectedDateHub = null }
        )
    }

    if (showReminderDialog) {
        ReminderEditDialog(
            reminder = reminderToEdit,
            initialDate = selectedDateHub ?: System.currentTimeMillis(),
            onDismiss = { showReminderDialog = false },
            onSave = { title, note, time, notify, repeat ->
                if (reminderToEdit == null) {
                    viewModel.addReminder(title, note, selectedDateHub!!, time, notify, null, repeat)
                    scope.launch { snackbarHostState.showSnackbar("Reminder created") }
                } else {
                    viewModel.updateReminder(reminderToEdit!!.id, title, note, selectedDateHub!!, time, notify, null, reminderToEdit!!.createdAt, repeat)
                    scope.launch { snackbarHostState.showSnackbar("Reminder updated") }
                }
                showReminderDialog = false
                selectedDateHub = null
            }
        )
    }
}
