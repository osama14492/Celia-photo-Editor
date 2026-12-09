package com.example.data

import com.example.model.AdjustmentType
import com.example.model.CropAspectRatio
import com.example.model.FilterPreset
import com.example.model.FrameStyle
import com.example.model.LayerItem
import com.example.model.LayerKind
import com.example.model.NormalizedCropRect
import com.example.model.PhotoEditState
import com.example.model.TextFontStyle
import org.json.JSONArray
import org.json.JSONObject

object EditStateSerializer {

    fun toJson(state: PhotoEditState): String {
        val root = JSONObject()
        root.put("filter", state.filter.name)
        root.put("filterIntensity", state.filterIntensity.toDouble())
        root.put("quarterTurns", state.quarterTurns)
        root.put("straightenAngle", state.straightenAngle.toDouble())
        root.put("flipHorizontal", state.flipHorizontal)
        root.put("flipVertical", state.flipVertical)
        root.put("aspectRatio", state.aspectRatio.name)
        root.put("frameStyle", state.frameStyle.name)
        root.put("frameThickness", state.frameThickness.toDouble())
        if (state.aiBaseOverridePath != null) {
            root.put("aiBaseOverridePath", state.aiBaseOverridePath)
        }

        val adjObj = JSONObject()
        state.adjustments.forEach { (k, v) ->
            adjObj.put(k.name, v.toDouble())
        }
        root.put("adjustments", adjObj)

        val cropObj = JSONObject().apply {
            put("left", state.cropRect.left.toDouble())
            put("top", state.cropRect.top.toDouble())
            put("right", state.cropRect.right.toDouble())
            put("bottom", state.cropRect.bottom.toDouble())
        }
        root.put("cropRect", cropObj)

        val layersArray = JSONArray()
        state.layers.forEach { layer ->
            layersArray.put(
                JSONObject().apply {
                    put("id", layer.id)
                    put("kind", layer.kind.name)
                    put("text", layer.text)
                    put("xNorm", layer.xNorm.toDouble())
                    put("yNorm", layer.yNorm.toDouble())
                    put("fontScale", layer.fontScale.toDouble())
                    put("colorIndex", layer.colorIndex)
                    put("bgColorIndex", layer.bgColorIndex)
                    put("fontStyle", layer.fontStyle.name)
                    put("hasBackdrop", layer.hasBackdrop)
                    put("opacity", layer.opacity.toDouble())
                    put("rotationDeg", layer.rotationDeg.toDouble())
                    put("isVisible", layer.isVisible)
                    put("isLocked", layer.isLocked)
                }
            )
        }
        root.put("layers", layersArray)
        return root.toString()
    }

    fun fromJson(raw: String): PhotoEditState {
        return runCatching {
            val root = JSONObject(raw)
            val filter = FilterPreset.entries.firstOrNull {
                it.name == root.optString("filter")
            } ?: FilterPreset.ORIGINAL
            val filterIntensity = root.optDouble("filterIntensity", 100.0).toFloat()
            val quarterTurns = root.optInt("quarterTurns", 0)
            val straightenAngle = root.optDouble("straightenAngle", 0.0).toFloat()
            val flipH = root.optBoolean("flipHorizontal", false)
            val flipV = root.optBoolean("flipVertical", false)
            val aspectRatio = CropAspectRatio.entries.firstOrNull {
                it.name == root.optString("aspectRatio")
            } ?: CropAspectRatio.FREE
            val frameStyle = FrameStyle.entries.firstOrNull {
                it.name == root.optString("frameStyle")
            } ?: FrameStyle.NONE
            val frameThickness = root.optDouble("frameThickness", 28.0).toFloat()
            val aiOverride = root.optString("aiBaseOverridePath", "").takeIf { it.isNotBlank() }

            val adjMap = mutableMapOf<AdjustmentType, Float>()
            val adjObj = root.optJSONObject("adjustments")
            if (adjObj != null) {
                AdjustmentType.entries.forEach { type ->
                    if (adjObj.has(type.name)) {
                        adjMap[type] = adjObj.optDouble(type.name, type.defaultValue.toDouble()).toFloat()
                    }
                }
            }

            val cropObj = root.optJSONObject("cropRect")
            val cropRect = if (cropObj != null) {
                NormalizedCropRect(
                    left = cropObj.optDouble("left", 0.0).toFloat(),
                    top = cropObj.optDouble("top", 0.0).toFloat(),
                    right = cropObj.optDouble("right", 1.0).toFloat(),
                    bottom = cropObj.optDouble("bottom", 1.0).toFloat()
                ).clamped()
            } else {
                NormalizedCropRect()
            }

            val layersList = mutableListOf<LayerItem>()
            val layersArr = root.optJSONArray("layers")
            if (layersArr != null) {
                for (i in 0 until layersArr.length()) {
                    val obj = layersArr.optJSONObject(i) ?: continue
                    val kind = LayerKind.entries.firstOrNull {
                        it.name == obj.optString("kind")
                    } ?: LayerKind.TEXT
                    val fontStyle = TextFontStyle.entries.firstOrNull {
                        it.name == obj.optString("fontStyle")
                    } ?: TextFontStyle.SERIF
                    layersList.add(
                        LayerItem(
                            id = obj.optString("id"),
                            kind = kind,
                            text = obj.optString("text"),
                            xNorm = obj.optDouble("xNorm", 0.5).toFloat(),
                            yNorm = obj.optDouble("yNorm", 0.5).toFloat(),
                            fontScale = obj.optDouble("fontScale", 1.0).toFloat(),
                            colorIndex = obj.optInt("colorIndex", 0),
                            bgColorIndex = obj.optInt("bgColorIndex", 2),
                            fontStyle = fontStyle,
                            hasBackdrop = obj.optBoolean("hasBackdrop", true),
                            opacity = obj.optDouble("opacity", 1.0).toFloat(),
                            rotationDeg = obj.optDouble("rotationDeg", 0.0).toFloat(),
                            isVisible = obj.optBoolean("isVisible", true),
                            isLocked = obj.optBoolean("isLocked", false)
                        )
                    )
                }
            }

            PhotoEditState(
                filter = filter,
                filterIntensity = filterIntensity,
                adjustments = adjMap,
                quarterTurns = quarterTurns,
                straightenAngle = straightenAngle,
                flipHorizontal = flipH,
                flipVertical = flipV,
                aspectRatio = aspectRatio,
                cropRect = cropRect,
                layers = layersList,
                frameStyle = frameStyle,
                frameThickness = frameThickness,
                aiBaseOverridePath = aiOverride
            )
        }.getOrDefault(PhotoEditState())
    }
}
