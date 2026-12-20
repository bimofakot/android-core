package com.massbim.core.ui.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

public class BugReportFormStateTest {
    @Test
    public fun `default values match expected form contract`() {
        val state =
            BugReportFormState(
                categories = listOf(BugReportCategoryOption(id = "bug", label = "Bug")),
                selectedCategoryId = "bug",
                message = "",
                replyEmail = "",
            )

        assertEquals(10, state.minWords)
        assertEquals(0, state.wordCount)
        assertEquals(3, state.maxAttachments)
        assertTrue(state.attachments.isEmpty())
        assertTrue(state.includeDiagnostics)
        assertFalse(state.hasPendingCrashReport)
        assertFalse(state.includeCrashLog)
        assertFalse(state.isCompressingImages)
        assertFalse(state.isSubmitting)
        assertEquals(0, state.cooldownRemainingSec)
        assertNull(state.successMessage)
        assertNull(state.errorMessage)
        assertFalse(state.showEmailFallback)
    }

    @Test
    public fun `copy updates fields without mutating original state`() {
        val attachment =
            BugReportAttachmentItem(
                id = "att-1",
                displayName = "screen.png",
                subtitle = "120 KB",
            )
        val initial =
            BugReportFormState(
                categories = listOf(BugReportCategoryOption(id = "ui", label = "UI")),
                selectedCategoryId = "ui",
                message = "Sample message",
                replyEmail = "user@example.com",
            )

        val updated =
            initial.copy(
                attachments = listOf(attachment),
                isSubmitting = true,
                cooldownRemainingSec = 30,
                showEmailFallback = true,
            )

        assertTrue(initial.attachments.isEmpty())
        assertFalse(initial.isSubmitting)
        assertEquals(listOf(attachment), updated.attachments)
        assertTrue(updated.isSubmitting)
        assertEquals(30, updated.cooldownRemainingSec)
        assertTrue(updated.showEmailFallback)
    }
}
