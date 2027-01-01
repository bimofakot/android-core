package com.massbim.core.ui.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

public class UpdatePromptStateTest {
    @Test
    public fun `singleton states are equal to themselves`() {
        assertEquals(UpdatePromptState.Hidden, UpdatePromptState.Hidden)
        assertEquals(UpdatePromptState.Checking, UpdatePromptState.Checking)
        assertEquals(UpdatePromptState.UpToDate, UpdatePromptState.UpToDate)
    }

    @Test
    public fun `Available uses expected default values`() {
        val state = UpdatePromptState.Available(versionTag = "0.6.0")
        assertEquals("0.6.0", state.versionTag)
        assertEquals("", state.changelog)
        assertNull(state.formattedSize)
    }

    @Test
    public fun `Error stores message`() {
        val error = UpdatePromptState.Error(message = "Network error")
        assertEquals("Network error", error.message)
    }
}
