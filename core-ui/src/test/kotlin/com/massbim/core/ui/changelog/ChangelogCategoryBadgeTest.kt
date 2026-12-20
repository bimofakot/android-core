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
class ChangelogCategoryBadgeTest {
    @get:Rule
    val composeTestRule: ComposeContentTestRule = createComposeRule()

    @Test
    fun categoryBadge_displaysFeatureLabel() {
        composeTestRule.setContent {
            MaterialTheme {
                ChangelogCategoryBadge(category = ChangelogCategory.FEATURE)
            }
        }

        composeTestRule.onNodeWithText("Fitur Baru").assertIsDisplayed()
    }

    @Test
    fun categoryBadge_displaysImprovementLabel() {
        composeTestRule.setContent {
            MaterialTheme {
                ChangelogCategoryBadge(category = ChangelogCategory.IMPROVEMENT)
            }
        }

        composeTestRule.onNodeWithText("Peningkatan").assertIsDisplayed()
    }

    @Test
    fun categoryBadge_displaysFixLabel() {
        composeTestRule.setContent {
            MaterialTheme {
                ChangelogCategoryBadge(category = ChangelogCategory.FIX)
            }
        }

        composeTestRule.onNodeWithText("Perbaikan").assertIsDisplayed()
    }
}
