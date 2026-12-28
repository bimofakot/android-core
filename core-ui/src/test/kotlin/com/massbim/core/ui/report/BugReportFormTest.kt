package com.massbim.core.ui.report

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "id-w411dp-h891dp")
class BugReportFormTest {
    @get:Rule
    val composeTestRule: ComposeContentTestRule = createComposeRule()

    private val sampleCategories =
        listOf(
            BugReportCategoryOption(id = "ui", label = "Antarmuka (UI)"),
            BugReportCategoryOption(id = "crash", label = "Aplikasi Crash")
        )

    private val baseState =
        BugReportFormState(
            categories = sampleCategories,
            selectedCategoryId = "ui",
            message = "Deskripsi bug awal",
            replyEmail = "test@example.com",
            attachments =
            listOf(
                BugReportAttachmentItem(
                    id = "att1",
                    displayName = "screenshot.jpg",
                    subtitle = "500 KB"
                )
            )
        )

    @Test
    fun bugReportForm_displaysFieldsAndAttachments() {
        composeTestRule.setContent {
            MaterialTheme {
                BugReportForm(
                    state = baseState,
                    onCategorySelected = {},
                    onMessageChange = {},
                    onReplyEmailChange = {},
                    onAddPhotoClick = {},
                    onRemoveAttachmentClick = {},
                    onIncludeDiagnosticsChange = {},
                    onIncludeCrashLogChange = {},
                    onSubmitClick = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Laporkan Masalah / Saran").assertIsDisplayed()
        composeTestRule.onNodeWithText("Antarmuka (UI)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Aplikasi Crash").assertIsDisplayed()
        composeTestRule.onNodeWithText("Deskripsi bug awal").assertIsDisplayed()
        composeTestRule.onNodeWithText("test@example.com").assertIsDisplayed()
        composeTestRule.onNodeWithText("screenshot.jpg").assertIsDisplayed()
    }

    @Test
    fun bugReportForm_interactionsTriggerCallbacks() {
        var selectedCategory = ""
        var updatedMessage = ""
        var updatedEmail = ""
        var addPhotoClicked = false
        var removedAttachmentId = ""
        var submitClicked = false

        composeTestRule.setContent {
            MaterialTheme {
                BugReportForm(
                    state = baseState.copy(wordCount = 10),
                    onCategorySelected = { selectedCategory = it },
                    onMessageChange = { updatedMessage = it },
                    onReplyEmailChange = { updatedEmail = it },
                    onAddPhotoClick = { addPhotoClicked = true },
                    onRemoveAttachmentClick = { removedAttachmentId = it },
                    onIncludeDiagnosticsChange = {},
                    onIncludeCrashLogChange = {},
                    onSubmitClick = { submitClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithText("Aplikasi Crash").performClick()
        assertEquals("crash", selectedCategory)

        composeTestRule.onNodeWithText("Deskripsi bug awal").performTextReplacement("Deskripsi bug awal tambahan")
        assertEquals("Deskripsi bug awal tambahan", updatedMessage)

        composeTestRule.onNodeWithText("Tambah Foto").performClick()
        assertTrue(addPhotoClicked)

        composeTestRule.onNodeWithContentDescription("Hapus lampiran screenshot.jpg").performClick()
        assertEquals("att1", removedAttachmentId)

        composeTestRule.onNodeWithText("Kirim Laporan").performClick()
        assertTrue(submitClicked)
    }

    @Test
    fun bugReportForm_submitDisabledDuringCooldownOrSubmitting() {
        val cooldownState = baseState.copy(cooldownRemainingSec = 30)

        composeTestRule.setContent {
            MaterialTheme {
                BugReportForm(
                    state = cooldownState,
                    onCategorySelected = {},
                    onMessageChange = {},
                    onReplyEmailChange = {},
                    onAddPhotoClick = {},
                    onRemoveAttachmentClick = {},
                    onIncludeDiagnosticsChange = {},
                    onIncludeCrashLogChange = {},
                    onSubmitClick = {}
                )
            }
        }

        composeTestRule
            .onNode(hasText("Tunggu 30d", substring = true) and hasClickAction())
            .assertIsNotEnabled()
    }

    @Test
    fun bugReportForm_submitDisabledWhenBelowMinWords() {
        val shortState = baseState.copy(wordCount = 3, minWords = 10)

        composeTestRule.setContent {
            MaterialTheme {
                BugReportForm(
                    state = shortState,
                    onCategorySelected = {},
                    onMessageChange = {},
                    onReplyEmailChange = {},
                    onAddPhotoClick = {},
                    onRemoveAttachmentClick = {},
                    onIncludeDiagnosticsChange = {},
                    onIncludeCrashLogChange = {},
                    onSubmitClick = {}
                )
            }
        }

        composeTestRule
            .onNode(hasText("Kirim Laporan") and hasClickAction())
            .assertIsNotEnabled()
    }
}
