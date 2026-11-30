package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.SportsGolf
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.GolfTipsRepository
import com.example.ai.SwingCoachRepository
import com.example.ai.SwingImageRepository
import com.example.ai.configureAppCheck
import com.example.auth.GoogleAuthHelper
import com.example.data.FirestoreSwingRepository
import com.example.data.LocationAndCoursesRepository
import com.example.ui.AppScreen
import com.example.ui.CompareSlot
import com.example.ui.SwingStudioViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.chat.CoachChatBottomSheet
import com.example.ui.compare.ComparisonScreen
import com.example.ui.home.HomeScreen
import com.example.ui.imagegen.ImageStudioBottomSheet
import com.example.ui.map.CourseMapScreen
import com.example.ui.range.RangeTrackerScreen
import com.example.ui.studio.StudioScreen
import com.example.ui.theme.FairwayEmerald
import com.example.ui.theme.PineObsidian
import com.example.ui.theme.PineSurfaceElevated
import com.example.ui.theme.SwingPlaneTheme
import com.example.ui.three_d.Swing3DScreen
import com.example.ui.tips.GolfTipsScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private data class TopLevelTab(
    val screen: AppScreen,
    val labelRes: Int,
    val icon: ImageVector,
    val testTag: String,
)

private val TOP_LEVEL_TABS = listOf(
    TopLevelTab(AppScreen.Home, R.string.tab_studio, Icons.Filled.SportsGolf, "nav_tab_studio"),
    TopLevelTab(AppScreen.CourseMap, R.string.tab_nearby_courses, Icons.Filled.Map, "nav_tab_nearby_courses"),
    TopLevelTab(AppScreen.RangeTracker, R.string.tab_shot_tracker, Icons.Filled.Radar, "nav_tab_shot_tracker"),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or Firebase operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val repository = FirestoreSwingRepository(applicationContext)
        val coachRepository = SwingCoachRepository()
        val imageRepository = SwingImageRepository()
        val golfTipsRepository = GolfTipsRepository()
        val locationRepository = LocationAndCoursesRepository(applicationContext)

        setContent {
            SwingPlaneTheme(darkTheme = true) {
                SwingPlaneAuthGate(
                    repository = repository,
                    coachRepository = coachRepository,
                    imageRepository = imageRepository,
                    golfTipsRepository = golfTipsRepository,
                    locationRepository = locationRepository,
                )
            }
        }
    }
}

@Composable
private fun SwingPlaneAuthGate(
    repository: FirestoreSwingRepository,
    coachRepository: SwingCoachRepository,
    imageRepository: SwingImageRepository,
    golfTipsRepository: GolfTipsRepository,
    locationRepository: LocationAndCoursesRepository,
) {
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val signedInUser = currentUser
    if (signedInUser == null) {
        AuthScreen()
    } else {
        val uid = signedInUser.uid
        key(uid) {
            val vm: SwingStudioViewModel = viewModel(
                key = uid,
                factory = remember(uid) {
                    SwingStudioViewModel.Factory(
                        userId = uid,
                        repository = repository,
                        coachRepository = coachRepository,
                        imageRepository = imageRepository,
                        golfTipsRepository = golfTipsRepository,
                        locationRepository = locationRepository,
                    )
                },
            )
            SwingPlaneRoot(
                userDisplayName = signedInUser.displayName ?: signedInUser.email,
                viewModel = vm,
            )
        }
    }
}

@Composable
private fun SwingPlaneRoot(
    userDisplayName: String?,
    viewModel: SwingStudioViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val practiceSpots by viewModel.practiceSpots.collectAsStateWithLifecycle()
    val rangeShots by viewModel.rangeShots.collectAsStateWithLifecycle()
    val syncError by viewModel.syncError.collectAsStateWithLifecycle()
    val homeFilter by viewModel.homeFilter.collectAsStateWithLifecycle()
    val isImporting by viewModel.isImporting.collectAsStateWithLifecycle()
    val studioState by viewModel.studioState.collectAsStateWithLifecycle()
    val compareState by viewModel.compareState.collectAsStateWithLifecycle()
    val chatState by viewModel.chatState.collectAsStateWithLifecycle()
    val imageStudioState by viewModel.imageStudioState.collectAsStateWithLifecycle()
    val golfTipsState by viewModel.golfTipsState.collectAsStateWithLifecycle()
    val nearbyCoursesState by viewModel.nearbyCoursesState.collectAsStateWithLifecycle()
    val rangeTrackerState by viewModel.rangeTrackerState.collectAsStateWithLifecycle()

    var pendingCompareSlot by remember { mutableStateOf<CompareSlot?>(null) }

    // Zero-permission Android Photo Picker for single swing import
    val singleVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.importVideoUri(uri)
        }
    }

    // Zero-permission Android Photo Picker for side-by-side comparison slot upload
    val compareVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val slot = pendingCompareSlot
        pendingCompareSlot = null
        if (uri != null && slot != null) {
            viewModel.importCompareVideoUri(slot, uri)
        }
    }

    // Zero-permission Android Photo Picker for AI Image Studio editing
    val imageEditPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.setImageStudioSourceFromUri(context, uri)
        }
    }

    // Zero-permission system video camera capture via FileProvider
    val videoCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo(),
    ) { success ->
        viewModel.onRecordingCompleted(success)
    }

    val isTopLevelTab = currentScreen == AppScreen.Home ||
        currentScreen == AppScreen.CourseMap ||
        currentScreen == AppScreen.RangeTracker

    fun navigateTopTab(target: AppScreen) {
        when (target) {
            AppScreen.Home -> viewModel.navigateHome()
            AppScreen.CourseMap -> viewModel.openCourseMap()
            AppScreen.RangeTracker -> viewModel.openRangeTracker()
            else -> Unit
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = isTopLevelTab && maxWidth >= 720.dp

        Scaffold(
            containerColor = PineObsidian,
            bottomBar = {
                if (isTopLevelTab && !useNavRail) {
                    NavigationBar(
                        containerColor = PineSurfaceElevated,
                        tonalElevation = 0.dp,
                    ) {
                        TOP_LEVEL_TABS.forEach { tab ->
                            val selected = currentScreen == tab.screen
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.screen) },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 1,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = PineObsidian,
                                    selectedTextColor = FairwayEmerald,
                                    indicatorColor = FairwayEmerald,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding()),
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = PineSurfaceElevated,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        TOP_LEVEL_TABS.forEach { tab ->
                            val selected = currentScreen == tab.screen
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.screen) },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = PineObsidian,
                                    selectedTextColor = FairwayEmerald,
                                    indicatorColor = FairwayEmerald,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (currentScreen) {
                        AppScreen.Home -> {
                            HomeScreen(
                                userDisplayName = userDisplayName,
                                sessions = sessions,
                                savedSpotsCount = practiceSpots.size,
                                activeFilter = homeFilter,
                                isImporting = isImporting,
                                syncErrorMessage = syncError,
                                onFilterSelected = viewModel::setHomeFilter,
                                onImportVideoClick = {
                                    singleVideoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                                    )
                                },
                                onRecordSwingClick = {
                                    val uri = viewModel.prepareRecordingUri()
                                    videoCaptureLauncher.launch(uri)
                                },
                                onOpenCompareMode = { viewModel.openCompareMode(seedFromCurrentStudio = false) },
                                onOpenCoachChat = viewModel::openCoachChat,
                                onOpenImageStudio = viewModel::openImageStudio,
                                onOpenSwing3D = viewModel::openSwing3D,
                                onOpenCourseMap = viewModel::openCourseMap,
                                onOpenGolfTips = viewModel::openGolfTips,
                                onSignOutClick = {
                                    scope.launch { GoogleAuthHelper.signOut(context) }
                                },
                                onLaunchPractice = viewModel::launchPracticeSession,
                                onOpenSession = viewModel::openSession,
                                onDeleteSession = viewModel::deleteSession,
                            )
                        }

                        AppScreen.CourseMap -> {
                            CourseMapScreen(
                                nearbyState = nearbyCoursesState,
                                savedSpots = practiceSpots,
                                syncErrorMessage = syncError,
                                onLocateAndSearch = viewModel::locateAndSearchNearbyCourses,
                                onAddSpot = viewModel::addPracticeSpot,
                                onDeleteSpot = viewModel::deletePracticeSpot,
                                onTrackShotsAtLocation = { name, lat, lng ->
                                    viewModel.openRangeTracker(rangeName = name, teeLat = lat, teeLng = lng)
                                },
                            )
                        }

                        AppScreen.RangeTracker -> {
                            RangeTrackerScreen(
                                state = rangeTrackerState,
                                shots = rangeShots,
                                onStartSensors = viewModel::startRangeSensors,
                                onStopSensors = viewModel::stopRangeSensors,
                                onLockTeeHere = viewModel::lockTeeAtCurrentGps,
                                onLockTargetCompass = viewModel::lockTargetBearingFromCompass,
                                onSelectClub = viewModel::selectRangeClub,
                                onSelectShape = viewModel::selectRangeShape,
                                onLogShotFromMapTap = viewModel::logRangeShotFromMapTap,
                                onLogShotAtCurrentGps = viewModel::logRangeShotAtCurrentGps,
                                onDeleteShot = viewModel::deleteRangeShot,
                            )
                        }

                        AppScreen.Studio -> {
                            StudioScreen(
                                state = studioState,
                                onBack = viewModel::navigateHome,
                                onTogglePlay = viewModel::togglePlayPause,
                                onSeek = viewModel::seekTo,
                                onStepFrame = viewModel::stepFrame,
                                onSelectSpeed = viewModel::setPlaybackSpeed,
                                onVideoPositionUpdated = viewModel::onVideoPositionUpdated,
                                onVideoDurationKnown = viewModel::onVideoDurationKnown,
                                onVideoAspectRatioKnown = viewModel::onVideoAspectRatioKnown,
                                onSeekConsumed = viewModel::consumeSeekRequest,
                                onSelectTool = viewModel::selectTool,
                                onSelectColor = viewModel::selectColor,
                                onCycleStrokeWidth = viewModel::cycleStrokeWidth,
                                onToggleDashed = viewModel::toggleDashed,
                                onToggleOverlaysVisible = viewModel::toggleOverlaysVisible,
                                onAddAnnotation = viewModel::addAnnotation,
                                onUpdateAnnotation = viewModel::updateAnnotation,
                                onSelectAnnotation = viewModel::selectAnnotation,
                                onAnglePointTapped = viewModel::onAnglePointTapped,
                                onDeleteSelected = viewModel::deleteSelectedAnnotation,
                                onClearAll = viewModel::clearAllAnnotations,
                                onUndo = viewModel::undo,
                                onRedo = viewModel::redo,
                                onApplyPreset = viewModel::applyPreset,
                                onSaveDetails = viewModel::updateSessionDetails,
                                onAddBookmark = viewModel::addBookmark,
                                onRemoveBookmark = viewModel::removeBookmark,
                                onExportSnapshot = {
                                    viewModel.exportAnnotatedSnapshot { snapshotUri ->
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "image/png"
                                            putExtra(Intent.EXTRA_STREAM, snapshotUri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Share Swing Analysis"))
                                    }
                                },
                                onOpenCompare = { viewModel.openCompareMode(seedFromCurrentStudio = true) },
                                onOpenCoachChat = viewModel::openCoachChat,
                                onClearStatusMessage = viewModel::clearStatusMessage,
                            )
                        }

                        AppScreen.Compare -> {
                            ComparisonScreen(
                                state = compareState,
                                savedSessions = sessions,
                                onBack = viewModel::navigateHome,
                                onSelectActiveSlot = viewModel::setCompareActiveSlot,
                                onUploadVideoForSlot = { slot ->
                                    pendingCompareSlot = slot
                                    compareVideoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                                    )
                                },
                                onLoadSavedSessionForSlot = viewModel::loadSessionIntoCompareSlot,
                                onLoadPracticeForSlot = viewModel::loadPracticeIntoCompareSlot,
                                onToggleSyncLock = viewModel::toggleCompareSyncLock,
                                onTogglePlay = viewModel::toggleComparePlayPause,
                                onSeekMaster = viewModel::seekCompareMaster,
                                onStepFrame = viewModel::stepCompareFrame,
                                onSelectSpeed = viewModel::setCompareSpeed,
                                onVideoPositionUpdated = viewModel::onCompareVideoPositionUpdated,
                                onVideoDurationKnown = viewModel::onCompareVideoDurationKnown,
                                onSeekConsumed = viewModel::consumeCompareSeekRequest,
                                onSelectTool = viewModel::selectCompareTool,
                                onSelectColor = viewModel::selectCompareColor,
                                onCycleStrokeWidth = viewModel::cycleCompareStrokeWidth,
                                onToggleDashed = viewModel::toggleCompareDashed,
                                onToggleOverlaysVisible = viewModel::toggleCompareOverlaysVisible,
                                onAddAnnotation = viewModel::addCompareAnnotation,
                                onUpdateAnnotation = viewModel::updateCompareAnnotation,
                                onSelectAnnotation = viewModel::selectCompareAnnotation,
                                onAnglePointTapped = viewModel::onCompareAnglePointTapped,
                                onDeleteSelected = viewModel::deleteCompareSelected,
                                onClearActivePane = viewModel::clearCompareActivePane,
                                onUndoActivePane = viewModel::undoCompareActivePane,
                                onRedoActivePane = viewModel::redoCompareActivePane,
                                onOpenCoachChat = viewModel::openCoachChat,
                                onClearStatusMessage = viewModel::clearCompareStatusMessage,
                            )
                        }

                        AppScreen.Swing3D -> {
                            Swing3DScreen(onBack = viewModel::navigateHome)
                        }

                        AppScreen.GolfTips -> {
                            GolfTipsScreen(
                                uiState = golfTipsState,
                                onGenerateTips = viewModel::generateGolfTips,
                                onAskCoachAboutTip = viewModel::askCoachAboutTip,
                                onBack = viewModel::navigateHome,
                            )
                        }
                    }
                }
            }
        }
    }

    if (chatState.isOpen) {
        CoachChatBottomSheet(
            messages = chatState.messages,
            streamingText = chatState.streamingText,
            isSending = chatState.isSending,
            errorMessage = chatState.errorMessage,
            modelMode = chatState.modelMode,
            canAttachCurrentFrame = currentScreen == AppScreen.Studio || currentScreen == AppScreen.Compare,
            isComparisonContext = currentScreen == AppScreen.Compare,
            onSelectModelMode = viewModel::selectCoachModelMode,
            onSendMessage = viewModel::sendCoachMessage,
            onResetChat = viewModel::resetCoachChat,
            onDismiss = viewModel::closeCoachChat,
        )
    }

    if (imageStudioState.isOpen) {
        ImageStudioBottomSheet(
            state = imageStudioState,
            canCaptureCurrentFrame = currentScreen == AppScreen.Studio && studioState.session != null,
            onPickPhoto = {
                imageEditPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            onCaptureCurrentFrame = viewModel::captureCurrentStudioFrameForImageEdit,
            onClearSourcePhoto = viewModel::clearImageStudioSource,
            onGenerateOrEdit = viewModel::generateOrEditSwingImage,
            onShareResult = {
                viewModel.shareGeneratedImage(context) { uri ->
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share AI Swing Visual"))
                }
            },
            onDismiss = viewModel::closeImageStudio,
        )
    }
}
