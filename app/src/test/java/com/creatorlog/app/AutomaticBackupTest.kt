package com.creatorlog.app

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.creatorlog.app.data.local.AppDatabase
import com.creatorlog.app.data.model.IdeaVaultEntry
import com.creatorlog.app.data.model.PaymentStatus
import com.creatorlog.app.data.model.Promotion
import com.creatorlog.app.data.model.Reminder
import com.creatorlog.app.data.model.RepeatType
import com.creatorlog.app.data.model.SongPost
import com.creatorlog.app.ui.TrackerViewModel
import com.creatorlog.app.util.AutomaticBackupEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AutomaticBackupTest {

    private lateinit var app: Application
    private lateinit var db: AppDatabase
    private lateinit var viewModel: TrackerViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()

        // 1. Construct an isolated, temporary in-memory Room database
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        // 2. Set AppDatabase.INSTANCE to our in-memory database via reflection
        val field = AppDatabase::class.java.getDeclaredField("INSTANCE")
        field.isAccessible = true
        field.set(null, db)

        viewModel = TrackerViewModel(app)

        // Clear backup directory before each test
        val backupDir = AutomaticBackupEngine.getBackupDirectory(app)
        backupDir.listFiles()?.forEach { it.delete() }
    }

    @After
    fun tearDown() {
        if (::db.isInitialized && db.isOpen) {
            db.close()
        }
        try {
            val field = AppDatabase::class.java.getDeclaredField("INSTANCE")
            field.isAccessible = true
            field.set(null, null)
        } catch (_: Exception) {}

        val backupDir = AutomaticBackupEngine.getBackupDirectory(app)
        backupDir.listFiles()?.forEach { it.delete() }
    }

    @Test
    fun performAutomaticBackup_createsFileMatchingRegex() = runTest {
        val createdFile = AutomaticBackupEngine.performAutomaticBackup(app)
        assertTrue("Created file must exist", createdFile.exists())
        assertTrue(
            "Filename '${createdFile.name}' must match AUTO_BACKUP_REGEX",
            AutomaticBackupEngine.AUTO_BACKUP_REGEX.matches(createdFile.name)
        )
    }

    @Test
    fun retentionPolicy_afterNineBackups_keepsOnlySevenNewest() = runTest {
        repeat(9) {
            AutomaticBackupEngine.performAutomaticBackup(app)
        }
        val remainingFiles = AutomaticBackupEngine.getAutomaticBackupFiles(app)
        assertEquals("Exactly 7 backups should remain after 9 runs", 7, remainingFiles.size)
    }

    @Test
    fun sameSecondBackups_getDifferentFilenames() = runTest {
        val backup1 = AutomaticBackupEngine.performAutomaticBackup(app)
        val backup2 = AutomaticBackupEngine.performAutomaticBackup(app)

        assertTrue("First backup file must exist", backup1.exists())
        assertTrue("Second backup file must exist", backup2.exists())
        assertNotEquals("Two backups created in rapid succession must have distinct filenames", backup1.name, backup2.name)
    }

    @Test
    fun roundTrip_seedDatabase_exportAndImportOnFreshDatabase_allDataMatches() = runTest {
        // Seed songs, ideas, reminders, and promotions synchronously into DAOs
        db.songPostDao().insertSongPost(
            SongPost(
                entryNumber = 1,
                title = "Song Alpha",
                movieName = "Movie A",
                singers = "Singer A",
                notes = "Notes A",
                musicDirector = "Director A",
                language = "Tamil",
                postDate = 1795270000000L,
                contentLink = "http://link.com/a",
                isPostedConfirmed = false
            )
        )
        db.ideaVaultDao().insertIdea(
            IdeaVaultEntry(
                title = "Idea Beta",
                content = "Idea Content Beta",
                category = "Tech",
                color = 0xFF00FF00,
                isPosted = false,
                createdAt = 1795270000000L,
                updatedAt = 1795270000000L,
                isPinned = false
            )
        )
        db.reminderDao().insertReminder(
            Reminder(
                title = "Reminder Gamma",
                note = "Note Gamma",
                reminderDate = 1795219200000L,
                reminderTime = 32400000L,
                repeatType = RepeatType.DAILY,
                notificationsEnabled = false,
                colorLabel = "Green",
                createdAt = 1795270000000L,
                updatedAt = 1795270000000L
            )
        )
        db.promotionDao().insertPromotion(
            Promotion(
                promotionTitle = "Promo Delta",
                amount = 1500.0,
                paymentStatus = PaymentStatus.PAID,
                client = "Client D",
                contentLink = "http://promo.com",
                notes = "Promo Notes",
                createdAt = 1795270000000L,
                paymentDate = 1795270000000L
            )
        )

        // Perform automatic backup
        val backupFile = AutomaticBackupEngine.performAutomaticBackup(app)
        val backupText = backupFile.readText(Charsets.UTF_8)
        assertTrue("Backup file text should not be blank", backupText.isNotBlank())

        // Close current DB and reset singleton for fresh DB instance
        db.close()
        val freshDb = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val field = AppDatabase::class.java.getDeclaredField("INSTANCE")
        field.isAccessible = true
        field.set(null, freshDb)

        val freshViewModel = TrackerViewModel(app)

        // Import the backup into fresh database
        val success = freshViewModel.importBackupJson(backupText)
        assertTrue("JSON import into fresh DB should succeed", success)

        // Assert all counts and key fields match
        val songs = freshDb.songPostDao().getAllSongPosts().first()
        val ideas = freshDb.ideaVaultDao().getAllIdeas().first()
        val reminders = freshDb.reminderDao().getAllReminders().first()
        val promotions = freshDb.promotionDao().getAllPromotions().first()

        assertEquals("Songs count should match", 1, songs.size)
        assertEquals("Song Alpha", songs[0].title)
        assertEquals("Movie A", songs[0].movieName)
        assertEquals("Singer A", songs[0].singers)

        assertEquals("Ideas count should match", 1, ideas.size)
        assertEquals("Idea Beta", ideas[0].title)
        assertEquals("Idea Content Beta", ideas[0].content)

        assertEquals("Reminders count should match", 1, reminders.size)
        assertEquals("Reminder Gamma", reminders[0].title)
        assertEquals("Note Gamma", reminders[0].note)

        assertEquals("Promotions count should match", 1, promotions.size)
        assertEquals("Promo Delta", promotions[0].promotionTitle)
        assertEquals(1500.0, promotions[0].amount, 0.001)

        freshDb.close()
    }

    @Test
    fun failedWrite_leavesNoPartialJsonFile() = runTest {
        val backupDir = AutomaticBackupEngine.getBackupDirectory(app)

        // Create a directory where file writing will fail (read-only dir)
        val readOnlyDir = File(app.filesDir, "automatic_backups")
        readOnlyDir.setReadOnly()

        try {
            // Attempt backup which may fail due to read-only permissions
            AutomaticBackupEngine.performAutomaticBackup(app)
        } catch (_: Exception) {
            // Exception expected when writing fails
        } finally {
            readOnlyDir.setWritable(true)
        }

        val partialJsonFiles = backupDir.listFiles()?.filter { it.name.endsWith(".new") || it.name.endsWith(".tmp") } ?: emptyList()
        assertTrue("Failed write should leave no temporary or partial .json files", partialJsonFiles.isEmpty())
    }
}
