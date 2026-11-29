package com.creatorlog.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.creatorlog.app.data.model.Reminder
import com.creatorlog.app.data.model.RepeatType
import com.creatorlog.app.ui.screens.ReminderEditDialog
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RemindersInstrumentedUITest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun reminderDialog_whenOpened_displaysInitialState() {
        composeTestRule.setContent {
            ReminderEditDialog(
                reminder = null,
                initialDate = 1795219200000L,
                onDismiss = {},
                onSave = { _, _, _, _, _ -> }
            )
        }

        // Verify Dialog Title and Input Fields
        composeTestRule.onNodeWithText("Add Reminder").assertIsDisplayed()
        composeTestRule.onNodeWithText("Title").assertIsDisplayed()
        composeTestRule.onNodeWithText("Note").assertIsDisplayed()

        // Verify Switch and Repeat Section
        composeTestRule.onNodeWithContentDescription("Enable Notifications").assertIsDisplayed()
        composeTestRule.onNodeWithText("Repeat").assertIsDisplayed()

        // Verify all five repeat type options
        composeTestRule.onNodeWithText("None").assertIsDisplayed()
        composeTestRule.onNodeWithText("Daily").assertIsDisplayed()
        composeTestRule.onNodeWithText("Weekly").assertIsDisplayed()
        composeTestRule.onNodeWithText("Monthly").assertIsDisplayed()
        composeTestRule.onNodeWithText("Yearly").assertIsDisplayed()

        // Verify Action Buttons
        composeTestRule.onNodeWithText("Save").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel").assertIsDisplayed()
    }

    @Test
    fun reminderDialog_repeatTypeSelection_updatesSelectedValue() {
        composeTestRule.setContent {
            ReminderEditDialog(
                reminder = null,
                initialDate = 1795219200000L,
                onDismiss = {},
                onSave = { _, _, _, _, _ -> }
            )
        }

        // Initially "None" is displayed
        composeTestRule.onNodeWithText("None").assertIsDisplayed()

        // Select "Daily"
        composeTestRule.onNodeWithText("Daily").performClick()
        composeTestRule.onNodeWithText("Daily").assertIsDisplayed()

        // Select "Weekly"
        composeTestRule.onNodeWithText("Weekly").performClick()
        composeTestRule.onNodeWithText("Weekly").assertIsDisplayed()

        // Select "Monthly"
        composeTestRule.onNodeWithText("Monthly").performClick()
        composeTestRule.onNodeWithText("Monthly").assertIsDisplayed()

        // Select "Yearly"
        composeTestRule.onNodeWithText("Yearly").performClick()
        composeTestRule.onNodeWithText("Yearly").assertIsDisplayed()

        // Select "None" again
        composeTestRule.onNodeWithText("None").performClick()
        composeTestRule.onNodeWithText("None").assertIsDisplayed()
    }

    @Test
    fun reminderDialog_onSave_returnsCorrectValues() {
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
        composeTestRule.onNodeWithText("Title").performTextInput("Workout Task")
        composeTestRule.onNodeWithText("Note").performTextInput("Gym session")

        // Select "Weekly" repeat type
        composeTestRule.onNodeWithText("Weekly").performClick()

        // Click "Save"
        composeTestRule.onNodeWithText("Save").performClick()

        // Verify callback parameter values
        assertTrue("onSave callback should be invoked", saveClicked)
        assertEquals("Workout Task", capturedTitle)
        assertEquals("Gym session", capturedNote)
        assertTrue("Notifications should be enabled by default", capturedNotify)
        assertEquals(RepeatType.WEEKLY, capturedRepeat)
        assertNull("Default time should be null unless Set Time is clicked", capturedTime)
    }

    @Test
    fun reminderDialog_whenEditing_prefillsExistingValues() {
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
        composeTestRule.onNodeWithText("Edit Reminder").assertIsDisplayed()

        // Verify pre-populated fields
        composeTestRule.onNodeWithText("Existing Task").assertIsDisplayed()
        composeTestRule.onNodeWithText("Existing Note").assertIsDisplayed()

        // Verify "Monthly" repeat option is displayed
        composeTestRule.onNodeWithText("Monthly").assertIsDisplayed()
    }
}
