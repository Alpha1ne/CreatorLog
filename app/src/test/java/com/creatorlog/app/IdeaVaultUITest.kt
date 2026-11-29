package com.creatorlog.app

import android.app.Application
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.creatorlog.app.data.local.AppDatabase
import com.creatorlog.app.data.model.IdeaVaultEntry
import com.creatorlog.app.ui.TrackerViewModel
import com.creatorlog.app.ui.screens.IdeaVaultScreen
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
class IdeaVaultUITest {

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

    @Test
    fun ideaVault_whenEmpty_displaysEmptyState() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            IdeaVaultScreen(
                viewModel = viewModel,
                onTabSelected = {},
                snackbarHostState = snackbarHostState
            )
        }

        // Wait for background Room Flow emissions to settle
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithTag("add_idea_fab").fetchSemanticsNodes().isNotEmpty()
        }

        // Verify Workspace Empty text and Add Idea FAB are visible
        composeTestRule.onNodeWithTag("add_idea_fab").assertIsDisplayed()
        composeTestRule.onNodeWithText("Workspace Empty").assertIsDisplayed()
    }

    @Test
    fun ideaVault_withIdeas_displaysIdeaCards() = runTest {
        val snackbarHostState = SnackbarHostState()

        // Pre-insert 2 test ideas into the in-memory database
        db.ideaVaultDao().insertIdea(
            IdeaVaultEntry(title = "Alpha Idea", content = "Content A", category = "Tech")
        )
        db.ideaVaultDao().insertIdea(
            IdeaVaultEntry(title = "Beta Idea", content = "Content B", category = "Vlog")
        )

        composeTestRule.setContent {
            IdeaVaultScreen(
                viewModel = viewModel,
                onTabSelected = {},
                snackbarHostState = snackbarHostState
            )
        }

        // Wait until room data propagates to the UI
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithText("Alpha Idea").fetchSemanticsNodes().isNotEmpty()
        }

        // Verify idea titles appear in cards
        composeTestRule.onNodeWithText("Alpha Idea").assertIsDisplayed()
        composeTestRule.onNodeWithText("Beta Idea").assertIsDisplayed()
    }

    @Test
    fun ideaVault_searchFiltering_filtersIdeas() = runTest {
        val snackbarHostState = SnackbarHostState()

        db.ideaVaultDao().insertIdea(
            IdeaVaultEntry(title = "Alpha Idea", content = "Content A", category = "Tech")
        )
        db.ideaVaultDao().insertIdea(
            IdeaVaultEntry(title = "Beta Idea", content = "Content B", category = "Vlog")
        )

        composeTestRule.setContent {
            IdeaVaultScreen(
                viewModel = viewModel,
                onTabSelected = {},
                snackbarHostState = snackbarHostState
            )
        }

        // Wait until both ideas render
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithText("Alpha Idea").fetchSemanticsNodes().isNotEmpty()
        }

        // Perform search input for "Alpha"
        composeTestRule.onNodeWithContentDescription("Search ideas, categories...").performTextInput("Alpha")

        // Wait for filtered result state
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithText("Beta Idea").fetchSemanticsNodes().isEmpty()
        }

        // Assert "Alpha Idea" remains displayed while "Beta Idea" is filtered out
        composeTestRule.onNodeWithText("Alpha Idea").assertIsDisplayed()
        composeTestRule.onNodeWithText("Beta Idea").assertDoesNotExist()
    }

    @Test
    fun ideaVault_addIdeaFab_opensIdeaFormDialog() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            IdeaVaultScreen(
                viewModel = viewModel,
                onTabSelected = {},
                snackbarHostState = snackbarHostState
            )
        }

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithTag("add_idea_fab").fetchSemanticsNodes().isNotEmpty()
        }

        // Click FAB
        composeTestRule.onNodeWithTag("add_idea_fab").performClick()

        // Wait for IdeaFormDialog to open
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithText("Save to Workspace").fetchSemanticsNodes().isNotEmpty()
        }

        // Assert IdeaFormDialog button "Save to Workspace" is displayed
        composeTestRule.onNodeWithText("Save to Workspace").assertIsDisplayed()
    }
}
