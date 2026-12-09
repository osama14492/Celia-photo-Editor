package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AdjustmentType
import com.example.model.AiActionType
import com.example.model.CropAspectRatio
import com.example.model.EditorToolTab
import com.example.model.FilterPreset
import com.example.model.FrameStyle
import com.example.model.LayerItem
import com.example.model.NormalizedCropRect
import com.example.registry.EditorToolRegistry
import com.example.registry.RegisteredDesignTemplate
import com.example.registry.RegisteredStickerPreset
import com.example.ui.components.AdjustToolPanel
import com.example.ui.components.AiStudioPanel
import com.example.ui.components.CropToolPanel
import com.example.ui.components.DesignTemplatesPanel
import com.example.ui.components.EditorCanvas
import com.example.ui.components.FiltersToolPanel
import com.example.ui.components.FrameToolPanel
import com.example.ui.components.LayersToolPanel
import com.example.viewmodel.AiUiState
import com.example.viewmodel.EditorUiState

@Composable
fun EditorScreen(
    uiState: EditorUiState,
    aiState: AiUiState,
    defaultShowGrid: Boolean,
    onBackConfirmed: () -> Unit,
    onSaveProject: (String?) -> Unit,
    onExportClick: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onResetAll: () -> Unit,
    onSelectTab: (EditorToolTab) -> Unit,
    onToggleGrid: () -> Unit,
    onCompareChange: (Boolean) -> Unit,
    onToggleSplitCompare: () -> Unit,
    onSelectFilter: (FilterPreset) -> Unit,
    onFilterIntensityChange: (Float) -> Unit,
    onSelectAdjustment: (AdjustmentType) -> Unit,
    onAdjustmentChange: (AdjustmentType, Float) -> Unit,
    onResetSingleAdjustment: (AdjustmentType) -> Unit,
    onAutoEnhance: () -> Unit,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onFlipH: () -> Unit,
    onFlipV: () -> Unit,
    onStraightenChange: (Float) -> Unit,
    onSelectAspectRatio: (CropAspectRatio) -> Unit,
    onCropRectChange: (NormalizedCropRect) -> Unit,
    onResetCrop: () -> Unit,
    onAddTextLayer: (String) -> Unit,
    onAddWatermark: (String) -> Unit,
    onAddStickerBadge: (RegisteredStickerPreset, String) -> Unit,
    onSelectLayer: (String) -> Unit,
    onUpdateSelectedLayer: ((LayerItem) -> LayerItem) -> Unit,
    onMoveLayerLive: (String, Float, Float) -> Unit,
    onMoveLayerUp: (String) -> Unit,
    onMoveLayerDown: (String) -> Unit,
    onDuplicateLayer: (String) -> Unit,
    onToggleLayerVisibility: (String) -> Unit,
    onToggleLayerLock: (String) -> Unit,
    onRemoveLayer: (String) -> Unit,
    onRunAiSmartTone: () -> Unit,
    onRunAiImageAction: (AiActionType, String) -> Unit,
    onDismissAiStatus: () -> Unit,
    onApplyDesignTemplate: (RegisteredDesignTemplate, String, String, String) -> Unit,
    onSelectFrame: (FrameStyle) -> Unit,
    onFrameThicknessChange: (Float) -> Unit,
    onGestureEnd: () -> Unit
) {
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showSaveProjectDialog by remember { mutableStateOf(false) }
    var saveTitleInput by remember { mutableStateOf("") }

    val openSaveDialog = {
        saveTitleInput = uiState.activeProjectTitle.orEmpty()
        showSaveProjectDialog = true
    }

    val handleBack = {
        if (uiState.editState.hasEdits && uiState.activeProjectId == null) {
            showDiscardDialog = true
        } else {
            onBackConfirmed()
        }
    }

    BackHandler(onBack = handleBack)

    val showGrid = uiState.gridOverride ?: defaultShowGrid
    val displayedBitmap = if (uiState.isComparingOriginal) {
        uiState.originalBitmap
    } else {
        uiState.renderedBitmap ?: uiState.originalBitmap
    }
    val selectedLayer = uiState.editState.layers.firstOrNull { it.id == uiState.selectedLayerId }
    val defaultTextSeed = stringResource(R.string.text_default)
    val isAiBusy = aiState is AiUiState.Loading

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .imePadding()
        ) {
            val isWideStudio = maxWidth >= 720.dp
            val portraitSheetMaxHeight = (maxHeight * 0.45f).coerceIn(240.dp, 340.dp)

            if (isWideStudio) {
                Column(modifier = Modifier.fillMaxSize()) {
                    EditorTopBar(
                        canUndo = uiState.canUndo,
                        canRedo = uiState.canRedo,
                        hasEdits = uiState.editState.hasEdits,
                        isSavedDraft = uiState.activeProjectId != null,
                        isSavingProject = uiState.isSavingProject,
                        showGrid = showGrid,
                        isCompactBar = false,
                        onBack = handleBack,
                        onUndo = onUndo,
                        onRedo = onRedo,
                        onToggleGrid = onToggleGrid,
                        onResetRequest = { showResetDialog = true },
                        onCompareChange = onCompareChange,
                        onSaveProject = openSaveDialog,
                        onExportClick = onExportClick
                    )

                    Row(modifier = Modifier.weight(1f)) {
                        EditorCanvas(
                            displayedBitmap = displayedBitmap,
                            originalBitmap = uiState.originalBitmap,
                            hasEdits = uiState.editState.hasEdits,
                            isLoading = uiState.isLoadingImage,
                            isAiBusy = isAiBusy,
                            activeTab = uiState.activeTab,
                            isComparingOriginal = uiState.isComparingOriginal,
                            isSplitCompareMode = uiState.isSplitCompareMode,
                            showRuleOfThirdsGrid = showGrid,
                            cropRect = uiState.editState.cropRect,
                            aspectRatio = uiState.editState.aspectRatio,
                            selectedLayer = selectedLayer,
                            onToggleSplitCompare = onToggleSplitCompare,
                            onCropRectChange = onCropRectChange,
                            onCropGestureEnd = onGestureEnd,
                            onMoveLayerLive = onMoveLayerLive,
                            onLayerDragEnd = onGestureEnd,
                            modifier = Modifier.weight(1f)
                        )

                        Surface(
                            modifier = Modifier
                                .width(340.dp)
                                .fillMaxHeight(),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    EditorActivePanel(
                                        uiState = uiState,
                                        aiState = aiState,
                                        selectedLayer = selectedLayer,
                                        defaultTextSeed = defaultTextSeed,
                                        onSelectFilter = onSelectFilter,
                                        onFilterIntensityChange = onFilterIntensityChange,
                                        onSelectAdjustment = onSelectAdjustment,
                                        onAdjustmentChange = onAdjustmentChange,
                                        onResetSingleAdjustment = onResetSingleAdjustment,
                                        onAutoEnhance = onAutoEnhance,
                                        onRotateLeft = onRotateLeft,
                                        onRotateRight = onRotateRight,
                                        onFlipH = onFlipH,
                                        onFlipV = onFlipV,
                                        onStraightenChange = onStraightenChange,
                                        onSelectAspectRatio = onSelectAspectRatio,
                                        onResetCrop = onResetCrop,
                                        onAddTextLayer = onAddTextLayer,
                                        onAddWatermark = onAddWatermark,
                                        onAddStickerBadge = onAddStickerBadge,
                                        onSelectLayer = onSelectLayer,
                                        onUpdateSelectedLayer = onUpdateSelectedLayer,
                                        onMoveLayerUp = onMoveLayerUp,
                                        onMoveLayerDown = onMoveLayerDown,
                                        onDuplicateLayer = onDuplicateLayer,
                                        onToggleLayerVisibility = onToggleLayerVisibility,
                                        onToggleLayerLock = onToggleLayerLock,
                                        onRemoveLayer = onRemoveLayer,
                                        onRunAiSmartTone = onRunAiSmartTone,
                                        onRunAiImageAction = onRunAiImageAction,
                                        onDismissAiStatus = onDismissAiStatus,
                                        onApplyDesignTemplate = onApplyDesignTemplate,
                                        onSelectFrame = onSelectFrame,
                                        onFrameThicknessChange = onFrameThicknessChange,
                                        onGestureEnd = onGestureEnd
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                                EditorTabBar(
                                    activeTab = uiState.activeTab,
                                    onSelectTab = onSelectTab
                                )
                            }
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    EditorTopBar(
                        canUndo = uiState.canUndo,
                        canRedo = uiState.canRedo,
                        hasEdits = uiState.editState.hasEdits,
                        isSavedDraft = uiState.activeProjectId != null,
                        isSavingProject = uiState.isSavingProject,
                        showGrid = showGrid,
                        isCompactBar = true,
                        onBack = handleBack,
                        onUndo = onUndo,
                        onRedo = onRedo,
                        onToggleGrid = onToggleGrid,
                        onResetRequest = { showResetDialog = true },
                        onCompareChange = onCompareChange,
                        onSaveProject = openSaveDialog,
                        onExportClick = onExportClick
                    )

                    EditorCanvas(
                        displayedBitmap = displayedBitmap,
                        originalBitmap = uiState.originalBitmap,
                        hasEdits = uiState.editState.hasEdits,
                        isLoading = uiState.isLoadingImage,
                        isAiBusy = isAiBusy,
                        activeTab = uiState.activeTab,
                        isComparingOriginal = uiState.isComparingOriginal,
                        isSplitCompareMode = uiState.isSplitCompareMode,
                        showRuleOfThirdsGrid = showGrid,
                        cropRect = uiState.editState.cropRect,
                        aspectRatio = uiState.editState.aspectRatio,
                        selectedLayer = selectedLayer,
                        onToggleSplitCompare = onToggleSplitCompare,
                        onCropRectChange = onCropRectChange,
                        onCropGestureEnd = onGestureEnd,
                        onMoveLayerLive = onMoveLayerLive,
                        onLayerDragEnd = onGestureEnd,
                        modifier = Modifier.weight(1f)
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                        tonalElevation = 3.dp
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 180.dp, max = portraitSheetMaxHeight)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                EditorActivePanel(
                                    uiState = uiState,
                                    aiState = aiState,
                                    selectedLayer = selectedLayer,
                                    defaultTextSeed = defaultTextSeed,
                                    onSelectFilter = onSelectFilter,
                                    onFilterIntensityChange = onFilterIntensityChange,
                                    onSelectAdjustment = onSelectAdjustment,
                                    onAdjustmentChange = onAdjustmentChange,
                                    onResetSingleAdjustment = onResetSingleAdjustment,
                                    onAutoEnhance = onAutoEnhance,
                                    onRotateLeft = onRotateLeft,
                                    onRotateRight = onRotateRight,
                                    onFlipH = onFlipH,
                                    onFlipV = onFlipV,
                                    onStraightenChange = onStraightenChange,
                                    onSelectAspectRatio = onSelectAspectRatio,
                                    onResetCrop = onResetCrop,
                                    onAddTextLayer = onAddTextLayer,
                                    onAddWatermark = onAddWatermark,
                                    onAddStickerBadge = onAddStickerBadge,
                                    onSelectLayer = onSelectLayer,
                                    onUpdateSelectedLayer = onUpdateSelectedLayer,
                                    onMoveLayerUp = onMoveLayerUp,
                                    onMoveLayerDown = onMoveLayerDown,
                                    onDuplicateLayer = onDuplicateLayer,
                                    onToggleLayerVisibility = onToggleLayerVisibility,
                                    onToggleLayerLock = onToggleLayerLock,
                                    onRemoveLayer = onRemoveLayer,
                                    onRunAiSmartTone = onRunAiSmartTone,
                                    onRunAiImageAction = onRunAiImageAction,
                                    onDismissAiStatus = onDismissAiStatus,
                                    onApplyDesignTemplate = onApplyDesignTemplate,
                                    onSelectFrame = onSelectFrame,
                                    onFrameThicknessChange = onFrameThicknessChange,
                                    onGestureEnd = onGestureEnd
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                            EditorTabBar(
                                activeTab = uiState.activeTab,
                                onSelectTab = onSelectTab
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(stringResource(R.string.dialog_discard_title)) },
            text = { Text(stringResource(R.string.dialog_discard_message)) },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            showDiscardDialog = false
                            onSaveProject(uiState.activeProjectTitle)
                            onBackConfirmed()
                        },
                        modifier = Modifier.testTag("save_and_exit_button")
                    ) {
                        Text(
                            text = stringResource(R.string.dialog_save_before_exit),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    TextButton(
                        onClick = {
                            showDiscardDialog = false
                            onBackConfirmed()
                        },
                        modifier = Modifier.testTag("confirm_discard_button")
                    ) {
                        Text(
                            text = stringResource(R.string.dialog_discard_confirm),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDiscardDialog = false },
                    modifier = Modifier.testTag("cancel_discard_button")
                ) {
                    Text(stringResource(R.string.dialog_keep_editing))
                }
            }
        )
    }

    if (showSaveProjectDialog) {
        AlertDialog(
            onDismissRequest = { showSaveProjectDialog = false },
            title = { Text(stringResource(R.string.dialog_save_project_title)) },
            text = {
                OutlinedTextField(
                    value = saveTitleInput,
                    onValueChange = { saveTitleInput = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.dialog_save_project_hint)) },
                    placeholder = { Text(stringResource(R.string.project_default_title)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_project_title_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSaveProjectDialog = false
                        onSaveProject(saveTitleInput.trim().takeIf { it.isNotEmpty() })
                    },
                    modifier = Modifier.testTag("confirm_save_project_button")
                ) {
                    Text(
                        text = stringResource(R.string.dialog_save_confirm),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSaveProjectDialog = false },
                    modifier = Modifier.testTag("cancel_save_project_button")
                ) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.dialog_reset_title)) },
            text = { Text(stringResource(R.string.dialog_reset_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onResetAll()
                    },
                    modifier = Modifier.testTag("confirm_reset_all_button")
                ) {
                    Text(
                        text = stringResource(R.string.dialog_reset_confirm),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetDialog = false },
                    modifier = Modifier.testTag("cancel_reset_all_button")
                ) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            }
        )
    }
}

@Composable
private fun EditorTopBar(
    canUndo: Boolean,
    canRedo: Boolean,
    hasEdits: Boolean,
    isSavedDraft: Boolean,
    isSavingProject: Boolean,
    showGrid: Boolean,
    isCompactBar: Boolean,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleGrid: () -> Unit,
    onResetRequest: () -> Unit,
    onCompareChange: (Boolean) -> Unit,
    onSaveProject: () -> Unit,
    onExportClick: () -> Unit
) {
    var overflowExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("editor_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }

            IconButton(
                onClick = onUndo,
                enabled = canUndo,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("undo_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = stringResource(R.string.cd_undo),
                    tint = if (canUndo) {
                        MaterialTheme.colorScheme.onBackground
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    }
                )
            }

            IconButton(
                onClick = onRedo,
                enabled = canRedo,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("redo_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Redo,
                    contentDescription = stringResource(R.string.cd_redo),
                    tint = if (canRedo) {
                        MaterialTheme.colorScheme.onBackground
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    }
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (!isCompactBar) {
                IconButton(
                    onClick = onToggleGrid,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("grid_toggle_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.GridOn,
                        contentDescription = stringResource(R.string.cd_grid_toggle),
                        tint = if (showGrid) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                if (hasEdits) {
                    IconButton(
                        onClick = onResetRequest,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("reset_all_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RestartAlt,
                            contentDescription = stringResource(R.string.cd_reset),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            if (hasEdits) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    onCompareChange(true)
                                    tryAwaitRelease()
                                    onCompareChange(false)
                                }
                            )
                        }
                        .testTag("compare_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Compare,
                        contentDescription = stringResource(R.string.cd_compare),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            IconButton(
                onClick = onSaveProject,
                enabled = !isSavingProject,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("save_project_button")
            ) {
                if (isSavingProject) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Icon(
                        imageVector = if (isSavedDraft) Icons.Outlined.BookmarkAdded else Icons.Outlined.Save,
                        contentDescription = stringResource(R.string.action_save_project),
                        tint = if (isSavedDraft) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onBackground
                        }
                    )
                }
            }

            if (isCompactBar) {
                Box {
                    IconButton(
                        onClick = { overflowExpanded = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("editor_more_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.cd_more_options),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    DropdownMenu(
                        expanded = overflowExpanded,
                        onDismissRequest = { overflowExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.cd_grid_toggle)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.GridOn,
                                    contentDescription = null,
                                    tint = if (showGrid) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            },
                            onClick = {
                                overflowExpanded = false
                                onToggleGrid()
                            },
                            modifier = Modifier.testTag("grid_toggle_button")
                        )
                        if (hasEdits) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.cd_reset),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.RestartAlt,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    overflowExpanded = false
                                    onResetRequest()
                                },
                                modifier = Modifier.testTag("reset_all_button")
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(2.dp))

            Button(
                onClick = onExportClick,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier
                    .height(40.dp)
                    .testTag("editor_export_button"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(
                    text = stringResource(R.string.action_export),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun EditorActivePanel(
    uiState: EditorUiState,
    aiState: AiUiState,
    selectedLayer: LayerItem?,
    defaultTextSeed: String,
    onSelectFilter: (FilterPreset) -> Unit,
    onFilterIntensityChange: (Float) -> Unit,
    onSelectAdjustment: (AdjustmentType) -> Unit,
    onAdjustmentChange: (AdjustmentType, Float) -> Unit,
    onResetSingleAdjustment: (AdjustmentType) -> Unit,
    onAutoEnhance: () -> Unit,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onFlipH: () -> Unit,
    onFlipV: () -> Unit,
    onStraightenChange: (Float) -> Unit,
    onSelectAspectRatio: (CropAspectRatio) -> Unit,
    onResetCrop: () -> Unit,
    onAddTextLayer: (String) -> Unit,
    onAddWatermark: (String) -> Unit,
    onAddStickerBadge: (RegisteredStickerPreset, String) -> Unit,
    onSelectLayer: (String) -> Unit,
    onUpdateSelectedLayer: ((LayerItem) -> LayerItem) -> Unit,
    onMoveLayerUp: (String) -> Unit,
    onMoveLayerDown: (String) -> Unit,
    onDuplicateLayer: (String) -> Unit,
    onToggleLayerVisibility: (String) -> Unit,
    onToggleLayerLock: (String) -> Unit,
    onRemoveLayer: (String) -> Unit,
    onRunAiSmartTone: () -> Unit,
    onRunAiImageAction: (AiActionType, String) -> Unit,
    onDismissAiStatus: () -> Unit,
    onApplyDesignTemplate: (RegisteredDesignTemplate, String, String, String) -> Unit,
    onSelectFrame: (FrameStyle) -> Unit,
    onFrameThicknessChange: (Float) -> Unit,
    onGestureEnd: () -> Unit
) {
    when (uiState.activeTab) {
        EditorToolTab.FILTERS -> FiltersToolPanel(
            editState = uiState.editState,
            filterThumbnails = uiState.filterThumbnails,
            onSelectFilter = onSelectFilter,
            onIntensityChange = onFilterIntensityChange,
            onIntensityGestureEnd = onGestureEnd
        )
        EditorToolTab.ADJUST -> AdjustToolPanel(
            editState = uiState.editState,
            selectedAdjustment = uiState.selectedAdjustment,
            luminanceHistogram = uiState.luminanceHistogram,
            onSelectAdjustment = onSelectAdjustment,
            onValueChange = onAdjustmentChange,
            onGestureEnd = onGestureEnd,
            onResetSingle = onResetSingleAdjustment,
            onAutoEnhance = onAutoEnhance
        )
        EditorToolTab.CROP -> CropToolPanel(
            editState = uiState.editState,
            onRotateLeft = onRotateLeft,
            onRotateRight = onRotateRight,
            onFlipH = onFlipH,
            onFlipV = onFlipV,
            onStraightenChange = onStraightenChange,
            onStraightenEnd = onGestureEnd,
            onSelectAspect = onSelectAspectRatio,
            onResetCrop = onResetCrop
        )
        EditorToolTab.LAYERS -> LayersToolPanel(
            layers = uiState.editState.layers,
            selectedLayer = selectedLayer,
            onAddTextLayer = { onAddTextLayer(defaultTextSeed) },
            onAddWatermark = onAddWatermark,
            onAddStickerBadge = onAddStickerBadge,
            onSelectLayer = onSelectLayer,
            onUpdateSelectedLayer = onUpdateSelectedLayer,
            onMoveLayerUp = onMoveLayerUp,
            onMoveLayerDown = onMoveLayerDown,
            onDuplicateLayer = onDuplicateLayer,
            onToggleVisibility = onToggleLayerVisibility,
            onToggleLock = onToggleLayerLock,
            onRemoveLayer = onRemoveLayer
        )
        EditorToolTab.AI_STUDIO -> AiStudioPanel(
            aiState = aiState,
            onRunSmartTone = onRunAiSmartTone,
            onRunAiImageAction = onRunAiImageAction,
            onDismissAiStatus = onDismissAiStatus
        )
        EditorToolTab.DESIGN -> DesignTemplatesPanel(
            activeTemplateId = uiState.activeTemplateId,
            onApplyTemplate = onApplyDesignTemplate
        )
        EditorToolTab.FRAME -> FrameToolPanel(
            editState = uiState.editState,
            onSelectFrame = onSelectFrame,
            onThicknessChange = onFrameThicknessChange,
            onThicknessEnd = onGestureEnd
        )
    }
}

@Composable
private fun EditorTabBar(
    activeTab: EditorToolTab,
    onSelectTab: (EditorToolTab) -> Unit
) {
    val activeTools = remember { EditorToolRegistry.activeTools() }
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        contentPadding = PaddingValues(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(activeTools, key = { it.tab.id }) { tool ->
            val selected = tool.tab == activeTab
            Column(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectTab(tool.tab) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("editor_tab_${tool.tab.name.lowercase()}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = tool.icon,
                    contentDescription = stringResource(tool.tab.labelRes),
                    tint = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = stringResource(tool.tab.labelRes),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}
