package com.creatorlog.app

import android.app.Application
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.creatorlog.app.data.local.AppDatabase
import com.creatorlog.app.ui.TrackerViewModel
import com.creatorlog.app.ui.screens.DashboardScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DashboardUITest {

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

        // 2. Inject the temporary in-memory database via reflection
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
    fun dashboard_whenLibraryIsEmpty_displaysWelcomeCard() = runTest {
        val snackbarHostState = SnackbarHostState()
        var addEditClicked = false

        composeTestRule.setContent {
            DashboardScreen(
                viewModel = viewModel,
                onNavigateToAddEdit = { addEditClicked = true },
                onNavigateToPromotions = {},
                onNavigateToAddEditPromotion = {},
                onNavigateToDailyStreak = {},
                onNavigateToCalendar = {},
                onTabSelected = {},
                snackbarHostState = snackbarHostState
            )
        }

        // Wait for stats Flow to emit the initial empty state
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithTag("welcome_card").fetchSemanticsNodes().isNotEmpty()
        }

        // 1. Verify Welcome Card is visible
        composeTestRule.onNodeWithTag("welcome_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Welcome to CreatorLog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Start by recording your first piece of content to see your library grow!").assertIsDisplayed()

        // 2. Verify Action Navigation (Add Content)
        composeTestRule.onNodeWithText("Add First Content").assertIsDisplayed().performClick()

        // 3. Verify callback fired successfully
        assertTrue("onNavigateToAddEdit should be called when 'Add First Content' is clicked", addEditClicked)
    }
}
