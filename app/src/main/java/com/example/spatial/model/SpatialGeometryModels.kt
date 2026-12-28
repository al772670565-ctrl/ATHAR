package com.example.spatial.model

enum class OpeningType(val arabicLabel: String) {
    DOOR("باب"),
    WINDOW("نافذة")
}

enum class GraphicsQuality(val arabicLabel: String, val gridStepMeters: Float, val showThickness: Boolean) {
    LOW("منخفضة (أداء أسرع)", 2.0f, false),
    MEDIUM("متوسطة (متوازنة)", 1.0f, true),
    HIGH("عالية (تفاصيل كاملة)", 0.5f, true)
}

data class Vec3(
    val x: Float,
    val y: Float,
    val z: Float
)

data class SpatialWall(
    val id: String,
    val startX: Float,
    val startZ: Float,
    val endX: Float,
    val endZ: Float,
    val height: Float = 2.8f,
    val thickness: Float = 0.14f,
    val isIncomplete: Boolean = false,
    val confidence: Float = 1.0f
)

data class SpatialOpening(
    val id: String,
    val wallId: String,
    val type: OpeningType,
    val offsetRatio: Float = 0.5f,
    val widthMeters: Float = 0.9f,
    val heightMeters: Float = 2.1f,
    val sillHeightMeters: Float = 0.0f
)

data class RoomGeometryModel(
    val roomId: String,
    val modelId: String,
    val version: Int,
    val sourceType: String, // MANUAL, SCAN, HYBRID
    val widthMeters: Float,
    val lengthMeters: Float,
    val heightMeters: Float,
    val floorPosX: Float,
    val floorPosZ: Float,
    val walls: List<SpatialWall>,
    val openings: List<SpatialOpening>,
    val scanCoveragePercent: Int = 0,
    val hasDepthData: Boolean = false,
    val incompleteParts: List<String> = emptyList()
)

data class SpatialPerformanceStats(
    val usedRamMb: Long = 0L,
    val maxRamMb: Long = 0L,
    val activeRoomsLoaded: Int = 0,
    val renderedQuads: Int = 0,
    val lastFrameMs: Float = 0f
)
