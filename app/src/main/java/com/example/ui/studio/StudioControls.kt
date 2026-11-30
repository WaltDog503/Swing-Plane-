package com.example.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.VerticalAlignCenter
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DrawingTool
import com.example.model.GeometryMath
import com.example.model.SwingBookmark
import com.example.ui.theme.DrawingColorPalette
import com.example.ui.theme.FairwayEmerald
import com.example.ui.theme.PineBorder
import com.example.ui.theme.PineObsidian
import com.example.ui.theme.PineSurfaceElevated
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.TelemetryTextStyle
import com.example.ui.theme.TourGold
import kotlin.math.roundToInt

private val PLAYBACK_SPEEDS = listOf(0.1f, 0.25f, 0.5f, 1.0f)
private val STROKE_WIDTHS = listOf(2.0f, 3.2f, 5.0f)

@Composable
fun PrecisionTimelineBar(
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    playbackSpeed: Float,
    bookmarks: List<SwingBookmark>,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onStepFrame: (Int) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onAddBookmarkClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeDuration = durationMs.coerceAtLeast(100L)
    val progress = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val frameIndex = (positionMs / 33L).toInt() + 1

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            // Bookmark jump chips (if any) + Timecode telemetry row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = GeometryMath.formatTimecode(positionMs),
                        style = TelemetryTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = FairwayEmerald,
                    )
                    Text(
                        text = "/ ${GeometryMath.formatTimecode(safeDuration)}",
                        style = TelemetryTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = "F$frameIndex",
                            style = TelemetryTextStyle.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }

                // Speed selector pill row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PLAYBACK_SPEEDS.forEach { spd ->
                        val selected = kotlin.math.abs(playbackSpeed - spd) < 0.02f
                        val label = if (spd == 1.0f) "1x" else "${spd}x"
                        Surface(
                            modifier = Modifier
                                .testTag("speed_${label}")
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectSpeed(spd) },
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            border = if (selected) BorderStroke(1.dp, FairwayEmerald) else null,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = label,
                                style = TelemetryTextStyle.copy(fontSize = 11.sp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            // Custom precision scrubber track with bookmark ticks
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .padding(horizontal = 10.dp),
                ) {
                    val tickCount = 30
                    for (i in 0..tickCount) {
                        val x = size.width * i / tickCount
                        val major = i % 5 == 0
                        val tickH = if (major) size.height else size.height * 0.45f
                        drawLine(
                            color = PineBorder.copy(alpha = if (major) 0.9f else 0.5f),
                            start = Offset(x, (size.height - tickH) / 2f),
                            end = Offset(x, (size.height + tickH) / 2f),
                            strokeWidth = if (major) 1.5.dp.toPx() else 1.dp.toPx(),
                        )
                    }
                    // Bookmark pins on the scrubber bar
                    bookmarks.forEach { bm ->
                        val bx = size.width * (bm.positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
                        drawCircle(
                            color = Color(bm.colorArgb),
                            radius = 4.5.dp.toPx(),
                            center = Offset(bx, size.height / 2f),
                        )
                    }
                }

                Slider(
                    value = progress,
                    onValueChange = { fraction ->
                        onSeek((fraction * safeDuration).toLong())
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("timeline_scrubber"),
                    colors = SliderDefaults.colors(
                        thumbColor = FairwayEmerald,
                        activeTrackColor = FairwayEmerald,
                        inactiveTrackColor = Color.Transparent,
                    ),
                )
            }

            // Transport controls + bookmark pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = { onStepFrame(-1) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("step_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipPrevious,
                            contentDescription = stringResource(R.string.action_step_back),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    Surface(
                        onClick = onTogglePlay,
                        shape = CircleShape,
                        color = FairwayEmerald,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("play_pause_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = stringResource(
                                    if (isPlaying) R.string.action_pause else R.string.action_play,
                                ),
                                tint = PineObsidian,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }

                    IconButton(
                        onClick = { onStepFrame(1) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("step_forward_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = stringResource(R.string.action_step_forward),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                // Scrollable swing position bookmark pills + add button
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    bookmarks.sortedBy { it.positionMs }.forEach { bm ->
                        val nearCurrent = kotlin.math.abs(bm.positionMs - positionMs) < 70L
                        val bmColor = Color(bm.colorArgb)
                        Surface(
                            onClick = { onSeek(bm.positionMs) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (nearCurrent) bmColor.copy(alpha = 0.24f) else PineSurfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (nearCurrent) bmColor else PineBorder,
                            ),
                            modifier = Modifier.testTag("bookmark_${bm.label}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(bmColor, CircleShape),
                                )
                                Text(
                                    text = bm.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = onAddBookmarkClick,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, TourGold.copy(alpha = 0.55f)),
                        modifier = Modifier.testTag("add_bookmark_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BookmarkAdd,
                                contentDescription = stringResource(R.string.action_add_bookmark),
                                tint = TourGold,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "Mark",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DrawingToolkitDock(
    activeTool: DrawingTool,
    activeColorArgb: Long,
    activeStrokeWidthDp: Float,
    activeDashed: Boolean,
    hasSelection: Boolean,
    hasAnnotations: Boolean,
    onSelectTool: (DrawingTool) -> Unit,
    onSelectColor: (Long) -> Unit,
    onCycleStrokeWidth: () -> Unit,
    onToggleDashed: () -> Unit,
    onDeleteSelected: () -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, PineBorder.copy(alpha = 0.65f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Row 1: Color swatches + Stroke width + Dashed toggle + Delete/Clear
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DrawingColorPalette.forEach { swatch ->
                        val isSelected = swatch.argb == activeColorArgb
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(swatch.color)
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) Color.White else PineBorder,
                                    shape = CircleShape,
                                )
                                .clickable { onSelectColor(swatch.argb) }
                                .testTag("color_${swatch.name.lowercase().replace(" ", "_")}"),
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Stroke thickness cycle chip
                    val widthIdx = STROKE_WIDTHS.indexOfFirst { kotlin.math.abs(it - activeStrokeWidthDp) < 0.4f }
                        .coerceAtLeast(0)
                    val widthLabel = when (widthIdx) {
                        0 -> "Thin"
                        1 -> "Med"
                        else -> "Bold"
                    }
                    Surface(
                        onClick = onCycleStrokeWidth,
                        shape = RoundedCornerShape(8.dp),
                        color = PineSurfaceElevated,
                        border = BorderStroke(1.dp, PineBorder),
                        modifier = Modifier.testTag("stroke_width_button"),
                    ) {
                        Text(
                            text = widthLabel,
                            style = TelemetryTextStyle.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        )
                    }

                    // Solid / Dashed toggle
                    Surface(
                        onClick = onToggleDashed,
                        shape = RoundedCornerShape(8.dp),
                        color = if (activeDashed) MaterialTheme.colorScheme.primaryContainer else PineSurfaceElevated,
                        border = BorderStroke(1.dp, if (activeDashed) FairwayEmerald else PineBorder),
                        modifier = Modifier.testTag("dashed_toggle_button"),
                    ) {
                        Text(
                            text = if (activeDashed) "Dash" else "Solid",
                            style = TelemetryTextStyle.copy(fontSize = 11.sp),
                            color = if (activeDashed) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        )
                    }

                    if (hasSelection) {
                        Surface(
                            onClick = onDeleteSelected,
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.testTag("delete_selected_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.action_delete_selected),
                                tint = SignalCrimson,
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(18.dp),
                            )
                        }
                    } else if (hasAnnotations) {
                        Surface(
                            onClick = onClearAll,
                            shape = RoundedCornerShape(8.dp),
                            color = PineSurfaceElevated,
                            border = BorderStroke(1.dp, PineBorder),
                            modifier = Modifier.testTag("clear_all_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = stringResource(R.string.action_clear),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(18.dp),
                            )
                        }
                    }
                }
            }

            // Row 2: Primary geometry tools rail
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DrawingTool.entries.forEach { tool ->
                    val selected = tool == activeTool
                    Surface(
                        onClick = { onSelectTool(tool) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) FairwayEmerald else PineSurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (selected) FairwayEmerald else PineBorder,
                        ),
                        modifier = Modifier
                            .testTag("tool_${tool.name.lowercase()}")
                            .minimumInteractiveComponentSize(),
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = toolIcon(tool),
                                contentDescription = tool.shortLabel,
                                tint = if (selected) PineObsidian else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(19.dp),
                            )
                            Text(
                                text = tool.shortLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (selected) PineObsidian else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun toolIcon(tool: DrawingTool): ImageVector = when (tool) {
    DrawingTool.SELECT -> Icons.Filled.NearMe
    DrawingTool.LINE -> Icons.Filled.Straighten
    DrawingTool.ANGLE -> Icons.Filled.ShowChart
    DrawingTool.CIRCLE -> Icons.Filled.RadioButtonUnchecked
    DrawingTool.BOX -> Icons.Filled.CheckBoxOutlineBlank
    DrawingTool.PLUMB -> Icons.Filled.VerticalAlignCenter
    DrawingTool.FREEHAND -> Icons.Filled.Gesture
}

fun nextStrokeWidth(current: Float): Float {
    val idx = STROKE_WIDTHS.indexOfFirst { kotlin.math.abs(it - current) < 0.4f }
    val nextIdx = if (idx < 0) 1 else (idx + 1) % STROKE_WIDTHS.size
    return STROKE_WIDTHS[nextIdx]
}
