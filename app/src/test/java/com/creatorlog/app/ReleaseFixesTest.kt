package com.creatorlog.app

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.creatorlog.app.data.local.AppDatabase
import com.creatorlog.app.ui.TrackerViewModel
import com.creatorlog.app.ui.screens.localDayStartToPickerUtc
import com.creatorlog.app.ui.screens.pickerUtcToLocalDayStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReleaseFixesTest {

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

        // 3. Instantiate TrackerViewModel using our in-memory database
        viewModel = TrackerViewModel(app)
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
    }

    @Test
    fun jsonRestore_keepsPromotionWithZeroAmount() = runTest {
        val jsonPayload = """
            {
                "version": 1,
                "appVersion": "1.7.1",
                "schemaVersion": 11,
                "exportedAt": 1795270000000,
                "promotions": [
                    {
                        "promotionTitle": "Zero Amount Campaign",
                        "amount": 0.0,
                        "paymentStatus": "PENDING",
                        "createdAt": 1795270000000
                    }
                ]
            }
        """.trimIndent()

        val success = viewModel.importBackupJson(jsonPayload)
        assertTrue("JSON import should succeed", success)

        val promotions = db.promotionDao().getAllPromotions().first()
        assertEquals("Promotion with amount 0.0 should be imported", 1, promotions.size)
        assertEquals("Zero Amount Campaign", promotions[0].promotionTitle)
        assertEquals(0.0, promotions[0].amount, 0.001)
    }

    @Test
    fun jsonRestore_duplicateRestore_doesNotDuplicateRecords() = runTest {
        val jsonPayload = """
            {
                "version": 1,
                "appVersion": "1.7.1",
                "schemaVersion": 11,
                "exportedAt": 1795270000000,
                "ideas": [
                    {
                        "title": "Unique Idea",
                        "content": "Idea content body",
                        "createdAt": 1795270000000
                    }
                ],
                "reminders": [
                    {
                        "title": "Unique Reminder",
                        "reminderDate": 1795219200000,
                        "repeatType": "NONE",
                        "createdAt": 1795270000000
                    }
                ],
                "promotions": [
                    {
                        "promotionTitle": "Unique Promotion",
                        "amount": 500.0,
                        "paymentStatus": "PAID",
                        "createdAt": 1795270000000
                    }
                ]
            }
        """.trimIndent()

        // First restore
        val firstSuccess = viewModel.importBackupJson(jsonPayload)
        assertTrue("First JSON import should succeed", firstSuccess)

        val ideasAfterFirst = db.ideaVaultDao().getAllIdeas().first().size
        val remindersAfterFirst = db.reminderDao().getAllReminders().first().size
        val promotionsAfterFirst = db.promotionDao().getAllPromotions().first().size

        assertEquals(1, ideasAfterFirst)
        assertEquals(1, remindersAfterFirst)
        assertEquals(1, promotionsAfterFirst)

        // Second restore of the same backup
        val secondSuccess = viewModel.importBackupJson(jsonPayload)
        assertTrue("Second JSON import should succeed", secondSuccess)

        val ideasAfterSecond = db.ideaVaultDao().getAllIdeas().first().size
        val remindersAfterSecond = db.reminderDao().getAllReminders().first().size
        val promotionsAfterSecond = db.promotionDao().getAllPromotions().first().size

        assertEquals("Ideas count must remain unchanged after second import", ideasAfterFirst, ideasAfterSecond)
        assertEquals("Reminders count must remain unchanged after second import", remindersAfterFirst, remindersAfterSecond)
        assertEquals("Promotions count must remain unchanged after second import", promotionsAfterFirst, promotionsAfterSecond)
    }

    @Test
    fun csvIdeasImport_keepsMultilineQuotedContentAsOneIdea() = runTest {
        val csvPayload = """
            id,title,content,category,color,isPosted,createdAt,updatedAt,isPinned
            1,"Idea Title","Multi-line content
            with line break, and a comma",General,,false,1795270000000,1795270000000,false
        """.trimIndent()

        val success = viewModel.importBackupCsvIdeas(csvPayload)
        assertTrue("CSV Ideas import should succeed", success)

        val ideas = db.ideaVaultDao().getAllIdeas().first()
        assertEquals("Multi-line idea content should be imported as 1 entry", 1, ideas.size)
        assertEquals("Idea Title", ideas[0].title)
        assertEquals("Multi-line content\nwith line break, and a comma", ideas[0].content)
    }

    @Test
    fun csvPromotionsImport_headerWithoutAmountColumn_skipsRows() = runTest {
        val csvPayloadWithoutAmount = """
            id,promotionTitle,paymentStatus,client,contentLink,notes,createdAt,paymentDate
            1,"Promo Without Amount",PAID,"Client A","http://link.com","Notes",1795270000000,1795270000000
        """.trimIndent()

        val success = viewModel.importBackupCsvPromotions(csvPayloadWithoutAmount)
        assertTrue("Import should succeed without throwing error", success)

        val promotions = db.promotionDao().getAllPromotions().first()
        assertEquals("Rows missing amount column in header should be skipped", 0, promotions.size)
    }

    @Test
    fun datePickerHelpers_roundTripSameCalendarDay() {
        val defaultTz = TimeZone.getDefault()
        try {
            val timezonesToTest = listOf("Asia/Kolkata", "America/Los_Angeles")
            for (tzId in timezonesToTest) {
                TimeZone.setDefault(TimeZone.getTimeZone(tzId))

                // Create a local midnight timestamp for 2026-11-21
                val localCal = Calendar.getInstance().apply {
                    set(2026, Calendar.NOVEMBER, 21, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val originalLocalMillis = localCal.timeInMillis

                val utcPickerMillis = localDayStartToPickerUtc(originalLocalMillis)
                val roundTripLocalMillis = pickerUtcToLocalDayStart(utcPickerMillis)

                assertEquals(
                    "Round-trip in timezone $tzId must yield the exact same local day start timestamp",
                    originalLocalMillis,
                    roundTripLocalMillis
                )

                val checkCal = Calendar.getInstance().apply { timeInMillis = roundTripLocalMillis }
                assertEquals(2026, checkCal.get(Calendar.YEAR))
                assertEquals(Calendar.NOVEMBER, checkCal.get(Calendar.MONTH))
                assertEquals(21, checkCal.get(Calendar.DAY_OF_MONTH))
            }
        } finally {
            TimeZone.setDefault(defaultTz)
        }
    }
}
