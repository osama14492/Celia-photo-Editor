package com.example

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.model.EditorToolTab
import com.example.model.PhotoSource
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.ExportScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioHomeScreen
import com.example.ui.theme.CeliaPhotoEditorTheme
import com.example.util.LocaleHelper
import com.example.util.StudioLanguage
import com.example.viewmodel.StudioViewModel
import java.io.File

const val ROUTE_STUDIO_HOME = "studio_home"
const val ROUTE_EDITOR = "editor"
const val ROUTE_EXPORT = "export"
const val ROUTE_SETTINGS = "settings"

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        LocaleHelper.buildOverrideConfiguration(newBase)?.let { config ->
            runCatching { applyOverrideConfiguration(config) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            val viewModel: StudioViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val savedProjects by viewModel.savedProjects.collectAsStateWithLifecycle()
            val editorState by viewModel.editorState.collectAsStateWithLifecycle()
            val exportState by viewModel.exportState.collectAsStateWithLifecycle()
            val aiState by viewModel.aiState.collectAsStateWithLifecycle()
            val navController = rememberNavController()

            val localizedContext = remember(settings.language) {
                LocaleHelper.localizedContext(this@MainActivity, settings.language)
            }
            val layoutDirection = remember(settings.language, localizedContext) {
                if (LocaleHelper.isRtl(localizedContext, settings.language)) {
                    LayoutDirection.Rtl
                } else {
                    LayoutDirection.Ltr
                }
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedContext.resources.configuration,
                LocalLayoutDirection provides layoutDirection
            ) {
                val context = LocalContext.current

                val photoPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickVisualMedia()
                ) { uri ->
                    if (uri != null) {
                        viewModel.openPhoto(PhotoSource.ContentUri(uri.toString()))
                        navController.navigate(ROUTE_EDITOR) {
                            launchSingleTop = true
                        }
                    }
                }

                val cameraLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.TakePicture()
                ) { success ->
                    val captureUri = viewModel.getLastCameraUri()
                    if (success && captureUri != null) {
                        viewModel.openPhoto(PhotoSource.ContentUri(captureUri.toString()))
                        navController.navigate(ROUTE_EDITOR) {
                            launchSingleTop = true
                        }
                    }
                }

                LaunchedEffect(editorState.errorMessageRes, context) {
                    val msgRes = editorState.errorMessageRes
                    if (msgRes != null) {
                        Toast.makeText(context, context.getString(msgRes), Toast.LENGTH_SHORT).show()
                        viewModel.clearError()
                    }
                }

                LaunchedEffect(editorState.toastMessageRes, context) {
                    val toastRes = editorState.toastMessageRes
                    if (toastRes != null) {
                        Toast.makeText(context, context.getString(toastRes), Toast.LENGTH_SHORT).show()
                        viewModel.clearToast()
                    }
                }

                CeliaPhotoEditorTheme(themeMode = settings.themeMode) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_STUDIO_HOME
                    ) {
                    composable(ROUTE_STUDIO_HOME) {
                        val applyLanguage: (StudioLanguage) -> Unit = { language ->
                            viewModel.setLanguage(language)
                            LocaleHelper.switchLanguage(this@MainActivity, this@MainActivity, language)
                        }
                        StudioHomeScreen(
                            recentExports = settings.recentExports,
                            savedProjects = savedProjects,
                            currentLanguage = settings.language,
                            onSwitchLanguage = applyLanguage,
                            onPickPhoto = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onTakePhoto = {
                                runCatching {
                                    val uri = viewModel.createCameraCaptureUri()
                                    cameraLauncher.launch(uri)
                                }.onFailure {
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.error_camera_launch),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            onOpenDesignStudio = {
                                viewModel.openPhoto(
                                    source = PhotoSource.SampleDrawable(
                                        R.drawable.img_studio_hero,
                                        R.string.sample_alpine
                                    ),
                                    initialTab = EditorToolTab.DESIGN
                                )
                                navController.navigate(ROUTE_EDITOR) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenSample = { sample ->
                                viewModel.openPhoto(sample)
                                navController.navigate(ROUTE_EDITOR) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenProject = { project ->
                                viewModel.openSavedProject(project)
                                navController.navigate(ROUTE_EDITOR) {
                                    launchSingleTop = true
                                }
                            },
                            onDeleteProject = { project ->
                                viewModel.deleteSavedProject(project.id)
                            },
                            onOpenRecent = { item ->
                                val fileUri = Uri.fromFile(File(item.previewPath)).toString()
                                viewModel.openPhoto(PhotoSource.ContentUri(fileUri))
                                navController.navigate(ROUTE_EDITOR) {
                                    launchSingleTop = true
                                }
                            },
                            onDeleteRecent = { item ->
                                viewModel.removeRecentExport(item.id)
                            },
                            onOpenSettings = {
                                navController.navigate(ROUTE_SETTINGS) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }

                    composable(ROUTE_EDITOR) {
                        EditorScreen(
                            uiState = editorState,
                            aiState = aiState,
                            defaultShowGrid = settings.showRuleOfThirdsGrid,
                            onBackConfirmed = {
                                navController.popBackStack()
                            },
                            onSaveProject = { customTitle ->
                                viewModel.saveCurrentProject(customTitle)
                            },
                            onExportClick = {
                                viewModel.resetExportState()
                                navController.navigate(ROUTE_EXPORT) {
                                    launchSingleTop = true
                                }
                            },
                            onUndo = viewModel::undo,
                            onRedo = viewModel::redo,
                            onResetAll = viewModel::resetAllEdits,
                            onSelectTab = viewModel::selectTab,
                            onToggleGrid = { viewModel.toggleGridOverlay(settings.showRuleOfThirdsGrid) },
                            onCompareChange = viewModel::setComparingOriginal,
                            onToggleSplitCompare = viewModel::toggleSplitCompare,
                            onSelectFilter = viewModel::applyFilter,
                            onFilterIntensityChange = viewModel::updateFilterIntensityLive,
                            onSelectAdjustment = viewModel::selectAdjustment,
                            onAdjustmentChange = viewModel::updateAdjustmentLive,
                            onResetSingleAdjustment = viewModel::resetSingleAdjustment,
                            onAutoEnhance = viewModel::applyLocalAutoEnhance,
                            onRotateLeft = viewModel::rotateLeft,
                            onRotateRight = viewModel::rotateRight,
                            onFlipH = viewModel::toggleFlipHorizontal,
                            onFlipV = viewModel::toggleFlipVertical,
                            onStraightenChange = viewModel::updateStraightenLive,
                            onSelectAspectRatio = viewModel::selectAspectRatio,
                            onCropRectChange = viewModel::updateCropRectLive,
                            onResetCrop = viewModel::resetCrop,
                            onAddTextLayer = viewModel::addTextLayer,
                            onAddWatermark = viewModel::addWatermarkLayer,
                            onAddStickerBadge = viewModel::addStickerBadge,
                            onSelectLayer = viewModel::selectLayer,
                            onUpdateSelectedLayer = viewModel::updateSelectedLayer,
                            onMoveLayerLive = viewModel::moveLayerLive,
                            onMoveLayerUp = viewModel::moveLayerUp,
                            onMoveLayerDown = viewModel::moveLayerDown,
                            onDuplicateLayer = viewModel::duplicateLayer,
                            onToggleLayerVisibility = viewModel::toggleLayerVisibility,
                            onToggleLayerLock = viewModel::toggleLayerLock,
                            onRemoveLayer = viewModel::removeLayer,
                            onRunAiSmartTone = viewModel::runAiSmartTone,
                            onRunAiImageAction = viewModel::runAiImageAction,
                            onDismissAiStatus = viewModel::clearAiState,
                            onApplyDesignTemplate = viewModel::applyDesignTemplate,
                            onSelectFrame = viewModel::selectFrameStyle,
                            onFrameThicknessChange = viewModel::updateFrameThicknessLive,
                            onGestureEnd = viewModel::endGestureEdit
                        )
                    }

                    composable(ROUTE_EXPORT) {
                        ExportScreen(
                            previewBitmap = editorState.renderedBitmap ?: editorState.originalBitmap,
                            defaultFormat = settings.defaultExportFormat,
                            defaultQuality = settings.defaultExportQuality,
                            exportState = exportState,
                            onBack = {
                                viewModel.resetExportState()
                                navController.popBackStack()
                            },
                            onExport = { format, quality, maxDim ->
                                viewModel.exportPhoto(format, quality, maxDim)
                            },
                            onWriteExportToUri = viewModel::writeCurrentExportToUri,
                            onDoneToStudio = {
                                viewModel.resetExportState()
                                navController.popBackStack(ROUTE_STUDIO_HOME, inclusive = false)
                            }
                        )
                    }

                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            onBack = { navController.popBackStack() },
                            onSelectLanguage = { language ->
                                viewModel.setLanguage(language)
                                LocaleHelper.switchLanguage(this@MainActivity, this@MainActivity, language)
                            },
                            onSelectTheme = viewModel::setThemeMode,
                            onSelectExportFormat = viewModel::setDefaultExportFormat,
                            onSelectExportQuality = viewModel::setDefaultExportQuality,
                            onToggleGrid = viewModel::setShowGridSetting,
                            onClearHistory = viewModel::clearRecentExportsHistory
                        )
                    }
                }
            }
            }
        }
    }
}
