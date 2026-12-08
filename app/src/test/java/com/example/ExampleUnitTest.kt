package com.example

import com.example.model.AdjustmentType
import com.example.model.FilterPreset
import com.example.model.NormalizedCropRect
import com.example.model.PhotoEditState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `default edit state reports no edits`() {
        val state = PhotoEditState()
        assertFalse(state.hasEdits)
    }

    @Test
    fun `modified filter or adjustment reports hasEdits`() {
        val withFilter = PhotoEditState(filter = FilterPreset.NOIR)
        assertTrue(withFilter.hasEdits)

        val withAdjustment = PhotoEditState(
            adjustments = mapOf(AdjustmentType.WARMTH to 35f)
        )
        assertTrue(withAdjustment.hasEdits)
    }

    @Test
    fun `normalized crop rect clamps to minimum span and bounds`() {
        val clamped = NormalizedCropRect(
            left = -0.5f,
            top = 0.9f,
            right = 0.05f,
            bottom = 1.5f
        ).clamped()

        assertEquals(0f, clamped.left, 0.001f)
        assertTrue(clamped.right >= 0.15f)
        assertTrue(clamped.bottom <= 1f)
        assertTrue(clamped.bottom - clamped.top >= 0.15f - 0.001f)
    }
}
