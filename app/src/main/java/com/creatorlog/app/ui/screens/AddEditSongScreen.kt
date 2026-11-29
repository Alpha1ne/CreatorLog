package com.creatorlog.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.creatorlog.app.data.model.SongPost
import com.creatorlog.app.ui.SongStatus
import com.creatorlog.app.ui.TrackerViewModel
import com.creatorlog.app.ui.theme.DesignSystem
import com.creatorlog.app.ui.theme.referencePalette
import kotlinx.coroutines.launch
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditSongScreen(
    viewModel: TrackerViewModel,
    editingSong: SongPost? = null,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState
) {
    var title by rememberSaveable { mutableStateOf(editingSong?.title ?: "") }
    var movieName by rememberSaveable { mutableStateOf(editingSong?.movieName ?: "") }
    var singers by rememberSaveable { mutableStateOf(editingSong?.singers ?: "") }
    var notes by rememberSaveable { mutableStateOf(editingSong?.notes ?: "") }
    var musicDirector by rememberSaveable { mutableStateOf(editingSong?.musicDirector ?: "") }
    var language by rememberSaveable { mutableStateOf(editingSong?.language ?: "") }
    var postDate by rememberSaveable { mutableStateOf(editingSong?.postDate) }
    var contentLink by rememberSaveable { mutableStateOf(editingSong?.contentLink ?: "") }

    var showDiscardDialog by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = localDayStartToPickerUtc(postDate ?: System.currentTimeMillis())
    )

    val duplicateMatches by viewModel.duplicateMatches.collectAsState()
    val now by viewModel.currentTime.collectAsState()
    val scope = rememberCoroutineScope()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    val hasChanges = remember(title, movieName, singers, notes, musicDirector, language, postDate, contentLink) {
        title != (editingSong?.title ?: "") ||
        movieName != (editingSong?.movieName ?: "") ||
        singers != (editingSong?.singers ?: "") ||
        notes != (editingSong?.notes ?: "") ||
        musicDirector != (editingSong?.musicDirector ?: "") ||
        language != (editingSong?.language ?: "") ||
        postDate != editingSong?.postDate ||
        contentLink != (editingSong?.contentLink ?: "")
    }

    LaunchedEffect(title, movieName, singers) {
        viewModel.checkDuplicateLive(title, movieName, singers, editingSong?.id ?: 0)
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.clearDuplicateWarning() }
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
                title = { Text(if (editingSong == null) "Add Content" else "Edit Content", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = { if (hasChanges) showDiscardDialog = true else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(DesignSystem.IconSizeMedium))
                    }
                },
                actions = {
                    val isLinkValid = contentLink.isBlank() || android.util.Patterns.WEB_URL.matcher(contentLink).matches()
                    IconButton(onClick = { 
                        if (title.isNotBlank() && isLinkValid) {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            saveSong(viewModel, editingSong, title, movieName, singers, notes, musicDirector, language, postDate, contentLink, onBack)
                            scope.launch {
                                snackbarHostState.showSnackbar("Content saved successfully")
                            }
                        }
                    }, enabled = title.isNotBlank() && isLinkValid) {
                        Icon(Icons.Default.Save, contentDescription = "Save", modifier = Modifier.size(DesignSystem.IconSizeMedium))
                    }
                }
            )
        },
        bottomBar = {
            val isLinkValid = contentLink.isBlank() || android.util.Patterns.WEB_URL.matcher(contentLink).matches()
            Surface(modifier = Modifier.imePadding(), shadowElevation = 4.dp, tonalElevation = 0.dp, color = palette.surface) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(DesignSystem.SpacingMedium),
                    horizontalArrangement = Arrangement.spacedBy(DesignSystem.SpacingNormal),
                    verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingSmall)
                ) {
                    OutlinedButton(
                        onClick = onBack, 
                        modifier = Modifier.weight(1f).widthIn(min = 140.dp * LocalDensity.current.fontScale).heightIn(min = DesignSystem.MinimumTouchTarget),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Cancel", style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = { 
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            saveSong(viewModel, editingSong, title, movieName, singers, notes, musicDirector, language, postDate, contentLink, onBack)
                            scope.launch {
                                snackbarHostState.showSnackbar("Content saved successfully")
                            }
                        },
                        enabled = title.isNotBlank() && isLinkValid,
                        modifier = Modifier.weight(1f).widthIn(min = 140.dp * LocalDensity.current.fontScale).heightIn(min = DesignSystem.MinimumTouchTarget),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Save Content", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = maxOf(DesignSystem.ScreenPadding, (LocalConfiguration.current.screenWidthDp.dp - 720.dp) / 2), vertical = DesignSystem.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(DesignSystem.CardSpacing)
        ) {
            DuplicateWarningSection(duplicateMatches = duplicateMatches)

            SongInformationSection(
                title = title, onTitleChange = { title = it },
                movieName = movieName, onMovieNameChange = { movieName = it },
                singers = singers, onSingersChange = { singers = it },
                musicDirector = musicDirector, onMusicDirectorChange = { musicDirector = it },
                language = language, onLanguageChange = { language = it },
                notes = notes, onNotesChange = { notes = it },
                contentLink = contentLink, onContentLinkChange = { contentLink = it }
            )

            SchedulingSection(
                postDate = postDate,
                status = postDate?.let { viewModel.getSongStatus(SongPost(title = title, movieName = movieName, singers = singers, notes = notes, postDate = it), now) },
                onPickDate = { showDatePicker = true },
                onClearDate = { postDate = null }
            )

            if (editingSong != null) {
                MetadataSection(
                    entryNumber = editingSong.entryNumber,
                    status = viewModel.getSongStatus(editingSong, now)
                )
            }

            AttachmentsSection()

            Spacer(modifier = Modifier.height(DesignSystem.SpacingLarge))
        }
    }

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { postDate = pickerUtcToLocalDayStart(it) }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = datePickerState) }
    }
    }
}

private fun saveSong(
    viewModel: TrackerViewModel,
    editingSong: SongPost?,
    title: String,
    movie: String,
    singers: String,
    notes: String,
    director: String,
    lang: String,
    date: Long?,
    link: String,
    onSuccess: () -> Unit
) {
    val finalLink = link.ifBlank { null }
    if (editingSong == null) {
        viewModel.addSongPost(title, movie, singers, notes, director, lang, date, finalLink)
    } else {
        viewModel.updateSongPost(editingSong.id, editingSong.entryNumber, title, movie, singers, notes, director, lang, date, finalLink)
    }
    onSuccess()
}
