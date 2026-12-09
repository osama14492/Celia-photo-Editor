package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CropAspectRatio
import com.example.model.EditorToolTab
import com.example.model.LayerItem
import com.example.model.NormalizedCropRect
import kotlin.math.min

private enum class CropHandle {
    TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, MOVE
}

@Composable
fun EditorCanvas(
    displayedBitmap: Bitmap?,
    originalBitmap: Bitmap?,
    hasEdits: Boolean,
    isLoading: Boolean,
    isAiBusy: Boolean,
    activeTab: EditorToolTab,
    isComparingOriginal: Boolean,
    isSplitCompareMode: Boolean,
    showRuleOfThirdsGrid: Boolean,
    cropRect: NormalizedCropRect,
    aspectRatio: CropAspectRatio,
    selectedLayer: LayerItem?,
    onToggleSplitCompare: () -> Unit,
    onCropRectChange: (NormalizedCropRect) -> Unit,
    onCropGestureEnd: () -> Unit,
    onMoveLayerLive: (String, Float, Float) -> Unit,
    onLayerDragEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var splitFraction by remember { mutableFloatStateOf(0.5f) }

    val activeCropRect by rememberUpdatedState(cropRect)
    val activeAspectRatio by rememberUpdatedState(aspectRatio)
    val activeLayer by rememberUpdatedState(selectedLayer)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("editor_canvas"),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("editor_loading_indicator")
            )
            return@BoxWithConstraints
        }
        if (displayedBitmap == null) {
            Text(
                text = stringResource(R.string.error_load_image),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(24.dp)
            )
            return@BoxWithConstraints
        }

        val density = LocalDensity.current
        val containerW = with(density) { maxWidth.toPx() }
        val containerH = with(density) { maxHeight.toPx() }

        val bmpW = displayedBitmap.width.toFloat().coerceAtLeast(1f)
        val bmpH = displayedBitmap.height.toFloat().coerceAtLeast(1f)
        val paddingPx = with(density) { 12.dp.toPx() }
        val availW = (containerW - paddingPx * 2).coerceAtLeast(1f)
        val availH = (containerH - paddingPx * 2).coerceAtLeast(1f)
        val fitScale = min(availW / bmpW, availH / bmpH)
        val imageDrawW = bmpW * fitScale
        val imageDrawH = bmpH * fitScale
        val imageLeft = (containerW - imageDrawW) / 2f
        val imageTop = (containerH - imageDrawH) / 2f
        val imageBounds = Rect(
            offset = Offset(imageLeft, imageTop),
            size = Size(imageDrawW, imageDrawH)
        )

        val splitEnabled = isSplitCompareMode &&
            hasEdits &&
            originalBitmap != null &&
            activeTab != EditorToolTab.CROP &&
            !isComparingOriginal

        val imageModifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .graphicsLayer {
                if (activeTab != EditorToolTab.CROP && !splitEnabled) {
                    scaleX = zoomScale
                    scaleY = zoomScale
                    translationX = panOffset.x
                    translationY = panOffset.y
                }
            }
            .let { baseMod ->
                when {
                    activeTab == EditorToolTab.CROP || splitEnabled -> baseMod
                    activeTab == EditorToolTab.LAYERS || activeTab == EditorToolTab.DESIGN -> {
                        if (selectedLayer != null && !selectedLayer.isLocked) {
                            baseMod.pointerInput(selectedLayer.id) {
                                detectDragGestures(
                                    onDragEnd = { onLayerDragEnd() },
                                    onDragCancel = { onLayerDragEnd() },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val current = activeLayer ?: return@detectDragGestures
                                        if (current.isLocked) return@detectDragGestures
                                        val dx = dragAmount.x / (imageDrawW * zoomScale).coerceAtLeast(1f)
                                        val dy = dragAmount.y / (imageDrawH * zoomScale).coerceAtLeast(1f)
                                        onMoveLayerLive(
                                            current.id,
                                            current.xNorm + dx,
                                            current.yNorm + dy
                                        )
                                    }
                                )
                            }
                        } else {
                            baseMod
                        }
                    }
                    else -> {
                        baseMod
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        zoomScale = 1f
                                        panOffset = Offset.Zero
                                    }
                                )
                            }
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val newScale = (zoomScale * zoom).coerceIn(1f, 4f)
                                    zoomScale = newScale
                                    if (newScale > 1.02f) {
                                        val maxPanX = (imageDrawW * (newScale - 1f)) / 2f
                                        val maxPanY = (imageDrawH * (newScale - 1f)) / 2f
                                        panOffset = Offset(
                                            x = (panOffset.x + pan.x).coerceIn(-maxPanX, maxPanX),
                                            y = (panOffset.y + pan.y).coerceIn(-maxPanY, maxPanY)
                                        )
                                    } else {
                                        panOffset = Offset.Zero
                                    }
                                }
                            }
                    }
                }
            }

        if (splitEnabled && originalBitmap != null) {
            val leftClip = remember(splitFraction) {
                GenericShape { size, _ ->
                    val cut = size.width * splitFraction.coerceIn(0.08f, 0.92f)
                    moveTo(0f, 0f)
                    lineTo(cut, 0f)
                    lineTo(cut, size.height)
                    lineTo(0f, size.height)
                    close()
                }
            }
            val rightClip = remember(splitFraction) {
                GenericShape { size, _ ->
                    val cut = size.width * splitFraction.coerceIn(0.08f, 0.92f)
                    moveTo(cut, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width, size.height)
                    lineTo(cut, size.height)
                    close()
                }
            }
            Image(
                bitmap = originalBitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.badge_original),
                contentScale = ContentScale.Fit,
                modifier = imageModifier.clip(leftClip)
            )
            Image(
                bitmap = displayedBitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.badge_edited),
                contentScale = ContentScale.Fit,
                modifier = imageModifier.clip(rightClip)
            )

            val accent = MaterialTheme.colorScheme.primary
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(imageBounds) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val normX = (change.position.x - imageBounds.left) /
                                imageBounds.width.coerceAtLeast(1f)
                            splitFraction = normX.coerceIn(0.08f, 0.92f)
                        }
                    }
            ) {
                val x = imageBounds.left + imageBounds.width * splitFraction.coerceIn(0.08f, 0.92f)
                drawLine(
                    color = accent,
                    start = Offset(x, imageBounds.top),
                    end = Offset(x, imageBounds.bottom),
                    strokeWidth = 2.5.dp.toPx()
                )
                drawCircle(
                    color = accent,
                    radius = 12.dp.toPx(),
                    center = Offset(x, imageBounds.center.y)
                )
                drawCircle(
                    color = Color.White,
                    radius = 6.dp.toPx(),
                    center = Offset(x, imageBounds.center.y)
                )
            }
        } else {
            Image(
                bitmap = displayedBitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.app_name),
                contentScale = ContentScale.Fit,
                modifier = imageModifier
            )
        }

        // Subtle Rule-of-Thirds Grid overlay
        if (showRuleOfThirdsGrid && activeTab != EditorToolTab.CROP && !isComparingOriginal && !splitEnabled) {
            val gridColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.22f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val rect = imageBounds
                for (i in 1..2) {
                    val x = rect.left + rect.width * (i / 3f)
                    drawLine(gridColor, Offset(x, rect.top), Offset(x, rect.bottom), strokeWidth = 1.dp.toPx())
                    val y = rect.top + rect.height * (i / 3f)
                    drawLine(gridColor, Offset(rect.left, y), Offset(rect.right, y), strokeWidth = 1.dp.toPx())
                }
            }
        }

        // Interactive Crop Frame Overlay
        if (activeTab == EditorToolTab.CROP) {
            var activeHandle by remember { mutableStateOf<CropHandle?>(null) }
            val scrimColor = Color.Black.copy(alpha = 0.62f)
            val borderColor = Color.White
            val accentColor = MaterialTheme.colorScheme.primary

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(imageBounds) {
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                val r = activeCropRect
                                val leftPx = imageBounds.left + r.left * imageBounds.width
                                val topPx = imageBounds.top + r.top * imageBounds.height
                                val rightPx = imageBounds.left + r.right * imageBounds.width
                                val bottomPx = imageBounds.top + r.bottom * imageBounds.height
                                val hitRadius = 44.dp.toPx()

                                activeHandle = when {
                                    (startOffset - Offset(leftPx, topPx)).getDistance() <= hitRadius -> CropHandle.TOP_LEFT
                                    (startOffset - Offset(rightPx, topPx)).getDistance() <= hitRadius -> CropHandle.TOP_RIGHT
                                    (startOffset - Offset(leftPx, bottomPx)).getDistance() <= hitRadius -> CropHandle.BOTTOM_LEFT
                                    (startOffset - Offset(rightPx, bottomPx)).getDistance() <= hitRadius -> CropHandle.BOTTOM_RIGHT
                                    startOffset.x in leftPx..rightPx && startOffset.y in topPx..bottomPx -> CropHandle.MOVE
                                    else -> null
                                }
                            },
                            onDragEnd = {
                                activeHandle = null
                                onCropGestureEnd()
                            },
                            onDragCancel = {
                                activeHandle = null
                                onCropGestureEnd()
                            },
                            onDrag = { change, drag ->
                                val handle = activeHandle ?: return@detectDragGestures
                                change.consume()
                                val dx = drag.x / imageBounds.width.coerceAtLeast(1f)
                                val dy = drag.y / imageBounds.height.coerceAtLeast(1f)
                                val current = activeCropRect
                                val minSpan = 0.16f
                                val lockedRatio = activeAspectRatio.ratio

                                val updated = when (handle) {
                                    CropHandle.MOVE -> {
                                        val w = current.right - current.left
                                        val h = current.bottom - current.top
                                        val nl = (current.left + dx).coerceIn(0f, 1f - w)
                                        val nt = (current.top + dy).coerceIn(0f, 1f - h)
                                        NormalizedCropRect(nl, nt, nl + w, nt + h)
                                    }
                                    CropHandle.TOP_LEFT -> {
                                        val nl = (current.left + dx).coerceIn(0f, current.right - minSpan)
                                        var nt = (current.top + dy).coerceIn(0f, current.bottom - minSpan)
                                        if (lockedRatio != null) {
                                            val targetNormH = ((current.right - nl) * imageBounds.width) /
                                                (lockedRatio * imageBounds.height)
                                            nt = (current.bottom - targetNormH).coerceIn(0f, current.bottom - minSpan)
                                        }
                                        NormalizedCropRect(nl, nt, current.right, current.bottom)
                                    }
                                    CropHandle.TOP_RIGHT -> {
                                        val nr = (current.right + dx).coerceIn(current.left + minSpan, 1f)
                                        var nt = (current.top + dy).coerceIn(0f, current.bottom - minSpan)
                                        if (lockedRatio != null) {
                                            val targetNormH = ((nr - current.left) * imageBounds.width) /
                                                (lockedRatio * imageBounds.height)
                                            nt = (current.bottom - targetNormH).coerceIn(0f, current.bottom - minSpan)
                                        }
                                        NormalizedCropRect(current.left, nt, nr, current.bottom)
                                    }
                                    CropHandle.BOTTOM_LEFT -> {
                                        val nl = (current.left + dx).coerceIn(0f, current.right - minSpan)
                                        var nb = (current.bottom + dy).coerceIn(current.top + minSpan, 1f)
                                        if (lockedRatio != null) {
                                            val targetNormH = ((current.right - nl) * imageBounds.width) /
                                                (lockedRatio * imageBounds.height)
                                            nb = (current.top + targetNormH).coerceIn(current.top + minSpan, 1f)
                                        }
                                        NormalizedCropRect(nl, current.top, current.right, nb)
                                    }
                                    CropHandle.BOTTOM_RIGHT -> {
                                        val nr = (current.right + dx).coerceIn(current.left + minSpan, 1f)
                                        var nb = (current.bottom + dy).coerceIn(current.top + minSpan, 1f)
                                        if (lockedRatio != null) {
                                            val targetNormH = ((nr - current.left) * imageBounds.width) /
                                                (lockedRatio * imageBounds.height)
                                            nb = (current.top + targetNormH).coerceIn(current.top + minSpan, 1f)
                                        }
                                        NormalizedCropRect(current.left, current.top, nr, nb)
                                    }
                                }.clamped()

                                onCropRectChange(updated)
                            }
                        )
                    }
            ) {
                val leftPx = imageBounds.left + cropRect.left * imageBounds.width
                val topPx = imageBounds.top + cropRect.top * imageBounds.height
                val rightPx = imageBounds.left + cropRect.right * imageBounds.width
                val bottomPx = imageBounds.top + cropRect.bottom * imageBounds.height
                val cropW = rightPx - leftPx
                val cropH = bottomPx - topPx

                drawRect(scrimColor, Offset(imageBounds.left, imageBounds.top), Size(imageBounds.width, topPx - imageBounds.top))
                drawRect(scrimColor, Offset(imageBounds.left, bottomPx), Size(imageBounds.width, imageBounds.bottom - bottomPx))
                drawRect(scrimColor, Offset(imageBounds.left, topPx), Size(leftPx - imageBounds.left, cropH))
                drawRect(scrimColor, Offset(rightPx, topPx), Size(imageBounds.right - rightPx, cropH))

                for (i in 1..2) {
                    val x = leftPx + cropW * (i / 3f)
                    drawLine(borderColor.copy(alpha = 0.4f), Offset(x, topPx), Offset(x, bottomPx), 1.dp.toPx())
                    val y = topPx + cropH * (i / 3f)
                    drawLine(borderColor.copy(alpha = 0.4f), Offset(leftPx, y), Offset(rightPx, y), 1.dp.toPx())
                }

                drawRect(
                    color = borderColor,
                    topLeft = Offset(leftPx, topPx),
                    size = Size(cropW, cropH),
                    style = Stroke(width = 1.5.dp.toPx())
                )

                val handleLen = 18.dp.toPx()
                val handleStroke = 3.5.dp.toPx()
                drawLine(accentColor, Offset(leftPx, topPx), Offset(leftPx + handleLen, topPx), handleStroke)
                drawLine(accentColor, Offset(leftPx, topPx), Offset(leftPx, topPx + handleLen), handleStroke)
                drawLine(accentColor, Offset(rightPx, topPx), Offset(rightPx - handleLen, topPx), handleStroke)
                drawLine(accentColor, Offset(rightPx, topPx), Offset(rightPx, topPx + handleLen), handleStroke)
                drawLine(accentColor, Offset(leftPx, bottomPx), Offset(leftPx + handleLen, bottomPx), handleStroke)
                drawLine(accentColor, Offset(leftPx, bottomPx), Offset(leftPx, bottomPx - handleLen), handleStroke)
                drawLine(accentColor, Offset(rightPx, bottomPx), Offset(rightPx - handleLen, bottomPx), handleStroke)
                drawLine(accentColor, Offset(rightPx, bottomPx), Offset(rightPx, bottomPx - handleLen), handleStroke)
            }
        }

        // Before / After Comparison Badge or Split labels
        AnimatedVisibility(
            visible = isComparingOriginal || splitEnabled,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp)
        ) {
            if (splitEnabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                    ) {
                        Text(
                            text = stringResource(R.string.badge_original),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                    ) {
                        Text(
                            text = stringResource(R.string.badge_edited),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            } else {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    tonalElevation = 4.dp
                ) {
                    Text(
                        text = stringResource(R.string.badge_original),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Floating One-Tap 1x Zoom Reset Pill
        AnimatedVisibility(
            visible = zoomScale > 1.05f && !isLoading && activeTab != EditorToolTab.CROP && !isAiBusy,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
        ) {
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable {
                        zoomScale = 1f
                        panOffset = Offset.Zero
                    }
                    .testTag("reset_zoom_button"),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                tonalElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.action_reset_zoom),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_reset_zoom),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Floating Split Compare Toggle Pill when edits exist
        if (hasEdits && activeTab != EditorToolTab.CROP && !isAiBusy) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(onClick = onToggleSplitCompare)
                    .testTag("split_compare_toggle"),
                shape = CircleShape,
                color = if (isSplitCompareMode) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)
                },
                tonalElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Compare,
                        contentDescription = stringResource(R.string.cd_split_compare),
                        tint = if (isSplitCompareMode) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSplitCompareMode) {
                            stringResource(R.string.badge_edited)
                        } else {
                            stringResource(R.string.badge_original)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSplitCompareMode) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isAiBusy,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.56f))
                    .testTag("ai_canvas_scrim"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    tonalElevation = 6.dp
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = stringResource(R.string.ai_processing),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
