package com.massbim.core.ui.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

public class UpdatePromptStateTest {
    @Test
    public fun `singleton states are equal to themselves`() {
        assertEquals(UpdatePromptState.Hidden, UpdatePromptState.Hidden)
        assertEquals(UpdatePromptState.Checking, UpdatePromptState.Checking)
        assertEquals(UpdatePromptState.UpToDate, UpdatePromptState.UpToDate)
        assertEquals(UpdatePromptState.Verifying, UpdatePromptState.Verifying)
    }

    @Test
    public fun `Available uses expected default values`() {
        val state = UpdatePromptState.Available(versionTag = "v1.2.3")
        assertEquals("v1.2.3", state.versionTag)
        assertEquals("", state.changelog)
        assertNull(state.formattedSize)
    }

    @Test
    public fun `Downloading preserves progress and optional label`() {
        val withoutLabel = UpdatePromptState.Downloading(versionTag = "v1.2.3", progress = 0.5f)
        assertNull(withoutLabel.progressLabel)
        assertEquals(0.5f, withoutLabel.progress, 0.0f)

        val withLabel = withoutLabel.copy(progress = 1.0f, progressLabel = "100%")
        assertEquals("100%", withLabel.progressLabel)
        assertEquals(1.0f, withLabel.progress, 0.0f)
    }

    @Test
    public fun `PermissionRequired and ReadyToInstall store versionTag`() {
        assertEquals("v2.0.0", UpdatePromptState.PermissionRequired("v2.0.0").versionTag)
        assertEquals("v2.0.0", UpdatePromptState.ReadyToInstall("v2.0.0").versionTag)
    }

    @Test
    public fun `Error defaults canRetryDownload to false`() {
        val error = UpdatePromptState.Error(message = "Network error")
        assertEquals("Network error", error.message)
        assertFalse(error.canRetryDownload)

        val retryable = error.copy(canRetryDownload = true)
        assertTrue(retryable.canRetryDownload)
    }
}
