package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.R
import com.example.model.AdjustmentType
import com.example.model.AiActionType
import com.example.util.LocaleHelper
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiPhotoRepository"
private const val IMAGE_EDIT_TIMEOUT_MS = 60_000L
private const val PRIMARY_TEXT_TIMEOUT_MS = 25_000L
private const val FALLBACK_TEXT_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class AiPhotoRepository(private val appContext: Context) {

    private fun ensureFirebaseReady() {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            val initialized = FirebaseApp.initializeApp(appContext)
            if (initialized == null && FirebaseApp.getApps(appContext).isEmpty()) {
                val msg = LocaleHelper.wrapContext(appContext)
                    .getString(R.string.ai_error_firebase_unconfigured)
                throw IllegalStateException(msg)
            }
        }
    }

    private val imageEditModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private val toneSchema = Schema.obj(
        properties = mapOf(
            "exposure" to Schema.integer(description = "Exposure offset from -45 to 45"),
            "contrast" to Schema.integer(description = "Contrast offset from -35 to 45"),
            "highlights" to Schema.integer(description = "Highlights recovery from -45 to 35"),
            "shadows" to Schema.integer(description = "Shadows lift from -30 to 50"),
            "saturation" to Schema.integer(description = "Saturation offset from -30 to 35"),
            "warmth" to Schema.integer(description = "Warmth offset from -35 to 35"),
            "sharpness" to Schema.integer(description = "Sharpness boost from 0 to 45")
        )
    )

    private fun createToneModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = toneSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryToneModel: GenerativeModel by lazy {
        createToneModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackToneModel: GenerativeModel by lazy {
        createToneModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    suspend fun applyAiImageEdit(
        inputBitmap: Bitmap,
        action: AiActionType,
        customPrompt: String
    ): Bitmap {
        ensureFirebaseReady()
        val instruction = buildInstruction(action, customPrompt)
        val promptContent = content {
            image(inputBitmap)
            text(instruction)
        }

        val response = withTimeout(IMAGE_EDIT_TIMEOUT_MS) {
            imageEditModel.generateContent(promptContent)
        }

        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()

        return imagePart?.image
            ?: throw IllegalStateException("AI model returned no edited image.")
    }

    suspend fun suggestSmartTone(inputBitmap: Bitmap): Map<AdjustmentType, Float> {
        ensureFirebaseReady()
        val prompt = content {
            image(inputBitmap)
            text(
                "Analyze the exposure, dynamic range, and color balance of this photo. " +
                    "Return optimal non-destructive slider adjustments as integers within the schema ranges " +
                    "to make it look balanced, vivid, and editorial."
            )
        }

        val jsonText = runWithTextFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Model returned empty tone suggestion.")
        }

        val obj = JSONObject(jsonText)
        return mapOf(
            AdjustmentType.EXPOSURE to obj.optDouble("exposure", 0.0).toFloat().coerceIn(-45f, 45f),
            AdjustmentType.CONTRAST to obj.optDouble("contrast", 0.0).toFloat().coerceIn(-35f, 45f),
            AdjustmentType.HIGHLIGHTS to obj.optDouble("highlights", 0.0).toFloat().coerceIn(-45f, 35f),
            AdjustmentType.SHADOWS to obj.optDouble("shadows", 0.0).toFloat().coerceIn(-30f, 50f),
            AdjustmentType.SATURATION to obj.optDouble("saturation", 0.0).toFloat().coerceIn(-30f, 35f),
            AdjustmentType.WARMTH to obj.optDouble("warmth", 0.0).toFloat().coerceIn(-35f, 35f),
            AdjustmentType.SHARPNESS to obj.optDouble("sharpness", 0.0).toFloat().coerceIn(0f, 45f)
        )
    }

    private suspend fun <T> runWithTextFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TEXT_TIMEOUT_MS) { block(primaryToneModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary tone model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary tone model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TEXT_TIMEOUT_MS) { block(fallbackToneModel) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun buildInstruction(action: AiActionType, customPrompt: String): String {
        val cleaned = customPrompt.trim()
        return when (action) {
            AiActionType.REMOVE_BACKGROUND ->
                "Isolate the main subject cleanly with crisp edges and replace the entire background with a pure clean studio white (#FFFFFF) backdrop."
            AiActionType.REMOVE_OBJECT -> {
                val target = cleaned.ifEmpty { "unwanted distracting objects in the background" }
                "Seamlessly remove '$target' from this photo and realistically inpaint the area to match the surrounding lighting, texture, and perspective while keeping the main subject untouched."
            }
            AiActionType.ENHANCE_QUALITY ->
                "Enhance image sharpness, clarity, and detail, reduce compression noise and blur, and balance natural lighting while preserving authentic colors and identity."
            AiActionType.PRODUCT_BACKDROP -> {
                val scene = cleaned.ifEmpty { "a minimalist warm marble podium with soft studio daylight shadows" }
                "Keep the main product or subject untouched and place it realistically onto $scene with matching studio reflections and soft natural contact shadows."
            }
        }
    }
}
