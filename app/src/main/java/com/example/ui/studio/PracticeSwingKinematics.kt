package com.example.ui.studio

import com.example.model.CameraAngle
import com.example.model.NormalizedPoint
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class GolferPose(
    val phaseCode: String,
    val phaseName: String,
    val head: NormalizedPoint,
    val neck: NormalizedPoint,
    val pelvis: NormalizedPoint,
    val leadShoulder: NormalizedPoint,
    val trailShoulder: NormalizedPoint,
    val leadElbow: NormalizedPoint,
    val trailElbow: NormalizedPoint,
    val hands: NormalizedPoint,
    val clubHead: NormalizedPoint,
    val leadKnee: NormalizedPoint,
    val trailKnee: NormalizedPoint,
    val leadFoot: NormalizedPoint,
    val trailFoot: NormalizedPoint,
    val ball: NormalizedPoint,
    val ballLaunched: Boolean,
    val ballFlightProgress: Float,
)

private data class KeyframePose(
    val t: Float,
    val phaseCode: String,
    val phaseName: String,
    val head: NormalizedPoint,
    val neck: NormalizedPoint,
    val pelvis: NormalizedPoint,
    val leadShoulder: NormalizedPoint,
    val trailShoulder: NormalizedPoint,
    val leadElbow: NormalizedPoint,
    val trailElbow: NormalizedPoint,
    val hands: NormalizedPoint,
    val clubAngleDeg: Float,
    val clubLength: Float,
    val leadKnee: NormalizedPoint,
    val trailKnee: NormalizedPoint,
    val leadFoot: NormalizedPoint,
    val trailFoot: NormalizedPoint,
)

object PracticeSwingKinematics {

    const val PRACTICE_DURATION_MS = 2400L

    private val dtlKeyframes = listOf(
        // P1 Address (golfer facing right toward ball at x=0.66, y=0.84)
        KeyframePose(
            t = 0.00f,
            phaseCode = "P1",
            phaseName = "Address",
            head = NormalizedPoint(0.515f, 0.275f),
            neck = NormalizedPoint(0.475f, 0.345f),
            pelvis = NormalizedPoint(0.355f, 0.545f),
            leadShoulder = NormalizedPoint(0.495f, 0.375f),
            trailShoulder = NormalizedPoint(0.455f, 0.390f),
            leadElbow = NormalizedPoint(0.515f, 0.495f),
            trailElbow = NormalizedPoint(0.485f, 0.505f),
            hands = NormalizedPoint(0.525f, 0.595f),
            clubAngleDeg = 60f,
            clubLength = 0.275f,
            leadKnee = NormalizedPoint(0.420f, 0.690f),
            trailKnee = NormalizedPoint(0.395f, 0.700f),
            leadFoot = NormalizedPoint(0.395f, 0.845f),
            trailFoot = NormalizedPoint(0.365f, 0.855f),
        ),
        // P2 Takeaway (shaft parallel to target line)
        KeyframePose(
            t = 0.16f,
            phaseCode = "P2",
            phaseName = "Takeaway",
            head = NormalizedPoint(0.515f, 0.278f),
            neck = NormalizedPoint(0.472f, 0.348f),
            pelvis = NormalizedPoint(0.352f, 0.542f),
            leadShoulder = NormalizedPoint(0.505f, 0.382f),
            trailShoulder = NormalizedPoint(0.430f, 0.378f),
            leadElbow = NormalizedPoint(0.500f, 0.490f),
            trailElbow = NormalizedPoint(0.440f, 0.495f),
            hands = NormalizedPoint(0.475f, 0.575f),
            clubAngleDeg = 128f,
            clubLength = 0.250f,
            leadKnee = NormalizedPoint(0.425f, 0.692f),
            trailKnee = NormalizedPoint(0.385f, 0.695f),
            leadFoot = NormalizedPoint(0.395f, 0.845f),
            trailFoot = NormalizedPoint(0.365f, 0.855f),
        ),
        // P3 Mid-Backswing
        KeyframePose(
            t = 0.31f,
            phaseCode = "P3",
            phaseName = "Mid-Backswing",
            head = NormalizedPoint(0.512f, 0.280f),
            neck = NormalizedPoint(0.468f, 0.348f),
            pelvis = NormalizedPoint(0.345f, 0.538f),
            leadShoulder = NormalizedPoint(0.510f, 0.395f),
            trailShoulder = NormalizedPoint(0.405f, 0.360f),
            leadElbow = NormalizedPoint(0.475f, 0.440f),
            trailElbow = NormalizedPoint(0.390f, 0.455f),
            hands = NormalizedPoint(0.420f, 0.460f),
            clubAngleDeg = 225f,
            clubLength = 0.265f,
            leadKnee = NormalizedPoint(0.432f, 0.695f),
            trailKnee = NormalizedPoint(0.375f, 0.690f),
            leadFoot = NormalizedPoint(0.395f, 0.845f),
            trailFoot = NormalizedPoint(0.365f, 0.855f),
        ),
        // P4 Top of Backswing
        KeyframePose(
            t = 0.47f,
            phaseCode = "P4",
            phaseName = "Top of Swing",
            head = NormalizedPoint(0.510f, 0.282f),
            neck = NormalizedPoint(0.462f, 0.350f),
            pelvis = NormalizedPoint(0.340f, 0.535f),
            leadShoulder = NormalizedPoint(0.515f, 0.405f),
            trailShoulder = NormalizedPoint(0.392f, 0.342f),
            leadElbow = NormalizedPoint(0.450f, 0.340f),
            trailElbow = NormalizedPoint(0.360f, 0.375f),
            hands = NormalizedPoint(0.365f, 0.275f),
            clubAngleDeg = 310f,
            clubLength = 0.255f,
            leadKnee = NormalizedPoint(0.438f, 0.698f),
            trailKnee = NormalizedPoint(0.368f, 0.688f),
            leadFoot = NormalizedPoint(0.395f, 0.845f),
            trailFoot = NormalizedPoint(0.365f, 0.855f),
        ),
        // P5-P6 Transition / Delivery (shallowing on plane)
        KeyframePose(
            t = 0.59f,
            phaseCode = "P6",
            phaseName = "Delivery",
            head = NormalizedPoint(0.518f, 0.295f),
            neck = NormalizedPoint(0.472f, 0.362f),
            pelvis = NormalizedPoint(0.358f, 0.548f),
            leadShoulder = NormalizedPoint(0.482f, 0.382f),
            trailShoulder = NormalizedPoint(0.440f, 0.405f),
            leadElbow = NormalizedPoint(0.485f, 0.475f),
            trailElbow = NormalizedPoint(0.425f, 0.495f),
            hands = NormalizedPoint(0.480f, 0.535f),
            clubAngleDeg = 195f,
            clubLength = 0.265f,
            leadKnee = NormalizedPoint(0.415f, 0.692f),
            trailKnee = NormalizedPoint(0.410f, 0.708f),
            leadFoot = NormalizedPoint(0.395f, 0.845f),
            trailFoot = NormalizedPoint(0.368f, 0.852f),
        ),
        // P7 Impact
        KeyframePose(
            t = 0.66f,
            phaseCode = "P7",
            phaseName = "Impact",
            head = NormalizedPoint(0.518f, 0.292f),
            neck = NormalizedPoint(0.474f, 0.358f),
            pelvis = NormalizedPoint(0.365f, 0.545f),
            leadShoulder = NormalizedPoint(0.460f, 0.368f),
            trailShoulder = NormalizedPoint(0.475f, 0.408f),
            leadElbow = NormalizedPoint(0.498f, 0.490f),
            trailElbow = NormalizedPoint(0.478f, 0.510f),
            hands = NormalizedPoint(0.530f, 0.592f),
            clubAngleDeg = 60f,
            clubLength = 0.278f,
            leadKnee = NormalizedPoint(0.398f, 0.688f),
            trailKnee = NormalizedPoint(0.425f, 0.715f),
            leadFoot = NormalizedPoint(0.395f, 0.845f),
            trailFoot = NormalizedPoint(0.375f, 0.848f),
        ),
        // P8 Release
        KeyframePose(
            t = 0.76f,
            phaseCode = "P8",
            phaseName = "Release",
            head = NormalizedPoint(0.505f, 0.286f),
            neck = NormalizedPoint(0.465f, 0.352f),
            pelvis = NormalizedPoint(0.378f, 0.538f),
            leadShoulder = NormalizedPoint(0.425f, 0.362f),
            trailShoulder = NormalizedPoint(0.505f, 0.398f),
            leadElbow = NormalizedPoint(0.470f, 0.455f),
            trailElbow = NormalizedPoint(0.515f, 0.470f),
            hands = NormalizedPoint(0.515f, 0.480f),
            clubAngleDeg = 350f,
            clubLength = 0.265f,
            leadKnee = NormalizedPoint(0.392f, 0.685f),
            trailKnee = NormalizedPoint(0.435f, 0.720f),
            leadFoot = NormalizedPoint(0.395f, 0.845f),
            trailFoot = NormalizedPoint(0.382f, 0.842f),
        ),
        // P10 Balanced Finish
        KeyframePose(
            t = 1.00f,
            phaseCode = "P10",
            phaseName = "Finish",
            head = NormalizedPoint(0.445f, 0.245f),
            neck = NormalizedPoint(0.430f, 0.320f),
            pelvis = NormalizedPoint(0.400f, 0.520f),
            leadShoulder = NormalizedPoint(0.392f, 0.345f),
            trailShoulder = NormalizedPoint(0.472f, 0.342f),
            leadElbow = NormalizedPoint(0.365f, 0.305f),
            trailElbow = NormalizedPoint(0.465f, 0.315f),
            hands = NormalizedPoint(0.370f, 0.245f),
            clubAngleDeg = 175f,
            clubLength = 0.245f,
            leadKnee = NormalizedPoint(0.395f, 0.680f),
            trailKnee = NormalizedPoint(0.425f, 0.715f),
            leadFoot = NormalizedPoint(0.395f, 0.845f),
            trailFoot = NormalizedPoint(0.390f, 0.835f),
        ),
    )

    private val faceOnKeyframes = listOf(
        // P1 Address (golfer facing camera, target to the left, ball slightly forward of center)
        KeyframePose(
            t = 0.00f,
            phaseCode = "P1",
            phaseName = "Address",
            head = NormalizedPoint(0.510f, 0.260f),
            neck = NormalizedPoint(0.505f, 0.335f),
            pelvis = NormalizedPoint(0.500f, 0.535f),
            leadShoulder = NormalizedPoint(0.435f, 0.352f),
            trailShoulder = NormalizedPoint(0.575f, 0.368f),
            leadElbow = NormalizedPoint(0.442f, 0.478f),
            trailElbow = NormalizedPoint(0.555f, 0.492f),
            hands = NormalizedPoint(0.468f, 0.585f),
            clubAngleDeg = 96f,
            clubLength = 0.268f,
            leadKnee = NormalizedPoint(0.422f, 0.692f),
            trailKnee = NormalizedPoint(0.578f, 0.692f),
            leadFoot = NormalizedPoint(0.392f, 0.852f),
            trailFoot = NormalizedPoint(0.608f, 0.852f),
        ),
        // P2 Takeaway (club moves right)
        KeyframePose(
            t = 0.16f,
            phaseCode = "P2",
            phaseName = "Takeaway",
            head = NormalizedPoint(0.514f, 0.260f),
            neck = NormalizedPoint(0.515f, 0.336f),
            pelvis = NormalizedPoint(0.512f, 0.534f),
            leadShoulder = NormalizedPoint(0.460f, 0.365f),
            trailShoulder = NormalizedPoint(0.580f, 0.355f),
            leadElbow = NormalizedPoint(0.510f, 0.472f),
            trailElbow = NormalizedPoint(0.590f, 0.475f),
            hands = NormalizedPoint(0.575f, 0.550f),
            clubAngleDeg = 18f,
            clubLength = 0.260f,
            leadKnee = NormalizedPoint(0.435f, 0.695f),
            trailKnee = NormalizedPoint(0.582f, 0.690f),
            leadFoot = NormalizedPoint(0.392f, 0.852f),
            trailFoot = NormalizedPoint(0.608f, 0.852f),
        ),
        // P3 Mid-Backswing
        KeyframePose(
            t = 0.31f,
            phaseCode = "P3",
            phaseName = "Mid-Backswing",
            head = NormalizedPoint(0.518f, 0.262f),
            neck = NormalizedPoint(0.522f, 0.338f),
            pelvis = NormalizedPoint(0.520f, 0.532f),
            leadShoulder = NormalizedPoint(0.495f, 0.375f),
            trailShoulder = NormalizedPoint(0.585f, 0.345f),
            leadElbow = NormalizedPoint(0.570f, 0.422f),
            trailElbow = NormalizedPoint(0.635f, 0.445f),
            hands = NormalizedPoint(0.648f, 0.405f),
            clubAngleDeg = 278f,
            clubLength = 0.265f,
            leadKnee = NormalizedPoint(0.448f, 0.698f),
            trailKnee = NormalizedPoint(0.585f, 0.688f),
            leadFoot = NormalizedPoint(0.392f, 0.852f),
            trailFoot = NormalizedPoint(0.608f, 0.852f),
        ),
        // P4 Top of Swing
        KeyframePose(
            t = 0.47f,
            phaseCode = "P4",
            phaseName = "Top of Swing",
            head = NormalizedPoint(0.520f, 0.264f),
            neck = NormalizedPoint(0.525f, 0.340f),
            pelvis = NormalizedPoint(0.524f, 0.532f),
            leadShoulder = NormalizedPoint(0.520f, 0.382f),
            trailShoulder = NormalizedPoint(0.585f, 0.335f),
            leadElbow = NormalizedPoint(0.590f, 0.320f),
            trailElbow = NormalizedPoint(0.645f, 0.382f),
            hands = NormalizedPoint(0.632f, 0.258f),
            clubAngleDeg = 185f,
            clubLength = 0.255f,
            leadKnee = NormalizedPoint(0.458f, 0.700f),
            trailKnee = NormalizedPoint(0.588f, 0.686f),
            leadFoot = NormalizedPoint(0.392f, 0.852f),
            trailFoot = NormalizedPoint(0.608f, 0.852f),
        ),
        // P6 Delivery (weight shifts left, lag preserved)
        KeyframePose(
            t = 0.59f,
            phaseCode = "P6",
            phaseName = "Delivery",
            head = NormalizedPoint(0.516f, 0.272f),
            neck = NormalizedPoint(0.502f, 0.346f),
            pelvis = NormalizedPoint(0.468f, 0.540f),
            leadShoulder = NormalizedPoint(0.448f, 0.352f),
            trailShoulder = NormalizedPoint(0.565f, 0.382f),
            leadElbow = NormalizedPoint(0.480f, 0.462f),
            trailElbow = NormalizedPoint(0.562f, 0.488f),
            hands = NormalizedPoint(0.540f, 0.545f),
            clubAngleDeg = 5f,
            clubLength = 0.265f,
            leadKnee = NormalizedPoint(0.412f, 0.692f),
            trailKnee = NormalizedPoint(0.552f, 0.704f),
            leadFoot = NormalizedPoint(0.392f, 0.852f),
            trailFoot = NormalizedPoint(0.604f, 0.852f),
        ),
        // P7 Impact (forward shaft lean, hips open & shifted)
        KeyframePose(
            t = 0.66f,
            phaseCode = "P7",
            phaseName = "Impact",
            head = NormalizedPoint(0.514f, 0.270f),
            neck = NormalizedPoint(0.495f, 0.344f),
            pelvis = NormalizedPoint(0.452f, 0.536f),
            leadShoulder = NormalizedPoint(0.422f, 0.344f),
            trailShoulder = NormalizedPoint(0.556f, 0.390f),
            leadElbow = NormalizedPoint(0.428f, 0.472f),
            trailElbow = NormalizedPoint(0.525f, 0.498f),
            hands = NormalizedPoint(0.445f, 0.585f),
            clubAngleDeg = 82f,
            clubLength = 0.268f,
            leadKnee = NormalizedPoint(0.402f, 0.688f),
            trailKnee = NormalizedPoint(0.532f, 0.710f),
            leadFoot = NormalizedPoint(0.392f, 0.852f),
            trailFoot = NormalizedPoint(0.595f, 0.848f),
        ),
        // P8 Release (arms extended toward target)
        KeyframePose(
            t = 0.77f,
            phaseCode = "P8",
            phaseName = "Release",
            head = NormalizedPoint(0.502f, 0.268f),
            neck = NormalizedPoint(0.478f, 0.340f),
            pelvis = NormalizedPoint(0.438f, 0.532f),
            leadShoulder = NormalizedPoint(0.415f, 0.340f),
            trailShoulder = NormalizedPoint(0.532f, 0.382f),
            leadElbow = NormalizedPoint(0.368f, 0.440f),
            trailElbow = NormalizedPoint(0.420f, 0.468f),
            hands = NormalizedPoint(0.332f, 0.490f),
            clubAngleDeg = 175f,
            clubLength = 0.265f,
            leadKnee = NormalizedPoint(0.398f, 0.685f),
            trailKnee = NormalizedPoint(0.515f, 0.715f),
            leadFoot = NormalizedPoint(0.392f, 0.852f),
            trailFoot = NormalizedPoint(0.580f, 0.842f),
        ),
        // P10 Finish (tall balanced finish over lead side)
        KeyframePose(
            t = 1.00f,
            phaseCode = "P10",
            phaseName = "Finish",
            head = NormalizedPoint(0.442f, 0.238f),
            neck = NormalizedPoint(0.436f, 0.312f),
            pelvis = NormalizedPoint(0.422f, 0.518f),
            leadShoulder = NormalizedPoint(0.398f, 0.338f),
            trailShoulder = NormalizedPoint(0.486f, 0.338f),
            leadElbow = NormalizedPoint(0.382f, 0.295f),
            trailElbow = NormalizedPoint(0.470f, 0.312f),
            hands = NormalizedPoint(0.405f, 0.240f),
            clubAngleDeg = 20f,
            clubLength = 0.248f,
            leadKnee = NormalizedPoint(0.400f, 0.682f),
            trailKnee = NormalizedPoint(0.492f, 0.722f),
            leadFoot = NormalizedPoint(0.392f, 0.852f),
            trailFoot = NormalizedPoint(0.562f, 0.835f),
        ),
    )

    fun evaluatePose(positionMs: Long, angle: CameraAngle): GolferPose {
        val t = (positionMs.toFloat() / PRACTICE_DURATION_MS.toFloat()).coerceIn(0f, 1f)
        val frames = if (angle == CameraAngle.DOWN_THE_LINE) dtlKeyframes else faceOnKeyframes
        val ball = if (angle == CameraAngle.DOWN_THE_LINE) {
            NormalizedPoint(0.662f, 0.840f)
        } else {
            NormalizedPoint(0.478f, 0.850f)
        }

        var idx = 0
        while (idx < frames.lastIndex && frames[idx + 1].t < t) {
            idx++
        }
        val a = frames[idx]
        val b = frames[(idx + 1).coerceAtMost(frames.lastIndex)]
        val segLen = (b.t - a.t).coerceAtLeast(0.0001f)
        val rawFrac = ((t - a.t) / segLen).coerceIn(0f, 1f)
        // Smoothstep easing for natural biomechanical acceleration
        val frac = rawFrac * rawFrac * (3f - 2f * rawFrac)

        val hands = lerpPoint(a.hands, b.hands, frac)
        val clubAngleDeg = lerpAngleDeg(a.clubAngleDeg, b.clubAngleDeg, frac)
        val clubLength = lerpFloat(a.clubLength, b.clubLength, frac)
        val rad = clubAngleDeg * PI / 180.0
        val clubHead = NormalizedPoint(
            x = hands.x + (cos(rad) * clubLength).toFloat(),
            y = hands.y + (sin(rad) * clubLength).toFloat(),
        )

        val currentLabelFrame = if (rawFrac < 0.55f) a else b
        val impactT = 0.66f
        val launched = t >= impactT
        val flightProgress = if (launched) ((t - impactT) / (1f - impactT)).coerceIn(0f, 1f) else 0f

        return GolferPose(
            phaseCode = currentLabelFrame.phaseCode,
            phaseName = currentLabelFrame.phaseName,
            head = lerpPoint(a.head, b.head, frac),
            neck = lerpPoint(a.neck, b.neck, frac),
            pelvis = lerpPoint(a.pelvis, b.pelvis, frac),
            leadShoulder = lerpPoint(a.leadShoulder, b.leadShoulder, frac),
            trailShoulder = lerpPoint(a.trailShoulder, b.trailShoulder, frac),
            leadElbow = lerpPoint(a.leadElbow, b.leadElbow, frac),
            trailElbow = lerpPoint(a.trailElbow, b.trailElbow, frac),
            hands = hands,
            clubHead = clubHead,
            leadKnee = lerpPoint(a.leadKnee, b.leadKnee, frac),
            trailKnee = lerpPoint(a.trailKnee, b.trailKnee, frac),
            leadFoot = lerpPoint(a.leadFoot, b.leadFoot, frac),
            trailFoot = lerpPoint(a.trailFoot, b.trailFoot, frac),
            ball = ball,
            ballLaunched = launched,
            ballFlightProgress = flightProgress,
        )
    }

    fun clubHeadTrail(positionMs: Long, angle: CameraAngle, samples: Int = 18): List<NormalizedPoint> {
        val windowMs = 340L
        val startMs = (positionMs - windowMs).coerceAtLeast(0L)
        if (positionMs <= startMs) return emptyList()
        return (0..samples).map { i ->
            val ms = startMs + ((positionMs - startMs) * i / samples)
            evaluatePose(ms, angle).clubHead
        }
    }

    private fun lerpFloat(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun lerpPoint(a: NormalizedPoint, b: NormalizedPoint, t: Float): NormalizedPoint =
        NormalizedPoint(lerpFloat(a.x, b.x, t), lerpFloat(a.y, b.y, t))

    private fun lerpAngleDeg(a: Float, b: Float, t: Float): Float {
        var diff = (b - a) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return a + diff * t
    }
}
