package com.example.registry

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BorderOuter
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R
import com.example.model.AiActionType
import com.example.model.DesignTemplateId
import com.example.model.EditorToolTab
import com.example.model.LayerItem
import com.example.model.LayerKind
import com.example.model.TextFontStyle

/**
 * Modular registry enabling new editing tools, AI actions, and Design Studio templates
 * to be plugged in declaratively without rewriting the editor scaffold or navigation.
 */
data class RegisteredEditorTool(
    val tab: EditorToolTab,
    val icon: ImageVector,
    val order: Int,
    val enabled: Boolean = true
)

data class RegisteredDesignTemplate(
    val id: DesignTemplateId,
    val badgeColorIndex: Int,
    val buildStarterLayers: (headline: String, offerTag: String, ctaText: String) -> List<LayerItem>
)

data class RegisteredStickerPreset(
    val id: String,
    val labelRes: Int,
    val colorIndex: Int,
    val bgColorIndex: Int
)

object EditorToolRegistry {

    private val customTools = mutableListOf<RegisteredEditorTool>()

    val defaultTools: List<RegisteredEditorTool> = listOf(
        RegisteredEditorTool(EditorToolTab.FILTERS, Icons.Outlined.AutoFixHigh, order = 10),
        RegisteredEditorTool(EditorToolTab.ADJUST, Icons.Outlined.Tune, order = 20),
        RegisteredEditorTool(EditorToolTab.CROP, Icons.Outlined.Crop, order = 30),
        RegisteredEditorTool(EditorToolTab.LAYERS, Icons.Outlined.Layers, order = 40),
        RegisteredEditorTool(EditorToolTab.AI_STUDIO, Icons.Outlined.AutoAwesome, order = 50),
        RegisteredEditorTool(EditorToolTab.DESIGN, Icons.Outlined.DashboardCustomize, order = 60),
        RegisteredEditorTool(EditorToolTab.FRAME, Icons.Outlined.BorderOuter, order = 70)
    )

    fun activeTools(): List<RegisteredEditorTool> {
        return (defaultTools + customTools)
            .filter { it.enabled }
            .distinctBy { it.tab }
            .sortedBy { it.order }
    }

    @Suppress("unused")
    fun registerExtensionTool(tool: RegisteredEditorTool) {
        customTools.removeAll { it.tab == tool.tab }
        customTools.add(tool)
    }

    val aiActions: List<AiActionType> = AiActionType.entries

    val stickerPresets: List<RegisteredStickerPreset> = listOf(
        RegisteredStickerPreset("new", R.string.sticker_new, colorIndex = 1, bgColorIndex = 2),
        RegisteredStickerPreset("sale", R.string.sticker_sale, colorIndex = 0, bgColorIndex = 7),
        RegisteredStickerPreset("best", R.string.sticker_best, colorIndex = 1, bgColorIndex = 6),
        RegisteredStickerPreset("limited", R.string.sticker_limited, colorIndex = 0, bgColorIndex = 3),
        RegisteredStickerPreset("free_ship", R.string.sticker_free_ship, colorIndex = 1, bgColorIndex = 4)
    )

    val designTemplates: List<RegisteredDesignTemplate> = listOf(
        RegisteredDesignTemplate(
            id = DesignTemplateId.PRODUCT_SHOWCASE,
            badgeColorIndex = 2,
            buildStarterLayers = { headline, offerTag, ctaText ->
                listOf(
                    LayerItem(
                        kind = LayerKind.BADGE_STICKER,
                        text = offerTag,
                        xNorm = 0.24f,
                        yNorm = 0.16f,
                        fontScale = 0.85f,
                        colorIndex = 1,
                        bgColorIndex = 2,
                        fontStyle = TextFontStyle.MONO,
                        hasBackdrop = true
                    ),
                    LayerItem(
                        kind = LayerKind.TEXT,
                        text = headline,
                        xNorm = 0.5f,
                        yNorm = 0.78f,
                        fontScale = 1.15f,
                        colorIndex = 0,
                        fontStyle = TextFontStyle.SERIF,
                        hasBackdrop = true
                    ),
                    LayerItem(
                        kind = LayerKind.BADGE_STICKER,
                        text = ctaText,
                        xNorm = 0.5f,
                        yNorm = 0.90f,
                        fontScale = 0.78f,
                        colorIndex = 1,
                        bgColorIndex = 6,
                        fontStyle = TextFontStyle.SANS,
                        hasBackdrop = true
                    )
                )
            }
        ),
        RegisteredDesignTemplate(
            id = DesignTemplateId.FLASH_SALE,
            badgeColorIndex = 7,
            buildStarterLayers = { headline, offerTag, ctaText ->
                listOf(
                    LayerItem(
                        kind = LayerKind.BADGE_STICKER,
                        text = offerTag,
                        xNorm = 0.75f,
                        yNorm = 0.16f,
                        fontScale = 1.0f,
                        colorIndex = 0,
                        bgColorIndex = 7,
                        fontStyle = TextFontStyle.MONO,
                        hasBackdrop = true
                    ),
                    LayerItem(
                        kind = LayerKind.TEXT,
                        text = headline,
                        xNorm = 0.5f,
                        yNorm = 0.76f,
                        fontScale = 1.2f,
                        colorIndex = 2,
                        fontStyle = TextFontStyle.SANS,
                        hasBackdrop = true
                    ),
                    LayerItem(
                        kind = LayerKind.BADGE_STICKER,
                        text = ctaText,
                        xNorm = 0.5f,
                        yNorm = 0.89f,
                        fontScale = 0.8f,
                        colorIndex = 1,
                        bgColorIndex = 0,
                        fontStyle = TextFontStyle.SANS,
                        hasBackdrop = true
                    )
                )
            }
        ),
        RegisteredDesignTemplate(
            id = DesignTemplateId.EDITORIAL_STORY,
            badgeColorIndex = 3,
            buildStarterLayers = { headline, _, ctaText ->
                listOf(
                    LayerItem(
                        kind = LayerKind.TEXT,
                        text = headline,
                        xNorm = 0.5f,
                        yNorm = 0.18f,
                        fontScale = 1.25f,
                        colorIndex = 0,
                        fontStyle = TextFontStyle.SERIF,
                        hasBackdrop = false
                    ),
                    LayerItem(
                        kind = LayerKind.BADGE_STICKER,
                        text = ctaText,
                        xNorm = 0.5f,
                        yNorm = 0.86f,
                        fontScale = 0.8f,
                        colorIndex = 1,
                        bgColorIndex = 6,
                        fontStyle = TextFontStyle.SANS,
                        hasBackdrop = true
                    )
                )
            }
        ),
        RegisteredDesignTemplate(
            id = DesignTemplateId.MINIMAL_POSTER,
            badgeColorIndex = 6,
            buildStarterLayers = { headline, _, _ ->
                listOf(
                    LayerItem(
                        kind = LayerKind.TEXT,
                        text = headline,
                        xNorm = 0.5f,
                        yNorm = 0.84f,
                        fontScale = 1.1f,
                        colorIndex = 1,
                        fontStyle = TextFontStyle.SERIF,
                        hasBackdrop = false
                    )
                )
            }
        ),
        RegisteredDesignTemplate(
            id = DesignTemplateId.LUXURY_LAUNCH,
            badgeColorIndex = 2,
            buildStarterLayers = { headline, offerTag, ctaText ->
                listOf(
                    LayerItem(
                        kind = LayerKind.BADGE_STICKER,
                        text = offerTag,
                        xNorm = 0.5f,
                        yNorm = 0.15f,
                        fontScale = 0.82f,
                        colorIndex = 1,
                        bgColorIndex = 2,
                        fontStyle = TextFontStyle.MONO,
                        hasBackdrop = true
                    ),
                    LayerItem(
                        kind = LayerKind.TEXT,
                        text = headline,
                        xNorm = 0.5f,
                        yNorm = 0.77f,
                        fontScale = 1.22f,
                        colorIndex = 6,
                        fontStyle = TextFontStyle.SERIF,
                        hasBackdrop = true
                    ),
                    LayerItem(
                        kind = LayerKind.BADGE_STICKER,
                        text = ctaText,
                        xNorm = 0.5f,
                        yNorm = 0.89f,
                        fontScale = 0.78f,
                        colorIndex = 0,
                        bgColorIndex = 3,
                        fontStyle = TextFontStyle.SANS,
                        hasBackdrop = true
                    )
                )
            }
        )
    )
}
