package com.massbim.core.ui.changelog

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "id-w411dp-h891dp")
class ChangelogTimelineTest {
    @get:Rule
    val composeTestRule: ComposeContentTestRule = createComposeRule()

    private val sampleReleases =
        listOf(
            ChangelogReleaseModel(
                versionName = "0.5.0",
                dateLabel = "2026-12-20",
                headline = "Headline v0.5.0",
                summary = "Ringkasan rilis v0.5.0",
                items =
                    listOf(
                        ChangelogItemModel(
                            category = ChangelogCategory.FEATURE,
                            title = "Item Fitur Utama",
                            detail = "Detail item fitur utama",
                        ),
                    ),
            ),
            ChangelogReleaseModel(
                versionName = "0.4.0",
                dateLabel = "2026-11-15",
                headline = "Headline v0.4.0",
                summary = "Ringkasan rilis v0.4.0",
                items =
                    listOf(
                        ChangelogItemModel(
                            category = ChangelogCategory.FIX,
                            title = "Item Perbaikan",
                            detail = "Detail item perbaikan",
                        ),
                    ),
            ),
        )

    @Test
    fun timeline_rendersReleasesAndBadgesCorrectly() {
        composeTestRule.setContent {
            MaterialTheme {
                ChangelogTimeline(
                    currentVersionName = "0.5.0",
                    releases = sampleReleases,
                )
            }
        }

        composeTestRule.onNodeWithText("v0.5.0").assertIsDisplayed()
        composeTestRule.onNodeWithText("Terbaru").assertIsDisplayed()
        composeTestRule.onNodeWithText("Terpasang").assertIsDisplayed()
        composeTestRule.onNodeWithText("Headline v0.5.0").assertIsDisplayed()
        composeTestRule.onNodeWithText("Item Fitur Utama").assertIsDisplayed()

        composeTestRule.onNodeWithText("v0.4.0").assertIsDisplayed()
        composeTestRule.onNodeWithText("Headline v0.4.0").assertIsDisplayed()
        composeTestRule.onNodeWithText("Item Perbaikan").assertIsDisplayed()
    }
}
