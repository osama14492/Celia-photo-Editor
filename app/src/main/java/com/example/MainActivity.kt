package com.example

import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.model.PhotoSource
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.ExportScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioHomeScreen
import com.example.ui.theme.CeliaPhotoEditorTheme
import com.example.viewmodel.StudioViewModel
import java.io.File

const val ROUTE_STUDIO_HOME = "studio_home"
const val ROUTE_EDITOR = "editor"
const val ROUTE_EXPORT = "export"
const val ROUTE_SETTINGS = "settings"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val viewModel: StudioViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val editorState by viewModel.editorState.collectAsStateWithLifecycle()
            val exportState by viewModel.exportState.collectAsStateWithLifecycle()
            val navController = rememberNavController()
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

            LaunchedEffect(editorState.errorMessageRes) {
                val msgRes = editorState.errorMessageRes
                if (msgRes != null) {
                    Toast.makeText(context, context.getString(msgRes), Toast.LENGTH_SHORT).show()
                    viewModel.clearError()
                }
            }

            CeliaPhotoEditorTheme(themeMode = settings.themeMode) {
                NavHost(
                    navController = navController,
                    startDestination = ROUTE_STUDIO_HOME
                ) {
                    composable(ROUTE_STUDIO_HOME) {
                        StudioHomeScreen(
                            recentExports = settings.recentExports,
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
                            onOpenSample = { sample ->
                                viewModel.openPhoto(sample)
                                navController.navigate(ROUTE_EDITOR) {
                                    launchSingleTop = true
                                }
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
                            defaultShowGrid = settings.showRuleOfThirdsGrid,
                            onBackConfirmed = {
                                navController.popBackStack()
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
                            onSelectFilter = viewModel::applyFilter,
                            onFilterIntensityChange = viewModel::updateFilterIntensityLive,
                            onSelectAdjustment = viewModel::selectAdjustment,
                            onAdjustmentChange = viewModel::updateAdjustmentLive,
                            onResetSingleAdjustment = viewModel::resetSingleAdjustment,
                            onRotateLeft = viewModel::rotateLeft,
                            onRotateRight = viewModel::rotateRight,
                            onFlipH = viewModel::toggleFlipHorizontal,
                            onFlipV = viewModel::toggleFlipVertical,
                            onStraightenChange = viewModel::updateStraightenLive,
                            onSelectAspectRatio = viewModel::selectAspectRatio,
                            onCropRectChange = viewModel::updateCropRectLive,
                            onResetCrop = viewModel::resetCrop,
                            onAddText = viewModel::addTextOverlay,
                            onSelectText = viewModel::selectTextOverlay,
                            onUpdateSelectedText = viewModel::updateSelectedText,
                            onMoveTextLive = viewModel::moveTextOverlayLive,
                            onRemoveSelectedText = viewModel::removeSelectedText,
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
                            onExport = viewModel::exportPhoto,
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
