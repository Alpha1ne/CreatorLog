package com.creatorlog.app.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creatorlog.app.R
import com.creatorlog.app.ui.StreakDayActivity
import com.creatorlog.app.ui.TrackerViewModel
import com.creatorlog.app.ui.theme.*
import com.creatorlog.app.util.openInstagramApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@Composable
private fun StreakReferenceTheme(content: @Composable () -> Unit) {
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
fun DailyStreakScreen(
    viewModel: TrackerViewModel,
    onBack: () -> Unit
) {
    val stats by viewModel.statsState.collectAsState()

    StreakReferenceTheme {
    Scaffold(
        containerColor = referencePalette.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = referencePalette.background),
                title = { Text("Daily Streak", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold) },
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
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = DesignSystem.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(DesignSystem.SectionSpacing)
        ) {
            Spacer(modifier = Modifier.height(DesignSystem.SpacingSmall))

            stats?.let { dashboardStats ->
                // 1. Creator Profile Section
                CreatorProfileSection()

                // 2. Current Streak Hero
                StreakHeroSection(streak = dashboardStats.currentStreak)

                // 3. Weekly Activity
                WeeklyActivitySection(weeklyData = dashboardStats.streakWeeklyActivity)

                // 4. Today's Status
                TodayStatusSection(isActiveToday = dashboardStats.streakWeeklyActivity.find { it.isToday }?.isActive ?: false)

                // 5. Next Milestone
                MilestoneProgressSection(
                    currentDays = dashboardStats.totalActiveDays,
                    nextMilestone = dashboardStats.nextMilestone,
                    progress = dashboardStats.milestoneProgress
                )

                // 6. Milestone Badges
                MilestoneBadgesSection(
                    achievedMilestones = dashboardStats.achievedMilestones
                )

                // 7. Streak Statistics
                StreakStatsSection(
                    longestStreak = dashboardStats.longestStreak,
                    totalActiveDays = dashboardStats.totalActiveDays
                )

                // 8. Motivational Card
                MotivationalSection()
            }

            Spacer(modifier = Modifier.height(116.dp))
        }
    }
    }
}

fun normalizeUsername(input: String): String {
    val trimmed = input.trim()
    val noAt = trimmed.dropWhile { it == '@' }.trim()
    return if (noAt.isBlank()) "creatorlog" else noAt
}

@Composable
fun CreatorProfileSection() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("vof_settings", Context.MODE_PRIVATE) }
    
    var storedUsername by remember {
        val raw = prefs.getString("instagram_username", "creatorlog") ?: "creatorlog"
        mutableStateOf(normalizeUsername(raw))
    }
    var dpRefreshTrigger by remember { mutableIntStateOf(0) }
    var profileBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }

    val formattedUsername = remember(storedUsername) {
        normalizeUsername(storedUsername)
    }

    LaunchedEffect(dpRefreshTrigger) {
        val file = File(context.filesDir, "profile_dp.jpg")
        if (file.exists() && file.length() > 0) {
            val bitmap = withContext(Dispatchers.IO) {
                try {
                    BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                } catch (_: Exception) {
                    null
                }
            }
            profileBitmap = bitmap
        } else {
            profileBitmap = null
        }
    }

    Card(
        onClick = { showEditDialog = true },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(DesignSystem.CornerRadiusLarge),
        colors = CardDefaults.cardColors(containerColor = referencePalette.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(DesignSystem.BorderThickness, referencePalette.edge)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingSmall)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // Circular 48.dp DP Container
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .border(
                            width = 2.dp,
                            color = referencePalette.edge,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (profileBitmap != null) {
                        Image(
                            bitmap = profileBitmap!!,
                            contentDescription = "Profile Picture",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(referencePalette.accent.copy(alpha = 0.1f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = referencePalette.accent,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }

                // Username and Subtitle
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = formattedUsername,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = referencePalette.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Instagram Creator",
                        style = MaterialTheme.typography.labelMedium,
                        color = referencePalette.secondary
                    )
                }

            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                // Open Instagram App Shortcut Button
                IconButton(
                    onClick = { openInstagramApp(context) },
                    modifier = Modifier.size(DesignSystem.MinimumTouchTarget)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_instagram),
                        contentDescription = "Open Instagram",
                        tint = referencePalette.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                // Edit Profile Button
                IconButton(
                    onClick = { showEditDialog = true },
                    modifier = Modifier.size(DesignSystem.MinimumTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit Profile",
                        tint = referencePalette.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }

    if (showEditDialog) {
        EditProfileDialog(
            currentUsername = storedUsername,
            hasDpImage = profileBitmap != null,
            onDismiss = { showEditDialog = false },
            onSaveUsername = { newUsername ->
                val normalized = normalizeUsername(newUsername)
                prefs.edit().putString("instagram_username", normalized).apply()
                storedUsername = normalized
                showEditDialog = false
            },
            onImageSelected = { uri ->
                val success = saveProfileDpImage(context, uri)
                if (success) {
                    dpRefreshTrigger++
                }
            },
            onRemoveImage = {
                removeProfileDpImage(context)
                dpRefreshTrigger++
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditProfileDialog(
    currentUsername: String,
    hasDpImage: Boolean,
    onDismiss: () -> Unit,
    onSaveUsername: (String) -> Unit,
    onImageSelected: (Uri) -> Unit,
    onRemoveImage: () -> Unit
) {
    var usernameInput by remember { mutableStateOf(currentUsername) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let {
            onImageSelected(it)
        }
    }

    StreakReferenceTheme {
    AlertDialog(
        containerColor = referencePalette.surface,
        tonalElevation = 0.dp,
        onDismissRequest = onDismiss,
        properties = DialogProperties(decorFitsSystemWindows = false),
        modifier = Modifier.systemBarsPadding().imePadding(),
        shape = RoundedCornerShape(DesignSystem.CornerRadiusLarge),
        title = {
            Text(
                text = "Edit Creator Profile",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Profile Picture",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = referencePalette.accent
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.heightIn(min = DesignSystem.MinimumTouchTarget),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddPhotoAlternate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Change Picture", style = MaterialTheme.typography.labelMedium)
                    }

                    if (hasDpImage) {
                        OutlinedButton(
                            onClick = onRemoveImage,
                            modifier = Modifier.heightIn(min = DesignSystem.MinimumTouchTarget),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Remove Profile Picture",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = referencePalette.edge.copy(alpha = 0.3f))

                Text(
                    text = "Instagram Username",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = referencePalette.accent
                )

                OutlinedTextField(
                    value = usernameInput,
                    onValueChange = { usernameInput = it },
                    label = { Text("Username") },
                    placeholder = { Text("e.g. mycreatorpage") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveUsername(usernameInput) },
                modifier = Modifier.heightIn(min = DesignSystem.MinimumTouchTarget),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = DesignSystem.MinimumTouchTarget)) {
                Text("Cancel")
            }
        }
    )
    }
}

private fun saveProfileDpImage(context: Context, uri: Uri): Boolean {
    return try {
        // 1. Decode bounds only to avoid full memory allocation
        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        context.contentResolver.openInputStream(uri)?.use { inputStream ->
            BitmapFactory.decodeStream(inputStream, null, options)
        }

        if (options.outWidth <= 0 || options.outHeight <= 0) return false

        // 2. Calculate inSampleSize
        // We want the final square to be up to 800x800.
        // So we can sample down until the shortest edge is around 800.
        var inSampleSize = 1
        val minEdge = minOf(options.outWidth, options.outHeight)
        while (minEdge / (inSampleSize * 2) >= 800) {
            inSampleSize *= 2
        }

        // 3. Decode the actual bitmap with the calculated inSampleSize
        options.inJustDecodeBounds = false
        options.inSampleSize = inSampleSize
        
        val originalBitmap = context.contentResolver.openInputStream(uri)?.use { inputStream ->
            BitmapFactory.decodeStream(inputStream, null, options)
        } ?: return false

        // 4. Center Crop to 1:1 Square
        val width = originalBitmap.width
        val height = originalBitmap.height
        val squareSize = minOf(width, height)
        val x = (width - squareSize) / 2
        val y = (height - squareSize) / 2

        val croppedBitmap = Bitmap.createBitmap(
            originalBitmap, x, y, squareSize, squareSize
        )

        // 5. Scale to max 800x800 for visual sharpness & small file footprint
        val finalBitmap = if (squareSize > 800) {
            Bitmap.createScaledBitmap(croppedBitmap, 800, 800, true)
        } else {
            croppedBitmap
        }

        // 6. Save to disk
        val file = File(context.filesDir, "profile_dp.jpg")
        file.outputStream().use { outputStream ->
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream)
        }

        // Clean up memory
        if (croppedBitmap != originalBitmap && croppedBitmap != finalBitmap) {
            croppedBitmap.recycle()
        }
        if (finalBitmap != originalBitmap) {
            finalBitmap.recycle()
        }
        originalBitmap.recycle()

        true
    } catch (_: Exception) {
        false
    }
}

private fun removeProfileDpImage(context: Context) {
    try {
        val file = File(context.filesDir, "profile_dp.jpg")
        if (file.exists()) {
            file.delete()
        }
    } catch (_: Exception) {}
}

@Composable
fun StreakHeroSection(streak: Int) {
    Surface(shape = RoundedCornerShape(24.dp), color = referencePalette.soft, contentColor = referencePalette.ink) {
    Column(Modifier.fillMaxWidth().padding(20.dp).semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingSmall)) {
        Text("Current streak", style = MaterialTheme.typography.labelLarge,
            color = referencePalette.secondary)
        Text("$streak Day Streak", style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.SemiBold, color = referencePalette.ink)
        Text("Keep the streak alive!", style = MaterialTheme.typography.bodyMedium,
            color = referencePalette.secondary)
    }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeeklyActivitySection(weeklyData: List<StreakDayActivity>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(DesignSystem.CornerRadiusLarge),
        colors = CardDefaults.cardColors(containerColor = referencePalette.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(DesignSystem.BorderThickness, referencePalette.edge)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                text = "Weekly Activity",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = referencePalette.accent
            )
            
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(DesignSystem.SpacingSmall),
                verticalArrangement = Arrangement.spacedBy(DesignSystem.SpacingMedium)
            ) {
                weeklyData.forEach { day ->
                    WeeklyDayItem(day)
                }
            }
        }
    }
}

@Composable
fun WeeklyDayItem(day: StreakDayActivity) {
    val sdf = SimpleDateFormat("d", Locale.getDefault())
    val dateStr = sdf.format(Date(day.date))
    
    Column(
        modifier = Modifier.widthIn(min = 32.dp).clearAndSetSemantics {
            contentDescription = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(Date(day.date)) +
                (if (day.isToday) ", Today" else "") + (if (day.isActive) ", Active" else ", Inactive")
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = day.dayName,
            style = MaterialTheme.typography.labelSmall,
            color = if (day.isToday) referencePalette.accent else referencePalette.secondary
        )
        
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(
                    when {
                        day.isActive -> referencePalette.accent
                        day.isToday -> referencePalette.accent.copy(alpha = 0.1f)
                        else -> referencePalette.soft
                    }
                )
                .then(
                    if (day.isToday && !day.isActive) Modifier.border(1.dp, referencePalette.accent, CircleShape)
                    else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            if (day.isActive) {
                Icon(Icons.Default.Check, contentDescription = null, tint = referencePalette.background, modifier = Modifier.size(16.dp))
            } else if (day.isToday) {
                Text(text = "⭐", fontSize = 14.sp)
            }
        }
        
        Text(
            text = dateStr,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal,
            color = if (day.isToday) referencePalette.accent else referencePalette.secondary
        )
    }
}

@Composable
fun TodayStatusSection(isActiveToday: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(DesignSystem.CornerRadiusLarge),
        colors = CardDefaults.cardColors(
            containerColor = if (isActiveToday) referencePalette.accent.copy(alpha = 0.05f) 
                             else referencePalette.soft.copy(alpha = 0.3f)
        ),
        border = BorderStroke(
            DesignSystem.BorderThickness, 
            if (isActiveToday) referencePalette.accent.copy(alpha = 0.2f) 
            else referencePalette.edge
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (isActiveToday) Icons.Default.CheckCircle else Icons.Default.Info,
                contentDescription = null,
                tint = referencePalette.accent
            )
            Text(
                text = if (isActiveToday) "✓ Active Today" else "○ No Activity Today",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = referencePalette.ink
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MilestoneProgressSection(currentDays: Int, nextMilestone: Int, progress: Float) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Next Milestone",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "$currentDays / $nextMilestone Days",
                style = MaterialTheme.typography.labelLarge,
                color = referencePalette.accent,
                fontWeight = FontWeight.SemiBold
            )
        }
        
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp)),
            color = referencePalette.accent,
            trackColor = referencePalette.accent.copy(alpha = 0.1f)
        )
        
        Text(
            text = "${nextMilestone - currentDays} days to go",
            style = MaterialTheme.typography.labelMedium,
            color = referencePalette.secondary
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MilestoneBadgesSection(achievedMilestones: Map<Int, Long>) {
    val milestones = listOf(7, 14, 30, 50, 100)
    val fontScale = LocalDensity.current.fontScale
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Milestones", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = ((maxWidth + 12.dp) / (144.dp * fontScale + 12.dp)).toInt().coerceIn(1, 3)
            val itemWidth = (maxWidth - 12.dp * (columns - 1)) / columns
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                milestones.forEach { milestone ->
                    MilestoneBadgeItem(milestone, achievedMilestones.containsKey(milestone),
                        achievedMilestones[milestone], Modifier.width(itemWidth))
                }
            }
        }
    }
}

@Composable
fun MilestoneBadgeItem(milestone: Int, isAchieved: Boolean, achievementDate: Long?, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isAchieved) referencePalette.accent.copy(alpha = 0.05f) 
                             else referencePalette.soft.copy(alpha = 0.3f)
        ),
        border = BorderStroke(
            DesignSystem.BorderThickness, 
            if (isAchieved) referencePalette.accent.copy(alpha = 0.2f) 
            else referencePalette.edge
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        if (isAchieved) referencePalette.accent.copy(alpha = 0.1f) 
                        else referencePalette.secondary.copy(alpha = 0.1f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = if (isAchieved) referencePalette.accent 
                           else referencePalette.secondary,
                    modifier = Modifier.size(24.dp)
                )
            }
            
            Text(
                text = "$milestone Days",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            
            if (isAchieved && achievementDate != null) {
                Text("Earned", style = MaterialTheme.typography.labelSmall, color = referencePalette.accent)
                val sdf = SimpleDateFormat("dd MMM yy", Locale.getDefault())
                Text(
                    text = sdf.format(Date(achievementDate)),
                    style = MaterialTheme.typography.labelSmall,
                    color = referencePalette.secondary
                )
            } else if (!isAchieved) {
                Text(
                    text = "Locked",
                    style = MaterialTheme.typography.labelSmall,
                    color = referencePalette.secondary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StreakStatsSection(longestStreak: Int, totalActiveDays: Int) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 320.dp * fontScale + DesignSystem.CardSpacing) 2 else 1
        val itemWidth = (maxWidth - DesignSystem.CardSpacing * (columns - 1)) / columns
        FlowRow(horizontalArrangement = Arrangement.spacedBy(DesignSystem.CardSpacing),
            verticalArrangement = Arrangement.spacedBy(DesignSystem.CardSpacing)) {
            StatItemCard("Longest Streak", "$longestStreak Days", Icons.Default.Timeline, Modifier.width(itemWidth))
            StatItemCard("Total Active Days", "$totalActiveDays Days", Icons.Default.CalendarToday, Modifier.width(itemWidth))
        }
    }
}

@Composable
fun StatItemCard(label: String, value: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(DesignSystem.CornerRadiusLarge),
        colors = CardDefaults.cardColors(containerColor = referencePalette.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(DesignSystem.BorderThickness, referencePalette.edge)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = referencePalette.accent, modifier = Modifier.size(24.dp))
            Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = referencePalette.secondary)
        }
    }
}

@Composable
fun MotivationalSection() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(DesignSystem.CornerRadiusLarge),
        colors = CardDefaults.cardColors(containerColor = referencePalette.soft.copy(alpha = 0.1f))
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Consistency is the key to growth.",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                color = referencePalette.accent
            )
            Text(
                text = "Create consistently and keep your streak alive!",
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                color = referencePalette.secondary
            )
        }
    }
}
