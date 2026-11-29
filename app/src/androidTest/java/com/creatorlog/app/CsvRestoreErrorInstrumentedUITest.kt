package com.creatorlog.app

import android.app.Application
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.core.app.ActivityOptionsCompat
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.creatorlog.app.data.local.AppDatabase
import com.creatorlog.app.ui.TrackerViewModel
import com.creatorlog.app.ui.screens.BackupSection
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CsvRestoreErrorInstrumentedUITest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()

        // 1. Construct an isolated in-memory Room database
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        // 2. Inject the temporary in-memory database via reflection into AppDatabase.INSTANCE
        val field = AppDatabase::class.java.getDeclaredField("INSTANCE")
        field.isAccessible = true
        field.set(null, db)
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

    private fun createTestRegistryOwner(resultUri: Uri?): ActivityResultRegistryOwner {
        val registry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?
            ) {
                dispatchResult(requestCode, resultUri)
            }
        }
        return object : ActivityResultRegistryOwner {
            override val activityResultRegistry: ActivityResultRegistry = registry
        }
    }

    @Test
    fun csvRestore_songsCard_invalidCsvDisplaysImportError() {
        val snackbarHostState = SnackbarHostState()
        val testUri = Uri.parse("content://com.creatorlog.app.test/invalid_songs.csv")

        // Single-line header (lines.size < 2) triggers CSV validation failure returning false
        val testViewModel = TrackerViewModel(app, streamReader = { uri ->
            if (uri == testUri) "invalid_single_line_header_without_rows" else null
        })

        val registryOwner = createTestRegistryOwner(testUri)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    BackupSection(
                        viewModel = testViewModel,
                        snackbarHostState = snackbarHostState
                    )
                }
            }
        }

        // Click Restore -> Click Continue
        composeTestRule.onNodeWithContentDescription("Restore: Content Library (CSV)", useUnmergedTree = true).performScrollTo().performClick()
        composeTestRule.onNodeWithText("Continue", useUnmergedTree = true).performClick()

        // Wait for coroutine import flow to set restoreErrorMessage
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithText("The selected file is not a valid Content Library CSV.", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }

        // Assert Import Error dialog with category-specific error message
        composeTestRule.onNodeWithText("Import Error", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("The selected file is not a valid Content Library CSV.", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun csvRestore_plannerCard_invalidCsvDisplaysImportError() {
        val snackbarHostState = SnackbarHostState()
        val testUri = Uri.parse("content://com.creatorlog.app.test/invalid_ideas.csv")

        val testViewModel = TrackerViewModel(app, streamReader = { uri ->
            if (uri == testUri) "invalid_single_line_header_without_rows" else null
        })

        val registryOwner = createTestRegistryOwner(testUri)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    BackupSection(
                        viewModel = testViewModel,
                        snackbarHostState = snackbarHostState
                    )
                }
            }
        }

        // Click Restore -> Click Continue
        composeTestRule.onNodeWithContentDescription("Restore: Planner Spreadsheet (CSV)", useUnmergedTree = true).performScrollTo().performClick()
        composeTestRule.onNodeWithText("Continue", useUnmergedTree = true).performClick()

        // Wait for coroutine import flow to set restoreErrorMessage
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithText("The selected file is not a valid Ideas CSV.", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }

        // Assert Import Error dialog with category-specific error message
        composeTestRule.onNodeWithText("Import Error", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("The selected file is not a valid Ideas CSV.", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun csvRestore_remindersCard_invalidCsvDisplaysImportError() {
        val snackbarHostState = SnackbarHostState()
        val testUri = Uri.parse("content://com.creatorlog.app.test/invalid_reminders.csv")

        val testViewModel = TrackerViewModel(app, streamReader = { uri ->
            if (uri == testUri) "invalid_single_line_header_without_rows" else null
        })

        val registryOwner = createTestRegistryOwner(testUri)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    BackupSection(
                        viewModel = testViewModel,
                        snackbarHostState = snackbarHostState
                    )
                }
            }
        }

        // Click Restore -> Click Continue
        composeTestRule.onNodeWithContentDescription("Restore: Reminders Spreadsheet (CSV)", useUnmergedTree = true).performScrollTo().performClick()
        composeTestRule.onNodeWithText("Continue", useUnmergedTree = true).performClick()

        // Wait for coroutine import flow to set restoreErrorMessage
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithText("The selected file is not a valid Reminders CSV.", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }

        // Assert Import Error dialog with category-specific error message
        composeTestRule.onNodeWithText("Import Error", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("The selected file is not a valid Reminders CSV.", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun csvRestore_promotionsCard_invalidCsvDisplaysImportError() {
        val snackbarHostState = SnackbarHostState()
        val testUri = Uri.parse("content://com.creatorlog.app.test/invalid_promotions.csv")

        val testViewModel = TrackerViewModel(app, streamReader = { uri ->
            if (uri == testUri) "invalid_single_line_header_without_rows" else null
        })

        val registryOwner = createTestRegistryOwner(testUri)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    BackupSection(
                        viewModel = testViewModel,
                        snackbarHostState = snackbarHostState
                    )
                }
            }
        }

        // Click Restore -> Click Continue
        composeTestRule.onNodeWithContentDescription("Restore: Promotions Spreadsheet (CSV)", useUnmergedTree = true).performScrollTo().performClick()
        composeTestRule.onNodeWithText("Continue", useUnmergedTree = true).performClick()

        // Wait for coroutine import flow to set restoreErrorMessage
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithText("The selected file is not a valid Promotions CSV.", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }

        // Assert Import Error dialog with category-specific error message
        composeTestRule.onNodeWithText("Import Error", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("The selected file is not a valid Promotions CSV.", useUnmergedTree = true).assertIsDisplayed()
    }
}
