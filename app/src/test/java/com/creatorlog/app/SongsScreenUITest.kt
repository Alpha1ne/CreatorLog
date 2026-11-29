package com.creatorlog.app

import android.app.Application
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.creatorlog.app.data.local.AppDatabase
import com.creatorlog.app.data.model.SongPost
import com.creatorlog.app.ui.TrackerViewModel
import com.creatorlog.app.ui.screens.SongsScreen
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SongsScreenUITest {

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
    fun songsScreen_whenEmpty_displaysEmptyState() = runTest {
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            SongsScreen(
                viewModel = viewModel,
                onNavigateToAddEdit = {},
                onTabSelected = {},
                snackbarHostState = snackbarHostState
            )
        }

        // Wait for background Room Flow emissions to settle
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithTag("add_song_fab").fetchSemanticsNodes().isNotEmpty()
        }

        // Verify Search toolbar and Add Song FAB are visible
        composeTestRule.onNodeWithTag("add_song_fab").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Search content...").assertIsDisplayed()
    }

    @Test
    fun songsScreen_withSongs_displaysListMode() = runTest {
        val snackbarHostState = SnackbarHostState()

        // Pre-insert 2 test song posts into the in-memory database
        db.songPostDao().insertSongPost(
            SongPost(entryNumber = 1, title = "Alpha Song", movieName = "Movie A", singers = "Singer A", notes = "", musicDirector = "", language = "")
        )
        db.songPostDao().insertSongPost(
            SongPost(entryNumber = 2, title = "Beta Song", movieName = "Movie B", singers = "Singer B", notes = "", musicDirector = "", language = "")
        )

        composeTestRule.setContent {
            SongsScreen(
                viewModel = viewModel,
                onNavigateToAddEdit = {},
                onTabSelected = {},
                snackbarHostState = snackbarHostState
            )
        }

        // Wait until room data propagates to the UI
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithText("Alpha Song").fetchSemanticsNodes().isNotEmpty()
        }

        // Verify song titles and entry numbers appear in list mode
        composeTestRule.onNodeWithText("Alpha Song").assertIsDisplayed()
        composeTestRule.onNodeWithText("Beta Song").assertIsDisplayed()
        composeTestRule.onNodeWithText("#0001").assertIsDisplayed()
        composeTestRule.onNodeWithText("#0002").assertIsDisplayed()
    }

    @Test
    fun songsScreen_searchFiltering_filtersSongsByTitle() = runTest {
        val snackbarHostState = SnackbarHostState()

        db.songPostDao().insertSongPost(
            SongPost(entryNumber = 1, title = "Alpha Song", movieName = "Movie A", singers = "Singer A", notes = "", musicDirector = "", language = "")
        )
        db.songPostDao().insertSongPost(
            SongPost(entryNumber = 2, title = "Beta Song", movieName = "Movie B", singers = "Singer B", notes = "", musicDirector = "", language = "")
        )

        composeTestRule.setContent {
            SongsScreen(
                viewModel = viewModel,
                onNavigateToAddEdit = {},
                onTabSelected = {},
                snackbarHostState = snackbarHostState
            )
        }

        // Wait until both songs render
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithText("Alpha Song").fetchSemanticsNodes().isNotEmpty()
        }

        // Perform search input for "Alpha"
        composeTestRule.onNodeWithContentDescription("Search content...").performTextInput("Alpha")

        // Wait for filtered result state
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithText("Beta Song").fetchSemanticsNodes().isEmpty()
        }

        // Assert "Alpha Song" remains displayed while "Beta Song" is filtered out
        composeTestRule.onNodeWithText("Alpha Song").assertIsDisplayed()
        composeTestRule.onNodeWithText("Beta Song").assertDoesNotExist()
    }

    @Test
    fun songsScreen_viewModeToggle_switchesToGrid() = runTest {
        val snackbarHostState = SnackbarHostState()

        db.songPostDao().insertSongPost(
            SongPost(entryNumber = 1, title = "Gamma Song", movieName = "Movie C", singers = "Singer C", notes = "", musicDirector = "", language = "")
        )

        composeTestRule.setContent {
            SongsScreen(
                viewModel = viewModel,
                onNavigateToAddEdit = {},
                onTabSelected = {},
                snackbarHostState = snackbarHostState
            )
        }

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithText("Gamma Song").fetchSemanticsNodes().isNotEmpty()
        }

        // Click "Grid view" toggle icon
        composeTestRule.onNodeWithContentDescription("Grid view").assertIsDisplayed().performClick()

        composeTestRule.waitForIdle()

        // Assert song remains displayed in Grid mode
        composeTestRule.onNodeWithText("Gamma Song").assertIsDisplayed()
    }

    @Test
    fun songsScreen_fabClick_triggersAddNavigation() = runTest {
        val snackbarHostState = SnackbarHostState()
        var navCallbackFired = false
        var passedSongParam: SongPost? = SongPost(title = "Sentinel", movieName = "", singers = "", notes = "")

        composeTestRule.setContent {
            SongsScreen(
                viewModel = viewModel,
                onNavigateToAddEdit = { song ->
                    navCallbackFired = true
                    passedSongParam = song
                },
                onTabSelected = {},
                snackbarHostState = snackbarHostState
            )
        }

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithTag("add_song_fab").fetchSemanticsNodes().isNotEmpty()
        }

        // Click FAB
        composeTestRule.onNodeWithTag("add_song_fab").performClick()

        // Assert callback was invoked with null (indicating new song creation)
        assertTrue("onNavigateToAddEdit callback should be triggered on FAB click", navCallbackFired)
        assertNull("Passed song parameter should be null when creating a new song", passedSongParam)
    }
}
