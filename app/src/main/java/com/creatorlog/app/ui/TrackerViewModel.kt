package com.creatorlog.app.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.creatorlog.app.data.local.AppDatabase
import androidx.room.withTransaction
import com.creatorlog.app.data.model.IdeaVaultEntry
import com.creatorlog.app.data.model.Reminder
import com.creatorlog.app.data.model.RepeatType
import com.creatorlog.app.data.model.SongPost
import com.creatorlog.app.data.model.Promotion
import com.creatorlog.app.data.model.PaymentStatus
import com.creatorlog.app.data.repository.TrackerRepository
import com.creatorlog.app.util.NotificationHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.*

enum class IdeaFilter { ALL, PENDING, POSTED }

enum class PromotionFilter { ALL, PAID, PENDING, PARTIAL }

enum class ViewMode { LIST, GRID }

enum class MatchLevel { EXACT, POSSIBLE, SIMILAR }

enum class SongStatus { SCHEDULED, POSTED }

data class MonthlyEarning(val monthYear: String, val amount: Double, val pendingAmount: Double = 0.0)

data class PromotionStats(
    val totalEarnings: Double = 0.0,
    val paidEarnings: Double = 0.0,
    val pendingEarnings: Double = 0.0,
    val partiallyPaidEarnings: Double = 0.0,
    val monthlyEarnings: List<MonthlyEarning> = emptyList()
)

data class DuplicateGroup(
    val exact: List<SongPost> = emptyList(),
    val possible: List<SongPost> = emptyList(),
    val similar: List<SongPost> = emptyList()
) {
    val isEmpty: Boolean get() = exact.isEmpty() && possible.isEmpty() && similar.isEmpty()
    val bestMatch: SongPost? get() = exact.firstOrNull() ?: possible.firstOrNull() ?: similar.firstOrNull()
    val topLevel: MatchLevel? get() = when {
        exact.isNotEmpty() -> MatchLevel.EXACT
        possible.isNotEmpty() -> MatchLevel.POSSIBLE
        similar.isNotEmpty() -> MatchLevel.SIMILAR
        else -> null
    }
}

class TrackerViewModel(
    application: Application,
    private val streamReader: ((Uri) -> String?)? = null
) : AndroidViewModel(application) {

    private val database = AppDatabase.getDatabase(application)
    private val repository: TrackerRepository
    private val notificationHelper = NotificationHelper(application)
    private val prefs = application.getSharedPreferences("vof_settings", Context.MODE_PRIVATE)

    // Time tracking for dynamic status
    private val _currentTime = MutableStateFlow(System.currentTimeMillis())
    val currentTime: StateFlow<Long> = _currentTime.asStateFlow()

    // Raw streams from DB
    val allSongPosts: StateFlow<List<SongPost>?>
    val allIdeas: StateFlow<List<IdeaVaultEntry>?>
    val allReminders: StateFlow<List<Reminder>?>
    val allPromotions: StateFlow<List<Promotion>?>

    // Search Query States
    val searchQuery = MutableStateFlow("")
    val ideasSearchQuery = MutableStateFlow("")
    val promotionSearchQuery = MutableStateFlow("")
    val ideasFilter = MutableStateFlow(IdeaFilter.ALL)
    val promotionStatusFilter = MutableStateFlow(PromotionFilter.ALL)
    val promotionViewMode = MutableStateFlow(ViewMode.LIST)

    init {
        repository = TrackerRepository(database.songPostDao(), database.ideaVaultDao(), database.reminderDao(), database.promotionDao())
        
        allSongPosts = repository.allSongPosts
            .onEach { 
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

        allIdeas = repository.allIdeas
            .onEach { 
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

        allReminders = repository.allReminders
            .onEach { 
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

        allPromotions = repository.allPromotions
            .onEach { 
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

        // Setup strategic time refresh for content scheduling
        viewModelScope.launch {
            allSongPosts.collect { songs ->
                if (songs != null) {
                    updateCurrentTime()
                    scheduleNextRefresh(songs)
                }
            }
        }
    }

    private fun updateCurrentTime() {
        _currentTime.value = System.currentTimeMillis()
    }

    private var nextRefreshJob: kotlinx.coroutines.Job? = null
    private fun scheduleNextRefresh(songs: List<SongPost>) {
        nextRefreshJob?.cancel()
        val now = System.currentTimeMillis()
        val nextScheduledTime = songs
            .mapNotNull { it.postDate }
            .filter { it > now }
            .minOrNull()

        if (nextScheduledTime != null) {
            val delayMillis = nextScheduledTime - now + 1000 // Add 1s buffer
            nextRefreshJob = viewModelScope.launch {
                kotlinx.coroutines.delay(delayMillis)
                updateCurrentTime()
            }
        }
    }

    fun onResume() {
        updateCurrentTime()
    }

    // Reactive list of songs matching the search query
    @OptIn(ExperimentalCoroutinesApi::class)
    val searchedSongs: StateFlow<List<SongPost>> = searchQuery
        .flatMapLatest { query ->
            repository.searchSongPosts(query)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Reactive list of ideas matching the search query and filter
    @OptIn(ExperimentalCoroutinesApi::class)
    val searchedIdeas: StateFlow<List<IdeaVaultEntry>> = combine(ideasSearchQuery, ideasFilter) { query, filter ->
        query to filter
    }.flatMapLatest { (query, filter) ->
        repository.searchIdeas(query).map { list ->
            when (filter) {
                IdeaFilter.ALL -> list
                IdeaFilter.PENDING -> list.filter { !it.isPosted }
                IdeaFilter.POSTED -> list.filter { it.isPosted }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val searchedPromotions: StateFlow<List<Promotion>> = promotionSearchQuery
        .flatMapLatest { query ->
            repository.searchPromotions(query)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Live Duplication Alert State (Grouped)
    private val _duplicateMatches = MutableStateFlow(DuplicateGroup())
    val duplicateMatches: StateFlow<DuplicateGroup> = _duplicateMatches.asStateFlow()

    // Screen-level state helpers
    fun checkDuplicateLive(title: String, movie: String, singers: String, excludeId: Int = 0) {
        if (title.isBlank()) {
            _duplicateMatches.value = DuplicateGroup()
            return
        }
        viewModelScope.launch {
            val potential = repository.getPotentialDuplicates(title.trim())
            val matches = potential.filter { it.id != excludeId }
            
            val cleanTitle = title.lowercase().trim()
            val cleanMovie = movie.lowercase().trim()
            val cleanSingers = singers.lowercase().trim()

            val exact = mutableListOf<SongPost>()
            val possible = mutableListOf<SongPost>()
            val similar = mutableListOf<SongPost>()

            matches.forEach { song ->
                val sTitle = song.title.lowercase().trim()
                val sMovie = song.movieName.lowercase().trim()
                val sSingers = song.singers.lowercase().trim()

                if (sTitle == cleanTitle) {
                    when {
                        sMovie == cleanMovie && sSingers == cleanSingers -> exact.add(song)
                        sMovie == cleanMovie -> possible.add(song)
                        else -> similar.add(song)
                    }
                }
            }
            
            _duplicateMatches.value = DuplicateGroup(
                exact = exact.sortedByDescending { it.postDate ?: 0L },
                possible = possible.sortedByDescending { it.postDate ?: 0L },
                similar = similar.sortedByDescending { it.postDate ?: 0L }
            )
        }
    }

    fun clearDuplicateWarning() {
        _duplicateMatches.value = DuplicateGroup()
    }

    // --- Song CRUD ---
    fun addSongPost(title: String, movieName: String, singers: String, notes: String, musicDirector: String, language: String, postDate: Long?, contentLink: String? = null) {
        viewModelScope.launch {
            val maxNum = repository.getMaxEntryNumber()
            repository.insertSongPost(
                SongPost(
                    entryNumber = maxNum + 1,
                    title = title.trim(),
                    movieName = movieName.trim(),
                    singers = singers.trim(),
                    notes = notes.trim(),
                    musicDirector = musicDirector.trim(),
                    language = language.trim(),
                    postDate = postDate?.let { normalizeDateToDayStart(it) },
                    contentLink = contentLink?.trim(),
                    isPostedConfirmed = false // Legacy field, not used in v1.2 logic
                )
            )
        }
    }

    fun updateSongPost(id: Int, entryNumber: Long, title: String, movieName: String, singers: String, notes: String, musicDirector: String, language: String, postDate: Long?, contentLink: String? = null) {
        viewModelScope.launch {
            repository.updateSongPost(
                SongPost(
                    id = id,
                    entryNumber = entryNumber,
                    title = title.trim(),
                    movieName = movieName.trim(),
                    singers = singers.trim(),
                    notes = notes.trim(),
                    musicDirector = musicDirector.trim(),
                    language = language.trim(),
                    postDate = postDate?.let { normalizeDateToDayStart(it) },
                    contentLink = contentLink?.trim(),
                    isPostedConfirmed = false // Legacy field
                )
            )
        }
    }
    
    private var lastDeletedSong: SongPost? = null

    fun deleteSongPost(songPost: SongPost) {
        viewModelScope.launch {
            lastDeletedSong = songPost
            repository.deleteSongPost(songPost)
        }
    }

    fun undoDeleteSong() {
        lastDeletedSong?.let { song ->
            viewModelScope.launch {
                repository.insertSongPost(song)
                lastDeletedSong = null
            }
        }
    }

    // --- Content Planner CRUD ---
    fun addIdea(title: String, content: String, category: String?, color: Long?, isPosted: Boolean) {
        viewModelScope.launch {
            repository.insertIdea(
                IdeaVaultEntry(
                    title = title.trim(),
                    content = content.trim(),
                    category = category?.trim(),
                    color = color,
                    isPosted = isPosted,
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis(),
                    isPinned = false
                )
            )
        }
    }

    fun updateIdea(id: Int, title: String, content: String, category: String?, color: Long?, isPosted: Boolean, isPinned: Boolean, createdAt: Long) {
        viewModelScope.launch {
            repository.updateIdea(
                IdeaVaultEntry(
                    id = id,
                    title = title.trim(),
                    content = content.trim(),
                    category = category?.trim(),
                    color = color,
                    isPosted = isPosted,
                    createdAt = createdAt,
                    updatedAt = System.currentTimeMillis(),
                    isPinned = isPinned
                )
            )
        }
    }

    fun togglePin(idea: IdeaVaultEntry) {
        viewModelScope.launch {
            repository.updateIdea(idea.copy(isPinned = !idea.isPinned, updatedAt = System.currentTimeMillis()))
        }
    }

    private var lastDeletedIdea: IdeaVaultEntry? = null

    fun deleteIdea(idea: IdeaVaultEntry) {
        viewModelScope.launch {
            lastDeletedIdea = idea
            repository.deleteIdea(idea)
        }
    }

    fun undoDeleteIdea() {
        lastDeletedIdea?.let { idea ->
            viewModelScope.launch {
                repository.insertIdea(idea)
                lastDeletedIdea = null
            }
        }
    }

    // --- Reminder CRUD ---
    fun addReminder(title: String, note: String, reminderDate: Long, reminderTime: Long?, notificationsEnabled: Boolean, colorLabel: String?, repeatType: RepeatType = RepeatType.NONE) {
        viewModelScope.launch {
            val reminder = Reminder(
                title = title.trim(),
                note = note.trim(),
                reminderDate = normalizeDateToDayStart(reminderDate),
                reminderTime = reminderTime,
                repeatType = repeatType,
                notificationsEnabled = notificationsEnabled,
                colorLabel = colorLabel,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            val id = repository.insertReminder(reminder)
            val savedReminder = reminder.copy(id = id.toInt())
            if (notificationsEnabled) {
                notificationHelper.scheduleReminder(savedReminder)
            }
        }
    }

    fun updateReminder(id: Int, title: String, note: String, reminderDate: Long, reminderTime: Long?, notificationsEnabled: Boolean, colorLabel: String?, createdAt: Long, repeatType: RepeatType = RepeatType.NONE) {
        viewModelScope.launch {
            val reminder = Reminder(
                id = id,
                title = title.trim(),
                note = note.trim(),
                reminderDate = normalizeDateToDayStart(reminderDate),
                reminderTime = reminderTime,
                repeatType = repeatType,
                notificationsEnabled = notificationsEnabled,
                colorLabel = colorLabel,
                createdAt = createdAt,
                updatedAt = System.currentTimeMillis()
            )
            repository.updateReminder(reminder)
            notificationHelper.cancelReminder(id)
            if (notificationsEnabled) {
                notificationHelper.scheduleReminder(reminder)
            }
        }
    }

    private var lastDeletedReminder: Reminder? = null

    fun deleteReminder(reminder: Reminder) {
        viewModelScope.launch {
            lastDeletedReminder = reminder
            repository.deleteReminder(reminder)
            notificationHelper.cancelReminder(reminder.id)
        }
    }

    fun undoDeleteReminder() {
        lastDeletedReminder?.let { reminder ->
            viewModelScope.launch {
                val id = repository.insertReminder(reminder)
                val restored = reminder.copy(id = id.toInt())
                if (restored.notificationsEnabled) {
                    notificationHelper.scheduleReminder(restored)
                }
                lastDeletedReminder = null
            }
        }
    }

    // --- Promotion CRUD ---
    fun addPromotion(title: String, amount: Double, status: PaymentStatus, client: String?, link: String?, notes: String?, paymentDate: Long?) {
        viewModelScope.launch {
            repository.insertPromotion(Promotion(
                promotionTitle = title.trim(),
                amount = amount,
                paymentStatus = status,
                client = client?.trim(),
                contentLink = link?.trim(),
                notes = notes?.trim(),
                paymentDate = paymentDate?.let { normalizeDateToDayStart(it) }
            ))
        }
    }

    fun updatePromotion(id: Int, title: String, amount: Double, status: PaymentStatus, client: String?, link: String?, notes: String?, createdAt: Long, paymentDate: Long?) {
        viewModelScope.launch {
            repository.updatePromotion(Promotion(
                id = id,
                promotionTitle = title.trim(),
                amount = amount,
                paymentStatus = status,
                client = client?.trim(),
                contentLink = link?.trim(),
                notes = notes?.trim(),
                createdAt = createdAt,
                paymentDate = paymentDate?.let { normalizeDateToDayStart(it) }
            ))
        }
    }

    private var lastDeletedPromotion: Promotion? = null
    fun deletePromotion(promotion: Promotion) {
        viewModelScope.launch {
            lastDeletedPromotion = promotion
            repository.deletePromotion(promotion)
        }
    }

    fun undoDeletePromotion() {
        lastDeletedPromotion?.let { promo ->
            viewModelScope.launch {
                repository.insertPromotion(promo)
                lastDeletedPromotion = null
            }
        }
    }

    // --- Dashboard Stats Calculations ---
    val statsState: StateFlow<DashboardStats?> = combine(
        allSongPosts,
        allIdeas,
        allReminders,
        allPromotions,
        currentTime
    ) { songs, ideas, reminders, promotions, now ->
        val res = if (songs == null || ideas == null || reminders == null || promotions == null) {
            null
        } else {
            calculateStats(songs, ideas, reminders, promotions, now)
        }
        res
    }
    .flowOn(Dispatchers.Default)
    .distinctUntilChanged()
    .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val todayAgendaItems = combine(allSongPosts, allReminders, currentTime) { songs, reminders, now ->
        val res = if (songs == null || reminders == null) {
            emptyList<SongPost>() to emptyList<Reminder>()
        } else {
            val today = normalizeDateToDayStart(now)
            val todaySongs = songs.filter { it.postDate == today }
            val todayReminders = reminders.filter { it.isOccurringOn(today) }
            todaySongs to todayReminders
        }
        res
    }
    .flowOn(Dispatchers.Default)
    .distinctUntilChanged()
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList<SongPost>() to emptyList<Reminder>())

    private fun calculateStats(songs: List<SongPost>, ideas: List<IdeaVaultEntry>, reminders: List<Reminder>, promotions: List<Promotion>, now: Long): DashboardStats {
        if (songs.isEmpty() && ideas.isEmpty() && reminders.isEmpty() && promotions.isEmpty()) {
            return DashboardStats(isLibraryEmpty = true)
        }

        // --- Daily Streak Persistence & History Sync ---
        val activationDate = if (prefs.contains("streak_activation_date")) {
            prefs.getLong("streak_activation_date", 0L)
        } else {
            val todayTs = normalizeDateToDayStart(now)
            prefs.edit().putLong("streak_activation_date", todayTs).apply()
            todayTs
        }

        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        
        // 1. Identify qualifying days from CURRENT database snapshot
        // Must be after activation and not in the future
        val currentQualifyingDays = (songs.asSequence()
            .filter { it.postDate != null && it.postDate!! >= activationDate && it.postDate!! <= now }
            .map { normalizeDateToDayStart(it.postDate!!) }
            + ideas.asSequence()
            .filter { it.isPosted && it.updatedAt >= activationDate && it.updatedAt <= now }
            .map { normalizeDateToDayStart(it.updatedAt) })
            .distinct()
            .toList()

        // 2. Sync current snapshot into permanent history (never remove, only add)
        val historySet = prefs.getStringSet("streak_history", emptySet())?.toMutableSet() ?: mutableSetOf()
        var historyChanged = false
        currentQualifyingDays.forEach { ts ->
            if (historySet.add(sdf.format(Date(ts)))) {
                historyChanged = true
            }
        }
        if (historyChanged) {
            prefs.edit().putStringSet("streak_history", historySet).apply()
        }

        // 3. Source of truth for streaks: Persistent history filtered by activation date
        val allActiveDays = historySet.mapNotNull {
            try { sdf.parse(it)?.time } catch (_: Exception) { null }
        }.filter { it >= activationDate && it <= now }.sorted()

        val todayStart = normalizeDateToDayStart(now)

        // --- Standard Stats Calculations ---
        var postedCount = 0
        var scheduledCount = 0
        var songsPostedToday = 0
        var songsLast7Days = 0
        var songsThisMonth = 0
        var lastMonthPosted = 0
        
        val sevenDaysAgo = now - (7L * 24 * 60 * 60 * 1000L)
        
        val calendar = Calendar.getInstance()
        val currentMonth = calendar.get(Calendar.MONTH)
        val currentYear = calendar.get(Calendar.YEAR)
        
        calendar.add(Calendar.MONTH, -1)
        val lastMonth = calendar.get(Calendar.MONTH)
        val lastMonthYear = calendar.get(Calendar.YEAR)

        val singerMap = mutableMapOf<String, Int>()
        val movieMap = mutableMapOf<String, Int>()
        val languageMap = mutableMapOf<String, Int>()
        val dayOfWeekMap = mutableMapOf<Int, Int>()
        val heatmapMap = mutableMapOf<Long, Int>()
        val weeklyActivity = IntArray(7) { 0 }

        val startOfWeek = Calendar.getInstance().apply { 
            timeInMillis = todayStart
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            if (timeInMillis > todayStart) add(Calendar.WEEK_OF_YEAR, -1)
        }.timeInMillis

        songs.forEach { song ->
            val status = getSongStatus(song, now)
            if (status == SongStatus.POSTED) postedCount++
            else if (status == SongStatus.SCHEDULED) scheduledCount++

            song.postDate?.let { date ->
                val dayStart = normalizeDateToDayStart(date)
                
                if (date in todayStart..now) songsPostedToday++
                if (date in sevenDaysAgo..now) songsLast7Days++
                
                val c = Calendar.getInstance().apply { timeInMillis = date }
                val m = c.get(Calendar.MONTH)
                val y = c.get(Calendar.YEAR)
                
                if (date <= now) {
                    if (m == currentMonth && y == currentYear) songsThisMonth++
                    if (m == lastMonth && y == lastMonthYear) lastMonthPosted++
                    
                    // Frequencies
                    song.singers.split(",").forEach { 
                        val s = it.trim()
                        if (s.isNotBlank()) singerMap[s] = (singerMap[s] ?: 0) + 1
                    }
                    val movie = song.movieName.trim()
                    if (movie.isNotBlank()) movieMap[movie] = (movieMap[movie] ?: 0) + 1
                    val lang = song.language.trim()
                    if (lang.isNotBlank()) languageMap[lang] = (languageMap[lang] ?: 0) + 1
                    
                    val dow = c.get(Calendar.DAY_OF_WEEK)
                    dayOfWeekMap[dow] = (dayOfWeekMap[dow] ?: 0) + 1
                    
                    if (date >= startOfWeek) {
                        val idx = if (dow == Calendar.SUNDAY) 6 else dow - 2
                        if (idx in 0..6) weeklyActivity[idx]++
                    }

                    heatmapMap[dayStart] = (heatmapMap[dayStart] ?: 0) + 1
                }
            }
        }

        val categoryCounts = ideas.asSequence()
            .mapNotNull { it.category?.trim() }
            .filter { it.isNotBlank() }
            .groupBy { it }
            .mapValues { it.value.size }
        val mostUsedCategory = categoryCounts.maxByOrNull { it.value }?.key ?: "N/A"

        val favDayIdx = dayOfWeekMap.maxByOrNull { it.value }?.key
        val favDayName = when (favDayIdx) {
            Calendar.SUNDAY -> "Sunday"
            Calendar.MONDAY -> "Monday"
            Calendar.TUESDAY -> "Tuesday"
            Calendar.WEDNESDAY -> "Wednesday"
            Calendar.THURSDAY -> "Thursday"
            Calendar.FRIDAY -> "Friday"
            Calendar.SATURDAY -> "Saturday"
            else -> "N/A"
        }

        // Duplicate Stats
        val duplicateCount = songs.groupBy { 
                val title = it.title.lowercase().trim()
                val movie = it.movieName.lowercase().trim()
                val singers = it.singers.lowercase().trim()
                "$title|$movie|$singers"
            }.count { it.value.size > 1 }

        // --- Dashboard Streak Metrics ---
        val milestones = listOf(7, 14, 30, 50, 100)
        val achievedMilestones = mutableMapOf<Int, Long>()
        milestones.forEach { milestone ->
            if (allActiveDays.size >= milestone) {
                // Achievement date is the N-th unique day in history
                achievedMilestones[milestone] = allActiveDays[milestone - 1]
            }
        }

        val nextMilestone = milestones.find { it > allActiveDays.size } ?: 100
        val prevMilestone = milestones.lastOrNull { it <= allActiveDays.size } ?: 0
        val milestoneProgress = if (nextMilestone > prevMilestone) {
            (allActiveDays.size - prevMilestone).toFloat() / (nextMilestone - prevMilestone)
        } else 1f

        // Weekly Streak Activity (for Daily Streak screen)
        val streakWeekly = mutableListOf<StreakDayActivity>()
        val cal = Calendar.getInstance()
        cal.timeInMillis = todayStart
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        if (cal.timeInMillis > todayStart) cal.add(Calendar.WEEK_OF_YEAR, -1)
        
        val dayFormat = SimpleDateFormat("EEE", Locale.getDefault())
        repeat(7) {
            val dateTs = cal.timeInMillis
            streakWeekly.add(
                StreakDayActivity(
                    date = dateTs,
                    dayName = dayFormat.format(cal.time),
                    isActive = allActiveDays.contains(dateTs),
                    isToday = dateTs == todayStart
                )
            )
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }

        return DashboardStats(
            totalSongs = songs.size,
            postedSongsCount = postedCount,
            scheduledSongsCount = scheduledCount,
            postingProgress = if (songs.isNotEmpty()) (postedCount.toFloat() / songs.size * 100).toInt() else 0,
            duplicateSongsCount = duplicateCount,
            isLibraryEmpty = songs.isEmpty() && ideas.isEmpty(),
            songsPostedToday = songsPostedToday,
            songsLast7Days = songsLast7Days,
            songsThisMonth = songsThisMonth,
            mostPostedSinger = singerMap.maxByOrNull { it.value }?.key ?: "N/A",
            mostPostedMovie = movieMap.maxByOrNull { it.value }?.key ?: "N/A",
            mostUsedLanguage = languageMap.maxByOrNull { it.value }?.key ?: "N/A",
            pendingIdeasCount = ideas.count { !it.isPosted },
            postedIdeasCount = ideas.count { it.isPosted },
            currentStreak = calculateStreak(allActiveDays, todayStart),
            longestStreak = calculateLongestStreak(allActiveDays),
            totalActiveDays = allActiveDays.size,
            weeklyActivity = weeklyActivity.toList(),
            streakWeeklyActivity = streakWeekly,
            nextMilestone = nextMilestone,
            milestoneProgress = milestoneProgress,
            achievedMilestones = achievedMilestones,
            lastMonthPostedCount = lastMonthPosted,
            favouritePostingDay = favDayName,
            mostUsedCategory = mostUsedCategory,
            activityHeatmap = heatmapMap,
            totalReminders = reminders.size,
            promotionStats = calculatePromotionStats(promotions)
        )
    }

    private fun calculateStreak(uniqueDays: List<Long>, todayStart: Long): Int {
        if (uniqueDays.isEmpty()) return 0
        val sortedDays = uniqueDays.sortedDescending()
        val first = sortedDays.first()
        
        // Streak is alive if there was activity today OR yesterday
        if (first == todayStart || first == todayStart - (24 * 60 * 60 * 1000L)) {
            var streak = 1
            for (i in 0 until sortedDays.size - 1) {
                if (sortedDays[i] - sortedDays[i+1] == (24 * 60 * 60 * 1000L)) {
                    streak++
                } else break
            }
            return streak
        }
        return 0
    }

    private fun calculateLongestStreak(uniqueDays: List<Long>): Int {
        if (uniqueDays.isEmpty()) return 0
        val sortedDays = uniqueDays.sorted()
        var longest = 1
        var current = 1
        for (i in 0 until sortedDays.size - 1) {
            if (sortedDays[i+1] - sortedDays[i] == (24 * 60 * 60 * 1000L)) {
                current++
            } else {
                longest = maxOf(longest, current)
                current = 1
            }
        }
        return maxOf(longest, current)
    }

    private fun calculatePromotionStats(promotions: List<Promotion>): PromotionStats {
        if (promotions.isEmpty()) return PromotionStats()

        var total = 0.0
        var paid = 0.0
        var pending = 0.0
        var partially = 0.0

        val monthlyMap = mutableMapOf<String, Double>()
        val pendingMap = mutableMapOf<String, Double>()
        val cal = Calendar.getInstance()
        val internalKeySdf = SimpleDateFormat("yyyy-MM", Locale.getDefault())
        val displayLabelSdf = SimpleDateFormat("MMM", Locale.getDefault())

        // Last 6 months window initialization
        val last6MonthsInfo = mutableListOf<Pair<String, String>>() // InternalKey to DisplayLabel
        for (i in 5 downTo 0) {
            val c = Calendar.getInstance()
            c.add(Calendar.MONTH, -i)
            val internalKey = internalKeySdf.format(c.time)
            val displayLabel = displayLabelSdf.format(c.time)
            last6MonthsInfo.add(internalKey to displayLabel)
            monthlyMap[internalKey] = 0.0
            pendingMap[internalKey] = 0.0
        }

        promotions.forEach { promo ->
            total += promo.amount
            when (promo.paymentStatus) {
                PaymentStatus.PAID -> {
                    paid += promo.amount
                    
                    // FIX 1 & 2: Only PAID promotions contribute to the monthly chart, using paymentDate.
                    // FIX 3: Fallback to createdAt if paymentDate is null.
                    cal.timeInMillis = promo.paymentDate ?: promo.createdAt
                    val internalKey = internalKeySdf.format(cal.time)
                    
                    if (monthlyMap.containsKey(internalKey)) {
                        monthlyMap[internalKey] = monthlyMap[internalKey]!! + promo.amount
                    }
                }
                PaymentStatus.PENDING -> {
                    pending += promo.amount
                    cal.timeInMillis = promo.createdAt
                    val internalKey = internalKeySdf.format(cal.time)
                    if (pendingMap.containsKey(internalKey)) {
                        pendingMap[internalKey] = pendingMap[internalKey]!! + promo.amount
                    }
                }
                PaymentStatus.PARTIALLY_PAID -> {
                    partially += promo.amount
                    cal.timeInMillis = promo.createdAt
                    val internalKey = internalKeySdf.format(cal.time)
                    if (pendingMap.containsKey(internalKey)) {
                        pendingMap[internalKey] = pendingMap[internalKey]!! + promo.amount
                    }
                }
            }
        }

        val monthlyEarningsList = last6MonthsInfo.map { (key, label) ->
            MonthlyEarning(label, monthlyMap[key] ?: 0.0, pendingMap[key] ?: 0.0)
        }

        return PromotionStats(
            totalEarnings = total,
            paidEarnings = paid,
            pendingEarnings = pending,
            partiallyPaidEarnings = partially,
            monthlyEarnings = monthlyEarningsList
        )
    }
    
    fun getSongStatus(song: SongPost, now: Long): SongStatus? {
        val date = song.postDate ?: return null
        val todayStart = normalizeDateToDayStart(now)
        return if (date <= todayStart) SongStatus.POSTED else SongStatus.SCHEDULED
    }

    private fun normalizeDateToDayStart(timestamp: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = timestamp
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private companion object {
        const val CURRENT_BACKUP_VERSION = 1
    }

    private fun parseRepeatType(raw: String?): RepeatType {
        if (raw.isNullOrBlank()) return RepeatType.NONE
        val clean = raw.trim().uppercase()
        return try {
            RepeatType.valueOf(clean)
        } catch (_: Exception) {
            android.util.Log.w("TrackerViewModel", "Unknown or invalid repeatType '$raw', falling back to RepeatType.NONE")
            RepeatType.NONE
        }
    }

    // --- JSON Backup & Export ---
    suspend fun exportBackupJson(): String = withContext(Dispatchers.Default) {
        val root = JSONObject()
        root.put("version", CURRENT_BACKUP_VERSION)
        root.put("appVersion", com.creatorlog.app.BuildConfig.VERSION_NAME)
        root.put("schemaVersion", 11)
        root.put("exportedAt", System.currentTimeMillis())

        val songs = repository.allSongPosts.first()
        val songsArray = JSONArray()
        songs.forEach { song ->
            songsArray.put(JSONObject().apply {
                put("id", song.id)
                put("entryNumber", song.entryNumber)
                put("title", song.title)
                put("movieName", song.movieName)
                put("singers", song.singers)
                put("notes", song.notes)
                put("musicDirector", song.musicDirector)
                put("language", song.language)
                put("postDate", song.postDate ?: JSONObject.NULL)
                put("contentLink", song.contentLink ?: JSONObject.NULL)
                put("isPostedConfirmed", song.isPostedConfirmed)
            })
        }
        root.put("songs", songsArray)

        val ideas = repository.allIdeas.first()
        val ideasArray = JSONArray()
        ideas.forEach { idea ->
            ideasArray.put(JSONObject().apply {
                put("id", idea.id)
                put("title", idea.title)
                put("content", idea.content)
                put("category", idea.category)
                put("color", idea.color)
                put("isPosted", idea.isPosted)
                put("createdAt", idea.createdAt)
                put("updatedAt", idea.updatedAt)
                put("isPinned", idea.isPinned)
            })
        }
        root.put("ideas", ideasArray)

        val reminders = repository.allReminders.first()
        val remindersArray = JSONArray()
        reminders.forEach { reminder ->
            remindersArray.put(JSONObject().apply {
                put("id", reminder.id)
                put("title", reminder.title)
                put("note", reminder.note)
                put("reminderDate", reminder.reminderDate)
                put("reminderTime", reminder.reminderTime ?: JSONObject.NULL)
                put("repeatType", reminder.repeatType.name)
                put("notificationsEnabled", reminder.notificationsEnabled)
                put("colorLabel", reminder.colorLabel ?: JSONObject.NULL)
                put("createdAt", reminder.createdAt)
                put("updatedAt", reminder.updatedAt)
            })
        }
        root.put("reminders", remindersArray)

        val promotions = repository.allPromotions.first()
        val promotionsArray = JSONArray()
        promotions.forEach { promo ->
            promotionsArray.put(JSONObject().apply {
                put("id", promo.id)
                put("promotionTitle", promo.promotionTitle)
                put("amount", promo.amount)
                put("paymentStatus", promo.paymentStatus.name)
                put("client", promo.client ?: JSONObject.NULL)
                put("contentLink", promo.contentLink ?: JSONObject.NULL)
                put("notes", promo.notes ?: JSONObject.NULL)
                put("createdAt", promo.createdAt)
                put("paymentDate", promo.paymentDate ?: JSONObject.NULL)
            })
        }
        root.put("promotions", promotionsArray)

        root.toString(4)
    }

    suspend fun importBackupJson(jsonString: String): Boolean = withContext(Dispatchers.IO) {
        if (jsonString.isBlank()) return@withContext false
        try {
            val root = JSONObject(jsonString)
            if (root.has("version")) {
                if (root.isNull("version")) {
                    android.util.Log.w("TrackerViewModel", "Invalid backup version: explicit null")
                    return@withContext false
                }
                val rawVersion = root.opt("version")
                if (rawVersion !is Int) {
                    android.util.Log.w("TrackerViewModel", "Invalid backup version data type: ${rawVersion?.javaClass?.simpleName}")
                    return@withContext false
                }
                if (rawVersion < 1) {
                    android.util.Log.w("TrackerViewModel", "Invalid non-positive backup version: $rawVersion")
                    return@withContext false
                }
                if (rawVersion > CURRENT_BACKUP_VERSION) {
                    android.util.Log.w("TrackerViewModel", "Unsupported future backup version: $rawVersion")
                    return@withContext false
                }
            }

            // Upfront Parsing & Validation into Memory Lists
            val songsToImport = mutableListOf<JSONObject>()
            if (root.has("songs")) {
                val songsArray = root.getJSONArray("songs")
                for (i in 0 until songsArray.length()) {
                    val sObj = songsArray.getJSONObject(i)
                    if (sObj.has("title") && sObj.has("movieName")) {
                        songsToImport.add(sObj)
                    } else {
                        android.util.Log.w("TrackerViewModel", "Skipping malformed JSON song entry: $sObj")
                    }
                }
                songsToImport.sortBy { it.optLong("postDate", 0L) }
            }

            val ideasToImport = mutableListOf<IdeaVaultEntry>()
            if (root.has("ideas")) {
                val ideasArray = root.getJSONArray("ideas")
                for (i in 0 until ideasArray.length()) {
                    val iObj = ideasArray.getJSONObject(i)
                    if (iObj.has("title") && iObj.has("content")) {
                        ideasToImport.add(
                            IdeaVaultEntry(
                                title = iObj.getString("title"),
                                content = iObj.getString("content"),
                                category = iObj.optString("category", ""),
                                color = if (iObj.isNull("color")) null else iObj.getLong("color"),
                                isPosted = iObj.optBoolean("isPosted", false),
                                createdAt = iObj.optLong("createdAt", System.currentTimeMillis()),
                                updatedAt = iObj.optLong("updatedAt", System.currentTimeMillis()),
                                isPinned = iObj.optBoolean("isPinned", false)
                            )
                        )
                    } else {
                        android.util.Log.w("TrackerViewModel", "Skipping malformed JSON idea entry: $iObj")
                    }
                }
            }

            val remindersToImport = mutableListOf<Reminder>()
            if (root.has("reminders")) {
                val remindersArray = root.getJSONArray("reminders")
                for (i in 0 until remindersArray.length()) {
                    val rObj = remindersArray.getJSONObject(i)
                    if (rObj.has("title") && rObj.has("reminderDate")) {
                        val repeatStr = if (rObj.has("repeatType") && !rObj.isNull("repeatType")) rObj.optString("repeatType") else null
                        val repeatType = parseRepeatType(repeatStr)

                        remindersToImport.add(
                            Reminder(
                                title = rObj.getString("title"),
                                note = rObj.optString("note", ""),
                                reminderDate = normalizeDateToDayStart(rObj.getLong("reminderDate")),
                                reminderTime = if (rObj.isNull("reminderTime")) null else rObj.getLong("reminderTime"),
                                repeatType = repeatType,
                                notificationsEnabled = rObj.optBoolean("notificationsEnabled", false),
                                colorLabel = if (rObj.isNull("colorLabel")) null else rObj.getString("colorLabel"),
                                createdAt = rObj.optLong("createdAt", System.currentTimeMillis()),
                                updatedAt = rObj.optLong("updatedAt", System.currentTimeMillis())
                            )
                        )
                    } else {
                        android.util.Log.w("TrackerViewModel", "Skipping malformed JSON reminder entry: $rObj")
                    }
                }
            }

            val promotionsToImport = mutableListOf<Promotion>()
            if (root.has("promotions")) {
                val promoArray = root.getJSONArray("promotions")
                for (i in 0 until promoArray.length()) {
                    val pObj = promoArray.getJSONObject(i)
                    if (pObj.has("promotionTitle") && pObj.has("amount")) {
                        val amount = pObj.getDouble("amount")
                        if (amount >= 0.0) {
                            promotionsToImport.add(
                                Promotion(
                                    promotionTitle = pObj.getString("promotionTitle"),
                                    amount = amount,
                                    paymentStatus = try { PaymentStatus.valueOf(pObj.optString("paymentStatus", "PENDING")) } catch (_: Exception) { PaymentStatus.PENDING },
                                    client = if (pObj.isNull("client")) null else pObj.getString("client"),
                                    contentLink = if (pObj.isNull("contentLink")) null else pObj.getString("contentLink"),
                                    notes = if (pObj.isNull("notes")) null else pObj.getString("notes"),
                                    createdAt = pObj.optLong("createdAt", System.currentTimeMillis()),
                                    paymentDate = if (pObj.isNull("paymentDate")) null else normalizeDateToDayStart(pObj.getLong("paymentDate"))
                                )
                            )
                        }
                    }
                }
            }

            // ATOMIC ROOM TRANSACTION
            val scheduledReminders = mutableListOf<Reminder>()
            database.withTransaction {
                if (songsToImport.isNotEmpty()) {
                    var currentMax = repository.getMaxEntryNumber()
                    songsToImport.forEach { sObj ->
                        val title = sObj.getString("title")
                        val movie = sObj.getString("movieName")
                        val singers = sObj.optString("singers", "")
                        if (repository.checkDuplicate(title, movie, singers) == null) {
                            val importedNum = sObj.optLong("entryNumber", 0L)
                            val finalNum = if (importedNum > 0) importedNum else {
                                currentMax++
                                currentMax
                            }
                            repository.insertSongPost(
                                SongPost(
                                    entryNumber = finalNum,
                                    title = title,
                                    movieName = movie,
                                    singers = singers,
                                    notes = sObj.optString("notes", ""),
                                    musicDirector = sObj.optString("musicDirector", ""),
                                    language = sObj.optString("language", ""),
                                    postDate = if (sObj.isNull("postDate")) null else normalizeDateToDayStart(sObj.getLong("postDate")),
                                    contentLink = if (sObj.isNull("contentLink")) null else sObj.getString("contentLink"),
                                    isPostedConfirmed = false
                                )
                            )
                            if (finalNum > currentMax) currentMax = finalNum
                        }
                    }
                }

                if (ideasToImport.isNotEmpty()) {
                    val existingIdeas = repository.allIdeas.first()
                    ideasToImport.forEach { idea ->
                        val exists = existingIdeas.any {
                            it.title == idea.title &&
                            it.content == idea.content &&
                            it.createdAt == idea.createdAt
                        }
                        if (!exists) {
                            repository.insertIdea(idea)
                        }
                    }
                }

                if (remindersToImport.isNotEmpty()) {
                    val existingReminders = repository.allReminders.first()
                    remindersToImport.forEach { reminder ->
                        val exists = existingReminders.any {
                            it.title == reminder.title &&
                            it.reminderDate == reminder.reminderDate &&
                            it.reminderTime == reminder.reminderTime &&
                            it.repeatType == reminder.repeatType &&
                            it.createdAt == reminder.createdAt
                        }
                        if (!exists) {
                            val id = repository.insertReminder(reminder)
                            if (reminder.notificationsEnabled) {
                                scheduledReminders.add(reminder.copy(id = id.toInt()))
                            }
                        }
                    }
                }

                if (promotionsToImport.isNotEmpty()) {
                    val existingPromotions = repository.allPromotions.first()
                    promotionsToImport.forEach { promo ->
                        val exists = existingPromotions.any {
                            it.promotionTitle == promo.promotionTitle &&
                            it.amount == promo.amount &&
                            it.paymentStatus == promo.paymentStatus &&
                            it.createdAt == promo.createdAt
                        }
                        if (!exists) {
                            repository.insertPromotion(promo)
                        }
                    }
                }
            }

            scheduledReminders.forEach { reminder ->
                try {
                    notificationHelper.scheduleReminder(reminder)
                } catch (e: Exception) {
                    android.util.Log.w("TrackerViewModel", "Failed to schedule reminder id=${reminder.id} after restore", e)
                }
            }
            true
        } catch (e: Exception) {
            android.util.Log.e("TrackerViewModel", "Error importing JSON backup", e)
            false
        }
    }

    // --- CSV Backup & Export ---
    suspend fun exportBackupCsvSongs(): String = withContext(Dispatchers.Default) {
        val sb = StringBuilder()
        sb.append("id,entryNumber,title,movieName,singers,notes,musicDirector,language,postDate,contentLink,isPostedConfirmed\n")
        allSongPosts.value?.forEach { song ->
            sb.append("${song.id},")
              .append("${song.entryNumber},")
              .append("\"${song.title.replace("\"", "\"\"")}\",")
              .append("\"${song.movieName.replace("\"", "\"\"")}\",")
              .append("\"${song.singers.replace("\"", "\"\"")}\",")
              .append("\"${song.notes.replace("\"", "\"\"")}\",")
              .append("\"${song.musicDirector.replace("\"", "\"\"")}\",")
              .append("\"${song.language.replace("\"", "\"\"")}\",")
              .append("${song.postDate ?: ""},")
              .append("\"${(song.contentLink ?: "").replace("\"", "\"\"")}\",")
              .append("${song.isPostedConfirmed}\n")
        }
        sb.toString()
    }

    suspend fun exportBackupCsvIdeas(): String = withContext(Dispatchers.Default) {
        val sb = StringBuilder()
        sb.append("id,title,content,category,color,isPosted,createdAt,updatedAt,isPinned\n")
        allIdeas.value?.forEach { idea ->
            sb.append("${idea.id},")
              .append("\"${idea.title.replace("\"", "\"\"")}\",")
              .append("\"${idea.content.replace("\"", "\"\"")}\",")
              .append("\"${(idea.category ?: "").replace("\"", "\"\"")}\",")
              .append("${idea.color ?: ""},")
              .append("${idea.isPosted},")
              .append("${idea.createdAt},")
              .append("${idea.updatedAt},")
              .append("${idea.isPinned}\n")
        }
        sb.toString()
    }

    suspend fun exportBackupCsvReminders(): String = withContext(Dispatchers.Default) {
        val sb = StringBuilder()
        sb.append("id,title,note,reminderDate,reminderTime,notificationsEnabled,colorLabel,createdAt,updatedAt,repeatType\n")
        allReminders.value?.forEach { reminder ->
            sb.append("${reminder.id},")
              .append("\"${reminder.title.replace("\"", "\"\"")}\",")
              .append("\"${reminder.note.replace("\"", "\"\"")}\",")
              .append("${reminder.reminderDate},")
              .append("${reminder.reminderTime ?: ""},")
              .append("${reminder.notificationsEnabled},")
              .append("\"${(reminder.colorLabel ?: "").replace("\"", "\"\"")}\",")
              .append("${reminder.createdAt},")
              .append("${reminder.updatedAt},")
              .append("${reminder.repeatType.name}\n")
        }
        sb.toString()
    }

    suspend fun exportBackupCsvPromotions(): String = withContext(Dispatchers.Default) {
        val sb = StringBuilder()
        sb.append("id,promotionTitle,amount,paymentStatus,client,contentLink,notes,createdAt,paymentDate\n")
        allPromotions.value?.forEach { promo ->
            sb.append("${promo.id},")
              .append("\"${promo.promotionTitle.replace("\"", "\"\"")}\",")
              .append("${promo.amount},")
              .append("${promo.paymentStatus.name},")
              .append("\"${(promo.client ?: "").replace("\"", "\"\"")}\",")
              .append("\"${(promo.contentLink ?: "").replace("\"", "\"\"")}\",")
              .append("\"${(promo.notes ?: "").replace("\"", "\"\"")}\",")
              .append("${promo.createdAt},")
              .append("${promo.paymentDate ?: ""}\n")
        }
        sb.toString()
    }

    suspend fun importBackupCsvSongs(csvString: String): Boolean = withContext(Dispatchers.IO) {
        if (csvString.isBlank()) return@withContext false
        try {
            val lines = splitCsvRecords(csvString)
            if (lines.size < 2) return@withContext false
            
            val header = lines.first().split(",")
            val entryNumIdx = header.indexOf("entryNumber")
            val titleIdx = header.indexOf("title")
            val movieIdx = header.indexOf("movieName")
            val singersIdx = header.indexOf("singers")
            val notesIdx = header.indexOf("notes")
            val directorIdx = header.indexOf("musicDirector")
            val langIdx = header.indexOf("language")
            val dateIdx = header.indexOf("postDate")
            val linkIdx = header.indexOf("contentLink")
            
            val rowsToImport = mutableListOf<List<String>>()
            for (i in 1 until lines.size) {
                val line = lines[i]
                if (line.isBlank()) continue
                val parts = parseCsvLine(line)
                if (parts.size >= 3) rowsToImport.add(parts)
            }
            
            database.withTransaction {
                var currentMax = repository.getMaxEntryNumber()
                rowsToImport.forEach { parts ->
                    val title = if (titleIdx != -1 && parts.size > titleIdx) parts[titleIdx] else ""
                    val movieName = if (movieIdx != -1 && parts.size > movieIdx) parts[movieIdx] else ""
                    
                    if (title.isNotBlank() && movieName.isNotBlank()) {
                        val singers = if (singersIdx != -1 && parts.size > singersIdx) parts[singersIdx] else ""
                        
                        if (repository.checkDuplicate(title, movieName, singers) == null) {
                            val importedNum = if (entryNumIdx != -1 && parts.size > entryNumIdx) parts[entryNumIdx].toLongOrNull() ?: 0L else 0L
                            val finalNum = if (importedNum > 0) importedNum else {
                                currentMax++
                                currentMax
                            }
                            
                            val postDate = if (dateIdx != -1 && parts.size > dateIdx) parts[dateIdx].toLongOrNull()?.let { normalizeDateToDayStart(it) } else null
                            val contentLink = if (linkIdx != -1 && parts.size > linkIdx && parts[linkIdx].isNotBlank()) parts[linkIdx] else null

                            repository.insertSongPost(SongPost(
                                entryNumber = finalNum,
                                title = title,
                                movieName = movieName,
                                singers = singers,
                                notes = if (notesIdx != -1 && parts.size > notesIdx) parts[notesIdx] else "",
                                musicDirector = if (directorIdx != -1 && parts.size > directorIdx) parts[directorIdx] else "",
                                language = if (langIdx != -1 && parts.size > langIdx) parts[langIdx] else "",
                                postDate = postDate,
                                contentLink = contentLink,
                                isPostedConfirmed = false
                            ))
                            if (finalNum > currentMax) currentMax = finalNum
                        }
                    }
                }
            }
            true
        } catch (e: Exception) {
            android.util.Log.e("TrackerViewModel", "Error importing CSV songs", e)
            false
        }
    }

    suspend fun importBackupCsvIdeas(csvString: String): Boolean = withContext(Dispatchers.IO) {
        if (csvString.isBlank()) return@withContext false
        try {
            val lines = splitCsvRecords(csvString)
            if (lines.size < 2) return@withContext false
            
            val header = lines.first().split(",")
            val titleIdx = header.indexOf("title")
            val contentIdx = header.indexOf("content")
            val catIdx = header.indexOf("category")
            val colorIdx = header.indexOf("color")
            val isPostedIdx = header.indexOf("isPosted")
            val createdIdx = header.indexOf("createdAt")
            val updatedIdx = header.indexOf("updatedAt")
            val pinnedIdx = header.indexOf("isPinned")

            val ideasToImport = mutableListOf<IdeaVaultEntry>()
            for (i in 1 until lines.size) {
                val line = lines[i]
                if (line.isBlank()) continue
                val parts = parseCsvLine(line)
                if (parts.size < 3) continue
                
                val title = if (titleIdx != -1 && parts.size > titleIdx) parts[titleIdx] else parts[1]
                val content = if (contentIdx != -1 && parts.size > contentIdx) parts[contentIdx] else parts[2]
                if (title.isNotBlank() && content.isNotBlank()) {
                    ideasToImport.add(
                        IdeaVaultEntry(
                            title = title,
                            content = content,
                            category = if (catIdx != -1 && parts.size > catIdx && parts[catIdx].isNotBlank()) parts[catIdx] else null,
                            color = if (colorIdx != -1 && parts.size > colorIdx && parts[colorIdx].isNotBlank()) parts[colorIdx].toLongOrNull() else null,
                            isPosted = if (isPostedIdx != -1 && parts.size > isPostedIdx) parts[isPostedIdx].toBoolean() else false,
                            createdAt = if (createdIdx != -1 && parts.size > createdIdx) parts[createdIdx].toLongOrNull() ?: System.currentTimeMillis() else System.currentTimeMillis(),
                            updatedAt = if (updatedIdx != -1 && parts.size > updatedIdx) parts[updatedIdx].toLongOrNull() ?: System.currentTimeMillis() else System.currentTimeMillis(),
                            isPinned = if (pinnedIdx != -1 && parts.size > pinnedIdx) parts[pinnedIdx].toBoolean() else false
                        )
                    )
                }
            }

            database.withTransaction {
                val existingIdeas = repository.allIdeas.first()
                ideasToImport.forEach { idea ->
                    val exists = existingIdeas.any {
                        it.title == idea.title &&
                        it.content == idea.content &&
                        it.createdAt == idea.createdAt
                    }
                    if (!exists) {
                        repository.insertIdea(idea)
                    }
                }
            }
            true
        } catch (e: Exception) {
            android.util.Log.e("TrackerViewModel", "Error importing CSV ideas", e)
            false
        }
    }

    suspend fun importBackupCsvReminders(csvString: String): Boolean = withContext(Dispatchers.IO) {
        if (csvString.isBlank()) return@withContext false
        try {
            val lines = splitCsvRecords(csvString)
            if (lines.size < 2) return@withContext false
            
            val header = lines.first().split(",")
            val titleIdx = header.indexOf("title")
            val noteIdx = header.indexOf("note")
            val dateIdx = header.indexOf("reminderDate")
            val timeIdx = header.indexOf("reminderTime")
            val repeatTypeIdx = header.indexOf("repeatType")
            val notifyIdx = header.indexOf("notificationsEnabled")
            val colorIdx = header.indexOf("colorLabel")
            val createdIdx = header.indexOf("createdAt")
            val updatedIdx = header.indexOf("updatedAt")

            val remindersToImport = mutableListOf<Reminder>()
            for (i in 1 until lines.size) {
                val line = lines[i]
                if (line.isBlank()) continue
                val parts = parseCsvLine(line)
                if (parts.size < 3) continue
                
                val title = if (titleIdx != -1 && parts.size > titleIdx) parts[titleIdx] else parts[1]
                val date = if (dateIdx != -1 && parts.size > dateIdx) parts[dateIdx].toLongOrNull() ?: 0L else parts[3].toLongOrNull() ?: 0L
                if (title.isNotBlank()) {
                    val repeatStr = if (repeatTypeIdx != -1 && parts.size > repeatTypeIdx) parts[repeatTypeIdx] else null
                    val repeatType = parseRepeatType(repeatStr)

                    remindersToImport.add(
                        Reminder(
                            title = title,
                            note = if (noteIdx != -1 && parts.size > noteIdx) parts[noteIdx] else "",
                            reminderDate = normalizeDateToDayStart(date),
                            reminderTime = if (timeIdx != -1 && parts.size > timeIdx && parts[timeIdx].isNotBlank()) parts[timeIdx].toLongOrNull() else null,
                            repeatType = repeatType,
                            notificationsEnabled = if (notifyIdx != -1 && parts.size > notifyIdx) parts[notifyIdx].toBoolean() else false,
                            colorLabel = if (colorIdx != -1 && parts.size > colorIdx && parts[colorIdx].isNotBlank()) parts[colorIdx] else null,
                            createdAt = if (createdIdx != -1 && parts.size > createdIdx) parts[createdIdx].toLongOrNull() ?: System.currentTimeMillis() else System.currentTimeMillis(),
                            updatedAt = if (updatedIdx != -1 && parts.size > updatedIdx) parts[updatedIdx].toLongOrNull() ?: System.currentTimeMillis() else System.currentTimeMillis()
                        )
                    )
                }
            }

            val scheduledReminders = mutableListOf<Reminder>()
            database.withTransaction {
                val existingReminders = repository.allReminders.first()
                remindersToImport.forEach { reminder ->
                    val exists = existingReminders.any {
                        it.title == reminder.title &&
                        it.reminderDate == reminder.reminderDate &&
                        it.reminderTime == reminder.reminderTime &&
                        it.repeatType == reminder.repeatType &&
                        it.createdAt == reminder.createdAt
                    }
                    if (!exists) {
                        val id = repository.insertReminder(reminder)
                        if (reminder.notificationsEnabled) {
                            scheduledReminders.add(reminder.copy(id = id.toInt()))
                        }
                    }
                }
            }

            scheduledReminders.forEach { reminder ->
                try {
                    notificationHelper.scheduleReminder(reminder)
                } catch (e: Exception) {
                    android.util.Log.w("TrackerViewModel", "Failed to schedule reminder id=${reminder.id} after restore", e)
                }
            }
            true
        } catch (e: Exception) {
            android.util.Log.e("TrackerViewModel", "Error importing CSV reminders", e)
            false
        }
    }

    suspend fun importBackupCsvPromotions(csvString: String): Boolean = withContext(Dispatchers.IO) {
        if (csvString.isBlank()) return@withContext false
        try {
            val lines = splitCsvRecords(csvString)
            if (lines.size < 2) return@withContext false
            
            val header = lines.first().split(",")
            val titleIdx = header.indexOf("promotionTitle")
            val amountIdx = header.indexOf("amount")
            val statusIdx = header.indexOf("paymentStatus")
            val clientIdx = header.indexOf("client")
            val linkIdx = header.indexOf("contentLink")
            val notesIdx = header.indexOf("notes")
            val createdIdx = header.indexOf("createdAt")
            val paymentDateIdx = header.indexOf("paymentDate")

            val promotionsToImport = mutableListOf<Promotion>()
            for (i in 1 until lines.size) {
                val line = lines[i]
                if (line.isBlank()) continue
                val parts = parseCsvLine(line)
                if (parts.size < 3) continue
                
                val title = if (titleIdx != -1 && parts.size > titleIdx) parts[titleIdx] else parts[1]
                val amount = if (amountIdx != -1 && parts.size > amountIdx) parts[amountIdx].toDoubleOrNull() else null
                if (title.isNotBlank() && amount != null && amount >= 0.0) {
                    val paymentDate = if (paymentDateIdx != -1 && parts.size > paymentDateIdx && parts[paymentDateIdx].isNotBlank()) {
                        parts[paymentDateIdx].toLongOrNull()?.let { normalizeDateToDayStart(it) }
                    } else null

                    promotionsToImport.add(
                        Promotion(
                            promotionTitle = title,
                            amount = amount,
                            paymentStatus = if (statusIdx != -1 && parts.size > statusIdx) {
                                try { PaymentStatus.valueOf(parts[statusIdx]) } catch (_: Exception) { PaymentStatus.PENDING }
                            } else PaymentStatus.PENDING,
                            client = if (clientIdx != -1 && parts.size > clientIdx && parts[clientIdx].isNotBlank()) parts[clientIdx] else null,
                            contentLink = if (linkIdx != -1 && parts.size > linkIdx && parts[linkIdx].isNotBlank()) parts[linkIdx] else null,
                            notes = if (notesIdx != -1 && parts.size > notesIdx && parts[notesIdx].isNotBlank()) parts[notesIdx] else null,
                            createdAt = if (createdIdx != -1 && parts.size > createdIdx) parts[createdIdx].toLongOrNull() ?: System.currentTimeMillis() else System.currentTimeMillis(),
                            paymentDate = paymentDate
                        )
                    )
                }
            }

            database.withTransaction {
                val existingPromotions = repository.allPromotions.first()
                promotionsToImport.forEach { promo ->
                    val exists = existingPromotions.any {
                        it.promotionTitle == promo.promotionTitle &&
                        it.amount == promo.amount &&
                        it.paymentStatus == promo.paymentStatus &&
                        it.createdAt == promo.createdAt
                    }
                    if (!exists) {
                        repository.insertPromotion(promo)
                    }
                }
            }
            true
        } catch (e: Exception) {
            android.util.Log.e("TrackerViewModel", "Error importing CSV promotions", e)
            false
        }
    }

    private fun splitCsvRecords(csv: String): List<String> {
        val records = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < csv.length) {
            val c = csv[i]
            if (c == '\"') {
                inQuotes = !inQuotes
                current.append(c)
            } else if (c == '\n' && !inQuotes) {
                var rec = current.toString()
                if (rec.endsWith('\r')) {
                    rec = rec.substring(0, rec.length - 1)
                }
                records.add(rec)
                current.setLength(0)
            } else {
                current.append(c)
            }
            i++
        }
        if (current.isNotEmpty()) {
            var rec = current.toString()
            if (rec.endsWith('\r')) {
                rec = rec.substring(0, rec.length - 1)
            }
            records.add(rec)
        }
        return records
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (c == '\"') {
                if (inQuotes && i + 1 < line.length && line[i + 1] == '\"') {
                    current.append('\"')
                    i++
                } else inQuotes = !inQuotes
            } else if (c == ',' && !inQuotes) {
                result.add(current.toString())
                current.setLength(0)
            } else current.append(c)
            i++
        }
        result.add(current.toString())
        return result
    }

    // --- File I/O Helpers for SAF ---
    fun writeToFile(uri: Uri, content: String, onResult: (Boolean) -> Unit): Job =
        viewModelScope.launch {
            val success = withContext(Dispatchers.IO) {
                try {
                    ensureActive()
                    if (content.isEmpty()) return@withContext false
                    val outputStream = getApplication<Application>().contentResolver.openOutputStream(uri)
                        ?: return@withContext false
                    OutputStreamWriter(outputStream, Charsets.UTF_8).use { writer ->
                        ensureActive()
                        writer.write(content)
                        writer.flush()
                    }
                    ensureActive()
                    true
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    false
                }
            }
            ensureActive()
            onResult(success)
        }


    fun readFromFile(uri: Uri, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val content = withContext(Dispatchers.IO) {
                try {
                    streamReader?.invoke(uri) ?: getApplication<Application>().contentResolver.openInputStream(uri)?.use { inputStream ->
                        BufferedReader(InputStreamReader(inputStream)).use { reader ->
                            reader.readText()
                        }
                    }
                } catch (e: Exception) {
                    null
                }
            }
            onResult(content)
        }
    }
}

class TrackerViewModelFactory(private val application: Application) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TrackerViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return TrackerViewModel(application) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}

data class DashboardStats(
    val totalSongs: Int = 0,
    val postedSongsCount: Int = 0,
    val scheduledSongsCount: Int = 0,
    val postingProgress: Int = 0,
    val duplicateSongsCount: Int = 0,
    val isLibraryEmpty: Boolean = true,
    val songsPostedToday: Int = 0,
    val songsLast7Days: Int = 0,
    val songsThisMonth: Int = 0,
    val mostPostedSinger: String = "N/A",
    val mostPostedMovie: String = "N/A",
    val mostUsedLanguage: String = "N/A",
    val pendingIdeasCount: Int = 0,
    val postedIdeasCount: Int = 0,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val totalActiveDays: Int = 0,
    val weeklyActivity: List<Int> = List(7) { 0 },
    val streakWeeklyActivity: List<StreakDayActivity> = emptyList(),
    val nextMilestone: Int = 7,
    val milestoneProgress: Float = 0f,
    val achievedMilestones: Map<Int, Long> = emptyMap(),
    val lastMonthPostedCount: Int = 0,
    val favouritePostingDay: String = "N/A",
    val mostUsedCategory: String = "N/A",
    val activityHeatmap: Map<Long, Int> = emptyMap(),
    val totalReminders: Int = 0,
    val promotionStats: PromotionStats = PromotionStats()
)

data class StreakDayActivity(
    val date: Long,
    val dayName: String,
    val isActive: Boolean,
    val isToday: Boolean
)
