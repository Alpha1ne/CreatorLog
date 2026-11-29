package com.creatorlog.app

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.creatorlog.app.data.local.AppDatabase
import com.creatorlog.app.data.model.Reminder
import com.creatorlog.app.data.model.RepeatType
import com.creatorlog.app.ui.TrackerViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupTransactionRollbackTest {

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
        // Clear AppDatabase.INSTANCE reflection handle
        try {
            val field = AppDatabase::class.java.getDeclaredField("INSTANCE")
            field.isAccessible = true
            field.set(null, null)
        } catch (_: Exception) {}
    }

    @Test
    fun importBackupJson_whenWriteFailsMidTransaction_rollsBackAllInserts() = runTest {
        // Initial baseline count must be 0
        val initialReminders = db.reminderDao().getAllReminders().first()
        assertEquals("Initial in-memory database must be empty", 0, initialReminders.size)

        // Install SQLite BEFORE INSERT trigger to fail on item #2
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_mid_transaction BEFORE INSERT ON reminders WHEN NEW.title LIKE '%FAIL%' BEGIN SELECT RAISE(FAIL, 'Injected SQLite Transaction Rollback Failure'); END;"
        )

        // Payload with 2 reminders: Item 1 is valid, Item 2 triggers the SQLite failure
        val jsonPayload = """
            {
                "version": 1,
                "appVersion": "1.7.0",
                "schemaVersion": 11,
                "exportedAt": 1795270000000,
                "songs": [],
                "ideas": [],
                "reminders": [
                    {
                        "id": 1,
                        "title": "[G146-TEST] Valid Item 1",
                        "note": "Valid Note",
                        "reminderDate": 1795219200000,
                        "reminderTime": 36000000,
                        "repeatType": "DAILY",
                        "notificationsEnabled": false,
                        "createdAt": 1795270000000,
                        "updatedAt": 1795270000000
                    },
                    {
                        "id": 2,
                        "title": "[G146-TEST] FAIL Item 2",
                        "note": "Trigger Rollback",
                        "reminderDate": 1795219200000,
                        "reminderTime": 40000000,
                        "repeatType": "WEEKLY",
                        "notificationsEnabled": false,
                        "createdAt": 1795270000000,
                        "updatedAt": 1795270000000
                    }
                ],
                "promotions": []
            }
        """.trimIndent()

        // Execute CreatorLog's ACTUAL importBackupJson function
        val success = viewModel.importBackupJson(jsonPayload)

        // 1. Confirm function returned false due to the injected failure
        assertFalse("importBackupJson must return false when a mid-transaction failure occurs", success)

        // 2. CRITICAL TRANSACTION ROLLBACK ASSERTION:
        // Confirm 0 records from the failed batch remain committed in the database
        val postReminders = db.reminderDao().getAllReminders().first()
        assertEquals(
            "Database must contain exactly 0 records because Room rolled back the entire transaction after Item #2 failed",
            0,
            postReminders.size
        )
    }

    @Test
    fun importBackupCsvReminders_whenWriteFailsMidTransaction_rollsBackAllInserts() = runTest {
        // Initial baseline count must be 0
        val initialReminders = db.reminderDao().getAllReminders().first()
        assertEquals("Initial in-memory database must be empty", 0, initialReminders.size)

        // Install SQLite BEFORE INSERT trigger to fail on item #2
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_mid_csv_transaction BEFORE INSERT ON reminders WHEN NEW.title LIKE '%FAIL%' BEGIN SELECT RAISE(FAIL, 'Injected CSV Rollback Failure'); END;"
        )

        val csvPayload = """
            id,title,note,reminderDate,reminderTime,notificationsEnabled,colorLabel,createdAt,updatedAt,repeatType
            1,"[G146-CSV] Valid Item 1","Valid Note",1795219200000,36000000,false,"",1795270000000,1795270000000,DAILY
            2,"[G146-CSV] FAIL Item 2","Fail Note",1795219200000,40000000,false,"",1795270000000,1795270000000,WEEKLY
        """.trimIndent()

        // Execute CreatorLog's ACTUAL importBackupCsvReminders function
        val success = viewModel.importBackupCsvReminders(csvPayload)

        // 1. Confirm function returned false due to the injected failure
        assertFalse("importBackupCsvReminders must return false when a mid-transaction failure occurs", success)

        // 2. CRITICAL TRANSACTION ROLLBACK ASSERTION:
        val postReminders = db.reminderDao().getAllReminders().first()
        assertEquals(
            "Database must contain 0 records because Room rolled back the entire transaction after Item #2 failed",
            0,
            postReminders.size
        )
    }

    @Test
    fun importBackupJson_whenPreExistingRecordsExistAndTransactionFails_preservesPreExistingRecords() = runTest {
        // Pre-insert an existing baseline reminder before test
        val baseline = Reminder(
            title = "[BASELINE] Pre-existing Item",
            note = "Baseline Note",
            reminderDate = 1795219200000,
            repeatType = RepeatType.NONE
        )
        db.reminderDao().insertReminder(baseline)

        val initialCount = db.reminderDao().getAllReminders().first().size
        assertEquals("Baseline should have 1 pre-existing reminder", 1, initialCount)

        // Install SQLite BEFORE INSERT trigger
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_mid_existing BEFORE INSERT ON reminders WHEN NEW.title LIKE '%FAIL%' BEGIN SELECT RAISE(FAIL, 'Injected Failure'); END;"
        )

        val jsonPayload = """
            {
                "version": 1,
                "appVersion": "1.7.0",
                "schemaVersion": 11,
                "exportedAt": 1795270000000,
                "songs": [],
                "ideas": [],
                "reminders": [
                    {
                        "id": 10,
                        "title": "[G146-TEST] Valid Item 1",
                        "note": "Note",
                        "reminderDate": 1795219200000,
                        "reminderTime": 36000000,
                        "repeatType": "DAILY",
                        "notificationsEnabled": false,
                        "createdAt": 1795270000000,
                        "updatedAt": 1795270000000
                    },
                    {
                        "id": 11,
                        "title": "[G146-TEST] FAIL Item 2",
                        "note": "Fail Note",
                        "reminderDate": 1795219200000,
                        "reminderTime": 40000000,
                        "repeatType": "WEEKLY",
                        "notificationsEnabled": false,
                        "createdAt": 1795270000000,
                        "updatedAt": 1795270000000
                    }
                ],
                "promotions": []
            }
        """.trimIndent()

        val success = viewModel.importBackupJson(jsonPayload)

        assertFalse(success)

        val postReminders = db.reminderDao().getAllReminders().first()
        assertEquals("Database count must remain 1 (pre-existing record preserved)", 1, postReminders.size)
        assertEquals("[BASELINE] Pre-existing Item", postReminders[0].title)
    }
}
