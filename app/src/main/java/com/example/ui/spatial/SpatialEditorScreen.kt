package com.example.ui.spatial

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoorFront
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Window
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.SpatialNodeType
import com.example.spatial.model.OpeningType
import com.example.spatial.model.RoomGeometryModel
import com.example.spatial.model.SpatialModelCodec
import com.example.spatial.model.SpatialOpening
import com.example.spatial.model.SpatialWall
import com.example.ui.components.AtharIcons
import com.example.ui.components.SectionHeader
import com.example.ui.viewmodel.AtharUiState
import java.util.UUID
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class EditorTool(val label: String) {
    MOVE_NODE("تحريك وحدة"),
    DRAW_WALL("رسم جدار"),
    INSPECT("تحديد جدار")
}

@Composable
fun SpatialEditorScreen(
    roomId: String,
    uiState: AtharUiState,
    onBack: () -> Unit,
    onSaveRoomModel: (roomId: String, geometry: RoomGeometryModel) -> Unit,
    onAddSpatialNode: (
        roomId: String,
        nodeType: SpatialNodeType,
        name: String
    ) -> Unit,
    onUpdateNodeTransform: (
        nodeId: String,
        x: Float,
        y: Float,
        z: Float,
        rotY: Float
    ) -> Unit,
    onDeleteNode: (nodeId: String) -> Unit,
    onAddNewRoomClick: (propertyId: String, buildingId: String, floorId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val room = uiState.rooms.find { it.id == roomId }
    val initialGeo = uiState.roomGeometries[roomId]
    if (room == null || initialGeo == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("تعذّر فتح الغرفة في المحرر")
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = onBack) { Text("رجوع") }
        }
        return
    }

    var workingGeo by remember(roomId, initialGeo.version) { mutableStateOf(initialGeo) }
    var activeTool by remember { mutableStateOf(EditorTool.MOVE_NODE) }
    var wallStartDraft by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var selectedWallId by remember { mutableStateOf<String?>(null) }
    var selectedNodeId by remember { mutableStateOf<String?>(null) }
    var showAddNodeDialog by remember { mutableStateOf(false) }
    var showAddOpeningDialog by remember { mutableStateOf(false) }

    val roomNodes = remember(uiState.spatialNodes, roomId) {
        uiState.spatialNodes.filter { it.roomId == roomId }
    }
    LaunchedEffect(roomNodes) {
        if (selectedNodeId == null || roomNodes.none { it.id == selectedNodeId }) {
            selectedNodeId = roomNodes.firstOrNull()?.id
        }
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val goldColor = MaterialTheme.colorScheme.tertiary
    val outlineColor = MaterialTheme.colorScheme.outline

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                    Column {
                        Text("المحرر المكاني • ${room.name}", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "الإصدار ${workingGeo.version} • المصدر: ${workingGeo.sourceType}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Button(
                    onClick = {
                        onSaveRoomModel(roomId, workingGeo)
                        onBack()
                    },
                    modifier = Modifier.testTag("save_spatial_model_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("حفظ")
                }
            }
        }

        // Hybrid Scan-to-Manual Merge Alert (when scan left incomplete walls)
        if (workingGeo.incompleteParts.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "دمج المسح مع التعديل (${workingGeo.incompleteParts.size} أجزاء غير مكتملة)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Text(
                            "الأجزاء الظاهرة باللون الذهبي المتقطع تحتاج إكمالًا أو تأكيدًا يدويًا، بينما تبقى الجدران المكتملة محفوظة كما هي.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        FilledTonalButton(
                            onClick = {
                                val fixedWalls = workingGeo.walls.map { w ->
                                    if (w.isIncomplete) w.copy(isIncomplete = false, confidence = 0.95f) else w
                                }
                                workingGeo = workingGeo.copy(
                                    walls = fixedWalls,
                                    incompleteParts = emptyList(),
                                    sourceType = "HYBRID"
                                )
                            },
                            modifier = Modifier.testTag("complete_incomplete_walls_button")
                        ) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("اعتماد وإكمال الأجزاء الناقصة")
                        }
                    }
                }
            }
        }

        // Editor Mode Selector
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EditorTool.entries.forEach { tool ->
                    FilterChip(
                        selected = activeTool == tool,
                        onClick = {
                            activeTool = tool
                            wallStartDraft = null
                        },
                        label = { Text(tool.label) }
                    )
                }
                FilterChip(
                    selected = false,
                    onClick = { onAddNewRoomClick(room.propertyId, room.buildingId, room.floorId) },
                    label = { Text("+ غرفة جديدة") }
                )
            }
        }

        // Interactive Architectural 2D Blueprint Canvas
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(270.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(activeTool, workingGeo, selectedNodeId, wallStartDraft) {
                                detectTapGestures { tap ->
                                    val pad = 36f
                                    val scale = minOf(
                                        (size.width - pad * 2f) / workingGeo.widthMeters.coerceAtLeast(2f),
                                        (size.height - pad * 2f) / workingGeo.lengthMeters.coerceAtLeast(2f)
                                    ) * 0.85f
                                    val cx = size.width * 0.5f
                                    val cy = size.height * 0.5f
                                    val worldX = ((tap.x - cx) / scale)
                                    val worldZ = ((tap.y - cy) / scale)

                                    when (activeTool) {
                                        EditorTool.MOVE_NODE -> {
                                            val node = roomNodes.find { it.id == selectedNodeId }
                                            if (node != null) {
                                                val hw = workingGeo.widthMeters * 0.45f
                                                val hl = workingGeo.lengthMeters * 0.45f
                                                onUpdateNodeTransform(
                                                    node.id,
                                                    worldX.coerceIn(-hw, hw),
                                                    node.localPosY ?: 0f,
                                                    worldZ.coerceIn(-hl, hl),
                                                    node.rotY ?: 0f
                                                )
                                            }
                                        }
                                        EditorTool.DRAW_WALL -> {
                                            val snappedX = (worldX * 4f).roundToInt() / 4f
                                            val snappedZ = (worldZ * 4f).roundToInt() / 4f
                                            val start = wallStartDraft
                                            if (start == null) {
                                                wallStartDraft = snappedX to snappedZ
                                            } else {
                                                if (hypot(snappedX - start.first, snappedZ - start.second) >= 0.35f) {
                                                    val newWall = SpatialWall(
                                                        id = "w_custom_${UUID.randomUUID().toString().take(6)}",
                                                        startX = start.first,
                                                        startZ = start.second,
                                                        endX = snappedX,
                                                        endZ = snappedZ,
                                                        height = workingGeo.heightMeters
                                                    )
                                                    workingGeo = workingGeo.copy(
                                                        walls = workingGeo.walls + newWall,
                                                        sourceType = if (workingGeo.sourceType == "SCAN") "HYBRID" else workingGeo.sourceType
                                                    )
                                                }
                                                wallStartDraft = null
                                            }
                                        }
                                        EditorTool.INSPECT -> {
                                            val hitWall = workingGeo.walls.minByOrNull { w ->
                                                val mx = (w.startX + w.endX) * 0.5f
                                                val mz = (w.startZ + w.endZ) * 0.5f
                                                hypot(worldX - mx, worldZ - mz)
                                            }
                                            selectedWallId = hitWall?.id
                                        }
                                    }
                                }
                            }
                    ) {
                        val pad = 36f
                        val scale = minOf(
                            (size.width - pad * 2f) / workingGeo.widthMeters.coerceAtLeast(2f),
                            (size.height - pad * 2f) / workingGeo.lengthMeters.coerceAtLeast(2f)
                        ) * 0.85f
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f

                        fun toPx(wx: Float, wz: Float) = Offset(cx + wx * scale, cy + wz * scale)

                        // Floor rectangle
                        val tl = toPx(-workingGeo.widthMeters * 0.5f, -workingGeo.lengthMeters * 0.5f)
                        val br = toPx(workingGeo.widthMeters * 0.5f, workingGeo.lengthMeters * 0.5f)
                        drawRect(
                            color = primaryColor.copy(alpha = 0.06f),
                            topLeft = tl,
                            size = androidx.compose.ui.geometry.Size(br.x - tl.x, br.y - tl.y)
                        )

                        // Walls
                        workingGeo.walls.forEach { w ->
                            val p1 = toPx(w.startX, w.startZ)
                            val p2 = toPx(w.endX, w.endZ)
                            val color = when {
                                selectedWallId == w.id -> Color(0xFFB3531F)
                                w.isIncomplete -> goldColor
                                else -> primaryColor
                            }
                            drawLine(
                                color = color,
                                start = p1,
                                end = p2,
                                strokeWidth = if (selectedWallId == w.id) 10f else 7f,
                                pathEffect = if (w.isIncomplete) PathEffect.dashPathEffect(floatArrayOf(14f, 10f)) else null
                            )
                        }

                        // Openings
                        workingGeo.openings.forEach { op ->
                            val wall = workingGeo.walls.find { it.id == op.wallId } ?: return@forEach
                            val ox = wall.startX + (wall.endX - wall.startX) * op.offsetRatio
                            val oz = wall.startZ + (wall.endZ - wall.startZ) * op.offsetRatio
                            drawCircle(
                                color = if (op.type == OpeningType.DOOR) Color(0xFF9C7B48) else Color(0xFF5FA5C7),
                                radius = 11f,
                                center = toPx(ox, oz)
                            )
                        }

                        // Draft wall start marker
                        wallStartDraft?.let { (sx, sz) ->
                            drawCircle(color = goldColor, radius = 10f, center = toPx(sx, sz))
                        }

                        // Room Nodes
                        roomNodes.forEachIndexed { idx, node ->
                            val nx = node.localPosX ?: (-0.8f + (idx % 3) * 0.8f)
                            val nz = node.localPosZ ?: (-0.6f + (idx / 3) * 0.7f)
                            val center = toPx(nx, nz)
                            val isSel = selectedNodeId == node.id
                            drawCircle(
                                color = if (isSel) goldColor else primaryColor.copy(alpha = 0.75f),
                                radius = if (isSel) 18f else 13f,
                                center = center
                            )
                            drawCircle(
                                color = outlineColor,
                                radius = if (isSel) 18f else 13f,
                                center = center,
                                style = Stroke(width = 2f)
                            )
                        }
                    }

                    Text(
                        text = when (activeTool) {
                            EditorTool.MOVE_NODE -> "اضغط على المخطط لتحريك الوحدة المحددة"
                            EditorTool.DRAW_WALL -> if (wallStartDraft == null) "اضغط لنقطة بداية الجدار" else "اضغط لنقطة نهاية الجدار"
                            EditorTool.INSPECT -> "اضغط على جدار لتحديده أو إكماله"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(8.dp)
                    )
                }
            }
        }

        // Room Dimensions & Floor Position Controls
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("أبعاد الغرفة وموضعها في الطابق", style = MaterialTheme.typography.titleMedium)
                    DimensionStepperRow(
                        label = "العرض (متر)",
                        value = workingGeo.widthMeters,
                        onDelta = { delta ->
                            workingGeo = SpatialModelCodec.rebuildRectangularWallsPreservingOpenings(
                                workingGeo,
                                workingGeo.widthMeters + delta,
                                workingGeo.lengthMeters,
                                workingGeo.heightMeters
                            )
                        }
                    )
                    DimensionStepperRow(
                        label = "الطول (متر)",
                        value = workingGeo.lengthMeters,
                        onDelta = { delta ->
                            workingGeo = SpatialModelCodec.rebuildRectangularWallsPreservingOpenings(
                                workingGeo,
                                workingGeo.widthMeters,
                                workingGeo.lengthMeters + delta,
                                workingGeo.heightMeters
                            )
                        }
                    )
                    DimensionStepperRow(
                        label = "الارتفاع (متر)",
                        value = workingGeo.heightMeters,
                        onDelta = { delta ->
                            workingGeo = SpatialModelCodec.rebuildRectangularWallsPreservingOpenings(
                                workingGeo,
                                workingGeo.widthMeters,
                                workingGeo.lengthMeters,
                                workingGeo.heightMeters + delta
                            )
                        }
                    )
                    DimensionStepperRow(
                        label = "إزاحة الغرفة X",
                        value = workingGeo.floorPosX,
                        onDelta = { delta -> workingGeo = workingGeo.copy(floorPosX = workingGeo.floorPosX + delta) }
                    )
                    DimensionStepperRow(
                        label = "إزاحة الغرفة Z",
                        value = workingGeo.floorPosZ,
                        onDelta = { delta -> workingGeo = workingGeo.copy(floorPosZ = workingGeo.floorPosZ + delta) }
                    )
                }
            }
        }

        // Walls & Openings Management
        item {
            SectionHeader(
                title = "الجدران والفتحات (${workingGeo.walls.size} جدار • ${workingGeo.openings.size} باب/نافذة)",
                actionLabel = "+ باب / نافذة",
                onActionClick = { showAddOpeningDialog = true }
            )
        }

        val wall = selectedWallId?.let { id -> workingGeo.walls.find { it.id == id } }
        if (wall != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("الجدار المحدد: ${wall.id}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (wall.isIncomplete) "الحالة: غير مكتمل من المسح" else "الحالة: مكتمل",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (wall.isIncomplete) {
                            TextButton(onClick = {
                                val updated = workingGeo.walls.map {
                                    if (it.id == wall.id) it.copy(isIncomplete = false, confidence = 0.95f) else it
                                }
                                workingGeo = workingGeo.copy(
                                    walls = updated,
                                    incompleteParts = updated.filter { it.isIncomplete }.map { it.id }
                                )
                            }) {
                                Text("إكمال")
                            }
                        }
                        if (workingGeo.walls.size > 3) {
                            IconButton(onClick = {
                                val updatedWalls = workingGeo.walls.filterNot { it.id == wall.id }
                                val updatedOpenings = workingGeo.openings.filterNot { it.wallId == wall.id }
                                workingGeo = workingGeo.copy(
                                    walls = updatedWalls,
                                    openings = updatedOpenings,
                                    incompleteParts = updatedWalls.filter { it.isIncomplete }.map { it.id }
                                )
                                selectedWallId = null
                            }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف الجدار", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        if (workingGeo.openings.isNotEmpty()) {
            items(workingGeo.openings, key = { it.id }) { op ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (op.type == OpeningType.DOOR) Icons.Outlined.DoorFront else Icons.Outlined.Window,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "${op.type.arabicLabel} (${"%.1f".format(op.widthMeters)}m)",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            workingGeo = workingGeo.copy(openings = workingGeo.openings.filterNot { it.id == op.id })
                        }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف الفتحة", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // Storage Units & Furniture in Room
        item {
            SectionHeader(
                title = "الخزائن والأرفف والأدراج والصناديق (${roomNodes.size})",
                actionLabel = "+ إضافة عنصر",
                onActionClick = { showAddNodeDialog = true }
            )
        }

        items(roomNodes, key = { it.id }) { node ->
            val isSel = selectedNodeId == node.id
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { selectedNodeId = node.id },
                shape = RoundedCornerShape(16.dp),
                color = if (isSel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .border(
                            1.dp,
                            if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            RoundedCornerShape(16.dp)
                        )
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = AtharIcons.nodeTypeIcon(node.nodeType),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(node.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${AtharIcons.nodeTypeLabel(node.nodeType)} • زاوية ${(node.rotY ?: 0f).roundToInt()}°",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = {
                        val nextRot = ((node.rotY ?: 0f) + 45f) % 360f
                        onUpdateNodeTransform(
                            node.id,
                            node.localPosX ?: 0f,
                            node.localPosY ?: 0f,
                            node.localPosZ ?: 0f,
                            nextRot
                        )
                    }) {
                        Icon(Icons.Outlined.RotateRight, contentDescription = "تغيير الاتجاه")
                    }
                    IconButton(onClick = { onDeleteNode(node.id) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف العنصر", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    if (showAddNodeDialog) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(SpatialNodeType.STORAGE) }
        AlertDialog(
            onDismissRequest = { showAddNodeDialog = false },
            title = { Text("إضافة عنصر للمحرر المكاني") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("الاسم (خزانة، رف، درج، صندوق...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SpatialNodeType.entries.forEach { t ->
                            FilterChip(
                                selected = type == t,
                                onClick = { type = t },
                                label = { Text(t.arabicLabel) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddSpatialNode(roomId, type, name)
                        showAddNodeDialog = false
                    },
                    enabled = name.isNotBlank()
                ) { Text("إضافة") }
            },
            dismissButton = {
                TextButton(onClick = { showAddNodeDialog = false }) { Text("إلغاء") }
            }
        )
    }

    if (showAddOpeningDialog && workingGeo.walls.isNotEmpty()) {
        var openingType by remember { mutableStateOf(OpeningType.DOOR) }
        var targetWallId by remember { mutableStateOf(workingGeo.walls.first().id) }
        var widthM by remember { mutableFloatStateOf(0.95f) }
        AlertDialog(
            onDismissRequest = { showAddOpeningDialog = false },
            title = { Text("إضافة باب أو نافذة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OpeningType.entries.forEach { t ->
                            FilterChip(
                                selected = openingType == t,
                                onClick = {
                                    openingType = t
                                    widthM = if (t == OpeningType.DOOR) 0.95f else 1.3f
                                },
                                label = { Text(t.arabicLabel) }
                            )
                        }
                    }
                    Text("اختر الجدار", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        workingGeo.walls.forEachIndexed { idx, w ->
                            FilterChip(
                                selected = targetWallId == w.id,
                                onClick = { targetWallId = w.id },
                                label = { Text("جدار ${idx + 1}") }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val newOp = SpatialOpening(
                        id = "op_${UUID.randomUUID().toString().take(6)}",
                        wallId = targetWallId,
                        type = openingType,
                        offsetRatio = 0.5f,
                        widthMeters = widthM,
                        heightMeters = if (openingType == OpeningType.DOOR) 2.05f else 1.1f,
                        sillHeightMeters = if (openingType == OpeningType.DOOR) 0f else 0.95f
                    )
                    workingGeo = workingGeo.copy(openings = workingGeo.openings + newOp)
                    showAddOpeningDialog = false
                }) { Text("إضافة") }
            },
            dismissButton = {
                TextButton(onClick = { showAddOpeningDialog = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun DimensionStepperRow(
    label: String,
    value: Float,
    onDelta: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onDelta(-0.4f) }) {
                Icon(Icons.Outlined.Remove, contentDescription = "إنقاص $label")
            }
            Text(
                text = "%.1f".format(value),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.width(44.dp)
            )
            IconButton(onClick = { onDelta(0.4f) }) {
                Icon(Icons.Outlined.Add, contentDescription = "زيادة $label")
            }
        }
    }
}
