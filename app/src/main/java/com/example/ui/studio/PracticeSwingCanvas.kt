package com.example.ui.studio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.model.CameraAngle
import com.example.model.NormalizedPoint
import com.example.ui.theme.FairwayEmerald
import com.example.ui.theme.PineObsidian
import com.example.ui.theme.TelemetryTextStyle
import com.example.ui.theme.TourGold

@Composable
fun PracticeSwingCanvas(
    positionMs: Long,
    cameraAngle: CameraAngle,
    modifier: Modifier = Modifier,
) {
    val pose = remember(positionMs, cameraAngle) {
        PracticeSwingKinematics.evaluatePose(positionMs, cameraAngle)
    }
    val trail = remember(positionMs, cameraAngle) {
        PracticeSwingKinematics.clubHeadTrail(positionMs, cameraAngle)
    }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            fun px(p: NormalizedPoint) = Offset(p.x * w, p.y * h)

            // Atmospheric studio night sky / indoor simulator bay backdrop
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF09130F),
                        Color(0xFF102019),
                        Color(0xFF152920),
                        Color(0xFF0C1812),
                    ),
                ),
            )

            // Subtle radial spotlight behind golfer
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        FairwayEmerald.copy(alpha = 0.14f),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.50f, h * 0.50f),
                    radius = w * 0.62f,
                ),
                radius = w * 0.62f,
                center = Offset(w * 0.50f, h * 0.50f),
            )

            // Architectural calibration grid lines
            val gridPaintColor = Color(0xFF3BE882).copy(alpha = 0.06f)
            val cols = 6
            val rows = 8
            for (c in 1 until cols) {
                val x = w * c / cols
                drawLine(gridPaintColor, Offset(x, 0f), Offset(x, h * 0.78f), strokeWidth = 1f)
            }
            for (r in 1 until rows) {
                val y = h * 0.78f * r / rows
                drawLine(gridPaintColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
            }

            // Fairway horizon & hitting turf bay
            val horizonY = h * 0.76f
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF123022),
                        Color(0xFF0E251A),
                        Color(0xFF08140E),
                    ),
                    startY = horizonY,
                    endY = h,
                ),
                topLeft = Offset(0f, horizonY),
                size = Size(w, h - horizonY),
            )
            drawLine(
                color = FairwayEmerald.copy(alpha = 0.25f),
                start = Offset(0f, horizonY),
                end = Offset(w, horizonY),
                strokeWidth = 1.5f,
            )

            // Hitting mat + alignment stick on turf
            drawRoundRect(
                color = Color(0xFF1A422F),
                topLeft = Offset(w * 0.14f, h * 0.815f),
                size = Size(w * 0.72f, h * 0.075f),
                cornerRadius = CornerRadius(10f, 10f),
            )
            drawLine(
                color = TourGold.copy(alpha = 0.35f),
                start = Offset(w * 0.18f, h * 0.855f),
                end = Offset(w * 0.82f, h * 0.855f),
                strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
            )

            // Soft ground shadow under golfer
            drawOval(
                color = Color.Black.copy(alpha = 0.42f),
                topLeft = Offset(w * 0.28f, h * 0.838f),
                size = Size(w * 0.38f, h * 0.036f),
            )

            // Subtle clubhead motion arc trail
            if (trail.size >= 2) {
                val trailPath = Path().apply {
                    val first = px(trail.first())
                    moveTo(first.x, first.y)
                    for (i in 1 until trail.size) {
                        val pt = px(trail[i])
                        lineTo(pt.x, pt.y)
                    }
                }
                drawPath(
                    path = trailPath,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            FairwayEmerald.copy(alpha = 0.25f),
                            FairwayEmerald.copy(alpha = 0.65f),
                        ),
                        start = px(trail.first()),
                        end = px(trail.last()),
                    ),
                    style = Stroke(width = w * 0.008f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            // Convert pose joints
            val pelvis = px(pose.pelvis)
            val neck = px(pose.neck)
            val head = px(pose.head)
            val leadShoulder = px(pose.leadShoulder)
            val trailShoulder = px(pose.trailShoulder)
            val leadElbow = px(pose.leadElbow)
            val trailElbow = px(pose.trailElbow)
            val hands = px(pose.hands)
            val clubHead = px(pose.clubHead)
            val leadKnee = px(pose.leadKnee)
            val trailKnee = px(pose.trailKnee)
            val leadFoot = px(pose.leadFoot)
            val trailFoot = px(pose.trailFoot)
            val ball = px(pose.ball)

            val backLimbColor = Color(0xFF7B9E8C)
            val frontLimbColor = Color(0xFFDCEBE2)
            val shirtColor = Color(0xFF285841)
            val pantsColor = Color(0xFF22352C)
            val jointDotColor = FairwayEmerald.copy(alpha = 0.65f)

            val legStroke = w * 0.030f
            val armStroke = w * 0.022f

            // Back leg (trail)
            drawLine(pantsColor, pelvis, trailKnee, strokeWidth = legStroke, cap = StrokeCap.Round)
            drawLine(pantsColor, trailKnee, trailFoot, strokeWidth = legStroke * 0.85f, cap = StrokeCap.Round)
            drawCircle(Color(0xFFCDDCD3), radius = w * 0.015f, center = trailFoot)

            // Front leg (lead)
            drawLine(Color(0xFF2E473B), pelvis, leadKnee, strokeWidth = legStroke, cap = StrokeCap.Round)
            drawLine(Color(0xFF2E473B), leadKnee, leadFoot, strokeWidth = legStroke * 0.85f, cap = StrokeCap.Round)
            drawCircle(Color(0xFFEBF5EF), radius = w * 0.016f, center = leadFoot)

            // Trail arm (behind torso)
            drawLine(backLimbColor, trailShoulder, trailElbow, strokeWidth = armStroke, cap = StrokeCap.Round)
            drawLine(backLimbColor, trailElbow, hands, strokeWidth = armStroke * 0.88f, cap = StrokeCap.Round)

            // Athletic torso polygon / capsule
            drawLine(
                color = shirtColor,
                start = pelvis,
                end = neck,
                strokeWidth = w * 0.068f,
                cap = StrokeCap.Round,
            )
            // Collar & shoulder bar
            drawLine(
                color = Color(0xFF397658),
                start = leadShoulder,
                end = trailShoulder,
                strokeWidth = w * 0.036f,
                cap = StrokeCap.Round,
            )

            // Golf club shaft & clubhead
            val gripEnd = Offset(
                x = hands.x + (clubHead.x - hands.x) * 0.22f,
                y = hands.y + (clubHead.y - hands.y) * 0.22f,
            )
            drawLine(
                color = Color(0xFFD6E3DC),
                start = hands,
                end = clubHead,
                strokeWidth = w * 0.0075f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color(0xFF101814),
                start = hands,
                end = gripEnd,
                strokeWidth = w * 0.013f,
                cap = StrokeCap.Round,
            )
            // Iron clubhead blade
            val dx = clubHead.x - hands.x
            val dy = clubHead.y - hands.y
            val len = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
            val perpX = -dy / len
            val perpY = dx / len
            drawLine(
                color = TourGold,
                start = Offset(clubHead.x - perpX * w * 0.012f, clubHead.y - perpY * w * 0.012f),
                end = Offset(clubHead.x + perpX * w * 0.026f, clubHead.y + perpY * w * 0.026f),
                strokeWidth = w * 0.014f,
                cap = StrokeCap.Round,
            )

            // Lead arm (foreground)
            drawLine(frontLimbColor, leadShoulder, leadElbow, strokeWidth = armStroke, cap = StrokeCap.Round)
            drawLine(frontLimbColor, leadElbow, hands, strokeWidth = armStroke * 0.88f, cap = StrokeCap.Round)
            // Gloved hands
            drawCircle(Color.White, radius = w * 0.016f, center = hands)

            // Head + golf visor cap
            val headRadius = w * 0.038f
            drawCircle(frontLimbColor, radius = headRadius, center = head)
            // Cap crown
            drawArc(
                color = Color(0xFF13291E),
                startAngle = 190f,
                sweepAngle = 165f,
                useCenter = true,
                topLeft = Offset(head.x - headRadius * 1.05f, head.y - headRadius * 1.05f),
                size = Size(headRadius * 2.1f, headRadius * 2.1f),
            )
            // Cap brim pointing toward ball/target
            val brimDir = if (cameraAngle == CameraAngle.DOWN_THE_LINE) 1f else -0.4f
            drawLine(
                color = FairwayEmerald,
                start = Offset(head.x, head.y - headRadius * 0.25f),
                end = Offset(head.x + brimDir * headRadius * 1.45f, head.y - headRadius * 0.12f),
                strokeWidth = w * 0.010f,
                cap = StrokeCap.Round,
            )

            // Subtle biomechanical tracking markers on key joints (pelvis, lead shoulder, head center)
            listOf(head, pelvis, leadShoulder, hands).forEach { joint ->
                drawCircle(jointDotColor, radius = w * 0.007f, center = joint)
            }

            // Golf ball on tee / launching post-impact
            if (!pose.ballLaunched) {
                drawLine(
                    color = TourGold.copy(alpha = 0.8f),
                    start = Offset(ball.x, ball.y + w * 0.006f),
                    end = Offset(ball.x, ball.y + w * 0.022f),
                    strokeWidth = w * 0.005f,
                    cap = StrokeCap.Round,
                )
                drawCircle(Color.White, radius = w * 0.011f, center = ball)
            } else {
                val p = pose.ballFlightProgress
                val flightBall = if (cameraAngle == CameraAngle.DOWN_THE_LINE) {
                    Offset(
                        x = ball.x + p * w * 0.04f,
                        y = ball.y - p * h * 0.56f,
                    )
                } else {
                    Offset(
                        x = ball.x - p * w * 0.55f,
                        y = ball.y - p * h * 0.48f,
                    )
                }
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, TourGold.copy(alpha = 0.75f)),
                        start = ball,
                        end = flightBall,
                    ),
                    start = ball,
                    end = flightBall,
                    strokeWidth = w * 0.006f,
                    cap = StrokeCap.Round,
                )
                drawCircle(Color.White, radius = (w * 0.011f * (1f - p * 0.55f)).coerceAtLeast(3f), center = flightBall)
            }
        }

        // Subtle live swing phase telemetry pill in top-left of practice frame
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .background(PineObsidian.copy(alpha = 0.78f), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(FairwayEmerald, CircleShape),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "${pose.phaseCode} · ${pose.phaseName.uppercase()}",
                style = TelemetryTextStyle,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
