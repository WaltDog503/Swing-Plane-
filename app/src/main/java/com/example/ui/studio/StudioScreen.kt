package com.example.ui.studio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.GridGoldenratio
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AnnotationItem
import com.example.model.CameraAngle
import com.example.model.DrawingTool
import com.example.model.GolfClub
import com.example.model.NormalizedPoint
import com.example.model.SwingBookmark
import com.example.model.SwingPreset
import com.example.model.SwingSourceType
import com.example.ui.StudioUiState
import com.example.ui.theme.FairwayEmerald
import com.example.ui.theme.PineBorder
import com.example.ui.theme.PineObsidian
import com.example.ui.theme.TelemetryTextStyle
import com.example.ui.theme.TourGold

@Composable
fun StudioScreen(
    state: StudioUiState,
    onBack: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onStepFrame: (Int) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onVideoPositionUpdated: (Long) -> Unit,
    onVideoDurationKnown: (Long) -> Unit,
    onVideoAspectRatioKnown: (Float) -> Unit,
    onSeekConsumed: () -> Unit,
    onSelectTool: (DrawingTool) -> Unit,
    onSelectColor: (Long) -> Unit,
    onCycleStrokeWidth: () -> Unit,
    onToggleDashed: () -> Unit,
    onToggleOverlaysVisible: () -> Unit,
    onAddAnnotation: (AnnotationItem) -> Unit,
    onUpdateAnnotation: (AnnotationItem, Boolean) -> Unit,
    onSelectAnnotation: (String?) -> Unit,
    onAnglePointTapped: (NormalizedPoint) -> Unit,
    onDeleteSelected: () -> Unit,
    onClearAll: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onApplyPreset: (SwingPreset) -> Unit,
    onSaveDetails: (title: String, club: GolfClub, angle: CameraAngle, notes: String) -> Unit,
    onAddBookmark: (SwingBookmark) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onExportSnapshot: () -> Unit,
    onOpenCompare: () -> Unit,
    onOpenCoachChat: () -> Unit,
    onClearStatusMessage: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val session = state.session ?: return
    var showPresetsSheet by remember { mutableStateOf(false) }
    var showDetailsSheet by remember { mutableStateOf(false) }
    var showBookmarkDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onClearStatusMessage()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PineObsidian)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Studio Telemetry Bar
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, PineBorder.copy(alpha = 0.55f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("studio_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        Text(
                            text = session.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${session.club.shortCode} · ${session.cameraAngle.badge} · ${state.annotations.size} guides",
                            style = TelemetryTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }

                    IconButton(
                        onClick = onUndo,
                        enabled = state.canUndo,
                        modifier = Modifier.testTag("studio_undo_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = stringResource(R.string.action_undo),
                            tint = if (state.canUndo) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            },
                        )
                    }

                    IconButton(
                        onClick = onRedo,
                        enabled = state.canRedo,
                        modifier = Modifier.testTag("studio_redo_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Redo,
                            contentDescription = stringResource(R.string.action_redo),
                            tint = if (state.canRedo) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            },
                        )
                    }

                    IconButton(
                        onClick = onToggleOverlaysVisible,
                        modifier = Modifier.testTag("studio_visibility_button"),
                    ) {
                        Icon(
                            imageVector = if (state.overlaysVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                            contentDescription = stringResource(R.string.action_toggle_visibility),
                            tint = if (state.overlaysVisible) FairwayEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    IconButton(
                        onClick = { showPresetsSheet = true },
                        modifier = Modifier.testTag("studio_presets_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GridGoldenratio,
                            contentDescription = stringResource(R.string.action_presets),
                            tint = TourGold,
                        )
                    }

                    IconButton(
                        onClick = onOpenCompare,
                        modifier = Modifier.testTag("studio_compare_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Compare,
                            contentDescription = "Compare side-by-side",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    IconButton(
                        onClick = onOpenCoachChat,
                        modifier = Modifier.testTag("studio_coach_chat_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "Ask Gemini Swing Coach",
                            tint = FairwayEmerald,
                        )
                    }

                    IconButton(
                        onClick = { showDetailsSheet = true },
                        modifier = Modifier.testTag("studio_notes_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Notes,
                            contentDescription = stringResource(R.string.action_session_notes),
                        )
                    }

                    IconButton(
                        onClick = onExportSnapshot,
                        enabled = !state.isExporting,
                        modifier = Modifier.testTag("studio_share_button"),
                    ) {
                        if (state.isExporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = FairwayEmerald,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.IosShare,
                                contentDescription = stringResource(R.string.action_share_frame),
                            )
                        }
                    }
                }
            }

            // Center Video / Practice Viewport + Interactive Drawing Canvas
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(PineObsidian)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                val containerAspect = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else 1f
                val targetAspect = if (session.sourceType == SwingSourceType.VIDEO_FILE) {
                    state.videoAspectRatio
                } else {
                    0.78f
                }

                val viewportModifier = if (containerAspect > targetAspect) {
                    Modifier
                        .fillMaxHeight()
                        .aspectRatio(targetAspect)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(targetAspect)
                }

                Box(
                    modifier = viewportModifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                ) {
                    if (session.sourceType == SwingSourceType.VIDEO_FILE && !session.videoPath.isNullOrBlank()) {
                        VideoPlayerSurface(
                            videoPath = session.videoPath,
                            isPlaying = state.isPlaying,
                            playbackSpeed = state.playbackSpeed,
                            seekRequestMs = state.seekRequestMs,
                            onSeekConsumed = onSeekConsumed,
                            onPositionChanged = onVideoPositionUpdated,
                            onDurationKnown = onVideoDurationKnown,
                            onVideoAspectRatioKnown = onVideoAspectRatioKnown,
                            onPlaybackEnded = {},
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        PracticeSwingCanvas(
                            positionMs = state.positionMs,
                            cameraAngle = session.cameraAngle,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    // Precision laser drawing canvas anchored to exact video bounds
                    SwingDrawingCanvas(
                        annotations = state.annotations,
                        overlaysVisible = state.overlaysVisible,
                        activeTool = state.activeTool,
                        activeColorArgb = state.activeColorArgb,
                        activeStrokeWidthDp = state.activeStrokeWidthDp,
                        activeDashed = state.activeDashed,
                        selectedAnnotationId = state.selectedAnnotationId,
                        pendingAnglePoints = state.pendingAnglePoints,
                        onAddAnnotation = onAddAnnotation,
                        onUpdateAnnotation = onUpdateAnnotation,
                        onSelectAnnotation = onSelectAnnotation,
                        onAnglePointTapped = onAnglePointTapped,
                        modifier = Modifier.fillMaxSize(),
                    )

                    // Contextual subtle hint chip in bottom-center of viewport
                    val hintRes = when (state.activeTool) {
                        DrawingTool.SELECT -> R.string.hint_select_tool
                        DrawingTool.LINE -> R.string.hint_line_tool
                        DrawingTool.ANGLE -> R.string.hint_angle_tool
                        DrawingTool.CIRCLE -> R.string.hint_circle_tool
                        DrawingTool.BOX -> R.string.hint_box_tool
                        DrawingTool.PLUMB -> R.string.hint_plumb_tool
                        DrawingTool.FREEHAND -> R.string.hint_freehand_tool
                    }
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 8.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = PineObsidian.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, PineBorder.copy(alpha = 0.8f)),
                    ) {
                        Text(
                            text = stringResource(hintRes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            // Bottom Precision Frame-by-Frame Timeline
            PrecisionTimelineBar(
                positionMs = state.positionMs,
                durationMs = state.durationMs,
                isPlaying = state.isPlaying,
                playbackSpeed = state.playbackSpeed,
                bookmarks = session.bookmarks,
                onTogglePlay = onTogglePlay,
                onSeek = onSeek,
                onStepFrame = onStepFrame,
                onSelectSpeed = onSelectSpeed,
                onAddBookmarkClick = { showBookmarkDialog = true },
            )

            // Bottom Drawing Toolkit Dock
            DrawingToolkitDock(
                activeTool = state.activeTool,
                activeColorArgb = state.activeColorArgb,
                activeStrokeWidthDp = state.activeStrokeWidthDp,
                activeDashed = state.activeDashed,
                hasSelection = state.selectedAnnotationId != null,
                hasAnnotations = state.annotations.isNotEmpty(),
                onSelectTool = onSelectTool,
                onSelectColor = onSelectColor,
                onCycleStrokeWidth = onCycleStrokeWidth,
                onToggleDashed = onToggleDashed,
                onDeleteSelected = onDeleteSelected,
                onClearAll = onClearAll,
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 56.dp),
        )
    }

    if (showPresetsSheet) {
        PresetsBottomSheet(
            onApplyPreset = onApplyPreset,
            onDismiss = { showPresetsSheet = false },
        )
    }

    if (showDetailsSheet) {
        SessionDetailsBottomSheet(
            session = session,
            onSaveDetails = onSaveDetails,
            onDeleteBookmark = onRemoveBookmark,
            onJumpToBookmark = onSeek,
            onDismiss = { showDetailsSheet = false },
        )
    }

    if (showBookmarkDialog) {
        AddBookmarkDialog(
            positionMs = state.positionMs,
            onAddBookmark = onAddBookmark,
            onDismiss = { showBookmarkDialog = false },
        )
    }
}
