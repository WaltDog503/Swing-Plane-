package com.example.ui.compare

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AnnotationItem
import com.example.model.CameraAngle
import com.example.model.DrawingTool
import com.example.model.GeometryMath
import com.example.model.NormalizedPoint
import com.example.model.SwingSession
import com.example.model.SwingSourceType
import com.example.ui.ComparePaneState
import com.example.ui.CompareSlot
import com.example.ui.ComparisonUiState
import com.example.ui.studio.DrawingToolkitDock
import com.example.ui.studio.PracticeSwingCanvas
import com.example.ui.studio.SwingDrawingCanvas
import com.example.ui.studio.VideoPlayerSurface
import com.example.ui.theme.FairwayEmerald
import com.example.ui.theme.PineBorder
import com.example.ui.theme.PineObsidian
import com.example.ui.theme.PineSurfaceElevated
import com.example.ui.theme.TelemetryTextStyle
import com.example.ui.theme.TourGold

private val COMPARE_SPEEDS = listOf(0.1f, 0.25f, 0.5f, 1.0f)

@Composable
fun ComparisonScreen(
    state: ComparisonUiState,
    savedSessions: List<SwingSession>,
    onBack: () -> Unit,
    onSelectActiveSlot: (CompareSlot) -> Unit,
    onUploadVideoForSlot: (CompareSlot) -> Unit,
    onLoadSavedSessionForSlot: (CompareSlot, SwingSession) -> Unit,
    onLoadPracticeForSlot: (CompareSlot, CameraAngle) -> Unit,
    onToggleSyncLock: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeekMaster: (Long) -> Unit,
    onStepFrame: (deltaFrames: Int, targetSlot: CompareSlot?) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onVideoPositionUpdated: (CompareSlot, Long) -> Unit,
    onVideoDurationKnown: (CompareSlot, Long) -> Unit,
    onSeekConsumed: (CompareSlot) -> Unit,
    onSelectTool: (DrawingTool) -> Unit,
    onSelectColor: (Long) -> Unit,
    onCycleStrokeWidth: () -> Unit,
    onToggleDashed: () -> Unit,
    onToggleOverlaysVisible: () -> Unit,
    onAddAnnotation: (CompareSlot, AnnotationItem) -> Unit,
    onUpdateAnnotation: (CompareSlot, AnnotationItem, Boolean) -> Unit,
    onSelectAnnotation: (CompareSlot, String?) -> Unit,
    onAnglePointTapped: (CompareSlot, NormalizedPoint) -> Unit,
    onDeleteSelected: () -> Unit,
    onClearActivePane: () -> Unit,
    onUndoActivePane: () -> Unit,
    onRedoActivePane: () -> Unit,
    onOpenCoachChat: () -> Unit,
    onClearStatusMessage: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onClearStatusMessage()
        }
    }

    val activePane = state.activePane
    val activeAccent = if (state.activeSlot == CompareSlot.LEFT) FairwayEmerald else TourGold

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PineObsidian)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Comparison Toolbar
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, PineBorder.copy(alpha = 0.6f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("compare_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }

                    // Active pane indicator selector (A / B)
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SlotTogglePill(
                            label = "A",
                            selected = state.activeSlot == CompareSlot.LEFT,
                            accent = FairwayEmerald,
                            onClick = { onSelectActiveSlot(CompareSlot.LEFT) },
                            testTag = "compare_select_slot_a",
                        )
                        SlotTogglePill(
                            label = "B",
                            selected = state.activeSlot == CompareSlot.RIGHT,
                            accent = TourGold,
                            onClick = { onSelectActiveSlot(CompareSlot.RIGHT) },
                            testTag = "compare_select_slot_b",
                        )
                        Text(
                            text = if (state.activeSlot == CompareSlot.LEFT) "Drawing A" else "Drawing B",
                            style = TelemetryTextStyle,
                            color = activeAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    IconButton(
                        onClick = onUndoActivePane,
                        enabled = activePane.canUndo,
                        modifier = Modifier.testTag("compare_undo_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = stringResource(R.string.action_undo),
                            tint = if (activePane.canUndo) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            },
                        )
                    }

                    IconButton(
                        onClick = onRedoActivePane,
                        enabled = activePane.canRedo,
                        modifier = Modifier.testTag("compare_redo_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Redo,
                            contentDescription = stringResource(R.string.action_redo),
                            tint = if (activePane.canRedo) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            },
                        )
                    }

                    IconButton(
                        onClick = onToggleOverlaysVisible,
                        modifier = Modifier.testTag("compare_visibility_button"),
                    ) {
                        Icon(
                            imageVector = if (state.overlaysVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                            contentDescription = stringResource(R.string.action_toggle_visibility),
                            tint = if (state.overlaysVisible) FairwayEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    IconButton(
                        onClick = onOpenCoachChat,
                        modifier = Modifier.testTag("compare_coach_chat_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "Ask Gemini Swing Coach",
                            tint = FairwayEmerald,
                        )
                    }
                }
            }

            // Side-by-side Dual Video Stage with Independent Drawing Canvases
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CompareVideoPane(
                    slot = CompareSlot.LEFT,
                    slotBadge = "A",
                    accentColor = FairwayEmerald,
                    pane = state.left,
                    isActiveSlot = state.activeSlot == CompareSlot.LEFT,
                    isImporting = state.isImportingSlot == CompareSlot.LEFT,
                    isPlaying = state.isPlaying && (state.isSyncLocked || state.activeSlot == CompareSlot.LEFT),
                    playbackSpeed = state.playbackSpeed,
                    overlaysVisible = state.overlaysVisible,
                    activeTool = state.activeTool,
                    activeColorArgb = state.activeColorArgb,
                    activeStrokeWidthDp = state.activeStrokeWidthDp,
                    activeDashed = state.activeDashed,
                    savedSessions = savedSessions,
                    onActivate = { onSelectActiveSlot(CompareSlot.LEFT) },
                    onUploadVideo = { onUploadVideoForSlot(CompareSlot.LEFT) },
                    onLoadSession = { onLoadSavedSessionForSlot(CompareSlot.LEFT, it) },
                    onLoadPractice = { onLoadPracticeForSlot(CompareSlot.LEFT, it) },
                    onStepFrame = { delta -> onStepFrame(delta, CompareSlot.LEFT) },
                    onVideoPositionUpdated = { onVideoPositionUpdated(CompareSlot.LEFT, it) },
                    onVideoDurationKnown = { onVideoDurationKnown(CompareSlot.LEFT, it) },
                    onSeekConsumed = { onSeekConsumed(CompareSlot.LEFT) },
                    onAddAnnotation = { onAddAnnotation(CompareSlot.LEFT, it) },
                    onUpdateAnnotation = { item, commit -> onUpdateAnnotation(CompareSlot.LEFT, item, commit) },
                    onSelectAnnotation = { onSelectAnnotation(CompareSlot.LEFT, it) },
                    onAnglePointTapped = { onAnglePointTapped(CompareSlot.LEFT, it) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )

                CompareVideoPane(
                    slot = CompareSlot.RIGHT,
                    slotBadge = "B",
                    accentColor = TourGold,
                    pane = state.right,
                    isActiveSlot = state.activeSlot == CompareSlot.RIGHT,
                    isImporting = state.isImportingSlot == CompareSlot.RIGHT,
                    isPlaying = state.isPlaying && (state.isSyncLocked || state.activeSlot == CompareSlot.RIGHT),
                    playbackSpeed = state.playbackSpeed,
                    overlaysVisible = state.overlaysVisible,
                    activeTool = state.activeTool,
                    activeColorArgb = state.activeColorArgb,
                    activeStrokeWidthDp = state.activeStrokeWidthDp,
                    activeDashed = state.activeDashed,
                    savedSessions = savedSessions,
                    onActivate = { onSelectActiveSlot(CompareSlot.RIGHT) },
                    onUploadVideo = { onUploadVideoForSlot(CompareSlot.RIGHT) },
                    onLoadSession = { onLoadSavedSessionForSlot(CompareSlot.RIGHT, it) },
                    onLoadPractice = { onLoadPracticeForSlot(CompareSlot.RIGHT, it) },
                    onStepFrame = { delta -> onStepFrame(delta, CompareSlot.RIGHT) },
                    onVideoPositionUpdated = { onVideoPositionUpdated(CompareSlot.RIGHT, it) },
                    onVideoDurationKnown = { onVideoDurationKnown(CompareSlot.RIGHT, it) },
                    onSeekConsumed = { onSeekConsumed(CompareSlot.RIGHT) },
                    onAddAnnotation = { onAddAnnotation(CompareSlot.RIGHT, it) },
                    onUpdateAnnotation = { item, commit -> onUpdateAnnotation(CompareSlot.RIGHT, item, commit) },
                    onSelectAnnotation = { onSelectAnnotation(CompareSlot.RIGHT, it) },
                    onAnglePointTapped = { onAnglePointTapped(CompareSlot.RIGHT, it) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }

            // Master Sync & Frame-by-Frame Transport Bar
            CompareMasterTransport(
                state = state,
                onToggleSyncLock = onToggleSyncLock,
                onTogglePlay = onTogglePlay,
                onSeekMaster = onSeekMaster,
                onStepBothOrActive = { delta -> onStepFrame(delta, null) },
                onSelectSpeed = onSelectSpeed,
            )

            // Independent Drawing Toolkit (applies to whichever video pane user draws on)
            DrawingToolkitDock(
                activeTool = state.activeTool,
                activeColorArgb = state.activeColorArgb,
                activeStrokeWidthDp = state.activeStrokeWidthDp,
                activeDashed = state.activeDashed,
                hasSelection = activePane.selectedAnnotationId != null,
                hasAnnotations = activePane.annotations.isNotEmpty(),
                onSelectTool = onSelectTool,
                onSelectColor = onSelectColor,
                onCycleStrokeWidth = onCycleStrokeWidth,
                onToggleDashed = onToggleDashed,
                onDeleteSelected = onDeleteSelected,
                onClearAll = onClearActivePane,
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 56.dp),
        )
    }
}

@Composable
private fun SlotTogglePill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) accent else PineSurfaceElevated,
        border = BorderStroke(1.dp, if (selected) accent else PineBorder),
        modifier = Modifier.testTag(testTag),
    ) {
        Text(
            text = label,
            style = TelemetryTextStyle.copy(fontWeight = FontWeight.Bold),
            color = if (selected) PineObsidian else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun CompareVideoPane(
    slot: CompareSlot,
    slotBadge: String,
    accentColor: Color,
    pane: ComparePaneState,
    isActiveSlot: Boolean,
    isImporting: Boolean,
    isPlaying: Boolean,
    playbackSpeed: Float,
    overlaysVisible: Boolean,
    activeTool: DrawingTool,
    activeColorArgb: Long,
    activeStrokeWidthDp: Float,
    activeDashed: Boolean,
    savedSessions: List<SwingSession>,
    onActivate: () -> Unit,
    onUploadVideo: () -> Unit,
    onLoadSession: (SwingSession) -> Unit,
    onLoadPractice: (CameraAngle) -> Unit,
    onStepFrame: (Int) -> Unit,
    onVideoPositionUpdated: (Long) -> Unit,
    onVideoDurationKnown: (Long) -> Unit,
    onSeekConsumed: () -> Unit,
    onAddAnnotation: (AnnotationItem) -> Unit,
    onUpdateAnnotation: (AnnotationItem, Boolean) -> Unit,
    onSelectAnnotation: (String?) -> Unit,
    onAnglePointTapped: (NormalizedPoint) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showSourceMenu by remember { mutableStateOf(false) }
    val frameNum = (pane.positionMs / 33L).toInt() + 1

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(
                width = if (isActiveSlot) 1.5.dp else 1.dp,
                color = if (isActiveSlot) accentColor else PineBorder,
                shape = RoundedCornerShape(14.dp),
            ),
    ) {
        // Pane Header: Badge + Upload Video menu
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PineSurfaceElevated)
                .clickable(onClick = onActivate)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(accentColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = slotBadge,
                        style = TelemetryTextStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = PineObsidian,
                    )
                }
                Text(
                    text = pane.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Box {
                Surface(
                    onClick = { showSourceMenu = true },
                    shape = RoundedCornerShape(8.dp),
                    color = accentColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
                    modifier = Modifier.testTag("compare_upload_${slotBadge.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.UploadFile,
                            contentDescription = "Load video $slotBadge",
                            tint = accentColor,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "Load",
                            style = TelemetryTextStyle.copy(fontSize = 10.sp),
                            color = accentColor,
                        )
                    }
                }

                DropdownMenu(
                    expanded = showSourceMenu,
                    onDismissRequest = { showSourceMenu = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Upload Video File...") },
                        onClick = {
                            showSourceMenu = false
                            onUploadVideo()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Practice Model · Down-the-Line") },
                        onClick = {
                            showSourceMenu = false
                            onLoadPractice(CameraAngle.DOWN_THE_LINE)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Practice Model · Face-On") },
                        onClick = {
                            showSourceMenu = false
                            onLoadPractice(CameraAngle.FACE_ON)
                        },
                    )
                    if (savedSessions.isNotEmpty()) {
                        HorizontalDivider()
                        savedSessions.take(5).forEach { saved ->
                            DropdownMenuItem(
                                text = { Text("Saved: ${saved.title}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                onClick = {
                                    showSourceMenu = false
                                    onLoadSession(saved)
                                },
                            )
                        }
                    }
                }
            }
        }

        // Video / Practice Surface + Independent Drawing Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (pane.sourceType == SwingSourceType.VIDEO_FILE && !pane.videoPath.isNullOrBlank()) {
                VideoPlayerSurface(
                    videoPath = pane.videoPath,
                    isPlaying = isPlaying,
                    playbackSpeed = playbackSpeed,
                    seekRequestMs = pane.seekRequestMs,
                    onSeekConsumed = onSeekConsumed,
                    onPositionChanged = onVideoPositionUpdated,
                    onDurationKnown = onVideoDurationKnown,
                    onVideoAspectRatioKnown = {},
                    onPlaybackEnded = {},
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                PracticeSwingCanvas(
                    positionMs = pane.positionMs,
                    cameraAngle = pane.cameraAngle,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            SwingDrawingCanvas(
                annotations = pane.annotations,
                overlaysVisible = overlaysVisible,
                activeTool = activeTool,
                activeColorArgb = activeColorArgb,
                activeStrokeWidthDp = activeStrokeWidthDp,
                activeDashed = activeDashed,
                selectedAnnotationId = pane.selectedAnnotationId,
                pendingAnglePoints = pane.pendingAnglePoints,
                onAddAnnotation = onAddAnnotation,
                onUpdateAnnotation = onUpdateAnnotation,
                onSelectAnnotation = onSelectAnnotation,
                onAnglePointTapped = onAnglePointTapped,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("compare_canvas_${slotBadge.lowercase()}"),
            )

            if (isImporting) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(PineObsidian.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = accentColor,
                        strokeWidth = 2.5.dp,
                    )
                }
            }
        }

        // Per-pane Micro Alignment Bar (-1f / timecode / +1f)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PineSurfaceElevated)
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                onClick = { onStepFrame(-1) },
                shape = RoundedCornerShape(6.dp),
                color = PineObsidian,
                modifier = Modifier.testTag("compare_step_back_${slotBadge.lowercase()}"),
            ) {
                Text(
                    text = "-1f",
                    style = TelemetryTextStyle.copy(fontSize = 10.sp),
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                )
            }

            Text(
                text = "${GeometryMath.formatTimecode(pane.positionMs)} · F$frameNum",
                style = TelemetryTextStyle.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )

            Surface(
                onClick = { onStepFrame(1) },
                shape = RoundedCornerShape(6.dp),
                color = PineObsidian,
                modifier = Modifier.testTag("compare_step_fwd_${slotBadge.lowercase()}"),
            ) {
                Text(
                    text = "+1f",
                    style = TelemetryTextStyle.copy(fontSize = 10.sp),
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun CompareMasterTransport(
    state: ComparisonUiState,
    onToggleSyncLock: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeekMaster: (Long) -> Unit,
    onStepBothOrActive: (Int) -> Unit,
    onSelectSpeed: (Float) -> Unit,
) {
    val driverPane = if (state.isSyncLocked) state.left else state.activePane
    val safeDuration = driverPane.durationMs.coerceAtLeast(100L)
    val progress = (driverPane.positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val offsetLabel = remember(state.syncOffsetMs) {
        val sign = if (state.syncOffsetMs >= 0L) "+" else "-"
        "$sign${"%.2f".format(kotlin.math.abs(state.syncOffsetMs) / 1000f)}s"
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Sync Lock button
                Surface(
                    onClick = onToggleSyncLock,
                    shape = RoundedCornerShape(10.dp),
                    color = if (state.isSyncLocked) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    border = BorderStroke(
                        1.dp,
                        if (state.isSyncLocked) FairwayEmerald else TourGold,
                    ),
                    modifier = Modifier.testTag("compare_sync_lock_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = if (state.isSyncLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                            contentDescription = "Toggle sync lock",
                            tint = if (state.isSyncLocked) FairwayEmerald else TourGold,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (state.isSyncLocked) "SYNC $offsetLabel" else "ALIGN ${if (state.activeSlot == CompareSlot.LEFT) "A" else "B"}",
                            style = TelemetryTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = if (state.isSyncLocked) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                        )
                    }
                }

                // Speed pills
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    COMPARE_SPEEDS.forEach { spd ->
                        val selected = kotlin.math.abs(state.playbackSpeed - spd) < 0.02f
                        val label = if (spd == 1.0f) "1x" else "${spd}x"
                        Surface(
                            onClick = { onSelectSpeed(spd) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else PineSurfaceElevated,
                            border = if (selected) BorderStroke(1.dp, FairwayEmerald) else null,
                        ) {
                            Text(
                                text = label,
                                style = TelemetryTextStyle.copy(fontSize = 10.sp),
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(
                    onClick = { onStepBothOrActive(-1) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("compare_master_step_back"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipPrevious,
                        contentDescription = stringResource(R.string.action_step_back),
                    )
                }

                Surface(
                    onClick = onTogglePlay,
                    shape = CircleShape,
                    color = FairwayEmerald,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("compare_master_play_pause"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = stringResource(
                                if (state.isPlaying) R.string.action_pause else R.string.action_play,
                            ),
                            tint = PineObsidian,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }

                IconButton(
                    onClick = { onStepBothOrActive(1) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("compare_master_step_fwd"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = stringResource(R.string.action_step_forward),
                    )
                }

                Slider(
                    value = progress,
                    onValueChange = { frac ->
                        onSeekMaster((frac * safeDuration).toLong())
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("compare_master_scrubber"),
                    colors = SliderDefaults.colors(
                        thumbColor = if (state.isSyncLocked) FairwayEmerald else TourGold,
                        activeTrackColor = if (state.isSyncLocked) FairwayEmerald else TourGold,
                    ),
                )
            }
        }
    }
}
