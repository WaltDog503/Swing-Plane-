package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.R
import com.example.model.AnnotationItem
import com.example.model.AnnotationType
import com.example.model.CameraAngle
import com.example.model.GolfClub
import com.example.model.NormalizedPoint
import com.example.model.PracticeSpot
import com.example.model.RangeShot
import com.example.model.ShotShape
import com.example.model.ShotTrackingMethod
import com.example.model.SwingBookmark
import com.example.model.SwingSession
import com.example.model.SwingSourceType
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class ImportedVideo(
    val localPath: String,
    val durationMs: Long,
)

class FirestoreSwingRepository(
    private val context: Context,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id),
    ),
) {
    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Please sign in to sync your swing data.")

    private fun swingsCollection(uid: String) =
        db.collection("users").document(uid).collection("swings")

    private fun rangesCollection(uid: String) =
        db.collection("users").document(uid).collection("ranges")

    private fun shotsCollection(uid: String) =
        db.collection("users").document(uid).collection("shots")

    fun observeSessions(uid: String? = auth.currentUser?.uid): Flow<List<SwingSession>> {
        if (uid.isNullOrBlank()) return flowOf(emptyList())
        val path = "users/$uid/swings"
        return swingsCollection(uid)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc -> doc.toSwingSessionOrNull() }
            }
            .catch { cause ->
                if (cause is CancellationException) throw cause
                val unwrapped = cause.cause ?: cause
                throw handleFirestoreError(unwrapped, OperationType.LIST, path)
            }
    }

    fun observePracticeSpots(uid: String? = auth.currentUser?.uid): Flow<List<PracticeSpot>> {
        if (uid.isNullOrBlank()) return flowOf(emptyList())
        val path = "users/$uid/ranges"
        return rangesCollection(uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc -> doc.toPracticeSpotOrNull() }
            }
            .catch { cause ->
                if (cause is CancellationException) throw cause
                val unwrapped = cause.cause ?: cause
                throw handleFirestoreError(unwrapped, OperationType.LIST, path)
            }
    }

    fun observeRangeShots(uid: String? = auth.currentUser?.uid): Flow<List<RangeShot>> {
        if (uid.isNullOrBlank()) return flowOf(emptyList())
        val path = "users/$uid/shots"
        return shotsCollection(uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc -> doc.toRangeShotOrNull() }
            }
            .catch { cause ->
                if (cause is CancellationException) throw cause
                val unwrapped = cause.cause ?: cause
                throw handleFirestoreError(unwrapped, OperationType.LIST, path)
            }
    }

    suspend fun createSession(session: SwingSession): Result<SwingSession> = runCatching {
        val uid = requireUserId()
        val docRef = swingsCollection(uid).document()
        val path = "users/$uid/swings/${docRef.id}"
        try {
            val payload = session.toCreateMap(uid)
            docRef.set(payload).await()
            val now = System.currentTimeMillis()
            session.copy(id = docRef.id, createdAtMs = now, updatedAtMs = now)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw handleFirestoreError(e, OperationType.CREATE, path)
        }
    }

    suspend fun updateSession(session: SwingSession): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(session.id.isNotBlank()) { "Cannot update a session without a document ID." }
        val path = "users/$uid/swings/${session.id}"
        try {
            val updates = session.toUpdateMap()
            swingsCollection(uid).document(session.id).update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    suspend fun deleteSession(session: SwingSession): Result<Unit> = runCatching {
        val uid = requireUserId()
        if (session.id.isBlank()) return@runCatching
        val path = "users/$uid/swings/${session.id}"
        try {
            swingsCollection(uid).document(session.id).delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw handleFirestoreError(e, OperationType.DELETE, path)
        }
        if (session.sourceType == SwingSourceType.VIDEO_FILE && !session.videoPath.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(session.videoPath)
                    if (file.exists() && file.absolutePath.startsWith(context.filesDir.absolutePath)) {
                        file.delete()
                    }
                }
            }
        }
    }

    suspend fun addPracticeSpot(
        name: String,
        latitude: Double,
        longitude: Double,
        notes: String,
    ): Result<PracticeSpot> = runCatching {
        val uid = requireUserId()
        val docRef = rangesCollection(uid).document()
        val path = "users/$uid/ranges/${docRef.id}"
        val cleanName = name.trim().ifBlank { "Practice Range" }.take(100)
        val cleanLat = latitude.coerceIn(-90.0, 90.0)
        val cleanLng = longitude.coerceIn(-180.0, 180.0)
        val cleanNotes = notes.trim().take(400)
        try {
            val payload = hashMapOf<String, Any>(
                "userId" to uid,
                "name" to cleanName,
                "latitude" to cleanLat,
                "longitude" to cleanLng,
                "notes" to cleanNotes,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            val now = System.currentTimeMillis()
            PracticeSpot(
                id = docRef.id,
                name = cleanName,
                latitude = cleanLat,
                longitude = cleanLng,
                notes = cleanNotes,
                createdAtMs = now,
                updatedAtMs = now,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw handleFirestoreError(e, OperationType.CREATE, path)
        }
    }

    suspend fun deletePracticeSpot(spotId: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        if (spotId.isBlank()) return@runCatching
        val path = "users/$uid/ranges/$spotId"
        try {
            rangesCollection(uid).document(spotId).delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw handleFirestoreError(e, OperationType.DELETE, path)
        }
    }

    suspend fun addRangeShot(shot: RangeShot): Result<RangeShot> = runCatching {
        val uid = requireUserId()
        val docRef = shotsCollection(uid).document()
        val path = "users/$uid/shots/${docRef.id}"
        val cleanDistance = shot.distanceYards.coerceIn(1.0, 450.0)
        val cleanOffline = shot.offlineYards.coerceIn(-200.0, 200.0)
        val cleanTeeLat = shot.teeLat.coerceIn(-90.0, 90.0)
        val cleanTeeLng = shot.teeLng.coerceIn(-180.0, 180.0)
        val cleanLandLat = shot.landingLat.coerceIn(-90.0, 90.0)
        val cleanLandLng = shot.landingLng.coerceIn(-180.0, 180.0)
        val cleanAcc = shot.gpsAccuracyMeters.coerceIn(0.0, 500.0)
        val cleanRange = shot.rangeName.trim().take(100)
        try {
            val payload = hashMapOf<String, Any>(
                "userId" to uid,
                "club" to shot.club.name,
                "distanceYards" to cleanDistance,
                "offlineYards" to cleanOffline,
                "teeLat" to cleanTeeLat,
                "teeLng" to cleanTeeLng,
                "landingLat" to cleanLandLat,
                "landingLng" to cleanLandLng,
                "gpsAccuracyMeters" to cleanAcc,
                "trackingMethod" to shot.trackingMethod.name,
                "shotShape" to shot.shotShape.name,
                "rangeName" to cleanRange,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            shot.copy(
                id = docRef.id,
                distanceYards = cleanDistance,
                offlineYards = cleanOffline,
                teeLat = cleanTeeLat,
                teeLng = cleanTeeLng,
                landingLat = cleanLandLat,
                landingLng = cleanLandLng,
                gpsAccuracyMeters = cleanAcc,
                rangeName = cleanRange,
                createdAtMs = System.currentTimeMillis(),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw handleFirestoreError(e, OperationType.CREATE, path)
        }
    }

    suspend fun deleteRangeShot(shotId: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        if (shotId.isBlank()) return@runCatching
        val path = "users/$uid/shots/$shotId"
        try {
            shotsCollection(uid).document(shotId).delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw handleFirestoreError(e, OperationType.DELETE, path)
        }
    }

    // --- Local Video & Snapshot File Helpers ---

    suspend fun importVideoFromUri(uri: Uri): ImportedVideo? = withContext(Dispatchers.IO) {
        val swingsDir = File(context.filesDir, "swings").apply { mkdirs() }
        val destFile = File(swingsDir, "swing_${UUID.randomUUID()}.mp4")
        val copied = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
                true
            } ?: false
        }.getOrDefault(false)

        if (!copied || !destFile.exists() || destFile.length() == 0L) {
            destFile.delete()
            return@withContext null
        }

        val durationMs = extractDurationMs(destFile)
        ImportedVideo(
            localPath = destFile.absolutePath,
            durationMs = durationMs,
        )
    }

    fun prepareRecordingTarget(): Pair<File, Uri> {
        val swingsDir = File(context.filesDir, "swings").apply { mkdirs() }
        val file = File(swingsDir, "recorded_${UUID.randomUUID()}.mp4")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        return file to uri
    }

    suspend fun extractDurationMs(file: File): Long = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                ?.coerceIn(500L, 600_000L) ?: 3000L
        } catch (_: Exception) {
            3000L
        } finally {
            retriever.release()
        }
    }

    suspend fun exportSnapshot(
        session: SwingSession,
        positionMs: Long,
        annotations: List<AnnotationItem>,
    ): Uri? = FrameSnapshotExporter.exportAnnotatedFrame(
        context = context,
        session = session,
        positionMs = positionMs,
        annotations = annotations,
    )

    suspend fun renderBitmapForAi(
        sourceType: SwingSourceType,
        videoPath: String?,
        cameraAngle: CameraAngle,
        positionMs: Long,
        annotations: List<AnnotationItem>,
    ): Bitmap? = FrameSnapshotExporter.renderAnnotatedBitmapForAi(
        sourceType = sourceType,
        videoPath = videoPath,
        cameraAngle = cameraAngle,
        positionMs = positionMs,
        annotations = annotations,
    )

    // --- Firestore Serialization / Deserialization (1:1 Parity with firestore.rules) ---

    private fun SwingSession.toCreateMap(uid: String): Map<String, Any> {
        val map = linkedMapOf<String, Any>(
            "userId" to uid,
            "title" to title.trim().ifBlank { "Untitled Swing" }.take(120),
            "sourceType" to sourceType.name,
            "cameraAngle" to cameraAngle.name,
            "club" to club.name,
            "durationMs" to durationMs.coerceIn(100L, 600_000L),
            "notes" to notes.take(1000),
            "annotations" to annotations.take(80).map { it.toFirestoreMap() },
            "bookmarks" to bookmarks.take(20).map { it.toFirestoreMap() },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        val cleanVideoPath = videoPath?.takeIf { it.isNotBlank() }?.take(500)
        if (cleanVideoPath != null) {
            map["localVideoPath"] = cleanVideoPath
        }
        return map
    }

    private fun SwingSession.toUpdateMap(): Map<String, Any> {
        val map = linkedMapOf<String, Any>(
            "title" to title.trim().ifBlank { "Untitled Swing" }.take(120),
            "sourceType" to sourceType.name,
            "cameraAngle" to cameraAngle.name,
            "club" to club.name,
            "durationMs" to durationMs.coerceIn(100L, 600_000L),
            "notes" to notes.take(1000),
            "annotations" to annotations.take(80).map { it.toFirestoreMap() },
            "bookmarks" to bookmarks.take(20).map { it.toFirestoreMap() },
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        val cleanVideoPath = videoPath?.takeIf { it.isNotBlank() }?.take(500)
        if (cleanVideoPath != null) {
            map["localVideoPath"] = cleanVideoPath
        }
        return map
    }

    private fun AnnotationItem.toFirestoreMap(): Map<String, Any> {
        val map = linkedMapOf<String, Any>(
            "id" to id,
            "type" to type.name,
            "points" to points.map { pt ->
                mapOf(
                    "x" to pt.x.toDouble(),
                    "y" to pt.y.toDouble(),
                )
            },
            "colorArgb" to colorArgb,
            "strokeWidthDp" to strokeWidthDp.toDouble(),
            "dashed" to dashed,
            "showMeasurement" to showMeasurement,
        )
        if (!label.isNullOrBlank()) {
            map["label"] = label
        }
        return map
    }

    private fun SwingBookmark.toFirestoreMap(): Map<String, Any> = mapOf(
        "id" to id,
        "label" to label,
        "positionMs" to positionMs,
        "colorArgb" to colorArgb,
    )

    private fun DocumentSnapshot.toSwingSessionOrNull(): SwingSession? {
        val data = data ?: return null
        val title = (data["title"] as? String)?.takeIf { it.isNotBlank() } ?: "Untitled Swing"
        val sourceTypeName = data["sourceType"] as? String
        val sourceType = SwingSourceType.entries.firstOrNull { it.name == sourceTypeName }
            ?: SwingSourceType.PRACTICE_DTL
        val angleName = data["cameraAngle"] as? String
        val cameraAngle = CameraAngle.entries.firstOrNull { it.name == angleName }
            ?: CameraAngle.DOWN_THE_LINE
        val clubName = data["club"] as? String
        val club = GolfClub.entries.firstOrNull { it.name == clubName }
            ?: GolfClub.IRON_7
        val durationMs = (data["durationMs"] as? Number)?.toLong()?.coerceIn(100L, 600_000L) ?: 2400L
        val notes = data["notes"] as? String ?: ""
        val localVideoPath = data["localVideoPath"] as? String

        val rawAnnotations = (data["annotations"] as? List<*>) ?: emptyList<Any>()
        val annotations = rawAnnotations.mapNotNull { entry ->
            val m = entry as? Map<*, *> ?: return@mapNotNull null
            val typeStr = m["type"] as? String ?: return@mapNotNull null
            val type = AnnotationType.entries.firstOrNull { it.name == typeStr } ?: return@mapNotNull null
            val rawPoints = (m["points"] as? List<*>) ?: emptyList<Any>()
            val points = rawPoints.mapNotNull { ptEntry ->
                val pm = ptEntry as? Map<*, *> ?: return@mapNotNull null
                val x = (pm["x"] as? Number)?.toFloat() ?: return@mapNotNull null
                val y = (pm["y"] as? Number)?.toFloat() ?: return@mapNotNull null
                NormalizedPoint(x, y)
            }
            if (points.isEmpty()) return@mapNotNull null
            AnnotationItem(
                id = (m["id"] as? String)?.ifBlank { UUID.randomUUID().toString() } ?: UUID.randomUUID().toString(),
                type = type,
                points = points,
                colorArgb = (m["colorArgb"] as? Number)?.toLong() ?: 0xFF3BE882,
                strokeWidthDp = (m["strokeWidthDp"] as? Number)?.toFloat() ?: 3f,
                dashed = (m["dashed"] as? Boolean) ?: false,
                label = m["label"] as? String,
                showMeasurement = (m["showMeasurement"] as? Boolean) ?: true,
            )
        }

        val rawBookmarks = (data["bookmarks"] as? List<*>) ?: emptyList<Any>()
        val bookmarks = rawBookmarks.mapNotNull { entry ->
            val m = entry as? Map<*, *> ?: return@mapNotNull null
            val label = m["label"] as? String ?: return@mapNotNull null
            val posMs = (m["positionMs"] as? Number)?.toLong() ?: return@mapNotNull null
            SwingBookmark(
                id = (m["id"] as? String)?.ifBlank { UUID.randomUUID().toString() } ?: UUID.randomUUID().toString(),
                label = label,
                positionMs = posMs,
                colorArgb = (m["colorArgb"] as? Number)?.toLong() ?: 0xFFF5B841,
            )
        }

        val createdMs = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: System.currentTimeMillis()
        val updatedMs = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: createdMs

        return SwingSession(
            id = id,
            title = title,
            sourceType = sourceType,
            videoPath = localVideoPath,
            cameraAngle = cameraAngle,
            club = club,
            durationMs = durationMs,
            notes = notes,
            annotations = annotations,
            bookmarks = bookmarks,
            createdAtMs = createdMs,
            updatedAtMs = updatedMs,
        )
    }

    private fun DocumentSnapshot.toPracticeSpotOrNull(): PracticeSpot? {
        val data = data ?: return null
        val name = (data["name"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val lat = (data["latitude"] as? Number)?.toDouble() ?: return null
        val lng = (data["longitude"] as? Number)?.toDouble() ?: return null
        val notes = data["notes"] as? String ?: ""
        val createdMs = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: System.currentTimeMillis()
        val updatedMs = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: createdMs
        return PracticeSpot(
            id = id,
            name = name,
            latitude = lat,
            longitude = lng,
            notes = notes,
            createdAtMs = createdMs,
            updatedAtMs = updatedMs,
        )
    }

    private fun DocumentSnapshot.toRangeShotOrNull(): RangeShot? {
        val data = data ?: return null
        val clubName = data["club"] as? String
        val club = GolfClub.entries.firstOrNull { it.name == clubName } ?: GolfClub.IRON_7
        val dist = (data["distanceYards"] as? Number)?.toDouble() ?: return null
        val offline = (data["offlineYards"] as? Number)?.toDouble() ?: 0.0
        val teeLat = (data["teeLat"] as? Number)?.toDouble() ?: return null
        val teeLng = (data["teeLng"] as? Number)?.toDouble() ?: return null
        val landLat = (data["landingLat"] as? Number)?.toDouble() ?: return null
        val landLng = (data["landingLng"] as? Number)?.toDouble() ?: return null
        val acc = (data["gpsAccuracyMeters"] as? Number)?.toDouble() ?: 0.0
        val methodName = data["trackingMethod"] as? String
        val method = ShotTrackingMethod.entries.firstOrNull { it.name == methodName }
            ?: ShotTrackingMethod.GPS_MAP_PIN
        val shapeName = data["shotShape"] as? String
        val shape = ShotShape.entries.firstOrNull { it.name == shapeName } ?: ShotShape.STRAIGHT
        val rangeName = data["rangeName"] as? String ?: ""
        val createdMs = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: System.currentTimeMillis()
        return RangeShot(
            id = id,
            club = club,
            distanceYards = dist,
            offlineYards = offline,
            teeLat = teeLat,
            teeLng = teeLng,
            landingLat = landLat,
            landingLng = landLng,
            gpsAccuracyMeters = acc,
            trackingMethod = method,
            shotShape = shape,
            rangeName = rangeName,
            createdAtMs = createdMs,
        )
    }
}
