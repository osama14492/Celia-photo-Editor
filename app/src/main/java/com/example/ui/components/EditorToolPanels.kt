package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Gradient
import androidx.compose.material.icons.outlined.HdrStrong
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RotateLeft
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Tonality
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Vignette
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AdjustmentType
import com.example.model.CropAspectRatio
import com.example.model.FilterPreset
import com.example.model.FrameStyle
import com.example.model.PhotoEditState
import com.example.model.TextFontStyle
import com.example.model.TextOverlayItem
import com.example.ui.theme.FrameDarkroomBlack
import com.example.ui.theme.FrameGalleryWhite
import com.example.ui.theme.FrameRoseTint
import com.example.ui.theme.FrameWarmCream
import com.example.ui.theme.TextSwatchAmber
import com.example.ui.theme.TextSwatchCharcoal
import com.example.ui.theme.TextSwatchCream
import com.example.ui.theme.TextSwatchCrimson
import com.example.ui.theme.TextSwatchRose
import com.example.ui.theme.TextSwatchSage
import com.example.ui.theme.TextSwatchSky
import com.example.ui.theme.TextSwatchWhite
import kotlin.math.abs
import kotlin.math.roundToInt

private val textSwatches = listOf(
    TextSwatchWhite,
    TextSwatchCharcoal,
    TextSwatchAmber,
    TextSwatchRose,
    TextSwatchSage,
    TextSwatchSky,
    TextSwatchCream,
    TextSwatchCrimson
)

@Composable
fun FiltersToolPanel(
    editState: PhotoEditState,
    filterThumbnails: Map<FilterPreset, Bitmap>,
    onSelectFilter: (FilterPreset) -> Unit,
    onIntensityChange: (Float) -> Unit,
    onIntensityGestureEnd: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (editState.filter != FilterPreset.ORIGINAL) {
            LabeledSliderRow(
                label = stringResource(R.string.label_filter_intensity),
                value = editState.filterIntensity,
                valueRange = 0f..100f,
                displayText = "${editState.filterIntensity.roundToInt()}%",
                onValueChange = onIntensityChange,
                onValueChangeFinished = onIntensityGestureEnd,
                testTag = "filter_intensity_slider"
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(FilterPreset.entries, key = { it.name }) { preset ->
                val isSelected = editState.filter == preset
                val thumb = filterThumbnails[preset]
                Column(
                    modifier = Modifier
                        .width(72.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectFilter(preset) }
                        .testTag("filter_item_${preset.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                },
                                shape = RoundedCornerShape(12.dp)
                            )
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        if (thumb != null) {
                            Image(
                                bitmap = thumb.asImageBitmap(),
                                contentDescription = stringResource(preset.labelRes),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                        }
                    }
                    Text(
                        text = stringResource(preset.labelRes),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun AdjustToolPanel(
    editState: PhotoEditState,
    selectedAdjustment: AdjustmentType,
    onSelectAdjustment: (AdjustmentType) -> Unit,
    onValueChange: (AdjustmentType, Float) -> Unit,
    onGestureEnd: () -> Unit,
    onResetSingle: (AdjustmentType) -> Unit
) {
    val currentVal = editState.getAdjustment(selectedAdjustment)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LabeledSliderRow(
            label = stringResource(selectedAdjustment.labelRes),
            value = currentVal,
            valueRange = selectedAdjustment.min..selectedAdjustment.max,
            displayText = formatSignedInt(currentVal),
            showReset = abs(currentVal - selectedAdjustment.defaultValue) > 0.5f,
            onReset = { onResetSingle(selectedAdjustment) },
            onValueChange = { onValueChange(selectedAdjustment, it) },
            onValueChangeFinished = onGestureEnd,
            testTag = "adjust_slider_${selectedAdjustment.name.lowercase()}"
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(AdjustmentType.entries, key = { it.name }) { type ->
                val isSelected = type == selectedAdjustment
                val isModified = abs(editState.getAdjustment(type) - type.defaultValue) > 0.5f
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectAdjustment(type) }
                        .testTag("adjust_chip_${type.name.lowercase()}"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box {
                            Icon(
                                imageVector = adjustmentIcon(type),
                                contentDescription = stringResource(type.labelRes),
                                tint = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp)
                            )
                            if (isModified) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                        .align(Alignment.TopEnd)
                                )
                            }
                        }
                        Text(
                            text = stringResource(type.labelRes),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CropToolPanel(
    editState: PhotoEditState,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onFlipH: () -> Unit,
    onFlipV: () -> Unit,
    onStraightenChange: (Float) -> Unit,
    onStraightenEnd: () -> Unit,
    onSelectAspect: (CropAspectRatio) -> Unit,
    onResetCrop: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LabeledSliderRow(
            label = stringResource(R.string.crop_straighten),
            value = editState.straightenAngle,
            valueRange = -45f..45f,
            displayText = "${editState.straightenAngle.roundToInt()}°",
            showReset = abs(editState.straightenAngle) > 0.5f,
            onReset = onResetCrop,
            onValueChange = onStraightenChange,
            onValueChangeFinished = onStraightenEnd,
            testTag = "straighten_slider"
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TransformActionButton(
                    icon = Icons.Outlined.RotateLeft,
                    contentDescription = stringResource(R.string.crop_rotate_left),
                    onClick = onRotateLeft,
                    testTag = "rotate_left_button"
                )
                TransformActionButton(
                    icon = Icons.Outlined.RotateRight,
                    contentDescription = stringResource(R.string.crop_rotate_right),
                    onClick = onRotateRight,
                    testTag = "rotate_right_button"
                )
                TransformActionButton(
                    icon = Icons.Outlined.Flip,
                    contentDescription = stringResource(R.string.crop_flip_h),
                    isActive = editState.flipHorizontal,
                    onClick = onFlipH,
                    testTag = "flip_h_button"
                )
                TransformActionButton(
                    icon = Icons.Outlined.Tonality,
                    contentDescription = stringResource(R.string.crop_flip_v),
                    isActive = editState.flipVertical,
                    onClick = onFlipV,
                    testTag = "flip_v_button"
                )
            }

            TextButton(
                onClick = onResetCrop,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("reset_crop_button")
            ) {
                Text(text = stringResource(R.string.crop_reset))
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(CropAspectRatio.entries, key = { it.name }) { ratio ->
                val selected = editState.aspectRatio == ratio
                FilterChip(
                    selected = selected,
                    onClick = { onSelectAspect(ratio) },
                    label = {
                        Text(
                            text = stringResource(ratio.labelRes),
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.testTag("aspect_chip_${ratio.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
fun TextToolPanel(
    overlays: List<TextOverlayItem>,
    selectedText: TextOverlayItem?,
    onAddText: () -> Unit,
    onSelectText: (String) -> Unit,
    onUpdateSelectedText: ((TextOverlayItem) -> TextOverlayItem) -> Unit,
    onRemoveSelectedText: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onAddText,
                modifier = Modifier
                    .height(44.dp)
                    .testTag("add_text_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.text_add), style = MaterialTheme.typography.labelLarge)
            }

            if (selectedText != null) {
                IconButton(
                    onClick = onRemoveSelectedText,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("delete_text_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.text_delete),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        if (overlays.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(overlays, key = { it.id }) { item ->
                    FilterChip(
                        selected = item.id == selectedText?.id,
                        onClick = { onSelectText(item.id) },
                        label = {
                            Text(
                                text = item.text.ifBlank { "..." },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
        }

        if (selectedText != null) {
            OutlinedTextField(
                value = selectedText.text,
                onValueChange = { newText ->
                    onUpdateSelectedText { it.copy(text = newText) }
                },
                placeholder = { Text(stringResource(R.string.text_placeholder)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("text_overlay_input"),
                shape = RoundedCornerShape(12.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextFontStyle.entries.forEach { style ->
                        FilterChip(
                            selected = selectedText.fontStyle == style,
                            onClick = { onUpdateSelectedText { it.copy(fontStyle = style) } },
                            label = { Text(stringResource(style.labelRes)) },
                            modifier = Modifier.testTag("text_font_${style.name.lowercase()}")
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.text_backdrop),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Switch(
                        checked = selectedText.hasBackdrop,
                        onCheckedChange = { checked ->
                            onUpdateSelectedText { it.copy(hasBackdrop = checked) }
                        },
                        modifier = Modifier.testTag("text_backdrop_switch")
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(textSwatches.indices.toList()) { idx ->
                    val swatch = textSwatches[idx]
                    val isSelected = selectedText.colorIndex == idx
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                                shape = CircleShape
                            )
                            .clickable { onUpdateSelectedText { it.copy(colorIndex = idx) } }
                            .testTag("text_color_$idx")
                    )
                }
            }

            LabeledSliderRow(
                label = stringResource(R.string.text_size),
                value = selectedText.fontScale,
                valueRange = 0.6f..2.0f,
                displayText = "${(selectedText.fontScale * 100).roundToInt()}%",
                onValueChange = { scale ->
                    onUpdateSelectedText { it.copy(fontScale = scale) }
                },
                onValueChangeFinished = {},
                horizontalPadding = 0.dp,
                testTag = "text_size_slider"
            )
        }
    }
}

@Composable
fun FrameToolPanel(
    editState: PhotoEditState,
    onSelectFrame: (FrameStyle) -> Unit,
    onThicknessChange: (Float) -> Unit,
    onThicknessEnd: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (editState.frameStyle != FrameStyle.NONE) {
            LabeledSliderRow(
                label = stringResource(R.string.frame_thickness),
                value = editState.frameThickness,
                valueRange = 10f..75f,
                displayText = "${editState.frameThickness.roundToInt()}",
                onValueChange = onThicknessChange,
                onValueChangeFinished = onThicknessEnd,
                testTag = "frame_thickness_slider"
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(FrameStyle.entries, key = { it.name }) { style ->
                val selected = editState.frameStyle == style
                val previewColor = when (style) {
                    FrameStyle.NONE -> MaterialTheme.colorScheme.surfaceVariant
                    FrameStyle.GALLERY_WHITE -> FrameGalleryWhite
                    FrameStyle.DARKROOM_BLACK -> FrameDarkroomBlack
                    FrameStyle.WARM_CREAM -> FrameWarmCream
                    FrameStyle.ROSE_TINT -> FrameRoseTint
                    FrameStyle.POLAROID -> FrameGalleryWhite
                }
                Column(
                    modifier = Modifier
                        .width(76.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectFrame(style) }
                        .testTag("frame_style_${style.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(previewColor)
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                                shape = RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .padding(bottom = if (style == FrameStyle.POLAROID) 5.dp else 0.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        )
                    }
                    Text(
                        text = stringResource(style.labelRes),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun LabeledSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    displayText: String,
    showReset: Boolean = false,
    onReset: () -> Unit = {},
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    horizontalPadding: androidx.compose.ui.unit.Dp = 16.dp,
    testTag: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (showReset) {
                    IconButton(
                        onClick = onReset,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("${testTag}_reset")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.cd_reset),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = displayText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}

@Composable
private fun TransformActionButton(
    icon: ImageVector,
    contentDescription: String,
    isActive: Boolean = false,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        }
    ) {
        Box(
            modifier = Modifier.size(44.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (isActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun adjustmentIcon(type: AdjustmentType): ImageVector = when (type) {
    AdjustmentType.EXPOSURE -> Icons.Outlined.Brightness6
    AdjustmentType.CONTRAST -> Icons.Outlined.Contrast
    AdjustmentType.HIGHLIGHTS -> Icons.Outlined.WbSunny
    AdjustmentType.SHADOWS -> Icons.Outlined.Tonality
    AdjustmentType.SATURATION -> Icons.Outlined.ColorLens
    AdjustmentType.VIBRANCE -> Icons.Outlined.Palette
    AdjustmentType.WARMTH -> Icons.Outlined.Thermostat
    AdjustmentType.TINT -> Icons.Outlined.Gradient
    AdjustmentType.FADE -> Icons.Outlined.Tune
    AdjustmentType.VIGNETTE -> Icons.Outlined.Vignette
    AdjustmentType.SHARPNESS -> Icons.Outlined.HdrStrong
    AdjustmentType.SEPIA -> Icons.Outlined.Palette
}

private fun formatSignedInt(value: Float): String {
    val intVal = value.roundToInt()
    return if (intVal > 0) "+$intVal" else intVal.toString()
}
