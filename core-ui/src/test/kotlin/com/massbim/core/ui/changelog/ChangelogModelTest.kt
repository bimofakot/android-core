package com.massbim.core.ui.changelog

import org.junit.Assert.assertEquals
import org.junit.Test

public class ChangelogModelTest {
    @Test
    public fun `ChangelogCategory contains expected entries in order`() {
        assertEquals(
            listOf(
                ChangelogCategory.FEATURE,
                ChangelogCategory.IMPROVEMENT,
                ChangelogCategory.FIX,
            ),
            ChangelogCategory.entries,
        )
    }

    @Test
    public fun `ChangelogItemModel defaults detail to empty string`() {
        val item =
            ChangelogItemModel(
                category = ChangelogCategory.FEATURE,
                title = "New theme",
            )
        assertEquals(ChangelogCategory.FEATURE, item.category)
        assertEquals("New theme", item.title)
        assertEquals("", item.detail)
    }

    @Test
    public fun `ChangelogReleaseModel defaults summary to empty string and preserves items`() {
        val items =
            listOf(
                ChangelogItemModel(
                    category = ChangelogCategory.FIX,
                    title = "Crash fix",
                    detail = "Fixed null check",
                ),
            )
        val release =
            ChangelogReleaseModel(
                versionName = "0.4.3",
                dateLabel = "2026-12-20",
                headline = "Stability update",
                items = items,
            )

        assertEquals("0.4.3", release.versionName)
        assertEquals("2026-12-20", release.dateLabel)
        assertEquals("Stability update", release.headline)
        assertEquals("", release.summary)
        assertEquals(items, release.items)
    }
}
