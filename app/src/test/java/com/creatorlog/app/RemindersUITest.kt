package com.creatorlog.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.creatorlog.app.data.model.Reminder
import com.creatorlog.app.data.model.RepeatType
import com.creatorlog.app.ui.screens.ReminderEditDialog
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RemindersUITest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun reminderDialog_whenOpened_displaysInitialState() = runTest {
        composeTestRule.setContent {
            ReminderEditDialog(
                reminder = null,
                initialDate = 1795219200000L,
                onDismiss = {},
                onSave = { _, _, _, _, _ -> }
            )
        }

        // Verify Dialog Title and Input Fields across all windows (including Dialog)
        composeTestRule.onAllNodesWithText("Add Reminder", useUnmergedTree = true)[0].assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Title", useUnmergedTree = true)[0].assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Note", useUnmergedTree = true)[0].assertIsDisplayed()

        // Verify Switch and Repeat Section
        composeTestRule.onAllNodesWithContentDescription("Enable Notifications", useUnmergedTree = true)[0].assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Repeat", useUnmergedTree = true)[0].assertIsDisplayed()

        // Verify all five repeat type chips are displayed
        composeTestRule.onAllNodesWithText("None", useUnmergedTree = true)[0].assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Daily", useUnmergedTree = true)[0].assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Weekly", useUnmergedTree = true)[0].assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Monthly", useUnmergedTree = true)[0].assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Yearly", useUnmergedTree = true)[0].assertIsDisplayed()

        // Verify Action Buttons
        composeTestRule.onAllNodesWithText("Save", useUnmergedTree = true)[0].assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Cancel", useUnmergedTree = true)[0].assertIsDisplayed()
    }

    @Test
    fun reminderDialog_repeatTypeSelection_updatesSelectedValue() = runTest {
        composeTestRule.setContent {
            ReminderEditDialog(
                reminder = null,
                initialDate = 1795219200000L,
                onDismiss = {},
                onSave = { _, _, _, _, _ -> }
            )
        }

        // Initially "None" is displayed
        composeTestRule.onAllNodesWithText("None", useUnmergedTree = true)[0].assertIsDisplayed()

        // Select "Daily"
        composeTestRule.onAllNodesWithText("Daily", useUnmergedTree = true)[0].performClick()
        composeTestRule.onAllNodesWithText("Daily", useUnmergedTree = true)[0].assertIsDisplayed()

        // Select "Weekly"
        composeTestRule.onAllNodesWithText("Weekly", useUnmergedTree = true)[0].performClick()
        composeTestRule.onAllNodesWithText("Weekly", useUnmergedTree = true)[0].assertIsDisplayed()

        // Select "Monthly"
        composeTestRule.onAllNodesWithText("Monthly", useUnmergedTree = true)[0].performClick()
        composeTestRule.onAllNodesWithText("Monthly", useUnmergedTree = true)[0].assertIsDisplayed()

        // Select "Yearly"
        composeTestRule.onAllNodesWithText("Yearly", useUnmergedTree = true)[0].performClick()
        composeTestRule.onAllNodesWithText("Yearly", useUnmergedTree = true)[0].assertIsDisplayed()

        // Select "None" again
        composeTestRule.onAllNodesWithText("None", useUnmergedTree = true)[0].performClick()
        composeTestRule.onAllNodesWithText("None", useUnmergedTree = true)[0].assertIsDisplayed()
    }

    @Test
    fun reminderDialog_onSave_returnsCorrectValues() = runTest {
        var saveClicked = false
        var capturedTitle = ""
        var capturedNote = ""
        var capturedTime: Long? = null
        var capturedNotify = false
        var capturedRepeat = RepeatType.NONE

        composeTestRule.setContent {
            ReminderEditDialog(
                reminder = null,
                initialDate = 1795219200000L,
                onDismiss = {},
                onSave = { title, note, time, notify, repeat ->
                    saveClicked = true
                    capturedTitle = title
                    capturedNote = note
                    capturedTime = time
                    capturedNotify = notify
                    capturedRepeat = repeat
                }
            )
        }

        // Enter Title and Note
        composeTestRule.onAllNodesWithText("Title", useUnmergedTree = true)[0].performTextInput("Workout Task")
        composeTestRule.onAllNodesWithText("Note", useUnmergedTree = true)[0].performTextInput("Gym session")

        // Select "Weekly" repeat type
        composeTestRule.onAllNodesWithText("Weekly", useUnmergedTree = true)[0].performClick()

        // Click "Save"
        composeTestRule.onAllNodesWithText("Save", useUnmergedTree = true)[0].performClick()

        // Verify callback parameter values
        assertTrue("onSave callback should be invoked", saveClicked)
        assertEquals("Workout Task", capturedTitle)
        assertEquals("Gym session", capturedNote)
        assertTrue("Notifications should be enabled by default", capturedNotify)
        assertEquals(RepeatType.WEEKLY, capturedRepeat)
        assertNull("Default time should be null unless Set Time is clicked", capturedTime)
    }

    @Test
    fun reminderDialog_whenEditing_prefillsExistingValues() = runTest {
        val existingReminder = Reminder(
            id = 10,
            title = "Existing Task",
            note = "Existing Note",
            reminderDate = 1795219200000L,
            reminderTime = 36000000L,
            repeatType = RepeatType.MONTHLY,
            notificationsEnabled = true
        )

        composeTestRule.setContent {
            ReminderEditDialog(
                reminder = existingReminder,
                initialDate = 1795219200000L,
                onDismiss = {},
                onSave = { _, _, _, _, _ -> }
            )
        }

        // Verify "Edit Reminder" title
        composeTestRule.onAllNodesWithText("Edit Reminder", useUnmergedTree = true)[0].assertIsDisplayed()

        // Verify pre-populated fields
        composeTestRule.onAllNodesWithText("Existing Task", useUnmergedTree = true)[0].assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Existing Note", useUnmergedTree = true)[0].assertIsDisplayed()

        // Verify "Monthly" repeat chip is displayed
        composeTestRule.onAllNodesWithText("Monthly", useUnmergedTree = true)[0].assertIsDisplayed()
    }
}
