package com.example.ui.spatial

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import com.example.data.local.entity.FloorEntity
import com.example.data.local.entity.RoomEntity
import com.example.data.local.entity.SpatialNodeEntity
import com.example.data.local.entity.SpatialNodeType
import com.example.data.repository.ResolvedItem
import com.example.spatial.engine.HitKind
import com.example.spatial.engine.HitTarget3D
import com.example.spatial.engine.RenderQuad3D
import com.example.spatial.engine.SpatialCamera3D
import com.example.spatial.engine.SpatialMath3D
import com.example.spatial.model.GraphicsQuality
import com.example.spatial.model.OpeningType
import com.example.spatial.model.RoomGeometryModel
import com.example.spatial.model.SpatialPerformanceStats
import com.example.spatial.model.Vec3
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun SpatialCanvas3D(
    camera: SpatialCamera3D,
    onCameraChange: (SpatialCamera3D) -> Unit,
    rooms: List<RoomEntity>,
    floorsById: Map<String, FloorEntity>,
    roomGeometries: Map<String, RoomGeometryModel>,
    nodesByRoom: Map<String, List<SpatialNodeEntity>>,
    itemsByRoom: Map<String, List<ResolvedItem>>,
    activeRoomId: String?,
    selectedRoomId: String?,
    selectedNodeId: String?,
    highlightedItemId: String?,
    cutawayEnabled: Boolean,
    panMode: Boolean,
    isPinningMode: Boolean,
    pinElevationMeters: Float,
    graphicsQuality: GraphicsQuality,
    onHitRoom: (String) -> Unit,
    onHitNode: (String) -> Unit,
    onHitItem: (String) -> Unit,
    onPinLocationTapped: (Vec3) -> Unit,
    onStatsUpdated: (SpatialPerformanceStats) -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val goldColor = MaterialTheme.colorScheme.tertiary
    val surfaceColor = MaterialTheme.colorScheme.surface
    val bgColor = MaterialTheme.colorScheme.background
    val outlineColor = MaterialTheme.colorScheme.outline

    var latestTargets by remember { mutableStateOf<List<HitTarget3D>>(emptyList()) }
    var viewportSize by remember { mutableStateOf(0f to 0f) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(panMode, camera) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val nextDist = (camera.distance / zoom).coerceIn(2.6f, 34f)
                    if (panMode || zoom != 1f) {
                        val panScale = camera.distance * 0.0018f
                        val yawRad = Math.toRadians(camera.yawDeg.toDouble()).toFloat()
                        val rightX = cos(yawRad)
                        val rightZ = -sin(yawRad)
                        val fwdX = -sin(yawRad)
                        val fwdZ = -cos(yawRad)
                        val dx = (-pan.x * rightX + pan.y * fwdX) * panScale
                        val dz = (-pan.x * rightZ + pan.y * fwdZ) * panScale
                        onCameraChange(
                            camera.copy(
                                distance = nextDist,
                                target = Vec3(
                                    (camera.target.x + dx).coerceIn(-18f, 18f),
                                    camera.target.y,
                                    (camera.target.z + dz).coerceIn(-18f, 18f)
                                )
                            ).clamped()
                        )
                    }
                }
            }
            .pointerInput(panMode) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val current = camera
                    if (panMode) {
                        val panScale = current.distance * 0.0022f
                        val yawRad = Math.toRadians(current.yawDeg.toDouble()).toFloat()
                        val rightX = cos(yawRad)
                        val rightZ = -sin(yawRad)
                        val fwdX = -sin(yawRad)
                        val fwdZ = -cos(yawRad)
                        val dx = (-dragAmount.x * rightX + dragAmount.y * fwdX) * panScale
                        val dz = (-dragAmount.x * rightZ + dragAmount.y * fwdZ) * panScale
                        onCameraChange(
                            current.copy(
                                target = Vec3(
                                    (current.target.x + dx).coerceIn(-18f, 18f),
                                    current.target.y,
                                    (current.target.z + dz).coerceIn(-18f, 18f)
                                )
                            ).clamped()
                        )
                    } else {
                        onCameraChange(
                            current.copy(
                                yawDeg = (current.yawDeg + dragAmount.x * 0.42f) % 360f,
                                pitchDeg = current.pitchDeg + dragAmount.y * 0.35f
                            ).clamped()
                        )
                    }
                }
            }
            .pointerInput(
                activeRoomId,
                isPinningMode,
                pinElevationMeters,
                camera,
                roomGeometries
            ) {
                detectTapGestures { tap ->
                    val (vw, vh) = viewportSize
                    if (isPinningMode && activeRoomId != null) {
                        val geo = roomGeometries[activeRoomId]
                        if (geo != null) {
                            val floorIdx = floorsById[rooms.find { it.id == activeRoomId }?.floorId]?.levelNumber ?: 0
                            val worldPlaneY = (if (activeRoomId != null) 0f else floorIdx * 3.1f) + pinElevationMeters
                            val worldHit = SpatialMath3D.raycastHorizontalPlane(
                                tapX = tap.x,
                                tapY = tap.y,
                                camera = camera,
                                viewportWidth = vw,
                                viewportHeight = vh,
                                planeY = worldPlaneY
                            )
                            if (worldHit != null) {
                                val hw = geo.widthMeters * 0.5f - 0.15f
                                val hl = geo.lengthMeters * 0.5f - 0.15f
                                val localX = worldHit.x.coerceIn(-hw, hw)
                                val localZ = worldHit.z.coerceIn(-hl, hl)
                                onPinLocationTapped(Vec3(localX, pinElevationMeters, localZ))
                                return@detectTapGestures
                            }
                        }
                    }

                    val hit = SpatialMath3D.pickHitTarget(tap, latestTargets)
                    when (hit?.kind) {
                        HitKind.ITEM_PIN -> onHitItem(hit.id)
                        HitKind.SPATIAL_NODE -> onHitNode(hit.id)
                        HitKind.ROOM -> onHitRoom(hit.id)
                        null -> {}
                    }
                }
            }
    ) {
        val startNs = System.nanoTime()
        viewportSize = size.width to size.height
        val vw = size.width
        val vh = size.height

        val quads = mutableListOf<RenderQuad3D>()
        val targets = mutableListOf<HitTarget3D>()
        val camForward = SpatialMath3D.cameraForwardXZ(camera.yawDeg)

        // Determine visible rooms (progressive loading: only active room in interior mode, or filtered floor rooms in Dollhouse)
        val visibleRooms = if (activeRoomId != null) {
            rooms.filter { it.id == activeRoomId }
        } else {
            rooms
        }

        // Exterior Architectural Base Platform in Dollhouse mode
        if (activeRoomId == null && visibleRooms.isNotEmpty() && graphicsQuality != GraphicsQuality.LOW) {
            quads += SpatialMath3D.buildCuboidQuads(
                center = Vec3(0f, -0.14f, 0f),
                sizeX = 12f,
                sizeY = 0.22f,
                sizeZ = 10f,
                rotYDeg = 0f,
                baseColor = bgColor.copy(alpha = 0.9f),
                strokeColor = outlineColor.copy(alpha = 0.35f),
                camera = camera,
                viewportWidth = vw,
                viewportHeight = vh
            )
        }

        visibleRooms.forEach { room ->
            val geo = roomGeometries[room.id] ?: return@forEach
            val floorEntity = floorsById[room.floorId]
            val floorLevel = if (activeRoomId == room.id) 0 else (floorEntity?.levelNumber ?: 0)
            val originX = if (activeRoomId == room.id) 0f else geo.floorPosX
            val originY = floorLevel * 3.1f
            val originZ = if (activeRoomId == room.id) 0f else geo.floorPosZ

            val isRoomSelected = selectedRoomId == room.id || activeRoomId == room.id
            val floorColor = if (isRoomSelected) {
                surfaceColor
            } else {
                Color(0xFFE7E2D4)
            }

            // Room Floor Slab
            quads += SpatialMath3D.buildCuboidQuads(
                center = Vec3(originX, originY - 0.06f, originZ),
                sizeX = geo.widthMeters,
                sizeY = 0.12f,
                sizeZ = geo.lengthMeters,
                rotYDeg = 0f,
                baseColor = floorColor,
                strokeColor = if (isRoomSelected) primaryColor else outlineColor.copy(alpha = 0.5f),
                camera = camera,
                viewportWidth = vw,
                viewportHeight = vh
            )

            // Interior Floor Grid (LOD governed by GraphicsQuality)
            if (activeRoomId == room.id || graphicsQuality == GraphicsQuality.HIGH) {
                drawRoomFloorGrid(
                    originX = originX,
                    originY = originY + 0.01f,
                    originZ = originZ,
                    width = geo.widthMeters,
                    length = geo.lengthMeters,
                    step = graphicsQuality.gridStepMeters,
                    camera = camera,
                    vw = vw,
                    vh = vh,
                    lineColor = outlineColor.copy(alpha = 0.25f)
                )
            }

            if (activeRoomId == null) {
                SpatialMath3D.buildBoundingHitTarget(
                    id = room.id,
                    kind = HitKind.ROOM,
                    center = Vec3(originX, originY + geo.heightMeters * 0.45f, originZ),
                    sizeX = geo.widthMeters,
                    sizeY = geo.heightMeters * 0.9f,
                    sizeZ = geo.lengthMeters,
                    camera = camera,
                    viewportWidth = vw,
                    viewportHeight = vh
                )?.let { targets.add(it) }
            }

            // Room Walls (with Cutaway & Incomplete Scan Highlighting)
            geo.walls.forEach { wall ->
                val dx = wall.endX - wall.startX
                val dz = wall.endZ - wall.startZ
                val len = hypot(dx, dz).coerceAtLeast(0.2f)
                val midX = originX + (wall.startX + wall.endX) * 0.5f
                val midZ = originZ + (wall.startZ + wall.endZ) * 0.5f
                val rotDeg = Math.toDegrees(atan2(dz.toDouble(), dx.toDouble())).toFloat()

                // Outward normal for cutaway check
                val nx = dz / len
                val nz = -dx / len
                val dotWithCamera = nx * camForward.first + nz * camForward.second
                val isFrontCutaway = cutawayEnabled && dotWithCamera < -0.15f
                val renderedHeight = if (isFrontCutaway) (wall.height * 0.22f) else wall.height
                val wallAlpha = when {
                    wall.isIncomplete -> 0.78f
                    isFrontCutaway -> 0.45f
                    else -> 0.94f
                }
                val wallColor = when {
                    wall.isIncomplete -> goldColor
                    isRoomSelected -> primaryColor.copy(alpha = 0.85f)
                    else -> secondaryColor
                }

                quads += SpatialMath3D.buildCuboidQuads(
                    center = Vec3(midX, originY + renderedHeight * 0.5f, midZ),
                    sizeX = len,
                    sizeY = renderedHeight,
                    sizeZ = if (graphicsQuality.showThickness) wall.thickness else 0.08f,
                    rotYDeg = -rotDeg,
                    baseColor = wallColor,
                    strokeColor = if (wall.isIncomplete) Color(0xFFB3531F) else outlineColor.copy(alpha = 0.6f),
                    camera = camera,
                    viewportWidth = vw,
                    viewportHeight = vh,
                    alpha = wallAlpha,
                    dashed = wall.isIncomplete
                )

                // Doors & Windows (Medium / High quality or interior view)
                if ((graphicsQuality != GraphicsQuality.LOW || activeRoomId == room.id) && !isFrontCutaway) {
                    geo.openings.filter { it.wallId == wall.id }.forEach { op ->
                        val ox = originX + wall.startX + dx * op.offsetRatio
                        val oz = originZ + wall.startZ + dz * op.offsetRatio
                        val opColor = if (op.type == OpeningType.DOOR) Color(0xFF9C7B48) else Color(0xFF81B2C9)
                        quads += SpatialMath3D.buildCuboidQuads(
                            center = Vec3(ox, originY + op.sillHeightMeters + op.heightMeters * 0.5f, oz),
                            sizeX = op.widthMeters.coerceAtMost(len * 0.85f),
                            sizeY = op.heightMeters,
                            sizeZ = wall.thickness + 0.04f,
                            rotYDeg = -rotDeg,
                            baseColor = opColor,
                            strokeColor = outlineColor,
                            camera = camera,
                            viewportWidth = vw,
                            viewportHeight = vh,
                            alpha = if (op.type == OpeningType.WINDOW) 0.72f else 0.96f
                        )
                    }
                }
            }

            // Spatial Nodes inside room (Furniture, Storage, Shelves, Drawers, Containers)
            val roomNodes = nodesByRoom[room.id].orEmpty()
            val showNodes = activeRoomId == room.id || graphicsQuality != GraphicsQuality.LOW
            if (showNodes) {
                roomNodes.forEachIndexed { idx, node ->
                    val defaultOffset = autoPlaceNodeInRoom(idx, roomNodes.size, geo)
                    val lx = node.localPosX ?: defaultOffset.x
                    val ly = node.localPosY ?: defaultOffset.y
                    val lz = node.localPosZ ?: defaultOffset.z
                    val (sx, sy, sz) = nodeDimensionsForType(node.nodeType, node)
                    val nodeWorldCenter = Vec3(originX + lx, originY + ly + sy * 0.5f, originZ + lz)
                    val nodeColor = when {
                        selectedNodeId == node.id -> goldColor
                        node.nodeType == SpatialNodeType.CONTAINER.name -> Color(0xFFB69B65)
                        node.nodeType == SpatialNodeType.STORAGE.name -> Color(0xFF5A7350)
                        node.nodeType == SpatialNodeType.SHELF.name -> Color(0xFF7D8E68)
                        node.nodeType == SpatialNodeType.DRAWER.name -> Color(0xFF8F7A53)
                        else -> secondaryColor
                    }

                    quads += SpatialMath3D.buildCuboidQuads(
                        center = nodeWorldCenter,
                        sizeX = sx,
                        sizeY = sy,
                        sizeZ = sz,
                        rotYDeg = node.rotY ?: 0f,
                        baseColor = nodeColor,
                        strokeColor = if (selectedNodeId == node.id) Color(0xFF2B210B) else outlineColor,
                        camera = camera,
                        viewportWidth = vw,
                        viewportHeight = vh
                    )

                    if (activeRoomId == room.id) {
                        SpatialMath3D.buildBoundingHitTarget(
                            id = node.id,
                            kind = HitKind.SPATIAL_NODE,
                            center = nodeWorldCenter,
                            sizeX = sx,
                            sizeY = sy,
                            sizeZ = sz,
                            camera = camera,
                            viewportWidth = vw,
                            viewportHeight = vh
                        )?.let { targets.add(it) }
                    }
                }
            }

            // Registered Items with 3D Positions (or Node-linked Positions)
            val roomItems = itemsByRoom[room.id].orEmpty()
            val nodeIndexMap = roomNodes.mapIndexed { idx, n -> n.id to idx }.toMap()
            roomItems.forEachIndexed { itemIdx, resolved ->
                val item = resolved.item
                val hasExplicitPos = item.localPosX != null && item.localPosZ != null
                val linkedNodeIdx = item.spatialNodeId?.let { nodeIndexMap[it] }
                val linkedNode = item.spatialNodeId?.let { id -> roomNodes.find { it.id == id } }

                val pinPos = when {
                    hasExplicitPos -> Vec3(
                        originX + item.localPosX!!,
                        originY + (item.localPosY ?: 0.35f),
                        originZ + item.localPosZ!!
                    )
                    linkedNode != null && linkedNodeIdx != null -> {
                        val base = autoPlaceNodeInRoom(linkedNodeIdx, roomNodes.size, geo)
                        Vec3(
                            originX + (linkedNode.localPosX ?: base.x),
                            originY + (linkedNode.localPosY ?: base.y) + 0.55f,
                            originZ + (linkedNode.localPosZ ?: base.z)
                        )
                    }
                    activeRoomId == room.id -> {
                        // Unpinned item in active room sits along entry margin cleanly
                        val angle = itemIdx * 0.9f
                        Vec3(
                            originX + cos(angle) * (geo.widthMeters * 0.25f),
                            originY + 0.25f,
                            originZ + sin(angle) * (geo.lengthMeters * 0.25f)
                        )
                    }
                    else -> null
                }

                if (pinPos != null) {
                    val isHighlighted = highlightedItemId == item.id
                    val pinSize = if (isHighlighted) 0.30f else 0.20f
                    val pinColor = when {
                        isHighlighted -> Color(0xFFD99A26)
                        hasExplicitPos -> primaryColor
                        else -> goldColor.copy(alpha = 0.8f)
                    }
                    quads += SpatialMath3D.buildCuboidQuads(
                        center = pinPos,
                        sizeX = pinSize,
                        sizeY = pinSize * 1.35f,
                        sizeZ = pinSize,
                        rotYDeg = 45f,
                        baseColor = pinColor,
                        strokeColor = Color.White,
                        camera = camera,
                        viewportWidth = vw,
                        viewportHeight = vh
                    )

                    if (activeRoomId == room.id) {
                        SpatialMath3D.buildBoundingHitTarget(
                            id = item.id,
                            kind = HitKind.ITEM_PIN,
                            center = pinPos,
                            sizeX = pinSize * 1.8f,
                            sizeY = pinSize * 2.0f,
                            sizeZ = pinSize * 1.8f,
                            camera = camera,
                            viewportWidth = vw,
                            viewportHeight = vh
                        )?.let { targets.add(it) }
                    }
                }
            }
        }

        // Painter's Algorithm Back-to-Front Sort
        quads.sortByDescending { it.avgDepth }
        quads.forEach { quad ->
            drawQuad3D(quad)
        }

        // Highlight ring for searched item
        if (highlightedItemId != null) {
            targets.find { it.id == highlightedItemId && it.kind == HitKind.ITEM_PIN }?.let { target ->
                drawCircle(
                    color = Color(0xFFD99A26).copy(alpha = 0.35f),
                    radius = 36f,
                    center = target.centerScreen
                )
                drawCircle(
                    color = Color(0xFFD99A26),
                    radius = 36f,
                    center = target.centerScreen,
                    style = Stroke(width = 3f)
                )
            }
        }

        latestTargets = targets
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000f
        val rt = Runtime.getRuntime()
        val usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)
        val maxMb = rt.maxMemory() / (1024L * 1024L)
        onStatsUpdated(
            SpatialPerformanceStats(
                usedRamMb = usedMb,
                maxRamMb = maxMb,
                activeRoomsLoaded = visibleRooms.size,
                renderedQuads = quads.size,
                lastFrameMs = elapsedMs
            )
        )
    }
}

private fun DrawScope.drawQuad3D(quad: RenderQuad3D) {
    val path = Path().apply {
        moveTo(quad.p0.x, quad.p0.y)
        lineTo(quad.p1.x, quad.p1.y)
        lineTo(quad.p2.x, quad.p2.y)
        lineTo(quad.p3.x, quad.p3.y)
        close()
    }
    drawPath(path = path, color = quad.fillColor)
    if (quad.strokeColor != null) {
        drawPath(
            path = path,
            color = quad.strokeColor,
            style = Stroke(
                width = quad.strokeWidth,
                pathEffect = if (quad.dashed) PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) else null
            )
        )
    }
}

private fun DrawScope.drawRoomFloorGrid(
    originX: Float,
    originY: Float,
    originZ: Float,
    width: Float,
    length: Float,
    step: Float,
    camera: SpatialCamera3D,
    vw: Float,
    vh: Float,
    lineColor: Color
) {
    val hw = width * 0.5f
    val hl = length * 0.5f
    var x = -hw + step
    while (x < hw) {
        val p1 = SpatialMath3D.project(Vec3(originX + x, originY, originZ - hl), camera, vw, vh)
        val p2 = SpatialMath3D.project(Vec3(originX + x, originY, originZ + hl), camera, vw, vh)
        if (p1 != null && p2 != null) {
            drawLine(lineColor, Offset(p1.x, p1.y), Offset(p2.x, p2.y), strokeWidth = 1f)
        }
        x += step
    }
    var z = -hl + step
    while (z < hl) {
        val p1 = SpatialMath3D.project(Vec3(originX - hw, originY, originZ + z), camera, vw, vh)
        val p2 = SpatialMath3D.project(Vec3(originX + hw, originY, originZ + z), camera, vw, vh)
        if (p1 != null && p2 != null) {
            drawLine(lineColor, Offset(p1.x, p1.y), Offset(p2.x, p2.y), strokeWidth = 1f)
        }
        z += step
    }
}

private fun autoPlaceNodeInRoom(
    index: Int,
    total: Int,
    geo: RoomGeometryModel
): Vec3 {
    val cols = 3
    val col = index % cols
    val row = index / cols
    val spanX = (geo.widthMeters - 0.9f).coerceAtLeast(1.0f)
    val spanZ = (geo.lengthMeters - 0.9f).coerceAtLeast(1.0f)
    val x = -spanX * 0.45f + (col.toFloat() / cols.coerceAtLeast(1)) * spanX
    val rowsCount = ((total - 1) / cols + 1).coerceAtLeast(1)
    val z = -spanZ * 0.4f + (row.toFloat() / rowsCount) * spanZ * 0.7f
    return Vec3(x, 0f, z)
}

private fun nodeDimensionsForType(type: String, node: SpatialNodeEntity): Triple<Float, Float, Float> {
    val base = when (runCatching { SpatialNodeType.valueOf(type) }.getOrNull()) {
        SpatialNodeType.STORAGE -> Triple(1.05f, 1.85f, 0.52f)
        SpatialNodeType.FURNITURE -> Triple(1.25f, 0.78f, 0.70f)
        SpatialNodeType.SHELF -> Triple(1.00f, 1.35f, 0.38f)
        SpatialNodeType.DRAWER -> Triple(0.75f, 0.65f, 0.48f)
        SpatialNodeType.CONTAINER -> Triple(0.46f, 0.34f, 0.38f)
        SpatialNodeType.ZONE, null -> Triple(1.20f, 0.12f, 1.00f)
    }
    return Triple(
        node.scaleX?.let { base.first * it } ?: base.first,
        node.scaleY?.let { base.second * it } ?: base.second,
        node.scaleZ?.let { base.third * it } ?: base.third
    )
}
