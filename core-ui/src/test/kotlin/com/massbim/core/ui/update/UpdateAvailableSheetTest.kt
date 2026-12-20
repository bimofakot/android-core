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
            versionTag = "0.5.0",
            changelog = "Catatan rilis v0.5.0",
            formattedSize = "12.5 MB",
        )

    @Test
    fun updateSheet_displaysAvailableStateInfo() {
        composeTestRule.setContent {
            MaterialTheme {
                UpdateAvailableSheet(
                    state = availableState,
                    appName = "Massbim Core",
                    currentVersionName = "0.4.0",
                    onDismiss = {},
                    onDownloadClick = {},
                    onCancelDownloadClick = {},
                    onOpenPermissionSettingsClick = {},
                    onInstallClick = {},
                    onRetryClick = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Pembaruan Massbim Core").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tersedia v0.5.0").assertIsDisplayed()
        composeTestRule.onNodeWithText("Catatan rilis v0.5.0").assertIsDisplayed()
        composeTestRule.onNodeWithText("• 12.5 MB").assertIsDisplayed()
    }

    @Test
    fun updateSheet_actionButtonsTriggerCallbacks() {
        var downloadClicked = false
        var dismissClicked = false

        composeTestRule.setContent {
            MaterialTheme {
                UpdateAvailableSheet(
                    state = availableState,
                    appName = "Massbim Core",
                    currentVersionName = "0.4.0",
                    onDismiss = { dismissClicked = true },
                    onDownloadClick = { downloadClicked = true },
                    onCancelDownloadClick = {},
                    onOpenPermissionSettingsClick = {},
                    onInstallClick = {},
                    onRetryClick = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Unduh & Pasang").performClick()
        assertTrue(downloadClicked)

        composeTestRule.onNodeWithText("Tutup").performClick()
        assertTrue(dismissClicked)
    }

    @Test
    fun updateSheet_displaysReadyToInstallState() {
        var installClicked = false
        val readyState = UpdatePromptState.ReadyToInstall(versionTag = "0.5.0")

        composeTestRule.setContent {
            MaterialTheme {
                UpdateAvailableSheet(
                    state = readyState,
                    appName = "Massbim Core",
                    currentVersionName = "0.4.0",
                    onDismiss = {},
                    onDownloadClick = {},
                    onCancelDownloadClick = {},
                    onOpenPermissionSettingsClick = {},
                    onInstallClick = { installClicked = true },
                    onRetryClick = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Siap Dipasang").assertIsDisplayed()
        composeTestRule.onNodeWithText("Pasang Sekarang").performClick()
        assertTrue(installClicked)
    }
}
