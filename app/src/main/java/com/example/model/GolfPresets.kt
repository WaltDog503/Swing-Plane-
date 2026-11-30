package com.example.model

object GolfPresets {

    fun buildAnnotations(preset: SwingPreset): List<AnnotationItem> = when (preset) {
        SwingPreset.SWING_PLANE_CORRIDOR -> listOf(
            AnnotationItem(
                type = AnnotationType.LINE,
                points = listOf(
                    NormalizedPoint(0.66f, 0.84f),
                    NormalizedPoint(0.22f, 0.36f),
                ),
                colorArgb = 0xFF3BE882,
                strokeWidthDp = 3f,
                dashed = false,
                label = "Shaft Plane",
            ),
            AnnotationItem(
                type = AnnotationType.LINE,
                points = listOf(
                    NormalizedPoint(0.66f, 0.84f),
                    NormalizedPoint(0.32f, 0.24f),
                ),
                colorArgb = 0xFFF5B841,
                strokeWidthDp = 2.5f,
                dashed = true,
                label = "Shoulder Plane",
            ),
        )

        SwingPreset.SPINE_AND_HEAD_BOX -> listOf(
            AnnotationItem(
                type = AnnotationType.LINE,
                points = listOf(
                    NormalizedPoint(0.35f, 0.56f),
                    NormalizedPoint(0.50f, 0.33f),
                ),
                colorArgb = 0xFF2EE6D6,
                strokeWidthDp = 3f,
                dashed = false,
                label = "Spine",
            ),
            AnnotationItem(
                type = AnnotationType.CIRCLE,
                points = listOf(
                    NormalizedPoint(0.52f, 0.27f),
                    NormalizedPoint(0.57f, 0.27f),
                ),
                colorArgb = 0xFFF5B841,
                strokeWidthDp = 2.5f,
                dashed = false,
                label = "Head",
                showMeasurement = false,
            ),
            AnnotationItem(
                type = AnnotationType.PLUMB,
                points = listOf(
                    NormalizedPoint(0.32f, 0.25f),
                    NormalizedPoint(0.32f, 0.86f),
                ),
                colorArgb = 0xFFFF5A5F,
                strokeWidthDp = 2.5f,
                dashed = true,
                label = "Glute Line",
                showMeasurement = false,
            ),
        )

        SwingPreset.FACE_ON_SWAY_WALLS -> listOf(
            AnnotationItem(
                type = AnnotationType.PLUMB,
                points = listOf(
                    NormalizedPoint(0.37f, 0.26f),
                    NormalizedPoint(0.37f, 0.87f),
                ),
                colorArgb = 0xFF3BE882,
                strokeWidthDp = 2.5f,
                dashed = true,
                label = "Lead Wall",
                showMeasurement = false,
            ),
            AnnotationItem(
                type = AnnotationType.PLUMB,
                points = listOf(
                    NormalizedPoint(0.62f, 0.26f),
                    NormalizedPoint(0.62f, 0.87f),
                ),
                colorArgb = 0xFFF5B841,
                strokeWidthDp = 2.5f,
                dashed = true,
                label = "Trail Wall",
                showMeasurement = false,
            ),
            AnnotationItem(
                type = AnnotationType.BOX,
                points = listOf(
                    NormalizedPoint(0.45f, 0.21f),
                    NormalizedPoint(0.56f, 0.32f),
                ),
                colorArgb = 0xFF2EE6D6,
                strokeWidthDp = 2.5f,
                dashed = false,
                label = "Head Box",
                showMeasurement = false,
            ),
        )
    }

    fun defaultPracticeBookmarks(): List<SwingBookmark> = listOf(
        SwingBookmark(label = "P1 Address", positionMs = 0L, colorArgb = 0xFF3BE882),
        SwingBookmark(label = "P4 Top", positionMs = 1120L, colorArgb = 0xFFF5B841),
        SwingBookmark(label = "P7 Impact", positionMs = 1580L, colorArgb = 0xFFFF5A5F),
        SwingBookmark(label = "P10 Finish", positionMs = 2320L, colorArgb = 0xFF2EE6D6),
    )
}
