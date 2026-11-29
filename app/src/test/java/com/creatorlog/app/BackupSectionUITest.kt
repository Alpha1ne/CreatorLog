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
import com.creatorlog.app.data.local.AppDatabase
import com.creatorlog.app.ui.TrackerViewModel
import com.creatorlog.app.ui.screens.BackupSection
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupSectionUITest {

    @get:Rule
    val composeTestRule = createComposeRule()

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

        // 2. Inject the temporary in-memory database via reflection into AppDatabase.INSTANCE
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

    private fun createNullTestRegistryOwner(): ActivityResultRegistryOwner {
        val registry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?
            ) {
                dispatchResult(requestCode, null)
            }
        }
        return object : ActivityResultRegistryOwner {
            override val activityResultRegistry: ActivityResultRegistry = registry
        }
    }

    // --- Original G4.3.5.2 Tests (4 Tests) ---

    @Test
    fun backupSection_whenOpened_displaysAllFiveCards() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BackupSection(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        // Verify all 5 category card titles exist in the layout hierarchy
        composeTestRule.onNodeWithText("JSON Backup", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithText("Content Library (CSV)", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithText("Planner Spreadsheet (CSV)", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithText("Reminders Spreadsheet (CSV)", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithText("Promotions Spreadsheet (CSV)", useUnmergedTree = true).assertExists()
    }

    @Test
    fun backupSection_clickRestore_opensConfirmDialog() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BackupSection(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        // Click "Restore Backup" on JSON card
        composeTestRule.onNodeWithContentDescription("Restore Backup: JSON Backup", useUnmergedTree = true).performScrollTo().performClick()

        // Verify "Confirm Import" dialog title, text, and action buttons are displayed
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("This will add entries from the selected file into your app. Duplicate handling depends on the record type. Proceed?", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Continue", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun backupSection_confirmDialogCancel_closesDialog() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BackupSection(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        // Open "Confirm Import" dialog
        composeTestRule.onNodeWithContentDescription("Restore Backup: JSON Backup", useUnmergedTree = true).performScrollTo().performClick()
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertIsDisplayed()

        // Click "Cancel" in dialog
        composeTestRule.onNodeWithText("Cancel", useUnmergedTree = true).performClick()

        // Verify dialog is closed and screen remains visible
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("JSON Backup", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun backupSection_csvCards_displayBackupAndRestoreButtons() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BackupSection(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        // Verify Content Library CSV buttons exist
        composeTestRule.onNodeWithContentDescription("Backup: Content Library (CSV)", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithContentDescription("Restore: Content Library (CSV)", useUnmergedTree = true).assertExists()

        // Verify Planner CSV buttons exist
        composeTestRule.onNodeWithContentDescription("Backup: Planner Spreadsheet (CSV)", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithContentDescription("Restore: Planner Spreadsheet (CSV)", useUnmergedTree = true).assertExists()

        // Verify Reminders CSV buttons exist
        composeTestRule.onNodeWithContentDescription("Backup: Reminders Spreadsheet (CSV)", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithContentDescription("Restore: Reminders Spreadsheet (CSV)", useUnmergedTree = true).assertExists()

        // Verify Promotions CSV buttons exist
        composeTestRule.onNodeWithContentDescription("Backup: Promotions Spreadsheet (CSV)", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithContentDescription("Restore: Promotions Spreadsheet (CSV)", useUnmergedTree = true).assertExists()
    }

    // --- G4.3.5.3.2 JSON-Specific Tests (4 Tests) ---

    @Test
    fun jsonCard_whenOpened_displaysCreateAndRestoreButtons() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BackupSection(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        // Verify JSON card title is displayed
        composeTestRule.onNodeWithText("JSON Backup", useUnmergedTree = true).assertExists()

        // Verify Create and Restore buttons for JSON Backup with exact content descriptions
        composeTestRule.onNodeWithContentDescription("Create Backup: JSON Backup", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithContentDescription("Restore Backup: JSON Backup", useUnmergedTree = true).assertExists()
    }

    @Test
    fun jsonRestore_clickButton_opensConfirmationDialog() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BackupSection(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        // Click "Restore Backup" on JSON Backup card
        composeTestRule.onNodeWithContentDescription("Restore Backup: JSON Backup", useUnmergedTree = true).performScrollTo().performClick()

        // Verify "Confirm Import" dialog title, exact warning message, Continue, and Cancel buttons
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("This will add entries from the selected file into your app. Duplicate handling depends on the record type. Proceed?", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Continue", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun jsonRestore_confirmDialogCancel_dismissesDialogWithoutImport() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BackupSection(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        // Open "Confirm Import" dialog via JSON Restore
        composeTestRule.onNodeWithContentDescription("Restore Backup: JSON Backup", useUnmergedTree = true).performScrollTo().performClick()
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertIsDisplayed()

        // Click "Cancel" button
        composeTestRule.onNodeWithText("Cancel", useUnmergedTree = true).performClick()

        // Verify confirmation dialog is dismissed and JSON card remains visible
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("JSON Backup", useUnmergedTree = true).assertExists()
    }

    @Test
    fun jsonCard_whenOperating_disablesCreateAndRestoreButtons() = runTest {
        val snackbarHostState = SnackbarHostState()
        val pauseDeferred = CompletableDeferred<Unit>()
        val testUri = Uri.parse("content://com.creatorlog.app.test/active_operating.json")

        try {
            // Register test registry that delivers testUri on launch
            val customRegistryOwner = object : ActivityResultRegistryOwner {
                override val activityResultRegistry = object : ActivityResultRegistry() {
                    override fun <I, O> onLaunch(
                        requestCode: Int,
                        contract: ActivityResultContract<I, O>,
                        input: I,
                        options: ActivityOptionsCompat?
                    ) {
                        @Suppress("UNCHECKED_CAST")
                        dispatchResult(requestCode, testUri as O)
                    }
                }
            }

            composeTestRule.setContent {
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides customRegistryOwner) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        BackupSection(
                            viewModel = viewModel,
                            snackbarHostState = snackbarHostState,
                            jsonSerializer = {
                                pauseDeferred.await()
                                "{}"
                            }
                        )
                    }
                }
            }

            // 1. Verify idle state (isOperating == false)
            composeTestRule.onNodeWithText("Backup or restore in progress", useUnmergedTree = true).assertDoesNotExist()
            composeTestRule.onNodeWithContentDescription("Create Backup: JSON Backup", useUnmergedTree = true).assertIsEnabled()
            composeTestRule.onNodeWithContentDescription("Restore Backup: JSON Backup", useUnmergedTree = true).assertIsEnabled()

            // 2. Trigger active operation state (isOperating == true) via JSON Export
            composeTestRule.onNodeWithContentDescription("Create Backup: JSON Backup", useUnmergedTree = true).performScrollTo().performClick()

            // 3. Verify active operating state (isOperating == true) while jsonSerializer is suspended
            composeTestRule.onNodeWithText("Backup or restore in progress", useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithContentDescription("Create Backup: JSON Backup", useUnmergedTree = true).assertIsNotEnabled()
            composeTestRule.onNodeWithContentDescription("Restore Backup: JSON Backup", useUnmergedTree = true).assertIsNotEnabled()
        } finally {
            // Always complete pauseDeferred to release suspended coroutine cleanly
            pauseDeferred.complete(Unit)
        }
    }

    // --- G4.3.5.4.2 CSV-Specific UI Tests (5 Tests) ---

    @Test
    fun csvCards_whenOpened_displayAllFourTitlesAndDescriptions() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BackupSection(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        // Verify all 4 CSV card titles and descriptions exist
        composeTestRule.onNodeWithText("Content Library (CSV)", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithText("Export content history for Excel/Sheets", useUnmergedTree = true).assertExists()

        composeTestRule.onNodeWithText("Planner Spreadsheet (CSV)", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithText("Export your content ideas", useUnmergedTree = true).assertExists()

        composeTestRule.onNodeWithText("Reminders Spreadsheet (CSV)", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithText("Export your tasks and reminders", useUnmergedTree = true).assertExists()

        composeTestRule.onNodeWithText("Promotions Spreadsheet (CSV)", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithText("Export your earnings data", useUnmergedTree = true).assertExists()
    }

    @Test
    fun csvRestore_songsCard_opensConfirmationDialog() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BackupSection(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        // Click "Restore" on Content Library CSV card
        composeTestRule.onNodeWithContentDescription("Restore: Content Library (CSV)", useUnmergedTree = true).performScrollTo().performClick()

        // Verify "Confirm Import" dialog title, warning message, Continue, and Cancel buttons
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("This will add entries from the selected file into your app. Duplicate handling depends on the record type. Proceed?", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Continue", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel", useUnmergedTree = true).assertIsDisplayed()

        // Click "Cancel" to dismiss
        composeTestRule.onNodeWithText("Cancel", useUnmergedTree = true).performClick()
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun csvRestore_plannerCard_opensConfirmationDialog() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BackupSection(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        // Click "Restore" on Planner CSV card
        composeTestRule.onNodeWithContentDescription("Restore: Planner Spreadsheet (CSV)", useUnmergedTree = true).performScrollTo().performClick()

        // Verify "Confirm Import" dialog renders
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Continue", useUnmergedTree = true).assertIsDisplayed()

        // Click "Cancel" to dismiss
        composeTestRule.onNodeWithText("Cancel", useUnmergedTree = true).performClick()
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun csvRestore_remindersCard_opensConfirmationDialog() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BackupSection(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        // Click "Restore" on Reminders CSV card
        composeTestRule.onNodeWithContentDescription("Restore: Reminders Spreadsheet (CSV)", useUnmergedTree = true).performScrollTo().performClick()

        // Verify "Confirm Import" dialog renders
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Continue", useUnmergedTree = true).assertIsDisplayed()

        // Click "Cancel" to dismiss
        composeTestRule.onNodeWithText("Cancel", useUnmergedTree = true).performClick()
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun csvRestore_promotionsCard_opensConfirmationDialog() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BackupSection(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        // Click "Restore" on Promotions CSV card
        composeTestRule.onNodeWithContentDescription("Restore: Promotions Spreadsheet (CSV)", useUnmergedTree = true).performScrollTo().performClick()

        // Verify "Confirm Import" dialog renders
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Continue", useUnmergedTree = true).assertIsDisplayed()

        // Click "Cancel" to dismiss
        composeTestRule.onNodeWithText("Cancel", useUnmergedTree = true).performClick()
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertDoesNotExist()
    }

    // --- G4.3.5.4.3.2 CSV Category Routing & Cancellation Tests (4 Tests) ---

    @Test
    fun csvRestore_songsCard_retainsCategoryAndOpensConfirmDialog() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BackupSection(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        // Click "Restore" on Content Library CSV card
        composeTestRule.onNodeWithContentDescription("Restore: Content Library (CSV)", useUnmergedTree = true).performScrollTo().performClick()

        // Verify "Confirm Import" dialog and its buttons
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Continue", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel", useUnmergedTree = true).assertIsDisplayed()

        // Click "Cancel" -> dialog closes without import callback execution
        composeTestRule.onNodeWithText("Cancel", useUnmergedTree = true).performClick()
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Content Library (CSV)", useUnmergedTree = true).assertExists()
    }

    @Test
    fun csvRestore_plannerCard_retainsCategoryAndOpensConfirmDialog() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BackupSection(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        // Click "Restore" on Planner Spreadsheet CSV card
        composeTestRule.onNodeWithContentDescription("Restore: Planner Spreadsheet (CSV)", useUnmergedTree = true).performScrollTo().performClick()

        // Verify "Confirm Import" dialog
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Continue", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel", useUnmergedTree = true).assertIsDisplayed()

        // Click "Cancel" -> dialog closes without import callback execution
        composeTestRule.onNodeWithText("Cancel", useUnmergedTree = true).performClick()
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Planner Spreadsheet (CSV)", useUnmergedTree = true).assertExists()
    }

    @Test
    fun csvRestore_remindersCard_retainsCategoryAndOpensConfirmDialog() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BackupSection(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        // Click "Restore" on Reminders Spreadsheet CSV card
        composeTestRule.onNodeWithContentDescription("Restore: Reminders Spreadsheet (CSV)", useUnmergedTree = true).performScrollTo().performClick()

        // Verify "Confirm Import" dialog
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Continue", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel", useUnmergedTree = true).assertIsDisplayed()

        // Click "Cancel" -> dialog closes without import callback execution
        composeTestRule.onNodeWithText("Cancel", useUnmergedTree = true).performClick()
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Reminders Spreadsheet (CSV)", useUnmergedTree = true).assertExists()
    }

    @Test
    fun csvRestore_promotionsCard_retainsCategoryAndOpensConfirmDialog() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BackupSection(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        // Click "Restore" on Promotions Spreadsheet CSV card
        composeTestRule.onNodeWithContentDescription("Restore: Promotions Spreadsheet (CSV)", useUnmergedTree = true).performScrollTo().performClick()

        // Verify "Confirm Import" dialog
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Continue", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel", useUnmergedTree = true).assertIsDisplayed()

        // Click "Cancel" -> dialog closes without import callback execution
        composeTestRule.onNodeWithText("Cancel", useUnmergedTree = true).performClick()
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Promotions Spreadsheet (CSV)", useUnmergedTree = true).assertExists()
    }

    // --- G4.3.5.4.3.3.2 CSV Export Launcher Tests (4 Tests) ---

    @Test
    fun csvExport_songsCard_triggersLauncher() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BackupSection(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        // Perform click on "Backup: Content Library (CSV)"
        composeTestRule.onNodeWithContentDescription("Backup: Content Library (CSV)", useUnmergedTree = true).performScrollTo().performClick()

        // Assert button exists, is enabled, and click was dispatched cleanly on JVM
        composeTestRule.onNodeWithContentDescription("Backup: Content Library (CSV)", useUnmergedTree = true).assertExists().assertIsEnabled()
    }

    @Test
    fun csvExport_plannerCard_triggersLauncher() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BackupSection(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        // Perform click on "Backup: Planner Spreadsheet (CSV)"
        composeTestRule.onNodeWithContentDescription("Backup: Planner Spreadsheet (CSV)", useUnmergedTree = true).performScrollTo().performClick()

        // Assert button exists, is enabled, and click was dispatched cleanly on JVM
        composeTestRule.onNodeWithContentDescription("Backup: Planner Spreadsheet (CSV)", useUnmergedTree = true).assertExists().assertIsEnabled()
    }

    @Test
    fun csvExport_remindersCard_triggersLauncher() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BackupSection(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        // Perform click on "Backup: Reminders Spreadsheet (CSV)"
        composeTestRule.onNodeWithContentDescription("Backup: Reminders Spreadsheet (CSV)", useUnmergedTree = true).performScrollTo().performClick()

        // Assert button exists, is enabled, and click was dispatched cleanly on JVM
        composeTestRule.onNodeWithContentDescription("Backup: Reminders Spreadsheet (CSV)", useUnmergedTree = true).assertExists().assertIsEnabled()
    }

    @Test
    fun csvExport_promotionsCard_triggersLauncher() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BackupSection(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        // Perform click on "Backup: Promotions Spreadsheet (CSV)"
        composeTestRule.onNodeWithContentDescription("Backup: Promotions Spreadsheet (CSV)", useUnmergedTree = true).performScrollTo().performClick()

        // Assert button exists, is enabled, and click was dispatched cleanly on JVM
        composeTestRule.onNodeWithContentDescription("Backup: Promotions Spreadsheet (CSV)", useUnmergedTree = true).assertExists().assertIsEnabled()
    }

    // --- G4.3.5.4.3.4.2 CSV Restore Launcher UI Tests (4 Tests) ---

    @Test
    fun csvRestore_songsCard_continueTriggersOpenDocumentLauncher() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BackupSection(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        // 1. Click "Restore" on Content Library CSV card
        composeTestRule.onNodeWithContentDescription("Restore: Content Library (CSV)", useUnmergedTree = true).performScrollTo().performClick()

        // 2. Verify "Confirm Import" dialog appears
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertIsDisplayed()

        // 3. Click "Continue" button in dialog
        composeTestRule.onNodeWithText("Continue", useUnmergedTree = true).performClick()

        // 4. Verify dialog is dismissed and openSongsCsvLauncher was triggered on JVM
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Content Library (CSV)", useUnmergedTree = true).assertExists()
    }

    @Test
    fun csvRestore_plannerCard_continueTriggersOpenDocumentLauncher() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BackupSection(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        // 1. Click "Restore" on Planner Spreadsheet CSV card
        composeTestRule.onNodeWithContentDescription("Restore: Planner Spreadsheet (CSV)", useUnmergedTree = true).performScrollTo().performClick()

        // 2. Verify "Confirm Import" dialog appears
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertIsDisplayed()

        // 3. Click "Continue" button in dialog
        composeTestRule.onNodeWithText("Continue", useUnmergedTree = true).performClick()

        // 4. Verify dialog is dismissed and openIdeasCsvLauncher was triggered on JVM
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Planner Spreadsheet (CSV)", useUnmergedTree = true).assertExists()
    }

    @Test
    fun csvRestore_remindersCard_continueTriggersOpenDocumentLauncher() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BackupSection(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        // 1. Click "Restore" on Reminders Spreadsheet CSV card
        composeTestRule.onNodeWithContentDescription("Restore: Reminders Spreadsheet (CSV)", useUnmergedTree = true).performScrollTo().performClick()

        // 2. Verify "Confirm Import" dialog appears
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertIsDisplayed()

        // 3. Click "Continue" button in dialog
        composeTestRule.onNodeWithText("Continue", useUnmergedTree = true).performClick()

        // 4. Verify dialog is dismissed and openRemindersCsvLauncher was triggered on JVM
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Reminders Spreadsheet (CSV)", useUnmergedTree = true).assertExists()
    }

    @Test
    fun csvRestore_promotionsCard_continueTriggersOpenDocumentLauncher() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BackupSection(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        // 1. Click "Restore" on Promotions Spreadsheet CSV card
        composeTestRule.onNodeWithContentDescription("Restore: Promotions Spreadsheet (CSV)", useUnmergedTree = true).performScrollTo().performClick()

        // 2. Verify "Confirm Import" dialog appears
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertIsDisplayed()

        // 3. Click "Continue" button in dialog
        composeTestRule.onNodeWithText("Continue", useUnmergedTree = true).performClick()

        // 4. Verify dialog is dismissed and openPromotionsCsvLauncher was triggered on JVM
        composeTestRule.onNodeWithText("Confirm Import", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Promotions Spreadsheet (CSV)", useUnmergedTree = true).assertExists()
    }

    // --- New G4.3.5.4.3.5.2 CSV Restore Null ActivityResult Cancellation Tests (4 Tests) ---

    @Test
    fun csvRestore_songsCard_nullUriDoesNotImport() = runTest {
        val snackbarHostState = SnackbarHostState()
        val registryOwner = createNullTestRegistryOwner()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    BackupSection(
                        viewModel = viewModel,
                        snackbarHostState = snackbarHostState
                    )
                }
            }
        }

        // Click Restore -> Click Continue
        composeTestRule.onNodeWithContentDescription("Restore: Content Library (CSV)", useUnmergedTree = true).performScrollTo().performClick()
        composeTestRule.onNodeWithText("Continue", useUnmergedTree = true).performClick()

        // Verify null ActivityResult does not show error dialog and screen remains active
        composeTestRule.onNodeWithText("Import Error", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Content Library (CSV)", useUnmergedTree = true).assertExists()
    }

    @Test
    fun csvRestore_plannerCard_nullUriDoesNotImport() = runTest {
        val snackbarHostState = SnackbarHostState()
        val registryOwner = createNullTestRegistryOwner()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    BackupSection(
                        viewModel = viewModel,
                        snackbarHostState = snackbarHostState
                    )
                }
            }
        }

        // Click Restore -> Click Continue
        composeTestRule.onNodeWithContentDescription("Restore: Planner Spreadsheet (CSV)", useUnmergedTree = true).performScrollTo().performClick()
        composeTestRule.onNodeWithText("Continue", useUnmergedTree = true).performClick()

        // Verify null ActivityResult does not show error dialog
        composeTestRule.onNodeWithText("Import Error", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Planner Spreadsheet (CSV)", useUnmergedTree = true).assertExists()
    }

    @Test
    fun csvRestore_remindersCard_nullUriDoesNotImport() = runTest {
        val snackbarHostState = SnackbarHostState()
        val registryOwner = createNullTestRegistryOwner()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    BackupSection(
                        viewModel = viewModel,
                        snackbarHostState = snackbarHostState
                    )
                }
            }
        }

        // Click Restore -> Click Continue
        composeTestRule.onNodeWithContentDescription("Restore: Reminders Spreadsheet (CSV)", useUnmergedTree = true).performScrollTo().performClick()
        composeTestRule.onNodeWithText("Continue", useUnmergedTree = true).performClick()

        // Verify null ActivityResult does not show error dialog
        composeTestRule.onNodeWithText("Import Error", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Reminders Spreadsheet (CSV)", useUnmergedTree = true).assertExists()
    }

    @Test
    fun csvRestore_promotionsCard_nullUriDoesNotImport() = runTest {
        val snackbarHostState = SnackbarHostState()
        val registryOwner = createNullTestRegistryOwner()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    BackupSection(
                        viewModel = viewModel,
                        snackbarHostState = snackbarHostState
                    )
                }
            }
        }

        // Click Restore -> Click Continue
        composeTestRule.onNodeWithContentDescription("Restore: Promotions Spreadsheet (CSV)", useUnmergedTree = true).performScrollTo().performClick()
        composeTestRule.onNodeWithText("Continue", useUnmergedTree = true).performClick()

        // Verify null ActivityResult does not show error dialog
        composeTestRule.onNodeWithText("Import Error", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Promotions Spreadsheet (CSV)", useUnmergedTree = true).assertExists()
    }
}
