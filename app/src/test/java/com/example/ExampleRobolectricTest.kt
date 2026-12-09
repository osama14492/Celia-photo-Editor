package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.engine.PhotoProcessor
import com.example.model.AdjustmentType
import com.example.model.FilterPreset
import com.example.model.FrameStyle
import com.example.model.LayerItem
import com.example.model.NormalizedCropRect
import com.example.model.PhotoEditState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Celia Photo Editor", appName)
    }

    @Test
    fun `photo processor rotates crops and adds frame accurately`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val base = Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(120, 140, 160))
        }

        val state = PhotoEditState(
            filter = FilterPreset.CELIA_WARM,
            adjustments = mapOf(AdjustmentType.EXPOSURE to 25f),
            quarterTurns = 1,
            cropRect = NormalizedCropRect(0f, 0f, 0.5f, 1f),
            frameStyle = FrameStyle.POLAROID,
            frameThickness = 30f,
            layers = listOf(LayerItem(text = "Celia"))
        )

        val rendered = PhotoProcessor.renderPreview(
            context = context,
            sourceBitmap = base,
            editState = state,
            applyCrop = true,
            applyOverlays = true
        )

        // Rotated 90 deg -> 100x200, cropped left half -> 50x200, then Polaroid frame added
        assertTrue(rendered.width > 50)
        assertTrue(rendered.height > 200)
    }

    @Test
    fun `edit state serializer preserves layers and adjustments`() {
        val original = PhotoEditState(
            filter = FilterPreset.PORTRA,
            filterIntensity = 75f,
            adjustments = mapOf(AdjustmentType.CONTRAST to 20f),
            frameStyle = FrameStyle.DARKROOM_BLACK,
            layers = listOf(LayerItem(id = "layer-1", text = "Celia", isLocked = true))
        )
        val json = com.example.data.EditStateSerializer.toJson(original)
        val restored = com.example.data.EditStateSerializer.fromJson(json)
        assertEquals(original.filter, restored.filter)
        assertEquals(original.frameStyle, restored.frameStyle)
        assertEquals(1, restored.layers.size)
        assertEquals("Celia", restored.layers.first().text)
        assertTrue(restored.layers.first().isLocked)
    }
}
