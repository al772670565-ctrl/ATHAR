package com.example.ui.spatial

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EditLocationAlt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.PanTool
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.spatial.engine.SpatialCamera3D
import com.example.spatial.model.GraphicsQuality
import com.example.spatial.model.SpatialPerformanceStats
import com.example.spatial.model.Vec3
import com.example.ui.components.AtharIcons
import com.example.ui.components.LocalPhotoThumbnail
import com.example.ui.components.LogicalPathChip
import com.example.ui.viewmodel.AtharUiState

@Composable
fun Dollhouse3DScreen(
    uiState: AtharUiState,
    initialRoomId: String? = null,
    highlightedItemId: String? = null,
    onClearHighlight: () -> Unit,
    onOpenManualEditor: (roomId: String) -> Unit,
    onOpenCameraScan: (roomId: String) -> Unit,
    onOpenContainerDetail: (nodeId: String) -> Unit,
    onOpenItemDetail: (itemId: String) -> Unit,
    onPinItemIn3D: (itemId: String, roomId: String, x: Float, y: Float, z: Float) -> Unit,
    onSetGraphicsQuality: (GraphicsQuality) -> Unit,
    onCreatePropertyClick: () -> Unit,
    onCreateRoomClick: (propertyId: String, buildingId: String, floorId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedPropertyId by remember { mutableStateOf(uiState.properties.firstOrNull()?.id) }
    var selectedFloorFilterId by remember { mutableStateOf<String?>(null) }
    var activeRoomId by remember { mutableStateOf(initialRoomId) }
    var selectedRoomId by remember { mutableStateOf(initialRoomId) }
    var selectedNodeId by remember { mutableStateOf<String?>(null) }
    var selectedItemId by remember { mutableStateOf(highlightedItemId) }

    var cutawayEnabled by remember { mutableStateOf(true) }
    var panMode by remember { mutableStateOf(false) }
    var showPerfHud by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }

    var isPinningMode by remember { mutableStateOf(false) }
    var itemToPinId by remember { mutableStateOf<String?>(null) }
    var pinElevationMeters by remember { mutableFloatStateOf(0.35f) }
    var showPickItemToPinDialog by remember { mutableStateOf(false) }

    var perfStats by remember { mutableStateOf(SpatialPerformanceStats()) }
    var camera by remember { mutableStateOf(SpatialCamera3D()) }

    // Synchronize Spatial Search target (Property -> Floor -> Room -> Interior -> Highlighted Item)
    LaunchedEffect(highlightedItemId, initialRoomId, uiState.items, uiState.rooms) {
        if (highlightedItemId != null) {
            val targetItem = uiState.items.find { it.item.id == highlightedItemId }
            val targetRoom = targetItem?.room
            if (targetRoom != null) {
                selectedPropertyId = targetRoom.propertyId
                selectedFloorFilterId = targetRoom.floorId
                selectedRoomId = targetRoom.id
                activeRoomId = targetRoom.id
                selectedItemId = highlightedItemId
                val ix = targetItem.item.localPosX ?: 0f
                val iz = targetItem.item.localPosZ ?: 0f
                camera = SpatialCamera3D(
                    target = Vec3(ix, 0.8f, iz),
                    yawDeg = 42f,
                    pitchDeg = 34f,
                    distance = 6.2f
                )
            }
        } else if (initialRoomId != null) {
            val room = uiState.rooms.find { it.id == initialRoomId }
            if (room != null) {
                selectedPropertyId = room.propertyId
                selectedFloorFilterId = room.floorId
                selectedRoomId = room.id
                activeRoomId = room.id
                camera = SpatialCamera3D(target = Vec3(0f, 0.9f, 0f), yawDeg = 38f, pitchDeg = 34f, distance = 6.8f)
            }
        }
    }

    LaunchedEffect(uiState.properties) {
        if (selectedPropertyId == null || uiState.properties.none { it.id == selectedPropertyId }) {
            selectedPropertyId = uiState.properties.firstOrNull()?.id
        }
    }

    BackHandler(enabled = activeRoomId != null || isPinningMode) {
        if (isPinningMode) {
            isPinningMode = false
            itemToPinId = null
        } else if (activeRoomId != null) {
            activeRoomId = null
            selectedNodeId = null
            selectedItemId = null
            onClearHighlight()
            camera = SpatialCamera3D(target = Vec3(0f, 1.0f, 0f), yawDeg = 38f, pitchDeg = 32f, distance = 11.5f)
        }
    }

    val propertyRooms = remember(uiState.rooms, selectedPropertyId, selectedFloorFilterId) {
        uiState.rooms.filter { room ->
            (selectedPropertyId == null || room.propertyId == selectedPropertyId) &&
                (selectedFloorFilterId == null || room.floorId == selectedFloorFilterId)
        }
    }
    val propertyBuildings = remember(uiState.buildings, selectedPropertyId) {
        uiState.buildings.filter { it.propertyId == selectedPropertyId }
    }
    val propertyFloors = remember(uiState.floors, propertyBuildings) {
        val bIds = propertyBuildings.map { it.id }.toSet()
        uiState.floors.filter { it.buildingId in bIds }
    }
    val floorsById = remember(uiState.floors) { uiState.floors.associateBy { it.id } }
    val nodesByRoom = remember(uiState.spatialNodes) { uiState.spatialNodes.groupBy { it.roomId } }
    val itemsByRoom = remember(uiState.items) { uiState.items.groupBy { it.room?.id ?: "" } }

    Box(modifier = modifier.fillMaxSize()) {
        if (uiState.properties.isEmpty() || uiState.rooms.isEmpty()) {
            // Helpful empty guidance for unsupported/fresh devices without fake prebuilt rooms
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Outlined.ViewInAr,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (uiState.properties.isEmpty()) "أنشئ منزلك الأول لعرض المجسم ثلاثي الأبعاد"
                    else "أضف غرفة واحدة على الأقل لبناء مجسم المنزل",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "يمكنك إنشاء الغرف يدويًا أو مسحها بالكاميرا في أي وقت دون الحاجة لعتاد خاص.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                if (uiState.properties.isEmpty()) {
                    Button(onClick = onCreatePropertyClick) {
                        Text("إضافة منزل / مكان")
                    }
                } else {
                    val prop = uiState.properties.first()
                    val b = uiState.buildings.firstOrNull { it.propertyId == prop.id }
                    val f = b?.let { building -> uiState.floors.firstOrNull { it.buildingId == building.id } }
                    if (b != null && f != null) {
                        Button(onClick = { onCreateRoomClick(prop.id, b.id, f.id) }) {
                            Text("إضافة أول غرفة")
                        }
                    }
                }
            }
            return
        }

        // 3D Viewport Canvas
        SpatialCanvas3D(
            camera = camera,
            onCameraChange = { camera = it },
            rooms = propertyRooms,
            floorsById = floorsById,
            roomGeometries = uiState.roomGeometries,
            nodesByRoom = nodesByRoom,
            itemsByRoom = itemsByRoom,
            activeRoomId = activeRoomId,
            selectedRoomId = selectedRoomId,
            selectedNodeId = selectedNodeId,
            highlightedItemId = selectedItemId ?: highlightedItemId,
            cutawayEnabled = cutawayEnabled,
            panMode = panMode,
            isPinningMode = isPinningMode,
            pinElevationMeters = pinElevationMeters,
            graphicsQuality = uiState.settings.graphicsQuality,
            onHitRoom = { roomId ->
                selectedRoomId = roomId
                selectedNodeId = null
                selectedItemId = null
            },
            onHitNode = { nodeId ->
                selectedNodeId = nodeId
                selectedItemId = null
            },
            onHitItem = { itemId ->
                selectedItemId = itemId
                selectedNodeId = null
            },
            onPinLocationTapped = { vec ->
                val targetRoom = activeRoomId ?: return@SpatialCanvas3D
                val targetItem = itemToPinId ?: return@SpatialCanvas3D
                onPinItemIn3D(targetItem, targetRoom, vec.x, vec.y, vec.z)
                selectedItemId = targetItem
                isPinningMode = false
                itemToPinId = null
            },
            onStatsUpdated = { perfStats = it },
            modifier = Modifier
                .fillMaxSize()
                .testTag("spatial_canvas_3d")
        )

        // Top HUD Controls
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (activeRoomId != null) {
                        val activeRoom = uiState.rooms.find { it.id == activeRoomId }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            IconButton(
                                onClick = {
                                    activeRoomId = null
                                    selectedNodeId = null
                                    selectedItemId = null
                                    isPinningMode = false
                                    onClearHighlight()
                                    camera = SpatialCamera3D(target = Vec3(0f, 1.0f, 0f), yawDeg = 38f, pitchDeg = 32f, distance = 11.5f)
                                },
                                modifier = Modifier.testTag("back_to_dollhouse")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "العودة للمنزل")
                            }
                            Column {
                                Text(
                                    text = activeRoom?.name ?: "الغرفة",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "المشهد الداخلي • Cutaway",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            uiState.properties.forEach { prop ->
                                FilterChip(
                                    selected = selectedPropertyId == prop.id,
                                    onClick = {
                                        selectedPropertyId = prop.id
                                        selectedFloorFilterId = null
                                        selectedRoomId = null
                                    },
                                    label = { Text(prop.name) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = AtharIcons.propertyTypeIcon(prop.type),
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { cutawayEnabled = !cutawayEnabled },
                            modifier = Modifier.testTag("toggle_cutaway")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Layers,
                                contentDescription = "تبديل Cutaway",
                                tint = if (cutawayEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { showQualityDialog = true }) {
                            Icon(Icons.Outlined.Tune, contentDescription = "جودة الرسوم")
                        }
                        IconButton(onClick = { showPerfHud = !showPerfHud }) {
                            Icon(
                                Icons.Outlined.Memory,
                                contentDescription = "مراقبة الأداء",
                                tint = if (showPerfHud) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Floor selector strip in Dollhouse mode
            if (activeRoomId == null && propertyFloors.size > 1) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedFloorFilterId == null,
                        onClick = { selectedFloorFilterId = null },
                        label = { Text("كل الطوابق (${propertyFloors.size})") }
                    )
                    propertyFloors.forEach { floor ->
                        FilterChip(
                            selected = selectedFloorFilterId == floor.id,
                            onClick = { selectedFloorFilterId = floor.id },
                            label = { Text(floor.name) }
                        )
                    }
                }
            }

            // Optional Performance HUD (RAM + Quads + Frame ms)
            AnimatedVisibility(visible = showPerfHud) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.92f)
                ) {
                    Text(
                        text = "RAM: ${perfStats.usedRamMb}/${perfStats.maxRamMb} MB • غرف نشطة: ${perfStats.activeRoomsLoaded} • أسطح: ${perfStats.renderedQuads} • رسم: ${"%.1f".format(perfStats.lastFrameMs)} ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // Pinning Banner when active
            AnimatedVisibility(visible = isPinningMode) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "اضغط على الموضع المطلوب داخل الغرفة لتثبيت الغرض",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            IconButton(onClick = {
                                isPinningMode = false
                                itemToPinId = null
                            }) {
                                Icon(Icons.Outlined.Close, contentDescription = "إلغاء التثبيت")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0.15f to "أرضي", 0.85f to "طاولة / درج", 1.55f to "رف علوي").forEach { (elev, label) ->
                                FilterChip(
                                    selected = pinElevationMeters == elev,
                                    onClick = { pinElevationMeters = elev },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Camera Orbit / Pan / Zoom Quick Controls (Side column)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalIconButton(onClick = {
                camera = camera.copy(distance = camera.distance * 0.82f).clamped()
            }) {
                Icon(Icons.Outlined.Add, contentDescription = "تقريب")
            }
            FilledTonalIconButton(onClick = {
                camera = camera.copy(distance = camera.distance * 1.22f).clamped()
            }) {
                Icon(Icons.Outlined.Remove, contentDescription = "إبعاد")
            }
            FilledTonalIconButton(onClick = {
                camera = camera.copy(yawDeg = (camera.yawDeg + 45f) % 360f).clamped()
            }) {
                Icon(Icons.Outlined.RotateRight, contentDescription = "تدوير 45 درجة")
            }
            FilledTonalIconButton(
                onClick = { panMode = !panMode },
                modifier = Modifier.testTag("toggle_pan_mode")
            ) {
                Icon(
                    imageVector = if (panMode) Icons.Outlined.PanTool else Icons.Outlined.OpenWith,
                    contentDescription = if (panMode) "وضع التدوير" else "وضع التحريك",
                    tint = if (panMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            }
            FilledTonalIconButton(onClick = {
                camera = if (activeRoomId != null) {
                    SpatialCamera3D(target = Vec3(0f, 0.9f, 0f), yawDeg = 38f, pitchDeg = 34f, distance = 6.8f)
                } else {
                    SpatialCamera3D(target = Vec3(0f, 1.0f, 0f), yawDeg = 38f, pitchDeg = 32f, distance = 11.5f)
                }
            }) {
                Icon(Icons.Outlined.CenterFocusStrong, contentDescription = "إعادة ضبط الكاميرا")
            }
        }

        // Bottom Contextual Card (Selected Room / Interior Actions / Selected Node / Highlighted Item)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val selectedItem = selectedItemId?.let { id -> uiState.items.find { it.item.id == id } }
            val selectedNode = selectedNodeId?.let { id -> uiState.spatialNodes.find { it.id == id } }
            val activeRoom = activeRoomId?.let { id -> uiState.rooms.find { it.id == id } }
            val selectedRoom = selectedRoomId?.let { id -> uiState.rooms.find { it.id == id } }

            if (selectedItem != null) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .border(1.5.dp, MaterialTheme.colorScheme.tertiary, RoundedCornerShape(22.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LocalPhotoThumbnail(
                            photoPath = selectedItem.item.primaryPhotoPath,
                            contentDescription = selectedItem.item.name,
                            size = 54.dp,
                            cornerRadius = 12.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = selectedItem.item.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            LogicalPathChip(path = selectedItem.logicalPath)
                            if (selectedItem.item.localPosX != null) {
                                Text(
                                    text = "إحداثيات الغرفة: X=${"%.1f".format(selectedItem.item.localPosX)}m • Y=${"%.1f".format(selectedItem.item.localPosY ?: 0f)}m • Z=${"%.1f".format(selectedItem.item.localPosZ ?: 0f)}m",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(onClick = { onOpenItemDetail(selectedItem.item.id) }) {
                            Text("التفاصيل")
                        }
                    }
                }
            } else if (selectedNode != null) {
                val nodeItemsCount = uiState.items.count { it.item.spatialNodeId == selectedNode.id }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(20.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = AtharIcons.nodeTypeIcon(selectedNode.nodeType),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(selectedNode.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${AtharIcons.nodeTypeLabel(selectedNode.nodeType)} • $nodeItemsCount غرض",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(onClick = { onOpenContainerDetail(selectedNode.id) }) {
                            Text("فتح المحتوى")
                        }
                    }
                }
            }

            if (activeRoom != null) {
                val roomGeo = uiState.roomGeometries[activeRoom.id]
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    tonalElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (roomGeo != null && roomGeo.incompleteParts.isNotEmpty()) {
                            Text(
                                text = "تنبيه: توجد ${roomGeo.incompleteParts.size} جدران غير مكتملة من المسح — يمكنك إكمالها يدويًا.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { showPickItemToPinDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pin_item_3d_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Outlined.PushPin, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("ربط غرض", maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = { onOpenManualEditor(activeRoom.id) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("open_manual_editor_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Outlined.EditLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تعديل", maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = { onOpenCameraScan(activeRoom.id) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("open_camera_scan_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Outlined.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("مسح", maxLines = 1)
                            }
                        }
                    }
                }
            } else if (selectedRoom != null) {
                val roomItemsCount = uiState.items.count { it.room?.id == selectedRoom.id }
                val roomNodesCount = uiState.spatialNodes.count { it.roomId == selectedRoom.id }
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(selectedRoom.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${AtharIcons.roomTypeLabel(selectedRoom.roomType)} • $roomNodesCount وحدة • $roomItemsCount غرض",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { selectedRoomId = null }) {
                                Icon(Icons.Outlined.Close, contentDescription = "إغلاق")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    activeRoomId = selectedRoom.id
                                    selectedNodeId = null
                                    selectedItemId = null
                                    camera = SpatialCamera3D(target = Vec3(0f, 0.9f, 0f), yawDeg = 38f, pitchDeg = 34f, distance = 6.8f)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("enter_room_3d_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Outlined.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("دخول الغرفة")
                            }
                            FilledTonalButton(
                                onClick = { onOpenManualEditor(selectedRoom.id) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Outlined.EditLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("محرر الغرفة")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQualityDialog) {
        AlertDialog(
            onDismissRequest = { showQualityDialog = false },
            title = { Text("الجودة الرسومية ومستوى التفاصيل (LOD)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GraphicsQuality.entries.forEach { quality ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSetGraphicsQuality(quality)
                                    showQualityDialog = false
                                },
                            color = if (uiState.settings.graphicsQuality == quality) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            }
                        ) {
                            Text(
                                text = quality.arabicLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQualityDialog = false }) { Text("إغلاق") }
            }
        )
    }

    if (showPickItemToPinDialog) {
        AlertDialog(
            onDismissRequest = { showPickItemToPinDialog = false },
            title = { Text("اختر غرضًا لتحديد موضعه في المجسم") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (uiState.items.isEmpty()) {
                        Text("لا توجد أغراض مسجلة بعد. سجّل غرضًا أولًا ثم حدد موضعه هنا.")
                    } else {
                        uiState.items.take(12).forEach { resolved ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        itemToPinId = resolved.item.id
                                        isPinningMode = true
                                        showPickItemToPinDialog = false
                                    },
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(resolved.item.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        resolved.logicalPath,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPickItemToPinDialog = false }) { Text("إغلاق") }
            }
        )
    }
}
