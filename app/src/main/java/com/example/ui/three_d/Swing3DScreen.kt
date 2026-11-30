package com.example.ui.three_d

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.FairwayEmerald
import com.example.ui.theme.LaserCyan
import com.example.ui.theme.PineBorder
import com.example.ui.theme.PineObsidian
import com.example.ui.theme.PineSurfaceElevated
import com.example.ui.theme.TelemetryTextStyle
import com.example.ui.theme.TourGold
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class Vec3(val x: Float, val y: Float, val z: Float)

@Composable
fun Swing3DScreen(
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    var yawDeg by remember { mutableFloatStateOf(38f) }
    var pitchDeg by remember { mutableFloatStateOf(22f) }
    var planeAngleDeg by remember { mutableFloatStateOf(52f) }
    var phase by remember { mutableFloatStateOf(0.55f) }
    var isPlaying by remember { mutableStateOf(true) }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            delay(16L)
            phase = (phase + 0.0055f) % 1f
        }
    }

    val phaseLabel = remember(phase) {
        when {
            phase < 0.08f -> "P1 · Address"
            phase < 0.22f -> "P2 · Takeaway"
            phase < 0.36f -> "P3 · Lead Arm Parallel"
            phase < 0.48f -> "P4 · Top of Backswing"
            phase < 0.58f -> "P5 · Transition Shallow"
            phase < 0.67f -> "P6 · Delivery"
            phase < 0.74f -> "P7 · Impact"
            phase < 0.85f -> "P8 · Release"
            else -> "P10 · Balanced Finish"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PineObsidian)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("swing_3d_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.title_swing_3d),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Drag anywhere to orbit 3D camera · Inspect plane tilt",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, FairwayEmerald.copy(alpha = 0.6f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ViewInAr,
                        contentDescription = null,
                        tint = FairwayEmerald,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "${planeAngleDeg.roundToInt()}° PLANE",
                        style = TelemetryTextStyle,
                        color = FairwayEmerald,
                    )
                }
            }
        }

        // Camera View Presets
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CameraPresetChip("3/4 Orbit", selected = false) { yawDeg = 38f; pitchDeg = 22f }
            CameraPresetChip("DTL", selected = false) { yawDeg = 0f; pitchDeg = 10f }
            CameraPresetChip("Face-On", selected = false) { yawDeg = 90f; pitchDeg = 10f }
            CameraPresetChip("Overhead", selected = false) { yawDeg = 45f; pitchDeg = 72f }
        }

        // Interactive 3D Viewport
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        yawDeg = (yawDeg + dragAmount.x * 0.45f) % 360f
                        pitchDeg = (pitchDeg + dragAmount.y * 0.35f).coerceIn(4f, 82f)
                    }
                }
                .testTag("swing_3d_viewport"),
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF07110C),
                border = BorderStroke(1.dp, PineBorder),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF102419), Color(0xFF060D09)),
                                center = Offset(size.width * 0.5f, size.height * 0.45f),
                                radius = size.maxDimension * 0.72f,
                            ),
                        )
                        render3DSwingScene(
                            yawDeg = yawDeg,
                            pitchDeg = pitchDeg,
                            planeAngleDeg = planeAngleDeg,
                            phase = phase,
                        )
                    }

                    // Telemetry overlay
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PineObsidian.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, PineBorder),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(
                                text = phaseLabel,
                                style = TelemetryTextStyle,
                                color = TourGold,
                            )
                            Text(
                                text = "YAW ${yawDeg.roundToInt()}° · PITCH ${pitchDeg.roundToInt()}°",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Legend overlay
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PineObsidian.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, PineBorder),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LegendDot(FairwayEmerald, "Backswing")
                            LegendDot(TourGold, "Downswing")
                            LegendDot(LaserCyan, "Follow")
                        }
                    }
                }
            }
        }

        // Bottom Controls Card
        Surface(
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            color = PineSurfaceElevated,
            border = BorderStroke(1.dp, PineBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        onClick = { isPlaying = !isPlaying },
                        shape = CircleShape,
                        color = FairwayEmerald,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("swing_3d_play_pause_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pause 3D swing" else "Play 3D swing",
                                tint = PineObsidian,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SWING TIMELINE (P1–P10)",
                            style = TelemetryTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Slider(
                            value = phase,
                            onValueChange = {
                                isPlaying = false
                                phase = it
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = FairwayEmerald,
                                activeTrackColor = FairwayEmerald,
                            ),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "PLANE ${planeAngleDeg.roundToInt()}°",
                        style = TelemetryTextStyle,
                        color = LaserCyan,
                    )
                    Slider(
                        value = planeAngleDeg,
                        onValueChange = { planeAngleDeg = it },
                        valueRange = 40f..66f,
                        colors = SliderDefaults.colors(
                            thumbColor = LaserCyan,
                            activeTrackColor = LaserCyan,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun CameraPresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else PineSurfaceElevated,
        border = BorderStroke(1.dp, if (selected) FairwayEmerald else PineBorder),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun DrawScope.render3DSwingScene(
    yawDeg: Float,
    pitchDeg: Float,
    planeAngleDeg: Float,
    phase: Float,
) {
    val yaw = yawDeg * PI.toFloat() / 180f
    val pitch = pitchDeg * PI.toFloat() / 180f
    val cosY = cos(yaw)
    val sinY = sin(yaw)
    val cosP = cos(pitch)
    val sinP = sin(pitch)

    val cx = size.width * 0.5f
    val cy = size.height * 0.60f
    val focal = size.minDimension * 1.15f
    val camDist = 4.2f

    fun project(p: Vec3): Offset {
        // Rotate around Y (yaw)
        val x1 = p.x * cosY - p.z * sinY
        val z1 = p.x * sinY + p.z * cosY
        val y1 = p.y - 0.85f // center vertically around torso
        // Rotate around X (pitch)
        val y2 = y1 * cosP - z1 * sinP
        val z2 = y1 * sinP + z1 * cosP
        val depth = (camDist + z2).coerceAtLeast(0.8f)
        val scale = focal / depth
        return Offset(cx + x1 * scale, cy - y2 * scale)
    }

    // 1. Ground grid
    val gridColor = Color(0xFF1F3D2D)
    for (i in -3..3) {
        val v = i * 0.45f
        drawLine(gridColor, project(Vec3(v, 0f, -1.35f)), project(Vec3(v, 0f, 1.35f)), strokeWidth = 1.5f)
        drawLine(gridColor, project(Vec3(-1.35f, 0f, v)), project(Vec3(1.35f, 0f, v)), strokeWidth = 1.5f)
    }

    // Target line along +Z
    val ballPos = Vec3(0.42f, 0.03f, 0f)
    drawLine(
        color = FairwayEmerald.copy(alpha = 0.7f),
        start = project(Vec3(ballPos.x, 0.01f, -1.3f)),
        end = project(Vec3(ballPos.x, 0.01f, 1.35f)),
        strokeWidth = 3f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
    )

    // 2. Tilted 3D Swing Plane Pane
    val planeRad = planeAngleDeg * PI.toFloat() / 180f
    val sinPl = sin(planeRad)
    val cosPl = cos(planeRad)
    val planeCenter = Vec3(0.08f, 0.92f, 0f)
    val ringRadius = 1.12f

    // Translucent filled disc representing the ideal swing plane
    val planeDiscPath = Path()
    val discSteps = 48
    for (i in 0..discSteps) {
        val theta = (i.toFloat() / discSteps) * 2f * PI.toFloat()
        val u = cos(theta) * ringRadius
        val v = sin(theta) * ringRadius
        val pt = Vec3(
            x = planeCenter.x + u * cosPl,
            y = (planeCenter.y - u * sinPl).coerceAtLeast(0.02f),
            z = planeCenter.z + v,
        )
        val screenPt = project(pt)
        if (i == 0) planeDiscPath.moveTo(screenPt.x, screenPt.y) else planeDiscPath.lineTo(screenPt.x, screenPt.y)
    }
    planeDiscPath.close()
    drawPath(planeDiscPath, color = FairwayEmerald.copy(alpha = 0.10f))
    drawPath(planeDiscPath, color = FairwayEmerald.copy(alpha = 0.42f), style = Stroke(width = 2.2f))

    // 3. Clubhead 3D Arc Trajectory (Backswing -> Shallow Downswing -> Follow-through)
    fun clubheadAt(t: Float): Vec3 {
        // Angle along the swing plane: address at theta=0 (bottom), top at -215 deg, finish at +210 deg
        val thetaDeg = when {
            t <= 0.45f -> -(t / 0.45f) * 215f
            t <= 0.72f -> -215f + ((t - 0.45f) / 0.27f) * 215f
            else -> ((t - 0.72f) / 0.28f) * 210f
        }
        // Slight shallowing drop in transition (t between 0.45 and 0.72)
        val shallowOffset = if (t in 0.45f..0.72f) {
            val k = sin(((t - 0.45f) / 0.27f) * PI.toFloat())
            -0.14f * k
        } else {
            0f
        }
        val theta = thetaDeg * PI.toFloat() / 180f
        val r = 1.06f
        val u = cos(theta) * r
        val v = sin(theta) * r
        val effPlaneRad = (planeAngleDeg + shallowOffset * 28f) * PI.toFloat() / 180f
        return Vec3(
            x = planeCenter.x + u * cos(effPlaneRad),
            y = (planeCenter.y - u * sin(effPlaneRad)).coerceAtLeast(0.04f),
            z = planeCenter.z + v,
        )
    }

    fun handsAt(t: Float): Vec3 {
        val thetaDeg = when {
            t <= 0.45f -> -(t / 0.45f) * 165f
            t <= 0.72f -> -165f + ((t - 0.45f) / 0.27f) * 165f
            else -> ((t - 0.72f) / 0.28f) * 160f
        }
        val theta = thetaDeg * PI.toFloat() / 180f
        val r = 0.46f
        val u = cos(theta) * r
        val v = sin(theta) * r
        return Vec3(
            x = planeCenter.x - 0.05f + u * cosPl,
            y = (planeCenter.y + 0.08f - u * sinPl).coerceAtLeast(0.45f),
            z = planeCenter.z + v * 0.85f,
        )
    }

    val arcSamples = 64
    for (i in 0 until arcSamples) {
        val t0 = i.toFloat() / arcSamples
        val t1 = (i + 1).toFloat() / arcSamples
        val segColor = when {
            t0 < 0.45f -> FairwayEmerald
            t0 < 0.72f -> TourGold
            else -> LaserCyan
        }
        val alpha = if (t0 <= phase) 0.95f else 0.24f
        drawLine(
            color = segColor.copy(alpha = alpha),
            start = project(clubheadAt(t0)),
            end = project(clubheadAt(t1)),
            strokeWidth = if (t0 <= phase) 5.5f else 2.5f,
            cap = StrokeCap.Round,
        )
    }

    // 4. Articulated 3D Golfer Skeleton + Spine Axis
    val torsoTurnDeg = when {
        phase <= 0.45f -> -(phase / 0.45f) * 85f
        phase <= 0.72f -> -85f + ((phase - 0.45f) / 0.27f) * 105f
        else -> 20f + ((phase - 0.72f) / 0.28f) * 75f
    }
    val turnRad = torsoTurnDeg * PI.toFloat() / 180f

    val leftFoot = Vec3(-0.36f, 0f, 0.24f)
    val rightFoot = Vec3(-0.36f, 0f, -0.24f)
    val pelvis = Vec3(-0.34f, 0.88f, 0f)
    val neck = Vec3(-0.08f, 1.42f, 0f)
    val head = Vec3(-0.02f, 1.58f, 0f)
    val shoulderHalf = 0.22f
    val leftShoulder = Vec3(
        neck.x + sin(turnRad) * shoulderHalf * 0.6f,
        neck.y - 0.06f,
        neck.z + cos(turnRad) * shoulderHalf,
    )
    val rightShoulder = Vec3(
        neck.x - sin(turnRad) * shoulderHalf * 0.6f,
        neck.y - 0.06f,
        neck.z - cos(turnRad) * shoulderHalf,
    )
    val currentHands = handsAt(phase)
    val currentClubhead = clubheadAt(phase)

    // Spine axis reference line
    drawLine(
        color = LaserCyan.copy(alpha = 0.65f),
        start = project(Vec3(pelvis.x - 0.1f, pelvis.y - 0.2f, 0f)),
        end = project(Vec3(head.x + 0.08f, head.y + 0.2f, 0f)),
        strokeWidth = 2.5f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
    )

    val bodyColor = Color(0xFFE5F2EA)
    val jointColor = FairwayEmerald
    fun limb(a: Vec3, b: Vec3, width: Float = 6f, color: Color = bodyColor) {
        drawLine(color, project(a), project(b), strokeWidth = width, cap = StrokeCap.Round)
    }

    // Legs & torso
    limb(leftFoot, Vec3(-0.32f, 0.45f, 0.22f), 6.5f)
    limb(Vec3(-0.32f, 0.45f, 0.22f), pelvis, 7f)
    limb(rightFoot, Vec3(-0.32f, 0.45f, -0.22f), 6.5f)
    limb(Vec3(-0.32f, 0.45f, -0.22f), pelvis, 7f)
    limb(pelvis, neck, 9f)
    limb(leftShoulder, rightShoulder, 7.5f)

    // Arms to hands
    limb(leftShoulder, currentHands, 5.5f, Color(0xFFCDE7D7))
    limb(rightShoulder, currentHands, 5.5f, Color(0xFFCDE7D7))

    // Golf Club Shaft + Head
    val shaftColor = when {
        phase < 0.45f -> FairwayEmerald
        phase < 0.72f -> TourGold
        else -> LaserCyan
    }
    limb(currentHands, currentClubhead, 5.5f, shaftColor)

    // Head sphere, joints, clubhead & golf ball
    drawCircle(Color(0xFFE5F2EA), radius = 15f, center = project(head))
    drawCircle(jointColor, radius = 6f, center = project(pelvis))
    drawCircle(jointColor, radius = 5.5f, center = project(leftShoulder))
    drawCircle(jointColor, radius = 5.5f, center = project(rightShoulder))
    drawCircle(TourGold, radius = 7f, center = project(currentHands))
    drawCircle(shaftColor, radius = 9f, center = project(currentClubhead))
    drawCircle(Color.White, radius = 7f, center = project(ballPos))
}
