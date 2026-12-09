package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.ai.AiPhotoRepository
import com.example.data.EditStateSerializer
import com.example.data.ProjectRepository
import com.example.data.SettingsRepository
import com.example.data.StudioSettings
import com.example.engine.ExportOutcome
import com.example.engine.PhotoProcessor
import com.example.model.AdjustmentType
import com.example.model.AiActionType
import com.example.model.CropAspectRatio
import com.example.model.EditorToolTab
import com.example.model.ExportFormat
import com.example.model.FilterPreset
import com.example.model.FrameStyle
import com.example.model.LayerItem
import com.example.model.LayerKind
import com.example.model.NormalizedCropRect
import com.example.model.PhotoEditState
import com.example.model.PhotoSource
import com.example.model.SavedProjectSummary
import com.example.registry.RegisteredDesignTemplate
import com.example.registry.RegisteredStickerPreset
import com.example.ui.theme.StudioThemeMode
import com.example.util.LocaleHelper
import com.example.util.StudioLanguage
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data object Exporting : ExportUiState
    data class Success(val outcome: ExportOutcome) : ExportUiState
    data object Error : ExportUiState
}

sealed interface AiUiState {
    data object Idle : AiUiState
    data class Loading(val labelRes: Int) : AiUiState
    data class Success(val messageRes: Int) : AiUiState
    data class Error(val message: String) : AiUiState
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
    val selectedLayerId: String? = null,
    val activeProjectId: String? = null,
    val activeProjectTitle: String? = null,
    val activeTemplateId: String? = null,
    val isComparingOriginal: Boolean = false,
    val isSplitCompareMode: Boolean = false,
    val isLoadingImage: Boolean = false,
    val isSavingProject: Boolean = false,
    val errorMessageRes: Int? = null,
    val toastMessageRes: Int? = null,
    val gridOverride: Boolean? = null,
    val luminanceHistogram: List<Float> = emptyList()
) {
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val settingsRepository = SettingsRepository(appContext)
    private val projectRepository = ProjectRepository(appContext)
    private val aiPhotoRepository = AiPhotoRepository(appContext)

    val settings: StateFlow<StudioSettings> = settingsRepository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StudioSettings(language = LocaleHelper.getSavedLanguage(appContext))
    )

    val savedProjects: StateFlow<List<SavedProjectSummary>> = projectRepository.allProjects.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private val _exportState = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()

    private val _aiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    private val renderTriggers = MutableSharedFlow<Unit>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    private var loadJob: Job? = null
    private var aiJob: Job? = null
    private var pendingUndoBaseline: PhotoEditState? = null
    private var lastCameraUri: Uri? = null

    init {
        viewModelScope.launch {
            renderTriggers.collect {
                val snapshot = _editorState.value
                val base = snapshot.originalBitmap ?: return@collect
                val edit = snapshot.editState
                val applyCropNow = snapshot.activeTab != EditorToolTab.CROP
                val (rendered, histogram) = withContext(Dispatchers.Default) {
                    val bmp = PhotoProcessor.renderPreview(
                        context = appContext,
                        sourceBitmap = base,
                        editState = edit,
                        applyCrop = applyCropNow,
                        applyOverlays = true
                    )
                    val hist = PhotoProcessor.computeLuminanceHistogram(bmp)
                    bmp to hist
                }
                _editorState.update { current ->
                    if (current.originalBitmap === base) {
                        current.copy(
                            renderedBitmap = rendered,
                            luminanceHistogram = histogram
                        )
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

    fun openPhoto(source: PhotoSource, initialTab: EditorToolTab = EditorToolTab.FILTERS) {
        loadJob?.cancel()
        aiJob?.cancel()
        pendingUndoBaseline = null
        _exportState.value = ExportUiState.Idle
        _aiState.value = AiUiState.Idle

        _editorState.update {
            it.copy(
                source = source,
                originalBitmap = null,
                renderedBitmap = null,
                isLoadingImage = true,
                errorMessageRes = null,
                toastMessageRes = null,
                editState = PhotoEditState(),
                undoStack = emptyList(),
                redoStack = emptyList(),
                activeTab = initialTab,
                selectedAdjustment = AdjustmentType.EXPOSURE,
                selectedLayerId = null,
                activeProjectId = null,
                activeProjectTitle = null,
                activeTemplateId = null,
                isComparingOriginal = false,
                isSplitCompareMode = false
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

            val (thumbs, histogram) = withContext(Dispatchers.Default) {
                val t = FilterPreset.entries.associateWith { preset ->
                    PhotoProcessor.generateFilterThumbnail(loaded, preset, thumbWidth = 128)
                }
                val h = PhotoProcessor.computeLuminanceHistogram(loaded)
                t to h
            }

            _editorState.update {
                it.copy(
                    originalBitmap = loaded,
                    renderedBitmap = loaded,
                    filterThumbnails = thumbs,
                    luminanceHistogram = histogram,
                    isLoadingImage = false
                )
            }
        }
    }

    fun openSavedProject(project: SavedProjectSummary) {
        loadJob?.cancel()
        aiJob?.cancel()
        pendingUndoBaseline = null
        _exportState.value = ExportUiState.Idle
        _aiState.value = AiUiState.Idle

        val restoredEdit = EditStateSerializer.fromJson(project.editStateJson)
        val source = PhotoSource.ContentUri(Uri.fromFile(File(project.workingImagePath)).toString())

        _editorState.update {
            it.copy(
                source = source,
                originalBitmap = null,
                renderedBitmap = null,
                isLoadingImage = true,
                errorMessageRes = null,
                toastMessageRes = null,
                editState = restoredEdit,
                undoStack = emptyList(),
                redoStack = emptyList(),
                activeTab = if (restoredEdit.layers.isNotEmpty()) EditorToolTab.LAYERS else EditorToolTab.FILTERS,
                selectedAdjustment = AdjustmentType.EXPOSURE,
                selectedLayerId = restoredEdit.layers.lastOrNull()?.id,
                activeProjectId = project.id,
                activeProjectTitle = project.title,
                activeTemplateId = project.activeTemplateId,
                isComparingOriginal = false,
                isSplitCompareMode = false
            )
        }

        loadJob = viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                PhotoProcessor.loadBitmapFromFilePath(project.workingImagePath, maxDimension = 1080)
            }
            if (loaded == null) {
                _editorState.update {
                    it.copy(
                        isLoadingImage = false,
                        errorMessageRes = R.string.error_load_image
                    )
                }
                return@launch
            }

            val (thumbs, histogram) = withContext(Dispatchers.Default) {
                val t = FilterPreset.entries.associateWith { preset ->
                    PhotoProcessor.generateFilterThumbnail(loaded, preset, thumbWidth = 128)
                }
                val h = PhotoProcessor.computeLuminanceHistogram(loaded)
                t to h
            }

            _editorState.update {
                it.copy(
                    originalBitmap = loaded,
                    renderedBitmap = loaded,
                    filterThumbnails = thumbs,
                    luminanceHistogram = histogram,
                    isLoadingImage = false
                )
            }
            scheduleRender()
        }
    }

    fun saveCurrentProject(customTitle: String? = null) {
        val snapshot = _editorState.value
        val base = snapshot.originalBitmap ?: return
        val preview = snapshot.renderedBitmap ?: base
        if (snapshot.isSavingProject) return

        _editorState.update { it.copy(isSavingProject = true) }
        viewModelScope.launch {
            runCatching {
                val localizedCtx = LocaleHelper.wrapContext(appContext)
                val timeLabel = SimpleDateFormat("MMM dd HH:mm", Locale.getDefault()).format(Date())
                val resolvedTitle = customTitle?.trim()?.takeIf { it.isNotEmpty() }
                    ?: snapshot.activeProjectTitle
                    ?: "${localizedCtx.getString(R.string.project_default_title)} • $timeLabel"

                val saved = projectRepository.saveProject(
                    existingProjectId = snapshot.activeProjectId,
                    title = resolvedTitle,
                    baseBitmap = base,
                    previewBitmap = preview,
                    editState = snapshot.editState,
                    activeTemplateId = snapshot.activeTemplateId
                )
                _editorState.update {
                    it.copy(
                        activeProjectId = saved.id,
                        activeProjectTitle = saved.title,
                        isSavingProject = false,
                        toastMessageRes = R.string.project_saved_toast
                    )
                }
            }.onFailure {
                _editorState.update {
                    it.copy(
                        isSavingProject = false,
                        errorMessageRes = R.string.error_load_image
                    )
                }
            }
        }
    }

    fun deleteSavedProject(projectId: String) {
        viewModelScope.launch {
            projectRepository.deleteProject(projectId)
            _editorState.update { current ->
                if (current.activeProjectId == projectId) current.copy(activeProjectId = null) else current
            }
        }
    }

    fun clearError() {
        _editorState.update { it.copy(errorMessageRes = null) }
    }

    fun clearToast() {
        _editorState.update { it.copy(toastMessageRes = null) }
    }

    fun clearAiState() {
        _aiState.value = AiUiState.Idle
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

    fun toggleSplitCompare() {
        _editorState.update { it.copy(isSplitCompareMode = !it.isSplitCompareMode) }
    }

    fun applyLocalAutoEnhance() {
        val base = _editorState.value.originalBitmap ?: return
        viewModelScope.launch {
            val computed = withContext(Dispatchers.Default) {
                PhotoProcessor.computeAutoEnhanceAdjustments(base)
            }
            val current = _editorState.value.editState
            val merged = current.adjustments.toMutableMap().apply {
                putAll(computed)
            }
            commitEditState(current.copy(adjustments = merged))
            _editorState.update { it.copy(toastMessageRes = R.string.toast_auto_fix_applied) }
        }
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
        val newRect = computeAspectCropRect(current, baseBitmap, aspectRatio)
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

    // --- Layers (Text & Sticker Badges) ---

    fun addTextLayer(defaultText: String) {
        val current = _editorState.value.editState
        val newItem = LayerItem(
            id = UUID.randomUUID().toString(),
            kind = LayerKind.TEXT,
            text = defaultText
        )
        commitEditState(current.copy(layers = current.layers + newItem))
        _editorState.update { it.copy(selectedLayerId = newItem.id) }
    }

    fun addStickerBadge(preset: RegisteredStickerPreset, labelText: String) {
        val current = _editorState.value.editState
        val newItem = LayerItem(
            id = UUID.randomUUID().toString(),
            kind = LayerKind.BADGE_STICKER,
            text = labelText,
            xNorm = 0.5f,
            yNorm = 0.22f,
            fontScale = 0.88f,
            colorIndex = preset.colorIndex,
            bgColorIndex = preset.bgColorIndex,
            hasBackdrop = true
        )
        commitEditState(current.copy(layers = current.layers + newItem))
        _editorState.update { it.copy(selectedLayerId = newItem.id) }
    }

    fun addWatermarkLayer(watermarkText: String) {
        val current = _editorState.value.editState
        val newItem = LayerItem(
            id = UUID.randomUUID().toString(),
            kind = LayerKind.TEXT,
            text = watermarkText,
            xNorm = 0.78f,
            yNorm = 0.90f,
            fontScale = 0.68f,
            colorIndex = 0,
            fontStyle = com.example.model.TextFontStyle.MONO,
            hasBackdrop = false,
            opacity = 0.72f
        )
        commitEditState(current.copy(layers = current.layers + newItem))
        _editorState.update { it.copy(selectedLayerId = newItem.id) }
    }

    fun selectLayer(id: String?) {
        _editorState.update { it.copy(selectedLayerId = id) }
    }

    fun updateSelectedLayer(transform: (LayerItem) -> LayerItem) {
        val selectedId = _editorState.value.selectedLayerId ?: return
        val current = _editorState.value.editState
        val updated = current.layers.map { item ->
            if (item.id == selectedId) transform(item) else item
        }
        commitEditState(current.copy(layers = updated))
    }

    fun moveLayerLive(id: String, xNorm: Float, yNorm: Float) {
        beginGestureEdit()
        val current = _editorState.value.editState
        val updated = current.layers.map { item ->
            if (item.id == id && !item.isLocked) {
                item.copy(
                    xNorm = xNorm.coerceIn(0.08f, 0.92f),
                    yNorm = yNorm.coerceIn(0.08f, 0.92f)
                )
            } else {
                item
            }
        }
        updateEditStateLive(current.copy(layers = updated))
    }

    fun moveLayerUp(id: String) {
        val current = _editorState.value.editState
        val list = current.layers.toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        if (idx < 0 || idx >= list.lastIndex) return
        val moved = list.removeAt(idx)
        list.add(idx + 1, moved)
        commitEditState(current.copy(layers = list))
    }

    fun moveLayerDown(id: String) {
        val current = _editorState.value.editState
        val list = current.layers.toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        if (idx <= 0) return
        val moved = list.removeAt(idx)
        list.add(idx - 1, moved)
        commitEditState(current.copy(layers = list))
    }

    fun duplicateLayer(id: String) {
        val current = _editorState.value.editState
        val original = current.layers.firstOrNull { it.id == id } ?: return
        val copyItem = original.copy(
            id = UUID.randomUUID().toString(),
            xNorm = (original.xNorm + 0.05f).coerceIn(0.08f, 0.92f),
            yNorm = (original.yNorm + 0.05f).coerceIn(0.08f, 0.92f),
            isLocked = false
        )
        commitEditState(current.copy(layers = current.layers + copyItem))
        _editorState.update { it.copy(selectedLayerId = copyItem.id) }
    }

    fun toggleLayerVisibility(id: String) {
        val current = _editorState.value.editState
        val updated = current.layers.map { item ->
            if (item.id == id) item.copy(isVisible = !item.isVisible) else item
        }
        commitEditState(current.copy(layers = updated))
    }

    fun toggleLayerLock(id: String) {
        val current = _editorState.value.editState
        val updated = current.layers.map { item ->
            if (item.id == id) item.copy(isLocked = !item.isLocked) else item
        }
        commitEditState(current.copy(layers = updated))
    }

    fun removeLayer(id: String) {
        val current = _editorState.value.editState
        val remaining = current.layers.filterNot { it.id == id }
        commitEditState(current.copy(layers = remaining))
        _editorState.update { state ->
            val nextSelected = if (state.selectedLayerId == id) remaining.lastOrNull()?.id else state.selectedLayerId
            state.copy(selectedLayerId = nextSelected)
        }
    }

    // --- Design Studio Templates ---

    fun applyDesignTemplate(
        template: RegisteredDesignTemplate,
        headline: String,
        offerTag: String,
        ctaText: String
    ) {
        val current = _editorState.value.editState
        val baseBitmap = _editorState.value.originalBitmap
        val ratioRect = computeAspectCropRect(current, baseBitmap, template.id.aspectRatio)
        val starterLayers = template.buildStarterLayers(headline, offerTag, ctaText)
        val next = current.copy(
            aspectRatio = template.id.aspectRatio,
            cropRect = ratioRect,
            frameStyle = template.id.frameStyle,
            filter = template.id.filterPreset,
            filterIntensity = 82f,
            layers = starterLayers
        )
        commitEditState(next)
        _editorState.update {
            it.copy(
                activeTemplateId = template.id.name,
                selectedLayerId = starterLayers.firstOrNull()?.id
            )
        }
    }

    // --- AI Studio (Firebase AI Logic) ---

    fun runAiSmartTone() {
        val base = _editorState.value.originalBitmap ?: return
        aiJob?.cancel()
        _aiState.value = AiUiState.Loading(R.string.ai_smart_tone)
        aiJob = viewModelScope.launch {
            runCatching {
                val inputBitmap = withContext(Dispatchers.Default) {
                    val currentState = _editorState.value.editState
                    currentState.aiBaseOverridePath?.let { path ->
                        PhotoProcessor.loadBitmapFromFilePath(path, maxDimension = 1024)
                    } ?: base
                }
                aiPhotoRepository.suggestSmartTone(inputBitmap)
            }.onSuccess { suggested ->
                val current = _editorState.value.editState
                val merged = current.adjustments.toMutableMap().apply {
                    putAll(suggested)
                }
                commitEditState(current.copy(adjustments = merged))
                _aiState.value = AiUiState.Success(R.string.ai_done_badge)
            }.onFailure { error ->
                _aiState.value = AiUiState.Error(formatAiError(error))
            }
        }
    }

    fun runAiImageAction(action: AiActionType, customPrompt: String) {
        val base = _editorState.value.originalBitmap ?: return
        aiJob?.cancel()
        _aiState.value = AiUiState.Loading(action.labelRes)

        val currentEdit = _editorState.value.editState
        val projectSeed = _editorState.value.activeProjectId ?: UUID.randomUUID().toString()

        aiJob = viewModelScope.launch {
            runCatching {
                val inputForAi = withContext(Dispatchers.Default) {
                    PhotoProcessor.renderPreview(
                        context = appContext,
                        sourceBitmap = base,
                        editState = currentEdit,
                        applyCrop = true,
                        applyOverlays = false
                    )
                }
                val resultBitmap = aiPhotoRepository.applyAiImageEdit(
                    inputBitmap = inputForAi,
                    action = action,
                    customPrompt = customPrompt
                )
                val savedPath = projectRepository.saveAiBitmapVersion(projectSeed, resultBitmap)
                if (inputForAi !== base) inputForAi.recycle()
                savedPath
            }.onSuccess { savedPath ->
                val next = _editorState.value.editState.copy(
                    aiBaseOverridePath = savedPath,
                    quarterTurns = 0,
                    straightenAngle = 0f,
                    flipHorizontal = false,
                    flipVertical = false,
                    cropRect = NormalizedCropRect()
                )
                commitEditState(next)
                _aiState.value = AiUiState.Success(R.string.ai_done_badge)
            }.onFailure { error ->
                _aiState.value = AiUiState.Error(formatAiError(error))
            }
        }
    }

    private fun formatAiError(error: Throwable): String {
        val localized = LocaleHelper.wrapContext(appContext)
        val raw = error.localizedMessage.orEmpty()
        return when {
            error is java.net.UnknownHostException || error is java.net.ConnectException ->
                localized.getString(R.string.ai_error_network)
            raw.contains("Default FirebaseApp is not initialized", ignoreCase = true) ->
                localized.getString(R.string.ai_error_firebase_unconfigured)
            raw.isNotBlank() -> raw
            else -> localized.getString(R.string.error_load_image)
        }
    }

    // --- Frames & Undo/Redo ---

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
                redoStack = (it.redoStack + state.editState).takeLast(30),
                selectedLayerId = if (previous.layers.any { l -> l.id == it.selectedLayerId }) {
                    it.selectedLayerId
                } else {
                    previous.layers.lastOrNull()?.id
                }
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
                redoStack = it.redoStack.dropLast(1),
                selectedLayerId = if (next.layers.any { l -> l.id == it.selectedLayerId }) {
                    it.selectedLayerId
                } else {
                    next.layers.lastOrNull()?.id
                }
            )
        }
        scheduleRender()
    }

    fun resetAllEdits() {
        val current = _editorState.value.editState
        if (!current.hasEdits) return
        commitEditState(PhotoEditState())
        _editorState.update { it.copy(selectedLayerId = null, activeTemplateId = null) }
    }

    fun resetExportState() {
        _exportState.value = ExportUiState.Idle
    }

    fun exportPhoto(format: ExportFormat, quality: Int, maxDimension: Int = 3072) {
        val source = _editorState.value.source ?: return
        val editState = _editorState.value.editState
        _exportState.value = ExportUiState.Exporting

        viewModelScope.launch {
            val outcome = PhotoProcessor.exportEditedPhoto(
                context = appContext,
                source = source,
                editState = editState,
                format = format,
                quality = quality,
                maxDimension = maxDimension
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

    fun setLanguage(language: StudioLanguage) {
        LocaleHelper.saveLanguageSync(appContext, language)
        viewModelScope.launch { settingsRepository.setLanguage(language) }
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

    private fun computeAspectCropRect(
        state: PhotoEditState,
        baseBitmap: Bitmap?,
        aspectRatio: CropAspectRatio
    ): NormalizedCropRect {
        return if (aspectRatio == CropAspectRatio.FREE || aspectRatio == CropAspectRatio.ORIGINAL) {
            NormalizedCropRect()
        } else {
            val targetRatio = aspectRatio.ratio ?: 1f
            val imgW = baseBitmap?.width?.toFloat() ?: 1f
            val imgH = baseBitmap?.height?.toFloat() ?: 1f
            val swapped = state.quarterTurns % 2 == 1
            val currentAspect = if (swapped) imgH / imgW else imgW / imgH
            computeCenteredAspectCrop(currentAspect, targetRatio)
        }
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
