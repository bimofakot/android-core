package com.massbim.core.ui.update

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "id-w411dp-h891dp")
class UpdateAvailableSheetTest {
    @get:Rule
    val composeTestRule: ComposeContentTestRule = createComposeRule()

    private val availableState =
        UpdatePromptState.Available(
            versionTag = "0.6.0",
            changelog = "Catatan rilis v0.6.0",
            formattedSize = "12.5 MB"
        )

    @Test
    fun updateSheet_displaysAvailableStateInfo() {
        composeTestRule.setContent {
            MaterialTheme {
                UpdateAvailableSheet(
                    state = availableState,
                    appName = "Massbim Core",
                    currentVersionName = "0.5.2",
                    onDismiss = {},
                    onOpenReleasePageClick = {},
                    onRetryClick = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Pembaruan Massbim Core").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tersedia v0.6.0").assertIsDisplayed()
        composeTestRule.onNodeWithText("Catatan rilis v0.6.0").assertIsDisplayed()
        composeTestRule.onNodeWithText("(12.5 MB)").assertIsDisplayed()
    }

    @Test
    fun updateSheet_actionButtonsTriggerCallbacks() {
        var openReleaseClicked = false
        var dismissClicked = false

        composeTestRule.setContent {
            MaterialTheme {
                UpdateAvailableSheet(
                    state = availableState,
                    appName = "Massbim Core",
                    currentVersionName = "0.5.2",
                    onDismiss = { dismissClicked = true },
                    onOpenReleasePageClick = { openReleaseClicked = true },
                    onRetryClick = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Unduh di Browser").performClick()
        assertTrue(openReleaseClicked)

        composeTestRule.onNodeWithText("Tutup").performClick()
        assertTrue(dismissClicked)
    }

    @Test
    fun updateSheet_displaysErrorStateAndTriggersRetryAndOpenGitHub() {
        var retryClicked = false
        var openReleaseClicked = false
        val errorState = UpdatePromptState.Error(message = "Gagal terhubung ke server.")

        composeTestRule.setContent {
            MaterialTheme {
                UpdateAvailableSheet(
                    state = errorState,
                    appName = "Massbim Core",
                    currentVersionName = "0.5.2",
                    onDismiss = {},
                    onOpenReleasePageClick = { openReleaseClicked = true },
                    onRetryClick = { retryClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithText("Pembaruan Gagal").assertIsDisplayed()
        composeTestRule.onNodeWithText("Gagal terhubung ke server.").assertIsDisplayed()
        composeTestRule.onNodeWithText("Coba Lagi").performClick()
        assertTrue(retryClicked)
        composeTestRule.onNodeWithText("Buka GitHub").performClick()
        assertTrue(openReleaseClicked)
    }
}
