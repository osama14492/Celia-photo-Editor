package com.example.model

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.example.R
import java.util.UUID

sealed interface PhotoSource {
    data class ContentUri(val uriString: String) : PhotoSource
    data class SampleDrawable(
        @DrawableRes val drawableRes: Int,
        @StringRes val titleRes: Int
    ) : PhotoSource
}

enum class EditorToolTab(val id: String, @StringRes val labelRes: Int) {
    FILTERS("filters", R.string.tab_filters),
    ADJUST("adjust", R.string.tab_adjust),
    CROP("crop", R.string.tab_crop),
    LAYERS("layers", R.string.tab_layers),
    AI_STUDIO("ai_studio", R.string.tab_ai),
    DESIGN("design", R.string.tab_design),
    FRAME("frame", R.string.tab_frame)
}

enum class AdjustmentType(
    @StringRes val labelRes: Int,
    val min: Float = -100f,
    val max: Float = 100f,
    val defaultValue: Float = 0f
) {
    EXPOSURE(R.string.adj_exposure, -100f, 100f, 0f),
    CONTRAST(R.string.adj_contrast, -100f, 100f, 0f),
    HIGHLIGHTS(R.string.adj_highlights, -100f, 100f, 0f),
    SHADOWS(R.string.adj_shadows, -100f, 100f, 0f),
    SATURATION(R.string.adj_saturation, -100f, 100f, 0f),
    VIBRANCE(R.string.adj_vibrance, -100f, 100f, 0f),
    WARMTH(R.string.adj_warmth, -100f, 100f, 0f),
    TINT(R.string.adj_tint, -100f, 100f, 0f),
    FADE(R.string.adj_fade, 0f, 100f, 0f),
    VIGNETTE(R.string.adj_vignette, 0f, 100f, 0f),
    SHARPNESS(R.string.adj_sharpness, 0f, 100f, 0f),
    GRAIN(R.string.adj_grain, 0f, 100f, 0f),
    SEPIA(R.string.adj_sepia, 0f, 100f, 0f)
}

enum class FilterPreset(@StringRes val labelRes: Int) {
    ORIGINAL(R.string.filter_original),
    CELIA_WARM(R.string.filter_celia_warm),
    NORDIC(R.string.filter_nordic),
    GOLDEN_HOUR(R.string.filter_golden_hour),
    NOIR(R.string.filter_noir),
    SILVER(R.string.filter_silver),
    PORTRA(R.string.filter_portra),
    MATTE(R.string.filter_matte),
    TEAL_AMBER(R.string.filter_teal_amber),
    ROSE(R.string.filter_rose),
    EDITORIAL(R.string.filter_editorial),
    MIDNIGHT(R.string.filter_midnight),
    EMERALD(R.string.filter_emerald),
    VELVET(R.string.filter_velvet),
    CHROME(R.string.filter_chrome)
}

enum class CropAspectRatio(
    @StringRes val labelRes: Int,
    val ratio: Float?
) {
    FREE(R.string.crop_free, null),
    ORIGINAL(R.string.crop_original, null),
    SQUARE(R.string.crop_square, 1f),
    PORTRAIT_4_5(R.string.crop_portrait, 4f / 5f),
    THREE_FOUR(R.string.crop_three_four, 3f / 4f),
    FOUR_THREE(R.string.crop_four_three, 4f / 3f),
    WIDE_16_9(R.string.crop_wide, 16f / 9f),
    STORY_9_16(R.string.crop_story, 9f / 16f)
}

data class NormalizedCropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    val isDefault: Boolean
        get() = left <= 0.001f && top <= 0.001f && right >= 0.999f && bottom >= 0.999f

    fun clamped(): NormalizedCropRect {
        val minSpan = 0.15f
        val l = left.coerceIn(0f, 1f - minSpan)
        val t = top.coerceIn(0f, 1f - minSpan)
        val r = right.coerceIn(l + minSpan, 1f)
        val b = bottom.coerceIn(t + minSpan, 1f)
        return NormalizedCropRect(l, t, r, b)
    }
}

enum class TextFontStyle(@StringRes val labelRes: Int) {
    SERIF(R.string.font_serif),
    SANS(R.string.font_sans),
    MONO(R.string.font_mono)
}

enum class LayerKind {
    TEXT,
    BADGE_STICKER
}

data class LayerItem(
    val id: String = UUID.randomUUID().toString(),
    val kind: LayerKind = LayerKind.TEXT,
    val text: String,
    val xNorm: Float = 0.5f,
    val yNorm: Float = 0.5f,
    val fontScale: Float = 1.0f,
    val colorIndex: Int = 0,
    val bgColorIndex: Int = 2,
    val fontStyle: TextFontStyle = TextFontStyle.SERIF,
    val hasBackdrop: Boolean = true,
    val opacity: Float = 1.0f,
    val rotationDeg: Float = 0f,
    val isVisible: Boolean = true,
    val isLocked: Boolean = false
)

enum class FrameStyle(@StringRes val labelRes: Int) {
    NONE(R.string.frame_none),
    GALLERY_WHITE(R.string.frame_gallery),
    DARKROOM_BLACK(R.string.frame_darkroom),
    WARM_CREAM(R.string.frame_cream),
    ROSE_TINT(R.string.frame_rose),
    POLAROID(R.string.frame_polaroid)
}

enum class ExportFormat(val label: String, val extension: String, val mimeType: String) {
    JPEG("JPEG", "jpg", "image/jpeg"),
    PNG("PNG", "png", "image/png"),
    WEBP("WEBP", "webp", "image/webp")
}

enum class ExportResolution(val maxDim: Int, @StringRes val labelRes: Int) {
    ORIGINAL(3072, R.string.export_scale_original),
    HD_2048(2048, R.string.export_scale_hd),
    SOCIAL_1080(1080, R.string.export_scale_social)
}

enum class AiActionType(@StringRes val labelRes: Int, @StringRes val descRes: Int) {
    REMOVE_BACKGROUND(R.string.ai_remove_bg, R.string.ai_remove_bg_desc),
    REMOVE_OBJECT(R.string.ai_remove_object, R.string.ai_remove_object_desc),
    ENHANCE_QUALITY(R.string.ai_enhance_quality, R.string.ai_enhance_quality_desc),
    PRODUCT_BACKDROP(R.string.ai_product_backdrop, R.string.ai_product_backdrop_desc)
}

enum class DesignTemplateId(
    @StringRes val titleRes: Int,
    @StringRes val categoryRes: Int,
    val aspectRatio: CropAspectRatio,
    val frameStyle: FrameStyle,
    val filterPreset: FilterPreset
) {
    PRODUCT_SHOWCASE(
        titleRes = R.string.tpl_product_showcase,
        categoryRes = R.string.tpl_cat_product,
        aspectRatio = CropAspectRatio.SQUARE,
        frameStyle = FrameStyle.GALLERY_WHITE,
        filterPreset = FilterPreset.EDITORIAL
    ),
    FLASH_SALE(
        titleRes = R.string.tpl_flash_sale,
        categoryRes = R.string.tpl_cat_ads,
        aspectRatio = CropAspectRatio.PORTRAIT_4_5,
        frameStyle = FrameStyle.DARKROOM_BLACK,
        filterPreset = FilterPreset.TEAL_AMBER
    ),
    EDITORIAL_STORY(
        titleRes = R.string.tpl_editorial_story,
        categoryRes = R.string.tpl_cat_story,
        aspectRatio = CropAspectRatio.STORY_9_16,
        frameStyle = FrameStyle.WARM_CREAM,
        filterPreset = FilterPreset.CELIA_WARM
    ),
    MINIMAL_POSTER(
        titleRes = R.string.tpl_minimal_poster,
        categoryRes = R.string.tpl_cat_poster,
        aspectRatio = CropAspectRatio.THREE_FOUR,
        frameStyle = FrameStyle.POLAROID,
        filterPreset = FilterPreset.PORTRA
    ),
    LUXURY_LAUNCH(
        titleRes = R.string.tpl_luxury_launch,
        categoryRes = R.string.tpl_cat_ads,
        aspectRatio = CropAspectRatio.SQUARE,
        frameStyle = FrameStyle.DARKROOM_BLACK,
        filterPreset = FilterPreset.GOLDEN_HOUR
    )
}

data class PhotoEditState(
    val filter: FilterPreset = FilterPreset.ORIGINAL,
    val filterIntensity: Float = 100f,
    val adjustments: Map<AdjustmentType, Float> = emptyMap(),
    val quarterTurns: Int = 0,
    val straightenAngle: Float = 0f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val aspectRatio: CropAspectRatio = CropAspectRatio.FREE,
    val cropRect: NormalizedCropRect = NormalizedCropRect(),
    val layers: List<LayerItem> = emptyList(),
    val frameStyle: FrameStyle = FrameStyle.NONE,
    val frameThickness: Float = 28f,
    val aiBaseOverridePath: String? = null
) {
    fun getAdjustment(type: AdjustmentType): Float = adjustments[type] ?: type.defaultValue

    val hasEdits: Boolean
        get() = filter != FilterPreset.ORIGINAL ||
            adjustments.any { (type, value) -> kotlin.math.abs(value - type.defaultValue) > 0.01f } ||
            quarterTurns % 4 != 0 ||
            kotlin.math.abs(straightenAngle) > 0.01f ||
            flipHorizontal ||
            flipVertical ||
            !cropRect.isDefault ||
            layers.isNotEmpty() ||
            frameStyle != FrameStyle.NONE ||
            aiBaseOverridePath != null
}

data class RecentExportItem(
    val id: String,
    val previewPath: String,
    val shareUriString: String,
    val displayName: String,
    val width: Int,
    val height: Int,
    val timestampMs: Long
)

data class SavedProjectSummary(
    val id: String,
    val title: String,
    val workingImagePath: String,
    val thumbnailPath: String,
    val editStateJson: String,
    val activeTemplateId: String?,
    val updatedAtMs: Long
)
