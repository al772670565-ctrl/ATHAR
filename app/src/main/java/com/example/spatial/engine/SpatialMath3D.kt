package com.example.spatial.engine

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.example.spatial.model.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class SpatialCamera3D(
    val target: Vec3 = Vec3(0f, 1.0f, 0f),
    val yawDeg: Float = 38f,
    val pitchDeg: Float = 32f,
    val distance: Float = 11.5f
) {
    fun clamped(): SpatialCamera3D = copy(
        pitchDeg = pitchDeg.coerceIn(12f, 82f),
        distance = distance.coerceIn(2.6f, 34f)
    )
}

data class ProjectedPoint(
    val x: Float,
    val y: Float,
    val depth: Float
)

data class RenderQuad3D(
    val p0: Offset,
    val p1: Offset,
    val p2: Offset,
    val p3: Offset,
    val avgDepth: Float,
    val fillColor: Color,
    val strokeColor: Color? = null,
    val strokeWidth: Float = 1.2f,
    val dashed: Boolean = false
)

data class HitTarget3D(
    val id: String,
    val kind: HitKind,
    val centerScreen: Offset,
    val radiusPx: Float,
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float,
    val depth: Float
)

enum class HitKind {
    ROOM,
    SPATIAL_NODE,
    ITEM_PIN
}

object SpatialMath3D {
    private const val DEG_TO_RAD = (PI / 180.0).toFloat()

    fun cameraForwardXZ(yawDeg: Float): Pair<Float, Float> {
        val yaw = yawDeg * DEG_TO_RAD
        // Camera sits at (+sin(yaw)*cos(pitch), +sin(pitch), +cos(yaw)*cos(pitch)) relative to target
        return -sin(yaw) to -cos(yaw)
    }

    fun cameraPosition(camera: SpatialCamera3D): Vec3 {
        val yaw = camera.yawDeg * DEG_TO_RAD
        val pitch = camera.pitchDeg * DEG_TO_RAD
        val cosP = cos(pitch)
        val cx = camera.target.x + camera.distance * sin(yaw) * cosP
        val cy = camera.target.y + camera.distance * sin(pitch)
        val cz = camera.target.z + camera.distance * cos(yaw) * cosP
        return Vec3(cx, cy, cz)
    }

    fun project(
        world: Vec3,
        camera: SpatialCamera3D,
        viewportWidth: Float,
        viewportHeight: Float
    ): ProjectedPoint? {
        if (viewportWidth <= 0f || viewportHeight <= 0f) return null
        val dx = world.x - camera.target.x
        val dy = world.y - camera.target.y
        val dz = world.z - camera.target.z

        val yaw = camera.yawDeg * DEG_TO_RAD
        val pitch = camera.pitchDeg * DEG_TO_RAD
        val cy = cos(yaw)
        val sy = sin(yaw)
        val cp = cos(pitch)
        val sp = sin(pitch)

        // Rotate around Y (yaw)
        val x1 = dx * cy - dz * sy
        val z1 = dx * sy + dz * cy

        // Rotate around X (pitch)
        val y2 = dy * cp - z1 * sp
        val z2 = dy * sp + z1 * cp

        // Camera lies at (0, 0, +distance) looking towards origin
        val camDepth = camera.distance - z2
        if (camDepth <= 0.25f) return null

        val focal = min(viewportWidth, viewportHeight) * 1.18f
        val sx = viewportWidth * 0.5f + (x1 * focal) / camDepth
        val syScreen = viewportHeight * 0.5f - (y2 * focal) / camDepth
        return ProjectedPoint(sx, syScreen, camDepth)
    }

    fun raycastHorizontalPlane(
        tapX: Float,
        tapY: Float,
        camera: SpatialCamera3D,
        viewportWidth: Float,
        viewportHeight: Float,
        planeY: Float
    ): Vec3? {
        if (viewportWidth <= 0f || viewportHeight <= 0f) return null
        val focal = min(viewportWidth, viewportHeight) * 1.18f
        val ndcX = (tapX - viewportWidth * 0.5f) / focal
        val ndcY = -(tapY - viewportHeight * 0.5f) / focal

        // View-space ray direction (camera looks along -Z in view space)
        val vx = ndcX
        val vy = ndcY
        val vz = -1f

        val yaw = camera.yawDeg * DEG_TO_RAD
        val pitch = camera.pitchDeg * DEG_TO_RAD
        val cy = cos(yaw)
        val sy = sin(yaw)
        val cp = cos(pitch)
        val sp = sin(pitch)

        // Inverse pitch rotation (-pitch around X)
        val y1 = vy * cp + vz * sp
        val z1 = -vy * sp + vz * cp

        // Inverse yaw rotation (-yaw around Y)
        val wx = vx * cy + z1 * sy
        val wz = -vx * sy + z1 * cy
        val wy = y1

        if (kotlin.math.abs(wy) < 1e-4f) return null
        val camPos = cameraPosition(camera)
        val t = (planeY - camPos.y) / wy
        if (t <= 0f) return null

        return Vec3(
            x = camPos.x + wx * t,
            y = planeY,
            z = camPos.z + wz * t
        )
    }

    fun buildCuboidQuads(
        center: Vec3,
        sizeX: Float,
        sizeY: Float,
        sizeZ: Float,
        rotYDeg: Float,
        baseColor: Color,
        strokeColor: Color?,
        camera: SpatialCamera3D,
        viewportWidth: Float,
        viewportHeight: Float,
        alpha: Float = 1f,
        dashed: Boolean = false
    ): List<RenderQuad3D> {
        val hx = sizeX * 0.5f
        val hy = sizeY * 0.5f
        val hz = sizeZ * 0.5f
        val rad = rotYDeg * DEG_TO_RAD
        val cosR = cos(rad)
        val sinR = sin(rad)

        fun corner(lx: Float, ly: Float, lz: Float): Vec3 {
            val rx = lx * cosR - lz * sinR
            val rz = lx * sinR + lz * cosR
            return Vec3(center.x + rx, center.y + ly, center.z + rz)
        }

        val v = arrayOf(
            corner(-hx, -hy, -hz), // 0 back-bottom-left
            corner(hx, -hy, -hz),  // 1 back-bottom-right
            corner(hx, -hy, hz),   // 2 front-bottom-right
            corner(-hx, -hy, hz),  // 3 front-bottom-left
            corner(-hx, hy, -hz),  // 4 back-top-left
            corner(hx, hy, -hz),   // 5 back-top-right
            corner(hx, hy, hz),    // 6 front-top-right
            corner(-hx, hy, hz)    // 7 front-top-left
        )

        val projected = v.map { project(it, camera, viewportWidth, viewportHeight) }
        if (projected.any { it == null }) return emptyList()
        val pts = projected.map { it!! }

        // 6 faces with shade factors for crisp architectural depth
        val faces = listOf(
            intArrayOf(4, 5, 6, 7) to 1.04f, // Top
            intArrayOf(3, 2, 6, 7) to 0.92f, // Front
            intArrayOf(1, 2, 6, 5) to 0.80f, // Right
            intArrayOf(0, 3, 7, 4) to 0.84f, // Left
            intArrayOf(0, 1, 5, 4) to 0.72f, // Back
            intArrayOf(0, 1, 2, 3) to 0.64f  // Bottom
        )

        return faces.map { (idx, shade) ->
            val p0 = pts[idx[0]]
            val p1 = pts[idx[1]]
            val p2 = pts[idx[2]]
            val p3 = pts[idx[3]]
            val avgDepth = (p0.depth + p1.depth + p2.depth + p3.depth) * 0.25f
            RenderQuad3D(
                p0 = Offset(p0.x, p0.y),
                p1 = Offset(p1.x, p1.y),
                p2 = Offset(p2.x, p2.y),
                p3 = Offset(p3.x, p3.y),
                avgDepth = avgDepth,
                fillColor = shadeColor(baseColor, shade, alpha),
                strokeColor = strokeColor?.copy(alpha = alpha),
                dashed = dashed
            )
        }
    }

    fun buildBoundingHitTarget(
        id: String,
        kind: HitKind,
        center: Vec3,
        sizeX: Float,
        sizeY: Float,
        sizeZ: Float,
        camera: SpatialCamera3D,
        viewportWidth: Float,
        viewportHeight: Float
    ): HitTarget3D? {
        val hx = sizeX * 0.5f
        val hy = sizeY * 0.5f
        val hz = sizeZ * 0.5f
        val corners = listOf(
            Vec3(center.x - hx, center.y - hy, center.z - hz),
            Vec3(center.x + hx, center.y - hy, center.z - hz),
            Vec3(center.x + hx, center.y - hy, center.z + hz),
            Vec3(center.x - hx, center.y - hy, center.z + hz),
            Vec3(center.x - hx, center.y + hy, center.z - hz),
            Vec3(center.x + hx, center.y + hy, center.z - hz),
            Vec3(center.x + hx, center.y + hy, center.z + hz),
            Vec3(center.x - hx, center.y + hy, center.z + hz)
        )
        val projected = corners.mapNotNull { project(it, camera, viewportWidth, viewportHeight) }
        if (projected.isEmpty()) return null
        val centerProj = project(center, camera, viewportWidth, viewportHeight) ?: return null

        val minX = projected.minOf { it.x }
        val maxX = projected.maxOf { it.x }
        val minY = projected.minOf { it.y }
        val maxY = projected.maxOf { it.y }
        val minDepth = projected.minOf { it.depth }
        val radius = max(36f, min(maxX - minX, maxY - minY) * 0.45f)

        return HitTarget3D(
            id = id,
            kind = kind,
            centerScreen = Offset(centerProj.x, centerProj.y),
            radiusPx = radius,
            minX = minX,
            maxX = maxX,
            minY = minY,
            maxY = maxY,
            depth = minDepth
        )
    }

    fun pickHitTarget(tap: Offset, targets: List<HitTarget3D>): HitTarget3D? {
        val matches = targets.filter { target ->
            val inBounds = tap.x in (target.minX - 18f)..(target.maxX + 18f) &&
                tap.y in (target.minY - 18f)..(target.maxY + 18f)
            val dx = tap.x - target.centerScreen.x
            val dy = tap.y - target.centerScreen.y
            val nearCenter = sqrt(dx * dx + dy * dy) <= max(44f, target.radiusPx)
            inBounds || nearCenter
        }
        return matches.minByOrNull { it.depth }
    }

    private fun shadeColor(base: Color, factor: Float, alpha: Float): Color {
        return Color(
            red = (base.red * factor).coerceIn(0f, 1f),
            green = (base.green * factor).coerceIn(0f, 1f),
            blue = (base.blue * factor).coerceIn(0f, 1f),
            alpha = alpha.coerceIn(0f, 1f)
        )
    }
}
