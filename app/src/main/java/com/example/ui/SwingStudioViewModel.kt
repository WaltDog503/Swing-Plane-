package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.ChatMessage
import com.example.ai.CoachModelMode
import com.example.ai.GolfCorrectionTip
import com.example.ai.GolfTipsRepository
import com.example.ai.GolfTipsUiState
import com.example.ai.SwingCoachRepository
import com.example.ai.SwingImageRepository
import com.example.ai.SwingMistakeCategory
import com.example.data.FirestoreSwingRepository
import com.example.data.GpsFix
import com.example.data.LocationAndCoursesRepository
import com.example.model.AnnotationItem
import com.example.model.AnnotationType
import com.example.model.CameraAngle
import com.example.model.DrawingTool
import com.example.model.GolfClub
import com.example.model.GolfPresets
import com.example.model.NormalizedPoint
import com.example.model.PracticeSpot
import com.example.model.RangeShot
import com.example.model.ShotShape
import com.example.model.ShotTrackingMethod
import com.example.model.SwingBookmark
import com.example.model.SwingPreset
import com.example.model.SwingSession
import com.example.model.SwingSourceType
import com.example.ui.imagegen.ImageStudioUiState
import com.example.ui.map.NearbyCoursesUiState
import com.example.ui.range.RangeTrackerUiState
import com.example.ui.studio.PracticeSwingKinematics
import com.example.ui.studio.nextStrokeWidth
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "SwingStudioViewModel"

sealed interface AppScreen {
    data object Home : AppScreen
    data object Studio : AppScreen
    data object Compare : AppScreen
    data object Swing3D : AppScreen
    data object CourseMap : AppScreen
    data object RangeTracker : AppScreen
    data object GolfTips : AppScreen
}

enum class CompareSlot { LEFT, RIGHT }

data class ComparePaneState(
    val title: String,
    val sourceType: SwingSourceType,
    val videoPath: String? = null,
    val cameraAngle: CameraAngle = CameraAngle.DOWN_THE_LINE,
    val positionMs: Long = 0L,
    val durationMs: Long = PracticeSwingKinematics.PRACTICE_DURATION_MS,
    val seekRequestMs: Long? = null,
    val annotations: List<AnnotationItem> = emptyList(),
    val undoStack: List<List<AnnotationItem>> = emptyList(),
    val redoStack: List<List<AnnotationItem>> = emptyList(),
    val selectedAnnotationId: String? = null,
    val pendingAnglePoints: List<NormalizedPoint> = emptyList(),
) {
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
}

data class ComparisonUiState(
    val left: ComparePaneState = ComparePaneState(
        title = "Swing A · DTL",
        sourceType = SwingSourceType.PRACTICE_DTL,
        cameraAngle = CameraAngle.DOWN_THE_LINE,
        annotations = GolfPresets.buildAnnotations(SwingPreset.SWING_PLANE_CORRIDOR),
    ),
    val right: ComparePaneState = ComparePaneState(
        title = "Swing B · Face-On",
        sourceType = SwingSourceType.PRACTICE_FACE_ON,
        cameraAngle = CameraAngle.FACE_ON,
        annotations = GolfPresets.buildAnnotations(SwingPreset.FACE_ON_SWAY_WALLS),
    ),
    val activeSlot: CompareSlot = CompareSlot.LEFT,
    val isSyncLocked: Boolean = true,
    val syncOffsetMs: Long = 0L, // rightPos - leftPos when sync-locked
    val isPlaying: Boolean = false,
    val playbackSpeed: Float = 0.5f,
    val activeTool: DrawingTool = DrawingTool.LINE,
    val activeColorArgb: Long = 0xFF3BE882,
    val activeStrokeWidthDp: Float = 3.2f,
    val activeDashed: Boolean = false,
    val overlaysVisible: Boolean = true,
    val isImportingSlot: CompareSlot? = null,
    val statusMessage: String? = null,
) {
    val activePane: ComparePaneState
        get() = if (activeSlot == CompareSlot.LEFT) left else right
}

data class CoachChatUiState(
    val isOpen: Boolean = false,
    val modelMode: CoachModelMode = CoachModelMode.PRO_COACH,
    val messages: List<ChatMessage> = emptyList(),
    val streamingText: String? = null,
    val isSending: Boolean = false,
    val errorMessage: String? = null,
)

data class StudioUiState(
    val session: SwingSession? = null,
    val annotations: List<AnnotationItem> = emptyList(),
    val undoStack: List<List<AnnotationItem>> = emptyList(),
    val redoStack: List<List<AnnotationItem>> = emptyList(),
    val activeTool: DrawingTool = DrawingTool.LINE,
    val activeColorArgb: Long = 0xFF3BE882,
    val activeStrokeWidthDp: Float = 3.2f,
    val activeDashed: Boolean = false,
    val overlaysVisible: Boolean = true,
    val selectedAnnotationId: String? = null,
    val pendingAnglePoints: List<NormalizedPoint> = emptyList(),
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = PracticeSwingKinematics.PRACTICE_DURATION_MS,
    val playbackSpeed: Float = 0.5f,
    val videoAspectRatio: Float = 0.78f,
    val seekRequestMs: Long? = null,
    val isExporting: Boolean = false,
    val statusMessage: String? = null,
) {
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
}

class SwingStudioViewModel(
    private val userId: String,
    private val repository: FirestoreSwingRepository,
    private val coachRepository: SwingCoachRepository,
    private val imageRepository: SwingImageRepository,
    private val golfTipsRepository: GolfTipsRepository,
    private val locationRepository: LocationAndCoursesRepository,
) : ViewModel() {

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    val sessions: StateFlow<List<SwingSession>> = repository.observeSessions(userId)
        .catch { err ->
            if (err is CancellationException) throw err
            _syncError.value = err.message ?: "Could not load swing sessions from Firestore."
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

    val practiceSpots: StateFlow<List<PracticeSpot>> = repository.observePracticeSpots(userId)
        .catch { err ->
            if (err is CancellationException) throw err
            _syncError.value = err.message ?: "Could not load saved practice ranges."
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

    val rangeShots: StateFlow<List<RangeShot>> = repository.observeRangeShots(userId)
        .catch { err ->
            if (err is CancellationException) throw err
            _syncError.value = err.message ?: "Could not load tracked range shots."
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

    private val _currentScreen = MutableStateFlow<AppScreen>(AppScreen.Home)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _homeFilter = MutableStateFlow<CameraAngle?>(null)
    val homeFilter: StateFlow<CameraAngle?> = _homeFilter.asStateFlow()

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    private val _studioState = MutableStateFlow(StudioUiState())
    val studioState: StateFlow<StudioUiState> = _studioState.asStateFlow()

    private val _compareState = MutableStateFlow(ComparisonUiState())
    val compareState: StateFlow<ComparisonUiState> = _compareState.asStateFlow()

    private val _chatState = MutableStateFlow(CoachChatUiState())
    val chatState: StateFlow<CoachChatUiState> = _chatState.asStateFlow()

    private val _imageStudioState = MutableStateFlow(ImageStudioUiState())
    val imageStudioState: StateFlow<ImageStudioUiState> = _imageStudioState.asStateFlow()

    private val _golfTipsState = MutableStateFlow<GolfTipsUiState>(GolfTipsUiState.Idle)
    val golfTipsState: StateFlow<GolfTipsUiState> = _golfTipsState.asStateFlow()

    private val _nearbyCoursesState = MutableStateFlow(NearbyCoursesUiState())
    val nearbyCoursesState: StateFlow<NearbyCoursesUiState> = _nearbyCoursesState.asStateFlow()

    private val _rangeTrackerState = MutableStateFlow(RangeTrackerUiState())
    val rangeTrackerState: StateFlow<RangeTrackerUiState> = _rangeTrackerState.asStateFlow()

    private var practicePlaybackJob: Job? = null
    private var comparePlaybackJob: Job? = null
    private var liveGpsJob: Job? = null
    private var compassJob: Job? = null
    private var pendingRecordingFile: File? = null
    private var preDragSnapshot: List<AnnotationItem>? = null
    private var comparePreDragSnapshot: Pair<CompareSlot, List<AnnotationItem>>? = null

    fun setHomeFilter(angle: CameraAngle?) {
        _homeFilter.value = angle
    }

    fun openSession(session: SwingSession) {
        stopAllLoops()
        _studioState.value = StudioUiState(
            session = session,
            annotations = session.annotations,
            durationMs = session.durationMs.coerceAtLeast(500L),
            positionMs = 0L,
            isPlaying = false,
            playbackSpeed = 0.5f,
            videoAspectRatio = 0.78f,
            seekRequestMs = 0L,
        )
        _currentScreen.value = AppScreen.Studio
    }

    fun openCompareMode(seedFromCurrentStudio: Boolean = false) {
        stopAllLoops()
        if (seedFromCurrentStudio) {
            val currentSession = _studioState.value.session
            if (currentSession != null) {
                _compareState.update { state ->
                    state.copy(
                        left = ComparePaneState(
                            title = currentSession.title,
                            sourceType = currentSession.sourceType,
                            videoPath = currentSession.videoPath,
                            cameraAngle = currentSession.cameraAngle,
                            positionMs = _studioState.value.positionMs,
                            durationMs = _studioState.value.durationMs,
                            seekRequestMs = _studioState.value.positionMs,
                            annotations = _studioState.value.annotations,
                        ),
                        isPlaying = false,
                    )
                }
            }
        } else {
            _compareState.update { it.copy(isPlaying = false) }
        }
        _currentScreen.value = AppScreen.Compare
    }

    fun launchPracticeSession(angle: CameraAngle) {
        viewModelScope.launch {
            val sourceType = if (angle == CameraAngle.DOWN_THE_LINE) {
                SwingSourceType.PRACTICE_DTL
            } else {
                SwingSourceType.PRACTICE_FACE_ON
            }
            val defaultPreset = if (angle == CameraAngle.DOWN_THE_LINE) {
                SwingPreset.SWING_PLANE_CORRIDOR
            } else {
                SwingPreset.FACE_ON_SWAY_WALLS
            }
            val newSession = SwingSession(
                title = if (angle == CameraAngle.DOWN_THE_LINE) {
                    "7-Iron DTL Practice"
                } else {
                    "7-Iron Face-On Practice"
                },
                sourceType = sourceType,
                cameraAngle = angle,
                club = GolfClub.IRON_7,
                durationMs = PracticeSwingKinematics.PRACTICE_DURATION_MS,
                notes = "Draw plane lines or measure spine angle across P1–P10 checkpoints.",
                annotations = GolfPresets.buildAnnotations(defaultPreset),
                bookmarks = GolfPresets.defaultPracticeBookmarks(),
            )
            repository.createSession(newSession)
                .onSuccess { saved ->
                    _syncError.value = null
                    openSession(saved)
                }
                .onFailure { err ->
                    _syncError.value = err.message ?: "Failed to save session to Firestore."
                }
        }
    }

    fun openSwing3D() {
        stopAllLoops()
        _currentScreen.value = AppScreen.Swing3D
    }

    fun openCourseMap() {
        stopAllLoops()
        _currentScreen.value = AppScreen.CourseMap
    }

    fun openRangeTracker(
        rangeName: String? = null,
        teeLat: Double? = null,
        teeLng: Double? = null,
    ) {
        stopAllLoops()
        if (!rangeName.isNullOrBlank() || (teeLat != null && teeLng != null)) {
            _rangeTrackerState.update { current ->
                current.copy(
                    activeRangeName = rangeName?.takeIf { it.isNotBlank() } ?: current.activeRangeName,
                    teeAnchor = if (teeLat != null && teeLng != null) {
                        GpsFix(latitude = teeLat, longitude = teeLng, accuracyMeters = 5f)
                    } else {
                        current.teeAnchor
                    },
                    statusMessage = if (teeLat != null && teeLng != null) {
                        "Tee anchor set at ${rangeName ?: "selected range"}. Tap satellite map to log shots or re-lock with live GPS."
                    } else {
                        current.statusMessage
                    },
                    errorMessage = null,
                )
            }
        }
        _currentScreen.value = AppScreen.RangeTracker
    }

    fun locateAndSearchNearbyCourses(radiusMeters: Int = 16_093) {
        viewModelScope.launch {
            _nearbyCoursesState.update {
                it.copy(
                    isLocating = true,
                    isSearching = false,
                    radiusMeters = radiusMeters,
                    errorMessage = null,
                )
            }
            val gpsResult = locationRepository.getCurrentGpsFix()
            val fix = gpsResult.getOrElse { err ->
                _nearbyCoursesState.update {
                    it.copy(
                        isLocating = false,
                        isSearching = false,
                        errorMessage = err.message ?: "Could not acquire GPS location.",
                    )
                }
                return@launch
            }

            _nearbyCoursesState.update {
                it.copy(
                    userGps = fix,
                    isLocating = false,
                    isSearching = true,
                )
            }

            locationRepository.searchNearbyCoursesAndRanges(
                latitude = fix.latitude,
                longitude = fix.longitude,
                radiusMeters = radiusMeters,
            ).onSuccess { courses ->
                _nearbyCoursesState.update {
                    it.copy(
                        isSearching = false,
                        courses = courses,
                        errorMessage = null,
                    )
                }
            }.onFailure { err ->
                _nearbyCoursesState.update {
                    it.copy(
                        isSearching = false,
                        errorMessage = err.message ?: "Could not load nearby golf courses.",
                    )
                }
            }
        }
    }

    fun startRangeSensors(hasLocationPermission: Boolean) {
        stopRangeSensors()
        compassJob = viewModelScope.launch {
            locationRepository.observeCompassHeading()
                .catch { /* compass optional */ }
                .collect { heading ->
                    _rangeTrackerState.update { it.copy(liveCompassDeg = heading) }
                }
        }
        if (hasLocationPermission) {
            liveGpsJob = viewModelScope.launch {
                locationRepository.getCurrentGpsFix().onSuccess { initial ->
                    _rangeTrackerState.update { current ->
                        current.copy(
                            liveGps = initial,
                            teeAnchor = current.teeAnchor ?: initial,
                        )
                    }
                }
                locationRepository.observeLiveGps()
                    .catch { err ->
                        _rangeTrackerState.update {
                            it.copy(errorMessage = err.message ?: "GPS stream interrupted.")
                        }
                    }
                    .collect { fix ->
                        _rangeTrackerState.update { current ->
                            current.copy(
                                liveGps = fix,
                                teeAnchor = current.teeAnchor ?: fix,
                            )
                        }
                    }
            }
        }
    }

    fun stopRangeSensors() {
        liveGpsJob?.cancel()
        liveGpsJob = null
        compassJob?.cancel()
        compassJob = null
    }

    fun lockTeeAtCurrentGps() {
        viewModelScope.launch {
            val fix = _rangeTrackerState.value.liveGps
                ?: locationRepository.getCurrentGpsFix().getOrNull()
            if (fix != null) {
                _rangeTrackerState.update {
                    it.copy(
                        liveGps = fix,
                        teeAnchor = fix,
                        statusMessage = "Tee bay GPS locked (±${"%.1f".format(fix.accuracyMeters)}m).",
                        errorMessage = null,
                    )
                }
            } else {
                _rangeTrackerState.update {
                    it.copy(errorMessage = "Waiting for a valid GPS fix before locking tee bay.")
                }
            }
        }
    }

    fun lockTargetBearingFromCompass() {
        val heading = _rangeTrackerState.value.liveCompassDeg ?: return
        _rangeTrackerState.update {
            it.copy(
                targetBearingDeg = heading.toDouble(),
                statusMessage = "Target aim line locked at ${heading.toInt()}° magnetic heading.",
                errorMessage = null,
            )
        }
    }

    fun selectRangeClub(club: GolfClub) {
        _rangeTrackerState.update { it.copy(selectedClub = club) }
    }

    fun selectRangeShape(shape: ShotShape) {
        _rangeTrackerState.update { it.copy(selectedShape = shape) }
    }

    fun logRangeShotFromMapTap(landingLat: Double, landingLng: Double) {
        val state = _rangeTrackerState.value
        val tee = state.teeAnchor ?: state.liveGps
        if (tee == null) {
            _rangeTrackerState.update {
                it.copy(errorMessage = "Lock your Tee GPS first (or select a range from Nearby Courses).")
            }
            return
        }
        val metrics = LocationAndCoursesRepository.computeShotMetrics(
            teeLat = tee.latitude,
            teeLng = tee.longitude,
            landingLat = landingLat,
            landingLng = landingLng,
            targetBearingDeg = state.targetBearingDeg,
        )
        if (metrics.distanceYards < 1.0 || metrics.distanceYards > 450.0) {
            _rangeTrackerState.update {
                it.copy(errorMessage = "Tap between 1 and 450 yards from your tee bay (${metrics.distanceYards.toInt()} yds measured).")
            }
            return
        }
        val shot = RangeShot(
            club = state.selectedClub,
            distanceYards = metrics.distanceYards,
            offlineYards = metrics.offlineYards,
            teeLat = tee.latitude,
            teeLng = tee.longitude,
            landingLat = landingLat,
            landingLng = landingLng,
            gpsAccuracyMeters = tee.accuracyMeters.toDouble(),
            trackingMethod = ShotTrackingMethod.GPS_MAP_PIN,
            shotShape = state.selectedShape,
            rangeName = state.activeRangeName,
        )
        viewModelScope.launch {
            repository.addRangeShot(shot)
                .onSuccess {
                    _rangeTrackerState.update {
                        it.copy(
                            statusMessage = "Logged ${shot.club.shortCode}: ${shot.distanceYards.toInt()} yds (satellite GPS).",
                            errorMessage = null,
                        )
                    }
                }
                .onFailure { err ->
                    _rangeTrackerState.update {
                        it.copy(errorMessage = err.message ?: "Could not save shot to Firestore.")
                    }
                }
        }
    }

    fun logRangeShotAtCurrentGps() {
        val state = _rangeTrackerState.value
        val tee = state.teeAnchor
        val current = state.liveGps
        if (tee == null || current == null) {
            _rangeTrackerState.update {
                it.copy(errorMessage = "Lock Tee GPS first and wait for a live GPS fix at your ball.")
            }
            return
        }
        val metrics = LocationAndCoursesRepository.computeShotMetrics(
            teeLat = tee.latitude,
            teeLng = tee.longitude,
            landingLat = current.latitude,
            landingLng = current.longitude,
            targetBearingDeg = state.targetBearingDeg,
        )
        if (metrics.distanceYards < 1.0 || metrics.distanceYards > 450.0) {
            _rangeTrackerState.update {
                it.copy(
                    errorMessage = "Current GPS is ${metrics.distanceYards.toInt()} yds from tee. Walk to the ball (1–450 yds) or tap the landing spot on the Satellite Map.",
                )
            }
            return
        }
        val shot = RangeShot(
            club = state.selectedClub,
            distanceYards = metrics.distanceYards,
            offlineYards = metrics.offlineYards,
            teeLat = tee.latitude,
            teeLng = tee.longitude,
            landingLat = current.latitude,
            landingLng = current.longitude,
            gpsAccuracyMeters = current.accuracyMeters.toDouble(),
            trackingMethod = ShotTrackingMethod.GPS_WALK,
            shotShape = state.selectedShape,
            rangeName = state.activeRangeName,
        )
        viewModelScope.launch {
            repository.addRangeShot(shot)
                .onSuccess {
                    _rangeTrackerState.update {
                        it.copy(
                            statusMessage = "Logged ${shot.club.shortCode}: ${shot.distanceYards.toInt()} yds (live GPS).",
                            errorMessage = null,
                        )
                    }
                }
                .onFailure { err ->
                    _rangeTrackerState.update {
                        it.copy(errorMessage = err.message ?: "Could not save shot to Firestore.")
                    }
                }
        }
    }

    fun deleteRangeShot(shotId: String) {
        viewModelScope.launch {
            repository.deleteRangeShot(shotId)
                .onFailure { err ->
                    _rangeTrackerState.update {
                        it.copy(errorMessage = err.message ?: "Failed to delete shot.")
                    }
                }
        }
    }

    fun openGolfTips() {
        stopAllLoops()
        _currentScreen.value = AppScreen.GolfTips
    }

    fun generateGolfTips(mistake: SwingMistakeCategory?, customFocus: String) {
        val cleanFocus = customFocus.trim()
        viewModelScope.launch {
            _golfTipsState.value = GolfTipsUiState.Loading(mistake, cleanFocus)
            try {
                val tips = golfTipsRepository.fetchCorrectionTips(mistake, cleanFocus)
                _golfTipsState.value = GolfTipsUiState.Success(
                    tips = tips,
                    selectedMistake = mistake,
                    customFocus = cleanFocus,
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Golf tips generation timed out", e)
                _golfTipsState.value = GolfTipsUiState.Error(
                    message = "Request timed out after 60 seconds. Please retry.",
                    selectedMistake = mistake,
                    customFocus = cleanFocus,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Golf tips generation failed", e)
                _golfTipsState.value = GolfTipsUiState.Error(
                    message = e.localizedMessage ?: "Failed to generate golf tips.",
                    selectedMistake = mistake,
                    customFocus = cleanFocus,
                )
            }
        }
    }

    fun askCoachAboutTip(tip: GolfCorrectionTip) {
        openCoachChat()
        sendCoachMessage(
            prompt = "Tell me more about fixing \"${tip.mistakeLabel}\" with \"${tip.title}\" (${tip.swingPhase}). " +
                "Give me a quick feel check for the \"${tip.drillTitle}\" drill.",
            attachCurrentFrames = false,
        )
    }

    fun addPracticeSpot(name: String, lat: Double, lng: Double, notes: String) {
        viewModelScope.launch {
            repository.addPracticeSpot(name, lat, lng, notes)
                .onSuccess { _syncError.value = null }
                .onFailure { err ->
                    _syncError.value = err.message ?: "Failed to save practice spot."
                }
        }
    }

    fun deletePracticeSpot(spotId: String) {
        viewModelScope.launch {
            repository.deletePracticeSpot(spotId)
                .onSuccess { _syncError.value = null }
                .onFailure { err ->
                    _syncError.value = err.message ?: "Failed to delete practice spot."
                }
        }
    }

    fun importVideoUri(uri: Uri) {
        viewModelScope.launch {
            _isImporting.value = true
            val imported = repository.importVideoFromUri(uri)
            _isImporting.value = false
            if (imported != null) {
                val stamp = SimpleDateFormat("MMM d · h:mm a", Locale.getDefault()).format(Date())
                val session = SwingSession(
                    title = "Swing $stamp",
                    sourceType = SwingSourceType.VIDEO_FILE,
                    videoPath = imported.localPath,
                    cameraAngle = CameraAngle.DOWN_THE_LINE,
                    club = GolfClub.DRIVER,
                    durationMs = imported.durationMs,
                )
                repository.createSession(session)
                    .onSuccess { saved ->
                        _syncError.value = null
                        openSession(saved)
                    }
                    .onFailure { err ->
                        _syncError.value = err.message ?: "Failed to sync swing session."
                    }
            } else {
                showStatusMessage("Could not load selected video.")
            }
        }
    }

    fun importCompareVideoUri(slot: CompareSlot, uri: Uri) {
        viewModelScope.launch {
            _compareState.update { it.copy(isImportingSlot = slot, isPlaying = false) }
            stopCompareLoop()
            val imported = repository.importVideoFromUri(uri)
            if (imported != null) {
                val label = if (slot == CompareSlot.LEFT) "Video A" else "Video B"
                val newPane = ComparePaneState(
                    title = label,
                    sourceType = SwingSourceType.VIDEO_FILE,
                    videoPath = imported.localPath,
                    cameraAngle = CameraAngle.DOWN_THE_LINE,
                    positionMs = 0L,
                    durationMs = imported.durationMs,
                    seekRequestMs = 0L,
                    annotations = emptyList(),
                )
                _compareState.update { state ->
                    val updated = if (slot == CompareSlot.LEFT) {
                        state.copy(left = newPane, activeSlot = CompareSlot.LEFT)
                    } else {
                        state.copy(right = newPane, activeSlot = CompareSlot.RIGHT)
                    }
                    updated.copy(
                        isImportingSlot = null,
                        syncOffsetMs = updated.right.positionMs - updated.left.positionMs,
                        statusMessage = "Loaded $label — scrub to align frames then lock sync",
                    )
                }
            } else {
                _compareState.update {
                    it.copy(
                        isImportingSlot = null,
                        statusMessage = "Could not load selected video.",
                    )
                }
            }
        }
    }

    fun loadSessionIntoCompareSlot(slot: CompareSlot, session: SwingSession) {
        stopCompareLoop()
        val pane = ComparePaneState(
            title = session.title,
            sourceType = session.sourceType,
            videoPath = session.videoPath,
            cameraAngle = session.cameraAngle,
            positionMs = 0L,
            durationMs = session.durationMs.coerceAtLeast(500L),
            seekRequestMs = 0L,
            annotations = session.annotations,
        )
        _compareState.update { state ->
            val updated = if (slot == CompareSlot.LEFT) {
                state.copy(left = pane, activeSlot = CompareSlot.LEFT, isPlaying = false)
            } else {
                state.copy(right = pane, activeSlot = CompareSlot.RIGHT, isPlaying = false)
            }
            updated.copy(syncOffsetMs = updated.right.positionMs - updated.left.positionMs)
        }
    }

    fun loadPracticeIntoCompareSlot(slot: CompareSlot, angle: CameraAngle) {
        stopCompareLoop()
        val source = if (angle == CameraAngle.DOWN_THE_LINE) {
            SwingSourceType.PRACTICE_DTL
        } else {
            SwingSourceType.PRACTICE_FACE_ON
        }
        val pane = ComparePaneState(
            title = if (slot == CompareSlot.LEFT) "Swing A · ${angle.badge}" else "Swing B · ${angle.badge}",
            sourceType = source,
            videoPath = null,
            cameraAngle = angle,
            positionMs = 0L,
            durationMs = PracticeSwingKinematics.PRACTICE_DURATION_MS,
            seekRequestMs = 0L,
            annotations = emptyList(),
        )
        _compareState.update { state ->
            val updated = if (slot == CompareSlot.LEFT) {
                state.copy(left = pane, activeSlot = CompareSlot.LEFT, isPlaying = false)
            } else {
                state.copy(right = pane, activeSlot = CompareSlot.RIGHT, isPlaying = false)
            }
            updated.copy(syncOffsetMs = updated.right.positionMs - updated.left.positionMs)
        }
    }

    fun prepareRecordingUri(): Uri {
        val (file, uri) = repository.prepareRecordingTarget()
        pendingRecordingFile = file
        return uri
    }

    fun onRecordingCompleted(success: Boolean) {
        val file = pendingRecordingFile
        pendingRecordingFile = null
        if (!success || file == null || !file.exists() || file.length() == 0L) {
            file?.delete()
            return
        }
        viewModelScope.launch {
            val durationMs = repository.extractDurationMs(file)
            val stamp = SimpleDateFormat("MMM d · h:mm a", Locale.getDefault()).format(Date())
            val session = SwingSession(
                title = "Recorded Swing · $stamp",
                sourceType = SwingSourceType.VIDEO_FILE,
                videoPath = file.absolutePath,
                cameraAngle = CameraAngle.DOWN_THE_LINE,
                club = GolfClub.IRON_7,
                durationMs = durationMs,
            )
            repository.createSession(session)
                .onSuccess { saved ->
                    _syncError.value = null
                    openSession(saved)
                }
                .onFailure { err ->
                    _syncError.value = err.message ?: "Failed to sync recorded swing."
                }
        }
    }

    fun deleteSession(session: SwingSession) {
        viewModelScope.launch {
            repository.deleteSession(session)
                .onFailure { err ->
                    _syncError.value = err.message ?: "Failed to delete swing session."
                }
        }
    }

    fun navigateHome() {
        stopAllLoops()
        _studioState.update { it.copy(isPlaying = false) }
        _compareState.update { it.copy(isPlaying = false) }
        _currentScreen.value = AppScreen.Home
    }

    // --- Single Studio Playback Controls ---

    fun togglePlayPause() {
        val current = _studioState.value
        val nextPlaying = !current.isPlaying
        _studioState.update { it.copy(isPlaying = nextPlaying) }
        if (current.session?.sourceType != SwingSourceType.VIDEO_FILE) {
            if (nextPlaying) startPracticeLoop() else stopPracticeLoop()
        }
    }

    fun seekTo(targetMs: Long) {
        val duration = _studioState.value.durationMs.coerceAtLeast(100L)
        val clamped = targetMs.coerceIn(0L, duration)
        _studioState.update {
            it.copy(
                positionMs = clamped,
                seekRequestMs = clamped,
            )
        }
    }

    fun stepFrame(deltaFrames: Int) {
        stopPracticeLoop()
        val current = _studioState.value
        val stepMs = 33L * deltaFrames
        val target = (current.positionMs + stepMs).coerceIn(0L, current.durationMs)
        _studioState.update {
            it.copy(
                isPlaying = false,
                positionMs = target,
                seekRequestMs = target,
            )
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        _studioState.update { it.copy(playbackSpeed = speed) }
    }

    fun onVideoPositionUpdated(posMs: Long) {
        _studioState.update { it.copy(positionMs = posMs) }
    }

    fun onVideoDurationKnown(durationMs: Long) {
        val validDuration = durationMs.coerceAtLeast(200L)
        _studioState.update { state ->
            val updatedSession = state.session?.copy(durationMs = validDuration)
            state.copy(durationMs = validDuration, session = updatedSession)
        }
        persistCurrentSession()
    }

    fun onVideoAspectRatioKnown(ratio: Float) {
        _studioState.update { it.copy(videoAspectRatio = ratio) }
    }

    fun consumeSeekRequest() {
        _studioState.update { it.copy(seekRequestMs = null) }
    }

    private fun startPracticeLoop() {
        stopPracticeLoop()
        practicePlaybackJob = viewModelScope.launch {
            var lastTick = System.currentTimeMillis()
            while (isActive && _studioState.value.isPlaying) {
                delay(16L)
                val now = System.currentTimeMillis()
                val dt = (now - lastTick).coerceIn(0L, 64L)
                lastTick = now
                _studioState.update { state ->
                    val dur = state.durationMs.coerceAtLeast(100L)
                    val advance = (dt * state.playbackSpeed).toLong().coerceAtLeast(1L)
                    val nextPos = (state.positionMs + advance) % dur
                    state.copy(positionMs = nextPos)
                }
            }
        }
    }

    private fun stopPracticeLoop() {
        practicePlaybackJob?.cancel()
        practicePlaybackJob = null
    }

    // --- Single Studio Drawing & Geometry Controls ---

    fun selectTool(tool: DrawingTool) {
        _studioState.update {
            it.copy(
                activeTool = tool,
                pendingAnglePoints = emptyList(),
                selectedAnnotationId = if (tool == DrawingTool.SELECT) it.selectedAnnotationId else null,
            )
        }
    }

    fun selectColor(argb: Long) {
        val current = _studioState.value
        val selectedId = current.selectedAnnotationId
        if (current.activeTool == DrawingTool.SELECT && selectedId != null) {
            val prev = current.annotations
            val updated = prev.map { item ->
                if (item.id == selectedId) item.copy(colorArgb = argb) else item
            }
            commitAnnotationChange(prev, updated, activeColorArgb = argb)
        } else {
            _studioState.update { it.copy(activeColorArgb = argb) }
        }
    }

    fun cycleStrokeWidth() {
        val next = nextStrokeWidth(_studioState.value.activeStrokeWidthDp)
        val current = _studioState.value
        val selectedId = current.selectedAnnotationId
        if (current.activeTool == DrawingTool.SELECT && selectedId != null) {
            val prev = current.annotations
            val updated = prev.map { item ->
                if (item.id == selectedId) item.copy(strokeWidthDp = next) else item
            }
            commitAnnotationChange(prev, updated, activeStrokeWidthDp = next)
        } else {
            _studioState.update { it.copy(activeStrokeWidthDp = next) }
        }
    }

    fun toggleDashed() {
        val next = !_studioState.value.activeDashed
        val current = _studioState.value
        val selectedId = current.selectedAnnotationId
        if (current.activeTool == DrawingTool.SELECT && selectedId != null) {
            val prev = current.annotations
            val updated = prev.map { item ->
                if (item.id == selectedId) item.copy(dashed = next) else item
            }
            commitAnnotationChange(prev, updated, activeDashed = next)
        } else {
            _studioState.update { it.copy(activeDashed = next) }
        }
    }

    fun toggleOverlaysVisible() {
        _studioState.update { it.copy(overlaysVisible = !it.overlaysVisible) }
    }

    fun selectAnnotation(id: String?) {
        _studioState.update { it.copy(selectedAnnotationId = id) }
    }

    fun addAnnotation(item: AnnotationItem) {
        val prev = _studioState.value.annotations
        val next = prev + item
        commitAnnotationChange(prev, next, selectedId = null)
    }

    fun onAnglePointTapped(point: NormalizedPoint) {
        val current = _studioState.value
        val nextPoints = current.pendingAnglePoints + point
        if (nextPoints.size >= 3) {
            val angleItem = AnnotationItem(
                type = AnnotationType.ANGLE,
                points = nextPoints.take(3),
                colorArgb = current.activeColorArgb,
                strokeWidthDp = current.activeStrokeWidthDp,
                dashed = current.activeDashed,
            )
            _studioState.update { it.copy(pendingAnglePoints = emptyList()) }
            addAnnotation(angleItem)
        } else {
            _studioState.update { it.copy(pendingAnglePoints = nextPoints) }
        }
    }

    fun updateAnnotation(updated: AnnotationItem, commitHistory: Boolean) {
        val current = _studioState.value
        if (preDragSnapshot == null) {
            preDragSnapshot = current.annotations
        }
        val replaced = current.annotations.map { if (it.id == updated.id) updated else it }
        if (commitHistory) {
            val snapshot = preDragSnapshot ?: current.annotations
            preDragSnapshot = null
            commitAnnotationChange(snapshot, replaced, selectedId = updated.id)
        } else {
            _studioState.update { it.copy(annotations = replaced) }
        }
    }

    fun deleteSelectedAnnotation() {
        val current = _studioState.value
        val targetId = current.selectedAnnotationId ?: return
        val prev = current.annotations
        val next = prev.filterNot { it.id == targetId }
        commitAnnotationChange(prev, next, selectedId = null)
    }

    fun clearAllAnnotations() {
        val prev = _studioState.value.annotations
        if (prev.isEmpty()) return
        commitAnnotationChange(prev, emptyList(), selectedId = null)
    }

    fun applyPreset(preset: SwingPreset) {
        val prev = _studioState.value.annotations
        val presetItems = GolfPresets.buildAnnotations(preset)
        commitAnnotationChange(prev, prev + presetItems, selectedId = null)
        showStatusMessage("Added ${preset.title} guides")
    }

    fun undo() {
        val current = _studioState.value
        val lastSnapshot = current.undoStack.lastOrNull() ?: return
        _studioState.update {
            it.copy(
                annotations = lastSnapshot,
                undoStack = it.undoStack.dropLast(1),
                redoStack = it.redoStack + listOf(current.annotations),
                selectedAnnotationId = null,
                pendingAnglePoints = emptyList(),
            )
        }
        persistCurrentSession()
    }

    fun redo() {
        val current = _studioState.value
        val nextSnapshot = current.redoStack.lastOrNull() ?: return
        _studioState.update {
            it.copy(
                annotations = nextSnapshot,
                undoStack = it.undoStack + listOf(current.annotations),
                redoStack = it.redoStack.dropLast(1),
                selectedAnnotationId = null,
                pendingAnglePoints = emptyList(),
            )
        }
        persistCurrentSession()
    }

    // --- Comparison Mode Playback & Sync ---

    fun setCompareActiveSlot(slot: CompareSlot) {
        _compareState.update { it.copy(activeSlot = slot) }
    }

    fun toggleCompareSyncLock() {
        _compareState.update { state ->
            val nextLocked = !state.isSyncLocked
            val newOffset = state.right.positionMs - state.left.positionMs
            state.copy(
                isSyncLocked = nextLocked,
                syncOffsetMs = newOffset,
                statusMessage = if (nextLocked) {
                    "Sync locked (offset ${formatSignedOffset(newOffset)})"
                } else {
                    "Align Mode: scrub A or B independently"
                },
            )
        }
    }

    fun toggleComparePlayPause() {
        val current = _compareState.value
        val nextPlaying = !current.isPlaying
        _compareState.update { it.copy(isPlaying = nextPlaying) }
        if (nextPlaying) {
            startCompareLoopIfNeeded()
        } else {
            stopCompareLoop()
        }
    }

    fun setCompareSpeed(speed: Float) {
        _compareState.update { it.copy(playbackSpeed = speed) }
    }

    fun seekCompareMaster(leftTargetMs: Long) {
        _compareState.update { state ->
            if (state.isSyncLocked) {
                val leftClamped = leftTargetMs.coerceIn(0L, state.left.durationMs.coerceAtLeast(100L))
                val rightClamped = (leftClamped + state.syncOffsetMs)
                    .coerceIn(0L, state.right.durationMs.coerceAtLeast(100L))
                state.copy(
                    left = state.left.copy(positionMs = leftClamped, seekRequestMs = leftClamped),
                    right = state.right.copy(positionMs = rightClamped, seekRequestMs = rightClamped),
                )
            } else {
                val slot = state.activeSlot
                val pane = if (slot == CompareSlot.LEFT) state.left else state.right
                val clamped = leftTargetMs.coerceIn(0L, pane.durationMs.coerceAtLeast(100L))
                val next = if (slot == CompareSlot.LEFT) {
                    state.copy(left = state.left.copy(positionMs = clamped, seekRequestMs = clamped))
                } else {
                    state.copy(right = state.right.copy(positionMs = clamped, seekRequestMs = clamped))
                }
                next.copy(syncOffsetMs = next.right.positionMs - next.left.positionMs)
            }
        }
    }

    fun stepCompareFrame(deltaFrames: Int, targetSlot: CompareSlot? = null) {
        stopCompareLoop()
        val deltaMs = 33L * deltaFrames
        _compareState.update { state ->
            val paused = state.copy(isPlaying = false)
            if (targetSlot == null && paused.isSyncLocked) {
                val nextLeft = (paused.left.positionMs + deltaMs)
                    .coerceIn(0L, paused.left.durationMs.coerceAtLeast(100L))
                val nextRight = (paused.right.positionMs + deltaMs)
                    .coerceIn(0L, paused.right.durationMs.coerceAtLeast(100L))
                paused.copy(
                    left = paused.left.copy(positionMs = nextLeft, seekRequestMs = nextLeft),
                    right = paused.right.copy(positionMs = nextRight, seekRequestMs = nextRight),
                )
            } else {
                val slot = targetSlot ?: paused.activeSlot
                if (slot == CompareSlot.LEFT) {
                    val nextLeft = (paused.left.positionMs + deltaMs)
                        .coerceIn(0L, paused.left.durationMs.coerceAtLeast(100L))
                    paused.copy(
                        left = paused.left.copy(positionMs = nextLeft, seekRequestMs = nextLeft),
                        syncOffsetMs = paused.right.positionMs - nextLeft,
                    )
                } else {
                    val nextRight = (paused.right.positionMs + deltaMs)
                        .coerceIn(0L, paused.right.durationMs.coerceAtLeast(100L))
                    paused.copy(
                        right = paused.right.copy(positionMs = nextRight, seekRequestMs = nextRight),
                        syncOffsetMs = nextRight - paused.left.positionMs,
                    )
                }
            }
        }
    }

    fun onCompareVideoPositionUpdated(slot: CompareSlot, posMs: Long) {
        _compareState.update { state ->
            if (slot == CompareSlot.LEFT) {
                state.copy(left = state.left.copy(positionMs = posMs))
            } else {
                state.copy(right = state.right.copy(positionMs = posMs))
            }
        }
    }

    fun onCompareVideoDurationKnown(slot: CompareSlot, durationMs: Long) {
        val valid = durationMs.coerceAtLeast(200L)
        _compareState.update { state ->
            if (slot == CompareSlot.LEFT) {
                state.copy(left = state.left.copy(durationMs = valid))
            } else {
                state.copy(right = state.right.copy(durationMs = valid))
            }
        }
    }

    fun consumeCompareSeekRequest(slot: CompareSlot) {
        _compareState.update { state ->
            if (slot == CompareSlot.LEFT) {
                state.copy(left = state.left.copy(seekRequestMs = null))
            } else {
                state.copy(right = state.right.copy(seekRequestMs = null))
            }
        }
    }

    private fun startCompareLoopIfNeeded() {
        stopCompareLoop()
        val initial = _compareState.value
        val leftIsPractice = initial.left.sourceType != SwingSourceType.VIDEO_FILE
        val rightIsPractice = initial.right.sourceType != SwingSourceType.VIDEO_FILE
        if (!leftIsPractice && !rightIsPractice) return

        comparePlaybackJob = viewModelScope.launch {
            var lastTick = System.currentTimeMillis()
            while (isActive && _compareState.value.isPlaying) {
                delay(16L)
                val now = System.currentTimeMillis()
                val dt = (now - lastTick).coerceIn(0L, 64L)
                lastTick = now
                _compareState.update { state ->
                    val advance = (dt * state.playbackSpeed).toLong().coerceAtLeast(1L)
                    val moveLeft = state.left.sourceType != SwingSourceType.VIDEO_FILE &&
                        (state.isSyncLocked || state.activeSlot == CompareSlot.LEFT)
                    val moveRight = state.right.sourceType != SwingSourceType.VIDEO_FILE &&
                        (state.isSyncLocked || state.activeSlot == CompareSlot.RIGHT)
                    state.copy(
                        left = if (moveLeft) {
                            val d = state.left.durationMs.coerceAtLeast(100L)
                            state.left.copy(positionMs = (state.left.positionMs + advance) % d)
                        } else state.left,
                        right = if (moveRight) {
                            val d = state.right.durationMs.coerceAtLeast(100L)
                            state.right.copy(positionMs = (state.right.positionMs + advance) % d)
                        } else state.right,
                    )
                }
            }
        }
    }

    private fun stopCompareLoop() {
        comparePlaybackJob?.cancel()
        comparePlaybackJob = null
    }

    // --- Comparison Mode Independent Drawing ---

    fun selectCompareTool(tool: DrawingTool) {
        _compareState.update { state ->
            state.copy(
                activeTool = tool,
                left = state.left.copy(
                    pendingAnglePoints = emptyList(),
                    selectedAnnotationId = if (tool == DrawingTool.SELECT) state.left.selectedAnnotationId else null,
                ),
                right = state.right.copy(
                    pendingAnglePoints = emptyList(),
                    selectedAnnotationId = if (tool == DrawingTool.SELECT) state.right.selectedAnnotationId else null,
                ),
            )
        }
    }

    fun selectCompareColor(argb: Long) {
        val state = _compareState.value
        val pane = state.activePane
        val selectedId = pane.selectedAnnotationId
        if (state.activeTool == DrawingTool.SELECT && selectedId != null) {
            val updated = pane.annotations.map { if (it.id == selectedId) it.copy(colorArgb = argb) else it }
            commitCompareAnnotationChange(state.activeSlot, pane.annotations, updated)
        }
        _compareState.update { it.copy(activeColorArgb = argb) }
    }

    fun cycleCompareStrokeWidth() {
        val next = nextStrokeWidth(_compareState.value.activeStrokeWidthDp)
        _compareState.update { it.copy(activeStrokeWidthDp = next) }
    }

    fun toggleCompareDashed() {
        _compareState.update { it.copy(activeDashed = !it.activeDashed) }
    }

    fun toggleCompareOverlaysVisible() {
        _compareState.update { it.copy(overlaysVisible = !it.overlaysVisible) }
    }

    fun addCompareAnnotation(slot: CompareSlot, item: AnnotationItem) {
        val pane = if (slot == CompareSlot.LEFT) _compareState.value.left else _compareState.value.right
        commitCompareAnnotationChange(slot, pane.annotations, pane.annotations + item, selectedId = null)
    }

    fun onCompareAnglePointTapped(slot: CompareSlot, point: NormalizedPoint) {
        val state = _compareState.value
        val pane = if (slot == CompareSlot.LEFT) state.left else state.right
        val nextPts = pane.pendingAnglePoints + point
        if (nextPts.size >= 3) {
            val angleItem = AnnotationItem(
                type = AnnotationType.ANGLE,
                points = nextPts.take(3),
                colorArgb = state.activeColorArgb,
                strokeWidthDp = state.activeStrokeWidthDp,
                dashed = state.activeDashed,
            )
            updateComparePane(slot) { it.copy(pendingAnglePoints = emptyList()) }
            addCompareAnnotation(slot, angleItem)
        } else {
            _compareState.update { it.copy(activeSlot = slot) }
            updateComparePane(slot) { it.copy(pendingAnglePoints = nextPts) }
        }
    }

    fun selectCompareAnnotation(slot: CompareSlot, id: String?) {
        _compareState.update { state ->
            state.copy(
                activeSlot = slot,
                left = if (slot == CompareSlot.LEFT) state.left.copy(selectedAnnotationId = id) else state.left.copy(selectedAnnotationId = null),
                right = if (slot == CompareSlot.RIGHT) state.right.copy(selectedAnnotationId = id) else state.right.copy(selectedAnnotationId = null),
            )
        }
    }

    fun updateCompareAnnotation(slot: CompareSlot, updated: AnnotationItem, commitHistory: Boolean) {
        val pane = if (slot == CompareSlot.LEFT) _compareState.value.left else _compareState.value.right
        if (comparePreDragSnapshot == null || comparePreDragSnapshot?.first != slot) {
            comparePreDragSnapshot = slot to pane.annotations
        }
        val replaced = pane.annotations.map { if (it.id == updated.id) updated else it }
        if (commitHistory) {
            val snap = comparePreDragSnapshot?.second ?: pane.annotations
            comparePreDragSnapshot = null
            commitCompareAnnotationChange(slot, snap, replaced, selectedId = updated.id)
        } else {
            _compareState.update { it.copy(activeSlot = slot) }
            updateComparePane(slot) { it.copy(annotations = replaced) }
        }
    }

    fun deleteCompareSelected() {
        val state = _compareState.value
        val slot = state.activeSlot
        val pane = state.activePane
        val id = pane.selectedAnnotationId ?: return
        commitCompareAnnotationChange(slot, pane.annotations, pane.annotations.filterNot { it.id == id }, selectedId = null)
    }

    fun clearCompareActivePane() {
        val state = _compareState.value
        val slot = state.activeSlot
        val pane = state.activePane
        if (pane.annotations.isEmpty()) return
        commitCompareAnnotationChange(slot, pane.annotations, emptyList(), selectedId = null)
    }

    fun undoCompareActivePane() {
        val state = _compareState.value
        val slot = state.activeSlot
        val pane = state.activePane
        val last = pane.undoStack.lastOrNull() ?: return
        updateComparePane(slot) {
            it.copy(
                annotations = last,
                undoStack = it.undoStack.dropLast(1),
                redoStack = it.redoStack + listOf(pane.annotations),
                selectedAnnotationId = null,
                pendingAnglePoints = emptyList(),
            )
        }
    }

    fun redoCompareActivePane() {
        val state = _compareState.value
        val slot = state.activeSlot
        val pane = state.activePane
        val next = pane.redoStack.lastOrNull() ?: return
        updateComparePane(slot) {
            it.copy(
                annotations = next,
                undoStack = it.undoStack + listOf(pane.annotations),
                redoStack = it.redoStack.dropLast(1),
                selectedAnnotationId = null,
                pendingAnglePoints = emptyList(),
            )
        }
    }

    fun clearCompareStatusMessage() {
        _compareState.update { it.copy(statusMessage = null) }
    }

    private fun commitCompareAnnotationChange(
        slot: CompareSlot,
        previous: List<AnnotationItem>,
        next: List<AnnotationItem>,
        selectedId: String? = null,
    ) {
        _compareState.update { it.copy(activeSlot = slot, overlaysVisible = true) }
        updateComparePane(slot) { pane ->
            pane.copy(
                annotations = next,
                undoStack = (pane.undoStack + listOf(previous)).takeLast(30),
                redoStack = emptyList(),
                selectedAnnotationId = selectedId,
            )
        }
    }

    private fun updateComparePane(slot: CompareSlot, transform: (ComparePaneState) -> ComparePaneState) {
        _compareState.update { state ->
            if (slot == CompareSlot.LEFT) {
                state.copy(left = transform(state.left))
            } else {
                state.copy(right = transform(state.right))
            }
        }
    }

    // --- Gemini Swing Coach Chatbot ---

    fun openCoachChat() {
        _chatState.update { it.copy(isOpen = true, errorMessage = null) }
    }

    fun closeCoachChat() {
        _chatState.update { it.copy(isOpen = false) }
    }

    fun selectCoachModelMode(mode: CoachModelMode) {
        coachRepository.setMode(mode)
        _chatState.update { it.copy(modelMode = mode, errorMessage = null) }
    }

    fun resetCoachChat() {
        coachRepository.resetConversation()
        _chatState.update {
            it.copy(
                messages = emptyList(),
                streamingText = null,
                isSending = false,
                errorMessage = null,
            )
        }
    }

    fun sendCoachMessage(prompt: String, attachCurrentFrames: Boolean) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty() || _chatState.value.isSending) return

        viewModelScope.launch {
            val attachedBitmaps = mutableListOf<Bitmap>()
            var contextSummary: String? = null

            if (attachCurrentFrames) {
                when (_currentScreen.value) {
                    AppScreen.Studio -> {
                        val s = _studioState.value
                        val session = s.session
                        if (session != null) {
                            val bmp = repository.renderBitmapForAi(
                                sourceType = session.sourceType,
                                videoPath = session.videoPath,
                                cameraAngle = session.cameraAngle,
                                positionMs = s.positionMs,
                                annotations = if (s.overlaysVisible) s.annotations else emptyList(),
                            )
                            if (bmp != null) attachedBitmaps.add(bmp)
                            contextSummary = "${session.club.displayName}, ${session.cameraAngle.displayName}, " +
                                "frame ${s.positionMs}ms, ${s.annotations.size} analytical lines drawn"
                        }
                    }
                    AppScreen.Compare -> {
                        val c = _compareState.value
                        val bmpA = repository.renderBitmapForAi(
                            sourceType = c.left.sourceType,
                            videoPath = c.left.videoPath,
                            cameraAngle = c.left.cameraAngle,
                            positionMs = c.left.positionMs,
                            annotations = if (c.overlaysVisible) c.left.annotations else emptyList(),
                        )
                        val bmpB = repository.renderBitmapForAi(
                            sourceType = c.right.sourceType,
                            videoPath = c.right.videoPath,
                            cameraAngle = c.right.cameraAngle,
                            positionMs = c.right.positionMs,
                            annotations = if (c.overlaysVisible) c.right.annotations else emptyList(),
                        )
                        if (bmpA != null) attachedBitmaps.add(bmpA)
                        if (bmpB != null) attachedBitmaps.add(bmpB)
                        contextSummary = "Side-by-side comparison: Image 1 is ${c.left.title} " +
                            "(${c.left.annotations.size} annotations) at ${c.left.positionMs}ms; " +
                            "Image 2 is ${c.right.title} (${c.right.annotations.size} annotations) at ${c.right.positionMs}ms"
                    }
                    AppScreen.Home, AppScreen.Swing3D, AppScreen.CourseMap, AppScreen.RangeTracker, AppScreen.GolfTips -> Unit
                }
            }

            val userMsg = ChatMessage(
                isUser = true,
                text = trimmed,
                attachedFramesCount = attachedBitmaps.size,
            )
            _chatState.update {
                it.copy(
                    messages = it.messages + userMsg,
                    streamingText = "",
                    isSending = true,
                    errorMessage = null,
                )
            }

            val accumulated = StringBuilder()
            try {
                withTimeout(60_000L) {
                    coachRepository.sendMessageStream(
                        promptText = trimmed,
                        attachedFrames = attachedBitmaps,
                        contextSummary = contextSummary,
                    ).collect { chunk ->
                        accumulated.append(chunk)
                        _chatState.update { it.copy(streamingText = accumulated.toString()) }
                    }
                }
                val finalReply = accumulated.toString().trim()
                if (finalReply.isNotEmpty()) {
                    _chatState.update {
                        it.copy(
                            messages = it.messages + ChatMessage(isUser = false, text = finalReply),
                            streamingText = null,
                            isSending = false,
                        )
                    }
                } else {
                    _chatState.update {
                        it.copy(
                            streamingText = null,
                            isSending = false,
                            errorMessage = "Gemini returned an empty response. Please try again.",
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini coach request timed out", e)
                _chatState.update {
                    it.copy(
                        streamingText = null,
                        isSending = false,
                        errorMessage = "Coach response timed out after 60 seconds. Please try again.",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI chat failed", e)
                _chatState.update {
                    it.copy(
                        streamingText = null,
                        isSending = false,
                        errorMessage = e.localizedMessage ?: "Unable to reach Gemini Coach right now.",
                    )
                }
            } finally {
                attachedBitmaps.forEach { if (!it.isRecycled) it.recycle() }
            }
        }
    }

    // --- Session Details & Bookmarks ---

    fun updateSessionDetails(
        title: String,
        club: GolfClub,
        angle: CameraAngle,
        notes: String,
    ) {
        _studioState.update { state ->
            val currentSession = state.session ?: return@update state
            state.copy(
                session = currentSession.copy(
                    title = title,
                    club = club,
                    cameraAngle = angle,
                    notes = notes,
                ),
            )
        }
        persistCurrentSession()
    }

    fun addBookmark(bookmark: SwingBookmark) {
        _studioState.update { state ->
            val currentSession = state.session ?: return@update state
            state.copy(
                session = currentSession.copy(
                    bookmarks = currentSession.bookmarks + bookmark,
                ),
            )
        }
        persistCurrentSession()
        showStatusMessage("Marked ${bookmark.label}")
    }

    fun removeBookmark(bookmarkId: String) {
        _studioState.update { state ->
            val currentSession = state.session ?: return@update state
            state.copy(
                session = currentSession.copy(
                    bookmarks = currentSession.bookmarks.filterNot { it.id == bookmarkId },
                ),
            )
        }
        persistCurrentSession()
    }

    fun exportAnnotatedSnapshot(onReady: (Uri) -> Unit) {
        val current = _studioState.value
        val session = current.session ?: return
        viewModelScope.launch {
            _studioState.update { it.copy(isExporting = true) }
            val uri = repository.exportSnapshot(
                session = session,
                positionMs = current.positionMs,
                annotations = if (current.overlaysVisible) current.annotations else emptyList(),
            )
            _studioState.update { it.copy(isExporting = false) }
            if (uri != null) {
                onReady(uri)
            } else {
                showStatusMessage("Could not export frame snapshot.")
            }
        }
    }

    fun clearStatusMessage() {
        _studioState.update { it.copy(statusMessage = null) }
    }

    private fun showStatusMessage(msg: String) {
        _studioState.update { it.copy(statusMessage = msg) }
    }

    private fun commitAnnotationChange(
        previous: List<AnnotationItem>,
        next: List<AnnotationItem>,
        selectedId: String? = _studioState.value.selectedAnnotationId,
        activeColorArgb: Long = _studioState.value.activeColorArgb,
        activeStrokeWidthDp: Float = _studioState.value.activeStrokeWidthDp,
        activeDashed: Boolean = _studioState.value.activeDashed,
    ) {
        _studioState.update { state ->
            val cappedUndo = (state.undoStack + listOf(previous)).takeLast(30)
            state.copy(
                annotations = next,
                undoStack = cappedUndo,
                redoStack = emptyList(),
                selectedAnnotationId = selectedId,
                activeColorArgb = activeColorArgb,
                activeStrokeWidthDp = activeStrokeWidthDp,
                activeDashed = activeDashed,
                overlaysVisible = true,
            )
        }
        persistCurrentSession()
    }

    // --- AI Image Generation & Editing Studio (Nano Banana 2.1) ---

    fun openImageStudio() {
        _imageStudioState.update { it.copy(isOpen = true, errorMessage = null) }
    }

    fun closeImageStudio() {
        _imageStudioState.update { it.copy(isOpen = false) }
    }

    fun setImageStudioSourceFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val bmp = imageRepository.decodeUriToBitmap(context, uri)
            if (bmp != null) {
                _imageStudioState.update {
                    it.copy(sourceBitmap = bmp, sourceLabel = "Gallery Photo", errorMessage = null)
                }
            } else {
                _imageStudioState.update {
                    it.copy(errorMessage = "Could not load selected image.")
                }
            }
        }
    }

    fun captureCurrentStudioFrameForImageEdit() {
        val s = _studioState.value
        val session = s.session ?: return
        viewModelScope.launch {
            val bmp = repository.renderBitmapForAi(
                sourceType = session.sourceType,
                videoPath = session.videoPath,
                cameraAngle = session.cameraAngle,
                positionMs = s.positionMs,
                annotations = if (s.overlaysVisible) s.annotations else emptyList(),
            )
            if (bmp != null) {
                _imageStudioState.update {
                    it.copy(
                        sourceBitmap = bmp,
                        sourceLabel = "Current Swing Frame",
                        errorMessage = null,
                    )
                }
            } else {
                _imageStudioState.update {
                    it.copy(errorMessage = "Could not capture the current frame.")
                }
            }
        }
    }

    fun clearImageStudioSource() {
        _imageStudioState.update { it.copy(sourceBitmap = null, sourceLabel = null) }
    }

    fun generateOrEditSwingImage(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty() || _imageStudioState.value.isGenerating) return
        val source = _imageStudioState.value.sourceBitmap
        viewModelScope.launch {
            _imageStudioState.update { it.copy(isGenerating = true, errorMessage = null) }
            try {
                val output = if (source != null) {
                    imageRepository.editImage(source, trimmed)
                } else {
                    imageRepository.generateImage(trimmed)
                }
                _imageStudioState.update {
                    it.copy(resultBitmap = output, isGenerating = false, errorMessage = null)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Image generation timed out", e)
                _imageStudioState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = "Image generation timed out after 60 seconds. Please retry.",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                _imageStudioState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = e.localizedMessage ?: "Failed to generate image.",
                    )
                }
            }
        }
    }

    fun shareGeneratedImage(context: Context, onReady: (Uri) -> Unit) {
        val bitmap = _imageStudioState.value.resultBitmap ?: return
        viewModelScope.launch {
            val uri = imageRepository.saveBitmapForShare(context, bitmap)
            if (uri != null) {
                onReady(uri)
            } else {
                _imageStudioState.update { it.copy(errorMessage = "Could not prepare image for sharing.") }
            }
        }
    }

    private fun persistCurrentSession() {
        val state = _studioState.value
        val currentSession = state.session ?: return
        if (currentSession.id.isBlank()) return
        val toSave = currentSession.copy(
            annotations = state.annotations,
            durationMs = state.durationMs,
        )
        _studioState.update { it.copy(session = toSave) }
        viewModelScope.launch {
            repository.updateSession(toSave)
                .onFailure { err ->
                    _syncError.value = err.message ?: "Failed to sync swing updates."
                }
        }
    }

    private fun stopAllLoops() {
        stopPracticeLoop()
        stopCompareLoop()
    }

    private fun formatSignedOffset(ms: Long): String {
        val sign = if (ms >= 0L) "+" else "-"
        val absMs = kotlin.math.abs(ms)
        return "$sign${"%.2f".format(absMs / 1000f)}s"
    }

    override fun onCleared() {
        super.onCleared()
        stopAllLoops()
        stopRangeSensors()
    }

    class Factory(
        private val userId: String,
        private val repository: FirestoreSwingRepository,
        private val coachRepository: SwingCoachRepository,
        private val imageRepository: SwingImageRepository,
        private val golfTipsRepository: GolfTipsRepository,
        private val locationRepository: LocationAndCoursesRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SwingStudioViewModel(
                userId = userId,
                repository = repository,
                coachRepository = coachRepository,
                imageRepository = imageRepository,
                golfTipsRepository = golfTipsRepository,
                locationRepository = locationRepository,
            ) as T
        }
    }
}
