package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.AutoFixOff
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PhotoFilter
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AiActionType
import com.example.model.LayerItem
import com.example.model.LayerKind
import com.example.model.TextFontStyle
import com.example.registry.EditorToolRegistry
import com.example.registry.RegisteredDesignTemplate
import com.example.registry.RegisteredStickerPreset
import com.example.ui.theme.TextSwatchAmber
import com.example.ui.theme.TextSwatchCharcoal
import com.example.ui.theme.TextSwatchCream
import com.example.ui.theme.TextSwatchCrimson
import com.example.ui.theme.TextSwatchRose
import com.example.ui.theme.TextSwatchSage
import com.example.ui.theme.TextSwatchSky
import com.example.ui.theme.TextSwatchWhite
import com.example.viewmodel.AiUiState
import kotlin.math.roundToInt

private val layerSwatches: List<Color> = listOf(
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
fun LayersToolPanel(
    layers: List<LayerItem>,
    selectedLayer: LayerItem?,
    onAddTextLayer: () -> Unit,
    onAddWatermark: (String) -> Unit,
    onAddStickerBadge: (RegisteredStickerPreset, String) -> Unit,
    onSelectLayer: (String) -> Unit,
    onUpdateSelectedLayer: ((LayerItem) -> LayerItem) -> Unit,
    onMoveLayerUp: (String) -> Unit,
    onMoveLayerDown: (String) -> Unit,
    onDuplicateLayer: (String) -> Unit,
    onToggleVisibility: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onRemoveLayer: (String) -> Unit
) {
    val watermarkSeed = stringResource(R.string.watermark_text)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onAddTextLayer,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("add_text_layer_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.text_add),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FilledTonalButton(
                onClick = { onAddWatermark(watermarkSeed) },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("add_watermark_button"),
                contentPadding = PaddingValues(horizontal = 12.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.layer_add_watermark),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (selectedLayer != null) {
                IconButton(
                    onClick = { onDuplicateLayer(selectedLayer.id) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("duplicate_layer_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = stringResource(R.string.layer_duplicate),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = { onRemoveLayer(selectedLayer.id) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("delete_layer_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.text_delete),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        // Quick Sticker Badges
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(EditorToolRegistry.stickerPresets, key = { it.id }) { preset ->
                val badgeLabel = stringResource(preset.labelRes)
                FilterChip(
                    selected = false,
                    onClick = { onAddStickerBadge(preset, badgeLabel) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Label,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    modifier = Modifier.testTag("sticker_preset_${preset.id}")
                )
            }
        }

        if (layers.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Layers,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.layers_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            // Ordered layer stack (topmost first for intuitive layer management)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                layers.asReversed().forEach { layer ->
                    val isSelected = layer.id == selectedLayer?.id
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectLayer(layer.id) }
                            .testTag("layer_row_${layer.id}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (layer.kind == LayerKind.BADGE_STICKER) {
                                    Icons.Outlined.Label
                                } else {
                                    Icons.Outlined.TextFields
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = layer.text.ifBlank { "..." },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onMoveLayerUp(layer.id) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ArrowUpward,
                                    contentDescription = stringResource(R.string.layer_move_up),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onMoveLayerDown(layer.id) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ArrowDownward,
                                    contentDescription = stringResource(R.string.layer_move_down),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onToggleVisibility(layer.id) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (layer.isVisible) {
                                        Icons.Outlined.Visibility
                                    } else {
                                        Icons.Outlined.VisibilityOff
                                    },
                                    contentDescription = stringResource(R.string.layer_visibility),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onToggleLock(layer.id) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (layer.isLocked) {
                                        Icons.Outlined.Lock
                                    } else {
                                        Icons.Outlined.LockOpen
                                    },
                                    contentDescription = stringResource(R.string.layer_lock),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (selectedLayer != null) {
            OutlinedTextField(
                value = selectedLayer.text,
                onValueChange = { newText ->
                    onUpdateSelectedLayer { it.copy(text = newText) }
                },
                placeholder = { Text(stringResource(R.string.text_placeholder)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("layer_text_input"),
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
                            selected = selectedLayer.fontStyle == style,
                            onClick = { onUpdateSelectedLayer { it.copy(fontStyle = style) } },
                            label = { Text(stringResource(style.labelRes)) },
                            modifier = Modifier.testTag("layer_font_${style.name.lowercase()}")
                        )
                    }
                }

                if (selectedLayer.kind == LayerKind.TEXT) {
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
                            checked = selectedLayer.hasBackdrop,
                            onCheckedChange = { checked ->
                                onUpdateSelectedLayer { it.copy(hasBackdrop = checked) }
                            },
                            modifier = Modifier.testTag("layer_backdrop_switch")
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.layer_text_color),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SwatchPickerRow(
                selectedIndex = selectedLayer.colorIndex,
                tagPrefix = "layer_text_color",
                onSelect = { idx -> onUpdateSelectedLayer { it.copy(colorIndex = idx) } }
            )

            if (selectedLayer.kind == LayerKind.BADGE_STICKER) {
                Text(
                    text = stringResource(R.string.layer_bg_color),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SwatchPickerRow(
                    selectedIndex = selectedLayer.bgColorIndex,
                    tagPrefix = "layer_bg_color",
                    onSelect = { idx -> onUpdateSelectedLayer { it.copy(bgColorIndex = idx) } }
                )
            }

            PanelSlider(
                label = stringResource(R.string.text_size),
                value = selectedLayer.fontScale,
                valueRange = 0.6f..2.0f,
                displayText = "${(selectedLayer.fontScale * 100).roundToInt()}%",
                onValueChange = { scale ->
                    onUpdateSelectedLayer { it.copy(fontScale = scale) }
                },
                testTag = "layer_size_slider"
            )

            PanelSlider(
                label = stringResource(R.string.layer_rotation),
                value = selectedLayer.rotationDeg,
                valueRange = -45f..45f,
                displayText = "${selectedLayer.rotationDeg.roundToInt()}°",
                onValueChange = { angle ->
                    onUpdateSelectedLayer { it.copy(rotationDeg = angle) }
                },
                testTag = "layer_rotation_slider"
            )

            PanelSlider(
                label = stringResource(R.string.layer_opacity),
                value = selectedLayer.opacity,
                valueRange = 0.2f..1.0f,
                displayText = "${(selectedLayer.opacity * 100).roundToInt()}%",
                onValueChange = { alpha ->
                    onUpdateSelectedLayer { it.copy(opacity = alpha) }
                },
                testTag = "layer_opacity_slider"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                FilledTonalButton(
                    onClick = {
                        onUpdateSelectedLayer { it.copy(xNorm = 0.5f, yNorm = 0.5f, rotationDeg = 0f) }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("layer_center_button"),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CenterFocusStrong,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.layer_center),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
fun AiStudioPanel(
    aiState: AiUiState,
    onRunSmartTone: () -> Unit,
    onRunAiImageAction: (AiActionType, String) -> Unit,
    onDismissAiStatus: () -> Unit
) {
    var selectedAction by remember { mutableStateOf(AiActionType.REMOVE_BACKGROUND) }
    var customPrompt by remember { mutableStateOf("") }
    val isBusy = aiState is AiUiState.Loading

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ai_studio_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.ai_smart_tone_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FilledTonalButton(
                    onClick = onRunSmartTone,
                    enabled = !isBusy,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("ai_smart_tone_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.ai_smart_tone),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        when (aiState) {
            is AiUiState.Loading -> {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = stringResource(R.string.ai_processing),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
            is AiUiState.Success -> {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onDismissAiStatus),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = stringResource(aiState.messageRes),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            is AiUiState.Error -> {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onDismissAiStatus),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = aiState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            AiUiState.Idle -> Unit
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(EditorToolRegistry.aiActions, key = { it.name }) { action ->
                val isSelected = selectedAction == action
                Card(
                    modifier = Modifier
                        .width(156.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !isBusy) { selectedAction = action }
                        .testTag("ai_action_${action.name.lowercase()}"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    ),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = aiActionIcon(action),
                            contentDescription = null,
                            tint = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Text(
                            text = stringResource(action.labelRes),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(action.descRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (selectedAction == AiActionType.REMOVE_OBJECT || selectedAction == AiActionType.PRODUCT_BACKDROP) {
            val hintRes = if (selectedAction == AiActionType.REMOVE_OBJECT) {
                R.string.ai_prompt_object_hint
            } else {
                R.string.ai_prompt_scene_hint
            }
            OutlinedTextField(
                value = customPrompt,
                onValueChange = { customPrompt = it },
                placeholder = { Text(stringResource(hintRes)) },
                singleLine = true,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_custom_prompt_input"),
                shape = RoundedCornerShape(12.dp)
            )
        }

        Button(
            onClick = { onRunAiImageAction(selectedAction, customPrompt) },
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("ai_apply_button"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.ai_apply_action),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
fun DesignTemplatesPanel(
    activeTemplateId: String?,
    onApplyTemplate: (RegisteredDesignTemplate, headline: String, offerTag: String, ctaText: String) -> Unit
) {
    val defaultHeadline = stringResource(R.string.tpl_seed_headline)
    val defaultOffer = stringResource(R.string.tpl_seed_offer)
    val defaultCta = stringResource(R.string.tpl_seed_cta)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.DashboardCustomize,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column {
                Text(
                    text = stringResource(R.string.design_studio_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.design_studio_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(EditorToolRegistry.designTemplates, key = { it.id.name }) { template ->
                val isSelected = activeTemplateId == template.id.name
                val swatch = layerSwatches[template.badgeColorIndex.coerceIn(0, layerSwatches.lastIndex)]
                Card(
                    modifier = Modifier
                        .width(154.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onApplyTemplate(template, defaultHeadline, defaultOffer, defaultCta)
                        }
                        .testTag("design_template_${template.id.name.lowercase()}"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    ),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = swatch.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = stringResource(template.id.categoryRes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = stringResource(template.id.aspectRatio.labelRes),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = stringResource(template.id.titleRes),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SwatchPickerRow(
    selectedIndex: Int,
    tagPrefix: String,
    onSelect: (Int) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        items(layerSwatches.indices.toList()) { idx ->
            val swatch = layerSwatches[idx]
            val isSelected = selectedIndex == idx
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable { onSelect(idx) }
                    .testTag("${tagPrefix}_$idx"),
                contentAlignment = Alignment.Center
            ) {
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
                )
            }
        }
    }
}

@Composable
private fun PanelSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    displayText: String,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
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
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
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

private fun aiActionIcon(action: AiActionType) = when (action) {
    AiActionType.REMOVE_BACKGROUND -> Icons.Outlined.AutoFixOff
    AiActionType.REMOVE_OBJECT -> Icons.Outlined.AutoFixHigh
    AiActionType.ENHANCE_QUALITY -> Icons.Outlined.PhotoFilter
    AiActionType.PRODUCT_BACKDROP -> Icons.Outlined.Storefront
}
