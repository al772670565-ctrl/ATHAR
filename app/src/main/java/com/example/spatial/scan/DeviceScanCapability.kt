package com.example.spatial.scan

import android.content.Context
import android.content.pm.PackageManager
import com.example.spatial.model.OpeningType
import com.example.spatial.model.RoomGeometryModel
import com.example.spatial.model.SpatialOpening
import com.example.spatial.model.SpatialWall
import com.google.ar.core.ArCoreApk
import com.google.ar.core.Config
import com.google.ar.core.Session
import java.util.UUID
import kotlin.math.abs

enum class ArCoreSupportStatus(val arabicLabel: String) {
    SUPPORTED_INSTALLED("مدعوم ومثبت"),
    SUPPORTED_NEEDS_UPDATE("مدعوم ويحتاج تحديث خدمات AR"),
    UNSUPPORTED("غير مدعوم على هذا الجهاز"),
    UNKNOWN("تعذّر التحقق من دعم ARCore")
}

data class DeviceScanCapability(
    val hasCamera: Boolean,
    val arCoreStatus: ArCoreSupportStatus,
    val depthApiSupported: Boolean
) {
    val canUseFullArCore: Boolean
        get() = hasCamera && arCoreStatus == ArCoreSupportStatus.SUPPORTED_INSTALLED
}

object DeviceScanInspector {
    fun inspect(context: Context): DeviceScanCapability {
        val hasCamera = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
        val availability = runCatching {
            ArCoreApk.getInstance().checkAvailability(context)
        }.getOrNull()

        val arStatus = when (availability) {
            ArCoreApk.Availability.SUPPORTED_INSTALLED -> ArCoreSupportStatus.SUPPORTED_INSTALLED
            ArCoreApk.Availability.SUPPORTED_APK_TOO_OLD,
            ArCoreApk.Availability.SUPPORTED_NOT_INSTALLED -> ArCoreSupportStatus.SUPPORTED_NEEDS_UPDATE
            ArCoreApk.Availability.UNSUPPORTED_DEVICE_NOT_CAPABLE -> ArCoreSupportStatus.UNSUPPORTED
            else -> ArCoreSupportStatus.UNKNOWN
        }

        val depthSupported = if (arStatus == ArCoreSupportStatus.SUPPORTED_INSTALLED) {
            runCatching {
                val session = Session(context)
                val supported = session.isDepthModeSupported(Config.DepthMode.AUTOMATIC)
                session.close()
                supported
            }.getOrDefault(false)
        } else {
            false
        }

        return DeviceScanCapability(
            hasCamera = hasCamera,
            arCoreStatus = arStatus,
            depthApiSupported = depthSupported
        )
    }
}

data class ScanSectorSample(
    val sectorIndex: Int, // 0..7 around 360 degrees
    val pitchDeg: Float,
    val estimatedWallDistanceMeters: Float?,
    val hasArPlaneOrDepth: Boolean
)

object CameraScanProcessor {
    /**
     * Converts collected directional camera/sensor/ARCore samples into an honest RoomGeometryModel.
     * Never claims full geometric accuracy from photos alone: missing sectors or lack of Depth/ARCore
     * explicitly mark affected walls as incomplete so the user completes them in Hybrid Scan-to-Manual Merge.
     */
    fun buildDraftFromScanSamples(
        roomId: String,
        existingModelId: String?,
        existingVersion: Int,
        samples: List<ScanSectorSample>,
        capability: DeviceScanCapability
    ): RoomGeometryModel {
        val coveredSectors = samples.map { it.sectorIndex }.distinct().toSet()
        val coveragePercent = ((coveredSectors.size / 8f) * 100f).toInt().coerceIn(0, 100)
        val depthUsed = samples.any { it.hasArPlaneOrDepth } && capability.depthApiSupported

        val distances = samples.mapNotNull { it.estimatedWallDistanceMeters }
        val avgHalfWidth = if (distances.isNotEmpty()) {
            (distances.average().toFloat()).coerceIn(1.5f, 6.0f)
        } else {
            2.1f
        }
        val avgHalfLength = if (distances.size >= 2) {
            ((distances.maxOrNull() ?: 2.0f) * 0.9f).coerceIn(1.5f, 6.0f)
        } else {
            1.8f
        }

        // Map each of the 4 primary walls to two 45-degree angular sectors
        val wallSectorPairs = listOf(
            setOf(7, 0), // North wall
            setOf(1, 2), // East wall
            setOf(3, 4), // South wall
            setOf(5, 6)  // West wall
        )

        val coords = listOf(
            Pair(-avgHalfWidth, -avgHalfLength) to Pair(avgHalfWidth, -avgHalfLength),
            Pair(avgHalfWidth, -avgHalfLength) to Pair(avgHalfWidth, avgHalfLength),
            Pair(avgHalfWidth, avgHalfLength) to Pair(-avgHalfWidth, avgHalfLength),
            Pair(-avgHalfWidth, avgHalfLength) to Pair(-avgHalfWidth, -avgHalfLength)
        )

        val wallNames = listOf("north", "east", "south", "west")
        val walls = coords.mapIndexed { idx, (start, end) ->
            val sectorHitCount = wallSectorPairs[idx].count { it in coveredSectors }
            val hasSufficientCoverage = sectorHitCount >= 1 && (depthUsed || samples.size >= 4)
            val confidence = when {
                depthUsed && sectorHitCount == 2 -> 0.92f
                sectorHitCount >= 1 -> 0.58f
                else -> 0.25f
            }
            SpatialWall(
                id = "w_scan_${wallNames[idx]}_${roomId.take(5)}",
                startX = start.first,
                startZ = start.second,
                endX = end.first,
                endZ = end.second,
                height = 2.8f,
                thickness = 0.14f,
                isIncomplete = !hasSufficientCoverage || !depthUsed,
                confidence = confidence
            )
        }

        val incompleteIds = walls.filter { it.isIncomplete }.map { it.id }
        val sourceType = when {
            incompleteIds.isEmpty() && depthUsed -> "SCAN"
            else -> "HYBRID"
        }

        return RoomGeometryModel(
            roomId = roomId,
            modelId = existingModelId ?: "mdl_${UUID.randomUUID().toString().take(8)}",
            version = existingVersion + 1,
            sourceType = sourceType,
            widthMeters = abs(avgHalfWidth * 2f),
            lengthMeters = abs(avgHalfLength * 2f),
            heightMeters = 2.8f,
            floorPosX = 0f,
            floorPosZ = 0f,
            walls = walls,
            openings = listOf(
                SpatialOpening(
                    id = "op_scan_door_${roomId.take(5)}",
                    wallId = walls[2].id,
                    type = OpeningType.DOOR,
                    offsetRatio = 0.5f,
                    widthMeters = 0.95f,
                    heightMeters = 2.05f,
                    sillHeightMeters = 0f
                )
            ),
            scanCoveragePercent = coveragePercent,
            hasDepthData = depthUsed,
            incompleteParts = incompleteIds
        )
    }
}
