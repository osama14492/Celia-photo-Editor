package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.SettingsRepository
import com.example.data.StudioSettings
import com.example.engine.ExportOutcome
import com.example.engine.PhotoProcessor
import com.example.model.AdjustmentType
import com.example.model.CropAspectRatio
import com.example.model.EditorToolTab
import com.example.model.ExportFormat
import com.example.model.FilterPreset
import com.example.model.FrameStyle
import com.example.model.NormalizedCropRect
import com.example.model.PhotoEditState
import com.example.model.PhotoSource
import com.example.model.TextFontStyle
import com.example.model.TextOverlayItem
import com.example.ui.theme.StudioThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data object Exporting : ExportUiState
    data class Success(val outcome: ExportOutcome) : ExportUiState
    data object Error : ExportUiState
}

data class EditorUiState(
    val source: PhotoSource? = null,
    val originalBitmap: Bitmap? = null,
    val renderedBitmap: Bitmap? = null,
    val filterThumbnails: Map<FilterPreset, Bitmap> = emptyMap(),
    val editState: PhotoEditState = PhotoEditState(),
    val undoStack: List<PhotoEditState> = emptyList(),
    val redoStack: List<PhotoEditState> = emptyList(),
    val activeTab: EditorToolTab = EditorToolTab.FILTERS,
    val selectedAdjustment: AdjustmentType = AdjustmentType.EXPOSURE,
    val selectedTextId: String? = null,
    val isComparingOriginal: Boolean = false,
    val isLoadingImage: Boolean = false,
    val errorMessageRes: Int? = null,
    val gridOverride: Boolean? = null
) {
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val settingsRepository = SettingsRepository(appContext)

    val settings: StateFlow<StudioSettings> = settingsRepository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StudioSettings()
    )

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private val _exportState = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()

    private val renderTriggers = MutableSharedFlow<Unit>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    private var loadJob: Job? = null
    private var pendingUndoBaseline: PhotoEditState? = null
    private var lastCameraUri: Uri? = null

    init {
        viewModelScope.launch {
            renderTriggers.collect {
                val snapshot = _editorState.value
                val base = snapshot.originalBitmap ?: return@collect
                val edit = snapshot.editState
                val applyCropNow = snapshot.activeTab != EditorToolTab.CROP
                val rendered = withContext(Dispatchers.Default) {
                    PhotoProcessor.renderPreview(
                        context = appContext,
                        sourceBitmap = base,
                        editState = edit,
                        applyCrop = applyCropNow,
                        applyOverlays = true
                    )
                }
                _editorState.update { current ->
                    if (current.originalBitmap === base) {
                        current.copy(renderedBitmap = rendered)
                    } else {
                        current
                    }
                }
            }
        }
    }

    fun createCameraCaptureUri(): Uri {
        val capturesDir = File(appContext.cacheDir, "captures").apply { mkdirs() }
        val file = File(capturesDir, "celia_capture_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            file
        )
        lastCameraUri = uri
        return uri
    }

    fun getLastCameraUri(): Uri? = lastCameraUri

    fun openPhoto(source: PhotoSource) {
        loadJob?.cancel()
        pendingUndoBaseline = null
        _exportState.value = ExportUiState.Idle

        _editorState.update {
            it.copy(
                source = source,
                originalBitmap = null,
                renderedBitmap = null,
                isLoadingImage = true,
                errorMessageRes = null,
                editState = PhotoEditState(),
                undoStack = emptyList(),
                redoStack = emptyList(),
                activeTab = EditorToolTab.FILTERS,
                selectedAdjustment = AdjustmentType.EXPOSURE,
                selectedTextId = null,
                isComparingOriginal = false
            )
        }

        loadJob = viewModelScope.launch {
            val loaded = PhotoProcessor.loadOrientedBitmap(appContext, source, maxDimension = 1080)
            if (loaded == null) {
                _editorState.update {
                    it.copy(
                        isLoadingImage = false,
                        errorMessageRes = R.string.error_load_image
                    )
                }
                return@launch
            }

            val thumbs = withContext(Dispatchers.Default) {
                FilterPreset.entries.associateWith { preset ->
                    PhotoProcessor.generateFilterThumbnail(loaded, preset, thumbWidth = 128)
                }
            }

            _editorState.update {
                it.copy(
                    originalBitmap = loaded,
                    renderedBitmap = loaded,
                    filterThumbnails = thumbs,
                    isLoadingImage = false
                )
            }
        }
    }

    fun clearError() {
        _editorState.update { it.copy(errorMessageRes = null) }
    }

    fun selectTab(tab: EditorToolTab) {
        _editorState.update { it.copy(activeTab = tab) }
        scheduleRender()
    }

    fun selectAdjustment(type: AdjustmentType) {
        _editorState.update { it.copy(selectedAdjustment = type) }
    }

    fun setComparingOriginal(comparing: Boolean) {
        _editorState.update { it.copy(isComparingOriginal = comparing) }
    }

    fun toggleGridOverlay(defaultSetting: Boolean) {
        _editorState.update { state ->
            val current = state.gridOverride ?: defaultSetting
            state.copy(gridOverride = !current)
        }
    }

    fun applyFilter(preset: FilterPreset) {
        val current = _editorState.value.editState
        if (current.filter == preset) return
        val next = current.copy(
            filter = preset,
            filterIntensity = if (preset == FilterPreset.ORIGINAL) 100f else current.filterIntensity
        )
        commitEditState(next)
    }

    fun beginGestureEdit() {
        if (pendingUndoBaseline == null) {
            pendingUndoBaseline = _editorState.value.editState
        }
    }

    fun endGestureEdit() {
        val baseline = pendingUndoBaseline ?: return
        pendingUndoBaseline = null
        val current = _editorState.value.editState
        if (baseline != current) {
            _editorState.update {
                it.copy(
                    undoStack = (it.undoStack + baseline).takeLast(30),
                    redoStack = emptyList()
                )
            }
        }
    }

    fun updateFilterIntensityLive(intensity: Float) {
        beginGestureEdit()
        val current = _editorState.value.editState
        updateEditStateLive(current.copy(filterIntensity = intensity.coerceIn(0f, 100f)))
    }

    fun updateAdjustmentLive(type: AdjustmentType, value: Float) {
        beginGestureEdit()
        val current = _editorState.value.editState
        val coerced = value.coerceIn(type.min, type.max)
        val updatedMap = current.adjustments.toMutableMap().apply {
            if (kotlin.math.abs(coerced - type.defaultValue) < 0.01f) {
                remove(type)
            } else {
                put(type, coerced)
            }
        }
        updateEditStateLive(current.copy(adjustments = updatedMap))
    }

    fun resetSingleAdjustment(type: AdjustmentType) {
        val current = _editorState.value.editState
        if (!current.adjustments.containsKey(type)) return
        val updatedMap = current.adjustments.toMutableMap().apply { remove(type) }
        commitEditState(current.copy(adjustments = updatedMap))
    }

    fun rotateLeft() {
        val current = _editorState.value.editState
        commitEditState(current.copy(quarterTurns = (current.quarterTurns + 3) % 4))
    }

    fun rotateRight() {
        val current = _editorState.value.editState
        commitEditState(current.copy(quarterTurns = (current.quarterTurns + 1) % 4))
    }

    fun toggleFlipHorizontal() {
        val current = _editorState.value.editState
        commitEditState(current.copy(flipHorizontal = !current.flipHorizontal))
    }

    fun toggleFlipVertical() {
        val current = _editorState.value.editState
        commitEditState(current.copy(flipVertical = !current.flipVertical))
    }

    fun updateStraightenLive(angle: Float) {
        beginGestureEdit()
        val current = _editorState.value.editState
        updateEditStateLive(current.copy(straightenAngle = angle.coerceIn(-45f, 45f)))
    }

    fun selectAspectRatio(aspectRatio: CropAspectRatio) {
        val current = _editorState.value.editState
        val baseBitmap = _editorState.value.originalBitmap
        val newRect = if (aspectRatio == CropAspectRatio.FREE || aspectRatio == CropAspectRatio.ORIGINAL) {
            NormalizedCropRect()
        } else {
            val targetRatio = aspectRatio.ratio ?: 1f
            val imgW = baseBitmap?.width?.toFloat() ?: 1f
            val imgH = baseBitmap?.height?.toFloat() ?: 1f
            val swapped = current.quarterTurns % 2 == 1
            val currentAspect = if (swapped) imgH / imgW else imgW / imgH
            computeCenteredAspectCrop(currentAspect, targetRatio)
        }
        commitEditState(current.copy(aspectRatio = aspectRatio, cropRect = newRect))
    }

    fun updateCropRectLive(rect: NormalizedCropRect) {
        beginGestureEdit()
        val current = _editorState.value.editState
        updateEditStateLive(current.copy(cropRect = rect.clamped()))
    }

    fun resetCrop() {
        val current = _editorState.value.editState
        commitEditState(
            current.copy(
                quarterTurns = 0,
                straightenAngle = 0f,
                flipHorizontal = false,
                flipVertical = false,
                aspectRatio = CropAspectRatio.FREE,
                cropRect = NormalizedCropRect()
            )
        )
    }

    fun addTextOverlay(defaultText: String) {
        val current = _editorState.value.editState
        val newItem = TextOverlayItem(
            id = UUID.randomUUID().toString(),
            text = defaultText
        )
        val next = current.copy(textOverlays = current.textOverlays + newItem)
        commitEditState(next)
        _editorState.update { it.copy(selectedTextId = newItem.id) }
    }

    fun selectTextOverlay(id: String?) {
        _editorState.update { it.copy(selectedTextId = id) }
    }

    fun updateSelectedText(transform: (TextOverlayItem) -> TextOverlayItem) {
        val selectedId = _editorState.value.selectedTextId ?: return
        val current = _editorState.value.editState
        val updated = current.textOverlays.map { item ->
            if (item.id == selectedId) transform(item) else item
        }
        commitEditState(current.copy(textOverlays = updated))
    }

    fun moveTextOverlayLive(id: String, xNorm: Float, yNorm: Float) {
        beginGestureEdit()
        val current = _editorState.value.editState
        val updated = current.textOverlays.map { item ->
            if (item.id == id) {
                item.copy(
                    xNorm = xNorm.coerceIn(0.08f, 0.92f),
                    yNorm = yNorm.coerceIn(0.08f, 0.92f)
                )
            } else {
                item
            }
        }
        updateEditStateLive(current.copy(textOverlays = updated))
    }

    fun removeSelectedText() {
        val selectedId = _editorState.value.selectedTextId ?: return
        val current = _editorState.value.editState
        val remaining = current.textOverlays.filterNot { it.id == selectedId }
        commitEditState(current.copy(textOverlays = remaining))
        _editorState.update { it.copy(selectedTextId = remaining.lastOrNull()?.id) }
    }

    fun selectFrameStyle(style: FrameStyle) {
        val current = _editorState.value.editState
        if (current.frameStyle == style) return
        commitEditState(current.copy(frameStyle = style))
    }

    fun updateFrameThicknessLive(thickness: Float) {
        beginGestureEdit()
        val current = _editorState.value.editState
        updateEditStateLive(current.copy(frameThickness = thickness.coerceIn(8f, 80f)))
    }

    fun undo() {
        val state = _editorState.value
        val previous = state.undoStack.lastOrNull() ?: return
        _editorState.update {
            it.copy(
                editState = previous,
                undoStack = it.undoStack.dropLast(1),
                redoStack = (it.redoStack + state.editState).takeLast(30)
            )
        }
        scheduleRender()
    }

    fun redo() {
        val state = _editorState.value
        val next = state.redoStack.lastOrNull() ?: return
        _editorState.update {
            it.copy(
                editState = next,
                undoStack = (it.undoStack + state.editState).takeLast(30),
                redoStack = it.redoStack.dropLast(1)
            )
        }
        scheduleRender()
    }

    fun resetAllEdits() {
        val current = _editorState.value.editState
        if (!current.hasEdits) return
        commitEditState(PhotoEditState())
        _editorState.update { it.copy(selectedTextId = null) }
    }

    fun resetExportState() {
        _exportState.value = ExportUiState.Idle
    }

    fun exportPhoto(format: ExportFormat, quality: Int) {
        val source = _editorState.value.source ?: return
        val editState = _editorState.value.editState
        _exportState.value = ExportUiState.Exporting

        viewModelScope.launch {
            val outcome = PhotoProcessor.exportEditedPhoto(
                context = appContext,
                source = source,
                editState = editState,
                format = format,
                quality = quality
            )
            if (outcome != null) {
                settingsRepository.addRecentExport(outcome.recentItem)
                _exportState.value = ExportUiState.Success(outcome)
            } else {
                _exportState.value = ExportUiState.Error
            }
        }
    }

    fun writeCurrentExportToUri(targetUri: Uri, format: ExportFormat, quality: Int) {
        val currentOutcome = (_exportState.value as? ExportUiState.Success)?.outcome ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                appContext.contentResolver.openOutputStream(targetUri)?.use { out ->
                    currentOutcome.fallbackFile.inputStream().use { input ->
                        input.copyTo(out)
                    }
                }
            }
        }
    }

    fun removeRecentExport(id: String) {
        viewModelScope.launch {
            settingsRepository.removeRecentExport(id)
        }
    }

    fun setThemeMode(mode: StudioThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setDefaultExportFormat(format: ExportFormat) {
        viewModelScope.launch { settingsRepository.setDefaultExportFormat(format) }
    }

    fun setDefaultExportQuality(quality: Int) {
        viewModelScope.launch { settingsRepository.setDefaultExportQuality(quality) }
    }

    fun setShowGridSetting(show: Boolean) {
        viewModelScope.launch {
            settingsRepository.setShowGrid(show)
            _editorState.update { it.copy(gridOverride = null) }
        }
    }

    fun clearRecentExportsHistory() {
        viewModelScope.launch { settingsRepository.clearRecentExports() }
    }

    private fun commitEditState(newState: PhotoEditState) {
        val current = _editorState.value.editState
        if (current == newState) return
        _editorState.update {
            it.copy(
                editState = newState,
                undoStack = (it.undoStack + current).takeLast(30),
                redoStack = emptyList()
            )
        }
        scheduleRender()
    }

    private fun updateEditStateLive(newState: PhotoEditState) {
        _editorState.update { it.copy(editState = newState) }
        scheduleRender()
    }

    private fun scheduleRender() {
        renderTriggers.tryEmit(Unit)
    }

    private fun computeCenteredAspectCrop(currentAspect: Float, targetAspect: Float): NormalizedCropRect {
        return if (targetAspect > currentAspect) {
            val normHeight = (currentAspect / targetAspect).coerceIn(0.15f, 1f)
            val top = (1f - normHeight) / 2f
            NormalizedCropRect(0f, top, 1f, top + normHeight)
        } else {
            val normWidth = (targetAspect / currentAspect).coerceIn(0.15f, 1f)
            val left = (1f - normWidth) / 2f
            NormalizedCropRect(left, 0f, left + normWidth, 1f)
        }
    }
}
