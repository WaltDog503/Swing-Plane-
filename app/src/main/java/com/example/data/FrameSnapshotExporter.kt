package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.AnnotationItem
import com.example.model.AnnotationType
import com.example.model.CameraAngle
import com.example.model.GeometryMath
import com.example.model.SwingSession
import com.example.model.SwingSourceType
import com.example.ui.studio.PracticeSwingKinematics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

object FrameSnapshotExporter {

    suspend fun exportAnnotatedFrame(
        context: Context,
        session: SwingSession,
        positionMs: Long,
        annotations: List<AnnotationItem>,
    ): Uri? = withContext(Dispatchers.IO) {
        val baseBitmap = createBaseFrameBitmap(session, positionMs) ?: return@withContext null
        val mutable = baseBitmap.copy(Bitmap.Config.ARGB_8888, true)
        if (mutable != baseBitmap) baseBitmap.recycle()

        val canvas = Canvas(mutable)
        drawAnnotationsOnAndroidCanvas(
            canvas = canvas,
            width = mutable.width.toFloat(),
            height = mutable.height.toFloat(),
            annotations = annotations,
        )

        val snapshotsDir = File(context.cacheDir, "snapshots").apply { mkdirs() }
        val outputFile = File(snapshotsDir, "swing_snapshot_${System.currentTimeMillis()}.png")
        FileOutputStream(outputFile).use { out ->
            mutable.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        mutable.recycle()

        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outputFile,
        )
    }

    suspend fun renderAnnotatedBitmapForAi(
        sourceType: SwingSourceType,
        videoPath: String?,
        cameraAngle: CameraAngle,
        positionMs: Long,
        annotations: List<AnnotationItem>,
    ): Bitmap? = withContext(Dispatchers.IO) {
        val tempSession = SwingSession(
            title = "Frame",
            sourceType = sourceType,
            videoPath = videoPath,
            cameraAngle = cameraAngle,
        )
        val baseBitmap = createBaseFrameBitmap(tempSession, positionMs) ?: return@withContext null
        val maxDim = 960
        val scale = min(
            1f,
            maxDim.toFloat() / max(baseBitmap.width, baseBitmap.height).toFloat().coerceAtLeast(1f),
        )
        val targetW = (baseBitmap.width * scale).toInt().coerceAtLeast(120)
        val targetH = (baseBitmap.height * scale).toInt().coerceAtLeast(120)
        val scaled = Bitmap.createScaledBitmap(baseBitmap, targetW, targetH, true)
        if (scaled != baseBitmap) baseBitmap.recycle()

        val mutable = if (scaled.isMutable) scaled else scaled.copy(Bitmap.Config.ARGB_8888, true).also {
            scaled.recycle()
        }
        val canvas = Canvas(mutable)
        drawAnnotationsOnAndroidCanvas(
            canvas = canvas,
            width = mutable.width.toFloat(),
            height = mutable.height.toFloat(),
            annotations = annotations,
        )
        mutable
    }

    private fun createBaseFrameBitmap(session: SwingSession, positionMs: Long): Bitmap? {
        if (session.sourceType == SwingSourceType.VIDEO_FILE && !session.videoPath.isNullOrBlank()) {
            val file = File(session.videoPath)
            if (file.exists()) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(file.absolutePath)
                    val frame = retriever.getFrameAtTime(
                        positionMs * 1000L,
                        MediaMetadataRetriever.OPTION_CLOSEST,
                    ) ?: retriever.getFrameAtTime(0L)
                    if (frame != null) return frame
                } catch (_: Exception) {
                    // Fall through to practice backdrop if metadata retrieval fails
                } finally {
                    retriever.release()
                }
            }
        }
        return renderPracticeFrameBitmap(positionMs, session.cameraAngle)
    }

    private fun renderPracticeFrameBitmap(positionMs: Long, angle: CameraAngle): Bitmap {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val wf = w.toFloat()
        val hf = h.toFloat()

        // Studio twilight backdrop gradient
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, hf,
                intArrayOf(0xFF0A1410.toInt(), 0xFF12231B.toInt(), 0xFF0B1812.toInt()),
                floatArrayOf(0f, 0.72f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, wf, hf, bgPaint)

        // Subtle turf plane
        val turfPaint = Paint().apply { color = 0xFF153425.toInt() }
        canvas.drawRect(0f, hf * 0.78f, wf, hf, turfPaint)

        // Golfer pose
        val pose = PracticeSwingKinematics.evaluatePose(positionMs, angle)
        fun pt(nx: Float, ny: Float) = Pair(nx * wf, ny * hf)

        val limbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE8F2EC.toInt()
            strokeWidth = wf * 0.016f
            strokeCap = Paint.Cap.ROUND
            style = Paint.Style.STROKE
        }
        val torsoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF9AC5AF.toInt()
            strokeWidth = wf * 0.022f
            strokeCap = Paint.Cap.ROUND
            style = Paint.Style.STROKE
        }
        val clubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF5B841.toInt()
            strokeWidth = wf * 0.008f
            strokeCap = Paint.Cap.ROUND
        }

        fun seg(p1: Pair<Float, Float>, p2: Pair<Float, Float>, paint: Paint) {
            canvas.drawLine(p1.first, p1.second, p2.first, p2.second, paint)
        }

        val pelvis = pt(pose.pelvis.x, pose.pelvis.y)
        val neck = pt(pose.neck.x, pose.neck.y)
        val head = pt(pose.head.x, pose.head.y)
        val lSh = pt(pose.leadShoulder.x, pose.leadShoulder.y)
        val tSh = pt(pose.trailShoulder.x, pose.trailShoulder.y)
        val lEl = pt(pose.leadElbow.x, pose.leadElbow.y)
        val tEl = pt(pose.trailElbow.x, pose.trailElbow.y)
        val hands = pt(pose.hands.x, pose.hands.y)
        val clubHead = pt(pose.clubHead.x, pose.clubHead.y)
        val lKn = pt(pose.leadKnee.x, pose.leadKnee.y)
        val tKn = pt(pose.trailKnee.x, pose.trailKnee.y)
        val lFt = pt(pose.leadFoot.x, pose.leadFoot.y)
        val tFt = pt(pose.trailFoot.x, pose.trailFoot.y)

        seg(pelvis, lKn, limbPaint)
        seg(lKn, lFt, limbPaint)
        seg(pelvis, tKn, limbPaint)
        seg(tKn, tFt, limbPaint)
        seg(pelvis, neck, torsoPaint)
        seg(lSh, tSh, torsoPaint)
        seg(lSh, lEl, limbPaint)
        seg(lEl, hands, limbPaint)
        seg(tSh, tEl, limbPaint)
        seg(tEl, hands, limbPaint)
        seg(hands, clubHead, clubPaint)

        val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE8F2EC.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawCircle(head.first, head.second, wf * 0.036f, headPaint)

        val ballPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawCircle(pose.ball.x * wf, pose.ball.y * hf, wf * 0.011f, ballPaint)

        return bmp
    }

    private fun drawAnnotationsOnAndroidCanvas(
        canvas: Canvas,
        width: Float,
        height: Float,
        annotations: List<AnnotationItem>,
    ) {
        val scale = width / 400f
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 13f * scale
            isFakeBoldText = true
        }
        val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCC0A110E.toInt()
            style = Paint.Style.FILL
        }

        annotations.forEach { item ->
            val strokePx = item.strokeWidthDp * scale * 1.15f
            val colorInt = item.colorArgb.toInt()
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorInt
                strokeWidth = strokePx
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                if (item.dashed) {
                    pathEffect = DashPathEffect(floatArrayOf(12f * scale, 8f * scale), 0f)
                }
            }
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorInt
                style = Paint.Style.FILL
            }

            when (item.type) {
                AnnotationType.LINE, AnnotationType.PLUMB -> {
                    if (item.points.size >= 2) {
                        val a = GeometryMath.toPixel(item.points[0], width, height)
                        val b = GeometryMath.toPixel(item.points[1], width, height)
                        canvas.drawLine(a.x, a.y, b.x, b.y, paint)
                        canvas.drawCircle(a.x, a.y, strokePx * 1.1f, dotPaint)
                        canvas.drawCircle(b.x, b.y, strokePx * 1.1f, dotPaint)
                        if (item.showMeasurement && item.type == AnnotationType.LINE) {
                            val deg = GeometryMath.lineSlopeAngleDegrees(item.points[0], item.points[1], width, height)
                            val label = item.label?.let { "$it · ${"%.1f".format(deg)}°" } ?: "${"%.1f".format(deg)}°"
                            drawBadge(canvas, (a.x + b.x) / 2f, (a.y + b.y) / 2f - 14f * scale, label, textPaint, pillBgPaint, colorInt, scale)
                        } else if (!item.label.isNullOrBlank()) {
                            drawBadge(canvas, a.x, min(a.y, b.y) - 14f * scale, item.label, textPaint, pillBgPaint, colorInt, scale)
                        }
                    }
                }
                AnnotationType.ANGLE -> {
                    if (item.points.size >= 3) {
                        val a = GeometryMath.toPixel(item.points[0], width, height)
                        val v = GeometryMath.toPixel(item.points[1], width, height)
                        val b = GeometryMath.toPixel(item.points[2], width, height)
                        canvas.drawLine(a.x, a.y, v.x, v.y, paint)
                        canvas.drawLine(v.x, v.y, b.x, b.y, paint)
                        val (startDeg, sweepDeg) = GeometryMath.angleArcSweep(item.points[0], item.points[1], item.points[2], width, height)
                        val arcR = min(
                            hypot((a.x - v.x).toDouble(), (a.y - v.y).toDouble()).toFloat(),
                            hypot((b.x - v.x).toDouble(), (b.y - v.y).toDouble()).toFloat(),
                        ).coerceIn(20f * scale, 56f * scale)
                        val arcFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = (colorInt and 0x00FFFFFF) or 0x33000000
                            style = Paint.Style.FILL
                        }
                        val rect = RectF(v.x - arcR, v.y - arcR, v.x + arcR, v.y + arcR)
                        canvas.drawArc(rect, startDeg, sweepDeg, true, arcFill)
                        canvas.drawArc(rect, startDeg, sweepDeg, false, paint)
                        val deg = GeometryMath.threePointAngleDegrees(item.points[0], item.points[1], item.points[2], width, height)
                        drawBadge(canvas, v.x, v.y - arcR - 10f * scale, "${"%.1f".format(deg)}°", textPaint, pillBgPaint, colorInt, scale)
                    }
                }
                AnnotationType.CIRCLE -> {
                    if (item.points.size >= 2) {
                        val c = GeometryMath.toPixel(item.points[0], width, height)
                        val e = GeometryMath.toPixel(item.points[1], width, height)
                        val r = hypot((e.x - c.x).toDouble(), (e.y - c.y).toDouble()).toFloat()
                        canvas.drawCircle(c.x, c.y, r, paint)
                        if (!item.label.isNullOrBlank()) {
                            drawBadge(canvas, c.x, c.y - r - 12f * scale, item.label, textPaint, pillBgPaint, colorInt, scale)
                        }
                    }
                }
                AnnotationType.BOX -> {
                    if (item.points.size >= 2) {
                        val p1 = GeometryMath.toPixel(item.points[0], width, height)
                        val p2 = GeometryMath.toPixel(item.points[1], width, height)
                        val rect = RectF(min(p1.x, p2.x), min(p1.y, p2.y), max(p1.x, p2.x), max(p1.y, p2.y))
                        canvas.drawRect(rect, paint)
                        if (!item.label.isNullOrBlank()) {
                            drawBadge(canvas, rect.centerX(), rect.top - 12f * scale, item.label, textPaint, pillBgPaint, colorInt, scale)
                        }
                    }
                }
                AnnotationType.FREEHAND -> {
                    if (item.points.size >= 2) {
                        val path = Path()
                        val first = GeometryMath.toPixel(item.points.first(), width, height)
                        path.moveTo(first.x, first.y)
                        for (i in 1 until item.points.size) {
                            val pt = GeometryMath.toPixel(item.points[i], width, height)
                            path.lineTo(pt.x, pt.y)
                        }
                        canvas.drawPath(path, paint)
                    }
                }
            }
        }
    }

    private fun drawBadge(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        text: String,
        textPaint: Paint,
        bgPaint: Paint,
        borderColor: Int,
        scale: Float,
    ) {
        val tw = textPaint.measureText(text)
        val padH = 8f * scale
        val padV = 5f * scale
        val fm = textPaint.fontMetrics
        val th = fm.descent - fm.ascent
        val rect = RectF(
            cx - tw / 2f - padH,
            cy - th / 2f - padV,
            cx + tw / 2f + padH,
            cy + th / 2f + padV,
        )
        canvas.drawRoundRect(rect, 8f * scale, 8f * scale, bgPaint)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 1.4f * scale
        }
        canvas.drawRoundRect(rect, 8f * scale, 8f * scale, borderPaint)
        canvas.drawText(text, cx - tw / 2f, cy - (fm.ascent + fm.descent) / 2f, textPaint)
    }
}
