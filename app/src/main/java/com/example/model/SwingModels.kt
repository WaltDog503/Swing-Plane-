package com.example.model

import java.util.UUID

enum class DrawingTool(val shortLabel: String) {
    SELECT("Select"),
    LINE("Line"),
    ANGLE("Angle"),
    CIRCLE("Circle"),
    BOX("Box"),
    PLUMB("Plumb"),
    FREEHAND("Draw"),
}

enum class AnnotationType {
    LINE,
    ANGLE,
    CIRCLE,
    BOX,
    PLUMB,
    FREEHAND,
}

enum class CameraAngle(val displayName: String, val badge: String) {
    DOWN_THE_LINE("Down-the-Line", "DTL"),
    FACE_ON("Face-On", "FO"),
}

enum class GolfClub(val displayName: String, val shortCode: String) {
    DRIVER("Driver", "DR"),
    WOOD_3("3 Wood", "3W"),
    HYBRID("Hybrid", "HY"),
    IRON_5("5 Iron", "5i"),
    IRON_7("7 Iron", "7i"),
    IRON_9("9 Iron", "9i"),
    PITCHING_WEDGE("Pitching Wedge", "PW"),
    SAND_WEDGE("Sand Wedge", "SW"),
    PUTTER("Putter", "PT"),
}

enum class SwingSourceType {
    VIDEO_FILE,
    PRACTICE_DTL,
    PRACTICE_FACE_ON,
}

data class NormalizedPoint(
    val x: Float,
    val y: Float,
)

data class AnnotationItem(
    val id: String = UUID.randomUUID().toString(),
    val type: AnnotationType,
    val points: List<NormalizedPoint>,
    val colorArgb: Long = 0xFF3BE882,
    val strokeWidthDp: Float = 3f,
    val dashed: Boolean = false,
    val label: String? = null,
    val showMeasurement: Boolean = true,
)

data class SwingBookmark(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val positionMs: Long,
    val colorArgb: Long = 0xFFF5B841,
)

data class SwingSession(
    val id: String = "",
    val title: String,
    val sourceType: SwingSourceType,
    val videoPath: String? = null,
    val cameraAngle: CameraAngle = CameraAngle.DOWN_THE_LINE,
    val club: GolfClub = GolfClub.IRON_7,
    val durationMs: Long = 2400L,
    val notes: String = "",
    val annotations: List<AnnotationItem> = emptyList(),
    val bookmarks: List<SwingBookmark> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
)

data class PracticeSpot(
    val id: String = "",
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val notes: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
)

enum class ShotTrackingMethod(val label: String) {
    GPS_WALK("GPS Walk"),
    GPS_MAP_PIN("GPS Satellite Pin"),
}

enum class ShotShape(val label: String) {
    STRAIGHT("Straight"),
    DRAW("Draw"),
    FADE("Fade"),
    PULL("Pull"),
    PUSH("Push"),
}

data class RangeShot(
    val id: String = "",
    val club: GolfClub,
    val distanceYards: Double,
    val offlineYards: Double,
    val teeLat: Double,
    val teeLng: Double,
    val landingLat: Double,
    val landingLng: Double,
    val gpsAccuracyMeters: Double = 0.0,
    val trackingMethod: ShotTrackingMethod = ShotTrackingMethod.GPS_MAP_PIN,
    val shotShape: ShotShape = ShotShape.STRAIGHT,
    val rangeName: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
)

data class NearbyCourse(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val address: String,
    val isDrivingRange: Boolean,
    val distanceMiles: Double,
    val rating: Double? = null,
    val sourceLabel: String,
)

enum class SwingPreset(val title: String, val subtitle: String, val angle: CameraAngle) {
    SWING_PLANE_CORRIDOR(
        title = "Swing Plane Corridor",
        subtitle = "Shaft plane + shoulder plane tunnel",
        angle = CameraAngle.DOWN_THE_LINE,
    ),
    SPINE_AND_HEAD_BOX(
        title = "Spine & Head Stability",
        subtitle = "Spine angle line + head circle + butt line",
        angle = CameraAngle.DOWN_THE_LINE,
    ),
    FACE_ON_SWAY_WALLS(
        title = "Sway Walls & Head Level",
        subtitle = "Lead/trail hip walls + head box + ball plumb",
        angle = CameraAngle.FACE_ON,
    ),
}
