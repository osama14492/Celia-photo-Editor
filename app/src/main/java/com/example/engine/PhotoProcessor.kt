package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.exifinterface.media.ExifInterface
import com.example.R
import com.example.model.AdjustmentType
import com.example.model.ExportFormat
import com.example.model.FilterPreset
import com.example.model.FrameStyle
import com.example.model.LayerItem
import com.example.model.LayerKind
import com.example.model.NormalizedCropRect
import com.example.model.PhotoEditState
import com.example.model.PhotoSource
import com.example.model.RecentExportItem
import com.example.model.TextFontStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

data class ExportOutcome(
    val recentItem: RecentExportItem,
    val shareUri: Uri,
    val savedToMediaStore: Boolean,
    val fallbackFile: File
)

object PhotoProcessor {

    private val paletteArgb = intArrayOf(
        0xFFFFFFFF.toInt(),
        0xFF14171F.toInt(),
        0xFFF5A64B.toInt(),
        0xFFE58296.toInt(),
        0xFF81C784.toInt(),
        0xFF64B5F6.toInt(),
        0xFFF5E6CA.toInt(),
        0xFFEF5350.toInt()
    )

    fun colorAt(index: Int): Int {
        return paletteArgb[index.coerceIn(0, paletteArgb.lastIndex)]
    }

    suspend fun loadOrientedBitmap(
        context: Context,
        source: PhotoSource,
        maxDimension: Int = 1080
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            when (source) {
                is PhotoSource.SampleDrawable -> {
                    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeResource(context.resources, source.drawableRes, options)
                    val sampleSize = calculateInSampleSize(options.outWidth, options.outHeight, maxDimension)
                    val decodeOpts = BitmapFactory.Options().apply {
                        inSampleSize = sampleSize
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    val decoded = BitmapFactory.decodeResource(context.resources, source.drawableRes, decodeOpts)
                    decoded?.let { scaleDownIfNeeded(it, maxDimension) }
                }
                is PhotoSource.ContentUri -> {
                    val uri = Uri.parse(source.uriString)
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, bounds)
                    }
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

                    val exifOrientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                        ExifInterface(stream).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL
                        )
                    } ?: ExifInterface.ORIENTATION_NORMAL

                    val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
                    val decodeOpts = BitmapFactory.Options().apply {
                        inSampleSize = sampleSize
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, decodeOpts)
                    } ?: return@runCatching null

                    val oriented = applyExifOrientation(raw, exifOrientation)
                    scaleDownIfNeeded(oriented, maxDimension)
                }
            }
        }.getOrNull()
    }

    fun loadBitmapFromFilePath(path: String, maxDimension: Int = 2048): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)?.let {
                scaleDownIfNeeded(it, maxDimension)
            }
        }.getOrNull()
    }

    fun renderPreview(
        context: Context,
        sourceBitmap: Bitmap,
        editState: PhotoEditState,
        applyCrop: Boolean = true,
        applyOverlays: Boolean = true
    ): Bitmap {
        val aiOverrideBitmap = editState.aiBaseOverridePath?.let { path ->
            loadBitmapFromFilePath(path, maxDimension = max(sourceBitmap.width, sourceBitmap.height).coerceAtLeast(1080))
        }
        val activeBase = aiOverrideBitmap ?: sourceBitmap

        val transformed = applyGeometry(
            source = activeBase,
            quarterTurns = editState.quarterTurns,
            straightenAngle = editState.straightenAngle,
            flipH = editState.flipHorizontal,
            flipV = editState.flipVertical,
            cropRect = if (applyCrop) editState.cropRect else NormalizedCropRect()
        )
        if (aiOverrideBitmap != null && transformed !== aiOverrideBitmap) {
            aiOverrideBitmap.recycle()
        }

        val colorAdjusted = applyColorPipeline(transformed, editState)
        if (colorAdjusted !== transformed && transformed !== sourceBitmap) {
            transformed.recycle()
        }

        val pixelAdjusted = applyPixelAdjustments(colorAdjusted, editState)
        if (pixelAdjusted !== colorAdjusted && colorAdjusted !== sourceBitmap) {
            colorAdjusted.recycle()
        }

        val withVignette = applyVignette(pixelAdjusted, editState.getAdjustment(AdjustmentType.VIGNETTE))
        if (withVignette !== pixelAdjusted && pixelAdjusted !== sourceBitmap) {
            pixelAdjusted.recycle()
        }

        val withFrame = if (applyOverlays) {
            applyFrame(withVignette, editState.frameStyle, editState.frameThickness)
        } else {
            withVignette
        }
        if (withFrame !== withVignette && withVignette !== sourceBitmap) {
            withVignette.recycle()
        }

        val visibleLayers = editState.layers.filter { it.isVisible }
        val finalBitmap = if (applyOverlays && visibleLayers.isNotEmpty()) {
            applyLayerOverlays(context, withFrame, visibleLayers)
        } else {
            withFrame
        }
        if (finalBitmap !== withFrame && withFrame !== sourceBitmap) {
            withFrame.recycle()
        }

        return finalBitmap
    }

    fun generateFilterThumbnail(
        sourceBitmap: Bitmap,
        preset: FilterPreset,
        thumbWidth: Int = 140
    ): Bitmap {
        val aspect = sourceBitmap.height.toFloat() / max(1, sourceBitmap.width).toFloat()
        val targetH = max(1, (thumbWidth * aspect).roundToInt())
        val scaled = Bitmap.createScaledBitmap(sourceBitmap, thumbWidth, targetH, true)
        val matrix = buildFilterColorMatrix(preset, 1.0f)
        val out = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(matrix)
        }
        canvas.drawBitmap(scaled, 0f, 0f, paint)
        if (scaled !== sourceBitmap) scaled.recycle()
        return out
    }

    suspend fun exportEditedPhoto(
        context: Context,
        source: PhotoSource,
        editState: PhotoEditState,
        format: ExportFormat,
        quality: Int,
        maxDimension: Int = 3072
    ): ExportOutcome? = withContext(Dispatchers.IO) {
        val cappedDim = maxDimension.coerceIn(720, 3072)
        val highRes = if (editState.aiBaseOverridePath != null) {
            loadBitmapFromFilePath(editState.aiBaseOverridePath, maxDimension = cappedDim)
                ?: loadOrientedBitmap(context, source, maxDimension = cappedDim)
        } else {
            loadOrientedBitmap(context, source, maxDimension = cappedDim)
        } ?: return@withContext null

        val rendered = renderPreview(
            context = context,
            sourceBitmap = highRes,
            editState = editState,
            applyCrop = true,
            applyOverlays = true
        )

        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val displayName = "Celia_${timeStamp}.${format.extension}"
        val compressFormat = when (format) {
            ExportFormat.JPEG -> Bitmap.CompressFormat.JPEG
            ExportFormat.PNG -> Bitmap.CompressFormat.PNG
            ExportFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
        }
        val effectiveQuality = if (format == ExportFormat.PNG) 100 else quality.coerceIn(60, 100)

        val projectsDir = File(context.filesDir, "projects").apply { mkdirs() }
        val id = UUID.randomUUID().toString()
        val internalFile = File(projectsDir, "$id.${format.extension}")
        FileOutputStream(internalFile).use { fos ->
            rendered.compress(compressFormat, effectiveQuality, fos)
        }

        val shareDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val shareFile = File(shareDir, displayName)
        FileOutputStream(shareFile).use { fos ->
            rendered.compress(compressFormat, effectiveQuality, fos)
        }
        val shareUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            shareFile
        )

        var savedToGallery = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Celia Photo Editor")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val insertedUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (insertedUri != null) {
                runCatching {
                    resolver.openOutputStream(insertedUri)?.use { out ->
                        rendered.compress(compressFormat, effectiveQuality, out)
                    }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(insertedUri, values, null, null)
                    savedToGallery = true
                }.onFailure {
                    resolver.delete(insertedUri, null, null)
                }
            }
        }

        val width = rendered.width
        val height = rendered.height
        if (rendered !== highRes) rendered.recycle()
        highRes.recycle()

        val recent = RecentExportItem(
            id = id,
            previewPath = internalFile.absolutePath,
            shareUriString = shareUri.toString(),
            displayName = displayName,
            width = width,
            height = height,
            timestampMs = System.currentTimeMillis()
        )
        ExportOutcome(
            recentItem = recent,
            shareUri = shareUri,
            savedToMediaStore = savedToGallery,
            fallbackFile = shareFile
        )
    }

    private fun applyGeometry(
        source: Bitmap,
        quarterTurns: Int,
        straightenAngle: Float,
        flipH: Boolean,
        flipV: Boolean,
        cropRect: NormalizedCropRect
    ): Bitmap {
        val turns = ((quarterTurns % 4) + 4) % 4
        val needsTransform = turns != 0 || abs(straightenAngle) > 0.05f || flipH || flipV

        val transformed = if (!needsTransform) {
            source
        } else {
            val matrix = Matrix().apply {
                postScale(if (flipH) -1f else 1f, if (flipV) -1f else 1f)
                postRotate(turns * 90f + straightenAngle)
            }
            val rotated = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
            if (abs(straightenAngle) > 0.05f) {
                val rad = Math.toRadians(abs(straightenAngle).toDouble())
                val factor = (1.0 / (kotlin.math.cos(rad) + kotlin.math.sin(rad) * 0.65)).toFloat()
                    .coerceIn(0.65f, 1f)
                val cropW = max(1, (rotated.width * factor).roundToInt())
                val cropH = max(1, (rotated.height * factor).roundToInt())
                val x = ((rotated.width - cropW) / 2).coerceAtLeast(0)
                val y = ((rotated.height - cropH) / 2).coerceAtLeast(0)
                val inscribed = Bitmap.createBitmap(rotated, x, y, cropW, cropH)
                if (inscribed !== rotated) rotated.recycle()
                inscribed
            } else {
                rotated
            }
        }

        if (cropRect.isDefault) return transformed

        val clamped = cropRect.clamped()
        val x = (clamped.left * transformed.width).roundToInt().coerceIn(0, max(0, transformed.width - 2))
        val y = (clamped.top * transformed.height).roundToInt().coerceIn(0, max(0, transformed.height - 2))
        val w = ((clamped.right - clamped.left) * transformed.width).roundToInt()
            .coerceIn(2, transformed.width - x)
        val h = ((clamped.bottom - clamped.top) * transformed.height).roundToInt()
            .coerceIn(2, transformed.height - y)

        val cropped = Bitmap.createBitmap(transformed, x, y, w, h)
        if (transformed !== source && cropped !== transformed) {
            transformed.recycle()
        }
        return cropped
    }

    private fun applyColorPipeline(source: Bitmap, state: PhotoEditState): Bitmap {
        val combined = ColorMatrix()

        if (state.filter != FilterPreset.ORIGINAL && state.filterIntensity > 0.1f) {
            val filterMatrix = buildFilterColorMatrix(
                state.filter,
                (state.filterIntensity / 100f).coerceIn(0f, 1f)
            )
            combined.postConcat(filterMatrix)
        }

        val exposure = state.getAdjustment(AdjustmentType.EXPOSURE) / 100f
        if (abs(exposure) > 0.005f) {
            val scale = 2.0f.pow(exposure * 1.35f)
            combined.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        scale, 0f, 0f, 0f, 0f,
                        0f, scale, 0f, 0f, 0f,
                        0f, 0f, scale, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        val contrast = state.getAdjustment(AdjustmentType.CONTRAST) / 100f
        if (abs(contrast) > 0.005f) {
            val c = if (contrast >= 0f) 1f + contrast * 0.85f else 1f + contrast * 0.55f
            val translate = (-0.5f * c + 0.5f) * 255f
            combined.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        c, 0f, 0f, 0f, translate,
                        0f, c, 0f, 0f, translate,
                        0f, 0f, c, 0f, translate,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        val saturation = state.getAdjustment(AdjustmentType.SATURATION) / 100f
        if (abs(saturation) > 0.005f) {
            val satMatrix = ColorMatrix().apply { setSaturation((1f + saturation).coerceIn(0f, 2.2f)) }
            combined.postConcat(satMatrix)
        }

        val warmth = state.getAdjustment(AdjustmentType.WARMTH) / 100f
        val tint = state.getAdjustment(AdjustmentType.TINT) / 100f
        if (abs(warmth) > 0.005f || abs(tint) > 0.005f) {
            val rShift = warmth * 28f + tint * 10f
            val gShift = warmth * 6f - tint * 22f
            val bShift = -warmth * 28f + tint * 10f
            combined.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        1f, 0f, 0f, 0f, rShift,
                        0f, 1f, 0f, 0f, gShift,
                        0f, 0f, 1f, 0f, bShift,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        val fade = state.getAdjustment(AdjustmentType.FADE) / 100f
        if (fade > 0.005f) {
            val lift = fade * 38f
            val compress = 1f - fade * 0.16f
            combined.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        compress, 0f, 0f, 0f, lift,
                        0f, compress, 0f, 0f, lift,
                        0f, 0f, compress, 0f, lift,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        val sepia = (state.getAdjustment(AdjustmentType.SEPIA) / 100f).coerceIn(0f, 1f)
        if (sepia > 0.005f) {
            val sepiaMatrix = blendColorMatrices(
                ColorMatrix(),
                ColorMatrix(
                    floatArrayOf(
                        0.393f, 0.769f, 0.189f, 0f, 0f,
                        0.349f, 0.686f, 0.168f, 0f, 0f,
                        0.272f, 0.534f, 0.131f, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f
                    )
                ),
                sepia
            )
            combined.postConcat(sepiaMatrix)
        }

        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(combined)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return out
    }

    private fun applyPixelAdjustments(source: Bitmap, state: PhotoEditState): Bitmap {
        val highlights = state.getAdjustment(AdjustmentType.HIGHLIGHTS) / 100f
        val shadows = state.getAdjustment(AdjustmentType.SHADOWS) / 100f
        val vibrance = state.getAdjustment(AdjustmentType.VIBRANCE) / 100f
        val sharpness = (state.getAdjustment(AdjustmentType.SHARPNESS) / 100f).coerceIn(0f, 1f)
        val grain = (state.getAdjustment(AdjustmentType.GRAIN) / 100f).coerceIn(0f, 1f)

        val needsTonePass = abs(highlights) > 0.01f || abs(shadows) > 0.01f || abs(vibrance) > 0.01f
        if (!needsTonePass && sharpness <= 0.01f && grain <= 0.01f) return source

        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        if (needsTonePass) {
            for (i in pixels.indices) {
                val c = pixels[i]
                val a = (c ushr 24) and 0xFF
                var r = ((c ushr 16) and 0xFF) / 255f
                var g = ((c ushr 8) and 0xFF) / 255f
                var b = (c and 0xFF) / 255f

                val lum = 0.299f * r + 0.587f * g + 0.114f * b

                if (abs(shadows) > 0.01f) {
                    val shadowMask = (1f - lum) * (1f - lum)
                    val delta = shadows * 0.42f * shadowMask
                    r = (r + delta).coerceIn(0f, 1f)
                    g = (g + delta).coerceIn(0f, 1f)
                    b = (b + delta).coerceIn(0f, 1f)
                }

                if (abs(highlights) > 0.01f) {
                    val highlightMask = lum * lum
                    val delta = highlights * 0.42f * highlightMask
                    r = (r + delta).coerceIn(0f, 1f)
                    g = (g + delta).coerceIn(0f, 1f)
                    b = (b + delta).coerceIn(0f, 1f)
                }

                if (abs(vibrance) > 0.01f) {
                    val maxC = max(r, max(g, b))
                    val minC = min(r, min(g, b))
                    val sat = maxC - minC
                    val avg = (r + g + b) / 3f
                    val boost = vibrance * (1f - sat) * 0.9f
                    r = (r + (r - avg) * boost).coerceIn(0f, 1f)
                    g = (g + (g - avg) * boost).coerceIn(0f, 1f)
                    b = (b + (b - avg) * boost).coerceIn(0f, 1f)
                }

                val ri = (r * 255f).roundToInt().coerceIn(0, 255)
                val gi = (g * 255f).roundToInt().coerceIn(0, 255)
                val bi = (b * 255f).roundToInt().coerceIn(0, 255)
                pixels[i] = (a shl 24) or (ri shl 16) or (gi shl 8) or bi
            }
        }

        val finalPixels = if (sharpness > 0.01f && w > 2 && h > 2) {
            val sharpOut = pixels.copyOf()
            val amount = sharpness * 1.15f
            for (y in 1 until h - 1) {
                val rowOffset = y * w
                for (x in 1 until w - 1) {
                    val idx = rowOffset + x
                    val c = pixels[idx]
                    val top = pixels[idx - w]
                    val bot = pixels[idx + w]
                    val left = pixels[idx - 1]
                    val right = pixels[idx + 1]

                    val a = (c ushr 24) and 0xFF
                    val cr = (c ushr 16) and 0xFF
                    val cg = (c ushr 8) and 0xFF
                    val cb = c and 0xFF

                    val avgR = (((top ushr 16) and 0xFF) + ((bot ushr 16) and 0xFF) +
                        ((left ushr 16) and 0xFF) + ((right ushr 16) and 0xFF)) / 4
                    val avgG = (((top ushr 8) and 0xFF) + ((bot ushr 8) and 0xFF) +
                        ((left ushr 8) and 0xFF) + ((right ushr 8) and 0xFF)) / 4
                    val avgB = ((top and 0xFF) + (bot and 0xFF) +
                        (left and 0xFF) + (right and 0xFF)) / 4

                    val nr = (cr + (cr - avgR) * amount).roundToInt().coerceIn(0, 255)
                    val ng = (cg + (cg - avgG) * amount).roundToInt().coerceIn(0, 255)
                    val nb = (cb + (cb - avgB) * amount).roundToInt().coerceIn(0, 255)
                    sharpOut[idx] = (a shl 24) or (nr shl 16) or (ng shl 8) or nb
                }
            }
            sharpOut
        } else {
            pixels
        }

        if (grain > 0.01f) {
            val maxNoise = (grain * 34f).roundToInt().coerceAtLeast(1)
            val span = maxNoise * 2 + 1
            for (i in finalPixels.indices) {
                val c = finalPixels[i]
                val a = (c ushr 24) and 0xFF
                var hash = (i * 0x27d4eb2d) xor (i ushr 15)
                hash = (hash * 0x165667b1)
                val delta = ((hash and 0x7FFFFFFF) % span) - maxNoise
                val r = (((c ushr 16) and 0xFF) + delta).coerceIn(0, 255)
                val g = (((c ushr 8) and 0xFF) + delta).coerceIn(0, 255)
                val b = ((c and 0xFF) + delta).coerceIn(0, 255)
                finalPixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }

        return Bitmap.createBitmap(finalPixels, w, h, Bitmap.Config.ARGB_8888)
    }

    fun computeAutoEnhanceAdjustments(bitmap: Bitmap): Map<AdjustmentType, Float> {
        val sampleW = min(160, bitmap.width).coerceAtLeast(1)
        val sampleH = min(160, bitmap.height).coerceAtLeast(1)
        val sampled = Bitmap.createScaledBitmap(bitmap, sampleW, sampleH, true)
        val pixels = IntArray(sampleW * sampleH)
        sampled.getPixels(pixels, 0, sampleW, 0, 0, sampleW, sampleH)
        if (sampled !== bitmap) sampled.recycle()

        var lumSum = 0.0
        var satSum = 0.0
        var darkCount = 0
        var brightCount = 0
        var rSum = 0.0
        var bSum = 0.0

        for (c in pixels) {
            val r = ((c ushr 16) and 0xFF) / 255f
            val g = ((c ushr 8) and 0xFF) / 255f
            val b = (c and 0xFF) / 255f
            val lum = 0.299f * r + 0.587f * g + 0.114f * b
            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            lumSum += lum
            satSum += (maxC - minC)
            rSum += r
            bSum += b
            if (lum < 0.22f) darkCount++
            if (lum > 0.82f) brightCount++
        }

        val count = pixels.size.coerceAtLeast(1)
        val avgLum = (lumSum / count).toFloat()
        val avgSat = (satSum / count).toFloat()
        val darkRatio = darkCount.toFloat() / count
        val brightRatio = brightCount.toFloat() / count
        val warmthBias = ((bSum - rSum) / count).toFloat()

        val exposure = ((0.50f - avgLum) * 58f).coerceIn(-22f, 26f)
        val shadows = (darkRatio * 68f).coerceIn(0f, 34f)
        val highlights = (-brightRatio * 64f).coerceIn(-32f, 0f)
        val contrast = if (darkRatio < 0.12f && brightRatio < 0.12f) 18f else 10f
        val vibrance = ((0.28f - avgSat) * 85f).coerceIn(6f, 28f)
        val warmth = (warmthBias * 38f).coerceIn(-12f, 14f)

        return mapOf(
            AdjustmentType.EXPOSURE to exposure,
            AdjustmentType.CONTRAST to contrast,
            AdjustmentType.HIGHLIGHTS to highlights,
            AdjustmentType.SHADOWS to shadows,
            AdjustmentType.VIBRANCE to vibrance,
            AdjustmentType.WARMTH to warmth,
            AdjustmentType.SHARPNESS to 14f
        )
    }

    fun computeLuminanceHistogram(bitmap: Bitmap, bins: Int = 32): List<Float> {
        val safeBins = bins.coerceIn(8, 64)
        val sampleW = min(96, bitmap.width).coerceAtLeast(1)
        val sampleH = min(96, bitmap.height).coerceAtLeast(1)
        val sampled = Bitmap.createScaledBitmap(bitmap, sampleW, sampleH, false)
        val pixels = IntArray(sampleW * sampleH)
        sampled.getPixels(pixels, 0, sampleW, 0, 0, sampleW, sampleH)
        if (sampled !== bitmap) sampled.recycle()

        val counts = IntArray(safeBins)
        for (c in pixels) {
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
            val idx = (lum * (safeBins - 1)).roundToInt().coerceIn(0, safeBins - 1)
            counts[idx]++
        }
        val peak = (counts.maxOrNull() ?: 1).coerceAtLeast(1).toFloat()
        return counts.map { (it / peak).coerceIn(0.04f, 1f) }
    }

    private fun applyVignette(source: Bitmap, vignettePercent: Float): Bitmap {
        val amount = (vignettePercent / 100f).coerceIn(0f, 1f)
        if (amount <= 0.01f) return source

        val out = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        val cx = out.width / 2f
        val cy = out.height / 2f
        val radius = max(cx, cy) * 1.18f
        val edgeAlpha = (amount * 215f).roundToInt().coerceIn(0, 225)
        val midAlpha = (amount * 75f).roundToInt().coerceIn(0, 90)

        val gradient = RadialGradient(
            cx,
            cy,
            radius,
            intArrayOf(Color.TRANSPARENT, Color.argb(midAlpha, 8, 10, 14), Color.argb(edgeAlpha, 5, 7, 10)),
            floatArrayOf(0.45f, 0.78f, 1.0f),
            Shader.TileMode.CLAMP
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = gradient
        }
        canvas.drawRect(0f, 0f, out.width.toFloat(), out.height.toFloat(), paint)
        return out
    }

    private fun applyFrame(source: Bitmap, frameStyle: FrameStyle, thicknessDp: Float): Bitmap {
        if (frameStyle == FrameStyle.NONE) return source

        val minDim = min(source.width, source.height).toFloat()
        val borderPx = max(6, ((thicknessDp / 100f) * minDim * 0.16f).roundToInt())
        val bottomExtra = if (frameStyle == FrameStyle.POLAROID) (borderPx * 2.4f).roundToInt() else borderPx

        val frameColor = when (frameStyle) {
            FrameStyle.GALLERY_WHITE -> 0xFFFAF9F6.toInt()
            FrameStyle.DARKROOM_BLACK -> 0xFF101216.toInt()
            FrameStyle.WARM_CREAM -> 0xFFF2E9DA.toInt()
            FrameStyle.ROSE_TINT -> 0xFFF3DCE1.toInt()
            FrameStyle.POLAROID -> 0xFFF8F6F1.toInt()
            FrameStyle.NONE -> Color.TRANSPARENT
        }

        val outW = source.width + borderPx * 2
        val outH = source.height + borderPx + bottomExtra
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(frameColor)
        canvas.drawBitmap(source, borderPx.toFloat(), borderPx.toFloat(), null)

        if (frameStyle == FrameStyle.DARKROOM_BLACK) {
            val hairline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF2D3342.toInt()
                style = Paint.Style.STROKE
                strokeWidth = max(1f, minDim * 0.0025f)
            }
            canvas.drawRect(
                borderPx.toFloat(),
                borderPx.toFloat(),
                (borderPx + source.width).toFloat(),
                (borderPx + source.height).toFloat(),
                hairline
            )
        }
        return out
    }

    private fun applyLayerOverlays(
        context: Context,
        source: Bitmap,
        layers: List<LayerItem>
    ): Bitmap {
        val out = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        val minDim = min(out.width, out.height).toFloat()

        layers.forEach { item ->
            if (item.text.isBlank()) return@forEach

            val typeface = when (item.fontStyle) {
                TextFontStyle.SERIF -> runCatching {
                    ResourcesCompat.getFont(context, R.font.playfair_display)
                }.getOrNull() ?: Typeface.SERIF
                TextFontStyle.SANS -> runCatching {
                    ResourcesCompat.getFont(context, R.font.plus_jakarta_sans)
                }.getOrNull() ?: Typeface.SANS_SERIF
                TextFontStyle.MONO -> runCatching {
                    ResourcesCompat.getFont(context, R.font.jetbrains_mono)
                }.getOrNull() ?: Typeface.MONOSPACE
            }

            val baseColor = colorAt(item.colorIndex)
            val alphaInt = (item.opacity.coerceIn(0.15f, 1f) * 255f).roundToInt()
            val textSizePx = max(18f, minDim * 0.056f * item.fontScale.coerceIn(0.5f, 2.2f))

            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = Typeface.create(typeface, Typeface.BOLD)
                this.textSize = textSizePx
                this.color = Color.argb(
                    alphaInt,
                    Color.red(baseColor),
                    Color.green(baseColor),
                    Color.blue(baseColor)
                )
                if (!item.hasBackdrop && item.kind == LayerKind.TEXT) {
                    setShadowLayer(textSizePx * 0.12f, 0f, textSizePx * 0.05f, Color.argb(150, 0, 0, 0))
                }
            }

            val maxTextWidth = (out.width * 0.84f).roundToInt().coerceAtLeast(60)
            val layout = StaticLayout.Builder
                .obtain(item.text, 0, item.text.length, textPaint, maxTextWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setIncludePad(false)
                .build()

            var actualMaxLineWidth = 0f
            for (line in 0 until layout.lineCount) {
                actualMaxLineWidth = max(actualMaxLineWidth, layout.getLineWidth(line))
            }

            val cx = item.xNorm.coerceIn(0.08f, 0.92f) * out.width
            val cy = item.yNorm.coerceIn(0.08f, 0.92f) * out.height
            val drawLeft = cx - maxTextWidth / 2f
            val drawTop = cy - layout.height / 2f

            canvas.save()
            if (abs(item.rotationDeg) > 0.25f) {
                canvas.rotate(item.rotationDeg, cx, cy)
            }

            if (item.hasBackdrop || item.kind == LayerKind.BADGE_STICKER) {
                val padX = textSizePx * (if (item.kind == LayerKind.BADGE_STICKER) 0.72f else 0.55f)
                val padY = textSizePx * (if (item.kind == LayerKind.BADGE_STICKER) 0.34f else 0.30f)
                val pillColor = if (item.kind == LayerKind.BADGE_STICKER) {
                    val bg = colorAt(item.bgColorIndex)
                    Color.argb(alphaInt, Color.red(bg), Color.green(bg), Color.blue(bg))
                } else {
                    val isLightText = Color.luminance(baseColor) > 0.5f
                    if (isLightText) {
                        Color.argb((alphaInt * 0.74f).roundToInt(), 14, 17, 23)
                    } else {
                        Color.argb((alphaInt * 0.86f).roundToInt(), 248, 246, 241)
                    }
                }
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pillColor }
                val rect = RectF(
                    cx - actualMaxLineWidth / 2f - padX,
                    drawTop - padY,
                    cx + actualMaxLineWidth / 2f + padX,
                    drawTop + layout.height + padY
                )
                val corner = if (item.kind == LayerKind.BADGE_STICKER) rect.height() / 2f else textSizePx * 0.38f
                canvas.drawRoundRect(rect, corner, corner, bgPaint)
            }

            canvas.translate(drawLeft, drawTop)
            layout.draw(canvas)
            canvas.restore()
        }
        return out
    }

    fun buildFilterColorMatrix(preset: FilterPreset, intensity: Float): ColorMatrix {
        val target = when (preset) {
            FilterPreset.ORIGINAL -> ColorMatrix()
            FilterPreset.CELIA_WARM -> ColorMatrix(
                floatArrayOf(
                    1.08f, 0.04f, 0f, 0f, 10f,
                    0.01f, 1.02f, 0f, 0f, 4f,
                    0f, 0.02f, 0.90f, 0f, -6f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            FilterPreset.NORDIC -> ColorMatrix(
                floatArrayOf(
                    0.90f, 0f, 0.05f, 0f, -4f,
                    0.02f, 0.98f, 0.06f, 0f, 4f,
                    0.05f, 0.08f, 1.12f, 0f, 12f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            FilterPreset.GOLDEN_HOUR -> ColorMatrix(
                floatArrayOf(
                    1.14f, 0.08f, 0f, 0f, 14f,
                    0.04f, 1.04f, 0f, 0f, 6f,
                    0f, 0f, 0.82f, 0f, -10f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            FilterPreset.NOIR -> ColorMatrix().apply {
                setSaturation(0f)
                postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.28f, 0f, 0f, 0f, -26f,
                            0f, 1.28f, 0f, 0f, -26f,
                            0f, 0f, 1.28f, 0f, -26f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            FilterPreset.SILVER -> ColorMatrix().apply {
                setSaturation(0f)
                postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.06f, 0f, 0f, 0f, 8f,
                            0f, 1.06f, 0f, 0f, 10f,
                            0f, 0f, 1.10f, 0f, 14f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            FilterPreset.PORTRA -> ColorMatrix(
                floatArrayOf(
                    1.05f, 0.04f, 0f, 0f, 8f,
                    0.02f, 1.01f, 0.02f, 0f, 5f,
                    0f, 0.03f, 0.96f, 0f, 4f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            FilterPreset.MATTE -> ColorMatrix(
                floatArrayOf(
                    0.88f, 0.03f, 0.02f, 0f, 22f,
                    0.02f, 0.88f, 0.03f, 0f, 22f,
                    0.02f, 0.02f, 0.90f, 0f, 24f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            FilterPreset.TEAL_AMBER -> ColorMatrix(
                floatArrayOf(
                    1.12f, 0f, -0.06f, 0f, 6f,
                    0.03f, 1.02f, 0.05f, 0f, 2f,
                    -0.08f, 0.14f, 1.08f, 0f, 8f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            FilterPreset.ROSE -> ColorMatrix(
                floatArrayOf(
                    1.08f, 0.04f, 0.06f, 0f, 10f,
                    0f, 0.96f, 0.04f, 0f, 2f,
                    0.06f, 0.02f, 1.04f, 0f, 8f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            FilterPreset.EDITORIAL -> ColorMatrix().apply {
                setSaturation(0.78f)
                postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.18f, 0f, 0f, 0f, -14f,
                            0f, 1.18f, 0f, 0f, -14f,
                            0f, 0f, 1.18f, 0f, -14f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            FilterPreset.MIDNIGHT -> ColorMatrix(
                floatArrayOf(
                    0.85f, 0f, 0.06f, 0f, -10f,
                    0f, 0.92f, 0.08f, 0f, -4f,
                    0.08f, 0.10f, 1.22f, 0f, 14f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            FilterPreset.EMERALD -> ColorMatrix(
                floatArrayOf(
                    0.88f, 0.04f, 0f, 0f, -6f,
                    0.02f, 1.12f, 0.04f, 0f, 8f,
                    0.02f, 0.08f, 0.98f, 0f, 2f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            FilterPreset.VELVET -> ColorMatrix(
                floatArrayOf(
                    1.10f, 0.02f, 0.06f, 0f, 6f,
                    0f, 0.92f, 0.04f, 0f, -4f,
                    0.08f, 0.02f, 1.08f, 0f, 10f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            FilterPreset.CHROME -> ColorMatrix().apply {
                setSaturation(0.32f)
                postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.22f, 0f, 0f, 0f, -18f,
                            0f, 1.22f, 0f, 0f, -18f,
                            0f, 0f, 1.24f, 0f, -16f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
        }
        return blendColorMatrices(ColorMatrix(), target, intensity.coerceIn(0f, 1f))
    }

    private fun blendColorMatrices(base: ColorMatrix, target: ColorMatrix, t: Float): ColorMatrix {
        val a = base.array
        val b = target.array
        val out = FloatArray(20)
        for (i in 0 until 20) {
            out[i] = a[i] + (b[i] - a[i]) * t
        }
        return ColorMatrix(out)
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        var halfW = width / 2
        var halfH = height / 2
        while ((halfW / inSampleSize) >= maxDim && (halfH / inSampleSize) >= maxDim) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val maxSide = max(bitmap.width, bitmap.height)
        if (maxSide <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / maxSide.toFloat()
        val targetW = max(1, (bitmap.width * ratio).roundToInt())
        val targetH = max(1, (bitmap.height * ratio).roundToInt())
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }
}
