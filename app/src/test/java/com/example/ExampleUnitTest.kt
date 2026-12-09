package com.example

import com.example.model.AdjustmentType
import com.example.model.ExportResolution
import com.example.model.FilterPreset
import com.example.model.LayerItem
import com.example.model.LayerKind
import com.example.model.NormalizedCropRect
import com.example.model.PhotoEditState
import com.example.registry.EditorToolRegistry
import com.example.util.StudioLanguage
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
    fun `modified filter adjustment or layer reports hasEdits`() {
        val withFilter = PhotoEditState(filter = FilterPreset.NOIR)
        assertTrue(withFilter.hasEdits)

        val withAdjustment = PhotoEditState(
            adjustments = mapOf(AdjustmentType.WARMTH to 35f)
        )
        assertTrue(withAdjustment.hasEdits)

        val withLayer = PhotoEditState(
            layers = listOf(LayerItem(kind = LayerKind.BADGE_STICKER, text = "NEW"))
        )
        assertTrue(withLayer.hasEdits)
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

    @Test
    fun `tool registry provides modular active tools and design templates`() {
        val tools = EditorToolRegistry.activeTools()
        assertTrue(tools.size >= 7)
        assertTrue(EditorToolRegistry.designTemplates.isNotEmpty())
        assertTrue(EditorToolRegistry.stickerPresets.isNotEmpty())

        val firstTemplate = EditorToolRegistry.designTemplates.first()
        val layers = firstTemplate.buildStarterLayers("Summer Drop", "NEW", "SHOP NOW")
        assertTrue(layers.isNotEmpty())
        assertEquals("NEW", layers.first().text)
    }

    @Test
    fun `grain adjustment triggers hasEdits and language options include Arabic and English`() {
        val withGrain = PhotoEditState(adjustments = mapOf(AdjustmentType.GRAIN to 40f))
        assertTrue(withGrain.hasEdits)
        assertEquals("ar", StudioLanguage.ARABIC.tag)
        assertEquals("en", StudioLanguage.ENGLISH.tag)
        assertEquals(null, StudioLanguage.SYSTEM.tag)
    }

    @Test
    fun `new film filters export resolutions and layer rotation are configured`() {
        val filters = FilterPreset.entries
        assertTrue(filters.contains(FilterPreset.EMERALD))
        assertTrue(filters.contains(FilterPreset.VELVET))
        assertTrue(filters.contains(FilterPreset.CHROME))

        assertEquals(3072, ExportResolution.ORIGINAL.maxDim)
        assertEquals(2048, ExportResolution.HD_2048.maxDim)
        assertEquals(1080, ExportResolution.SOCIAL_1080.maxDim)

        val rotatedLayer = LayerItem(text = "CELIA", rotationDeg = -18f)
        assertEquals(-18f, rotatedLayer.rotationDeg, 0.001f)
    }
}
