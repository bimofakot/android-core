package com.massbim.core.ui.changelog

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
class ChangelogGreetingDialogTest {
    @get:Rule
    val composeTestRule: ComposeContentTestRule = createComposeRule()

    private val sampleRelease =
        ChangelogReleaseModel(
            versionName = "0.5.0",
            dateLabel = "2026-12-20",
            headline = "Fitur Baru Tersedia!",
            summary = "Ringkasan rilis",
            items =
                listOf(
                    ChangelogItemModel(
                        category = ChangelogCategory.FEATURE,
                        title = "Pembaruan UI",
                    ),
                ),
        )

    @Test
    fun greetingDialog_displaysTitleAndItems() {
        composeTestRule.setContent {
            MaterialTheme {
                ChangelogGreetingDialog(
                    release = sampleRelease,
                    onOpenFullChangelog = {},
                    onDismiss = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Apa yang Baru • v0.5.0").assertIsDisplayed()
        composeTestRule.onNodeWithText("Fitur Baru Tersedia!").assertIsDisplayed()
        composeTestRule.onNodeWithText("Pembaruan UI").assertIsDisplayed()
    }

    @Test
    fun greetingDialog_actionButtonsTriggerCallbacks() {
        var openFullClicked = false
        var dismissClicked = false

        composeTestRule.setContent {
            MaterialTheme {
                ChangelogGreetingDialog(
                    release = sampleRelease,
                    onOpenFullChangelog = { openFullClicked = true },
                    onDismiss = { dismissClicked = true },
                )
            }
        }

        composeTestRule.onNodeWithText("Lihat Semua").performClick()
        assertTrue(openFullClicked)

        composeTestRule.onNodeWithText("Mengerti").performClick()
        assertTrue(dismissClicked)
    }
}
