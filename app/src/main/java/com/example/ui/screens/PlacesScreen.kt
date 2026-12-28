package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditLocationAlt
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.PostAdd
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.data.local.entity.SpatialNodeEntity
import com.example.data.local.entity.SpatialNodeType
import com.example.ui.components.AtharIcons
import com.example.ui.components.ItemSummaryCard
import com.example.ui.components.LogicalPathChip
import com.example.ui.components.SectionHeader
import com.example.ui.viewmodel.AtharUiState

@Composable
fun PlacesScreen(
    uiState: AtharUiState,
    initialSelectedPropertyId: String?,
    onAddPropertyClick: () -> Unit,
    onDeleteProperty: (String) -> Unit,
    onAddBuildingClick: (propertyId: String) -> Unit,
    onDeleteBuilding: (String) -> Unit,
    onAddFloorClick: (buildingId: String) -> Unit,
    onDeleteFloor: (String) -> Unit,
    onAddRoomClick: (propertyId: String, buildingId: String, floorId: String) -> Unit,
    onOpenRoom: (roomId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedPropertyId by remember { mutableStateOf(initialSelectedPropertyId) }
    var selectedBuildingId by remember { mutableStateOf<String?>(null) }
    var selectedFloorId by remember { mutableStateOf<String?>(null) }
    var propertyToDelete by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uiState.properties, initialSelectedPropertyId) {
        if (initialSelectedPropertyId != null && uiState.properties.any { it.id == initialSelectedPropertyId }) {
            selectedPropertyId = initialSelectedPropertyId
        } else if (selectedPropertyId == null || uiState.properties.none { it.id == selectedPropertyId }) {
            selectedPropertyId = uiState.properties.firstOrNull()?.id
        }
    }

    val buildingsForProperty = remember(selectedPropertyId, uiState.buildings) {
        uiState.buildings.filter { it.propertyId == selectedPropertyId }
    }
    LaunchedEffect(buildingsForProperty) {
        if (selectedBuildingId == null || buildingsForProperty.none { it.id == selectedBuildingId }) {
            selectedBuildingId = buildingsForProperty.firstOrNull()?.id
        }
    }

    val floorsForBuilding = remember(selectedBuildingId, uiState.floors) {
        uiState.floors.filter { it.buildingId == selectedBuildingId }
    }
    LaunchedEffect(floorsForBuilding) {
        if (selectedFloorId == null || floorsForBuilding.none { it.id == selectedFloorId }) {
            selectedFloorId = floorsForBuilding.firstOrNull()?.id
        }
    }

    val roomsForFloor = remember(selectedFloorId, uiState.rooms) {
        uiState.rooms.filter { it.floorId == selectedFloorId }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "إدارة الأماكن والغرف",
                actionLabel = "+ إضافة مكان",
                onActionClick = onAddPropertyClick
            )
        }

        if (uiState.properties.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Apartment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Text("لا توجد أماكن مسجلة بعد", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "ابدأ بإضافة منزل أو مكتب أو مخزن، ثم أنشئ المباني والطوابق والغرف.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = onAddPropertyClick, modifier = Modifier.testTag("places_empty_add")) {
                            Text("إضافة أول مكان")
                        }
                    }
                }
            }
        } else {
            // Properties Horizontal Selector
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.properties.forEach { prop ->
                        FilterChip(
                            selected = selectedPropertyId == prop.id,
                            onClick = { selectedPropertyId = prop.id },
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

            val activeProperty = uiState.properties.find { it.id == selectedPropertyId }
            if (activeProperty != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                    RoundedCornerShape(20.dp)
                                )
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeProperty.name,
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = buildString {
                                        append(AtharIcons.propertyTypeLabel(activeProperty.type))
                                        if (activeProperty.address.isNotBlank()) {
                                            append(" • ")
                                            append(activeProperty.address)
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { propertyToDelete = activeProperty.id }) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "حذف المكان",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                // Buildings Selector & Action
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(
                            title = "المباني",
                            actionLabel = "+ مبنى",
                            onActionClick = { onAddBuildingClick(activeProperty.id) }
                        )
                        if (buildingsForProperty.isNotEmpty()) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                buildingsForProperty.forEach { building ->
                                    FilterChip(
                                        selected = selectedBuildingId == building.id,
                                        onClick = { selectedBuildingId = building.id },
                                        label = { Text(building.name) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Floors Selector & Action
                val activeBuildingId = selectedBuildingId
                if (activeBuildingId != null) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionHeader(
                                title = "الطوابق",
                                actionLabel = "+ طابق",
                                onActionClick = { onAddFloorClick(activeBuildingId) }
                            )
                            if (floorsForBuilding.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    floorsForBuilding.forEach { floor ->
                                        FilterChip(
                                            selected = selectedFloorId == floor.id,
                                            onClick = { selectedFloorId = floor.id },
                                            label = { Text(floor.name) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Outlined.Layers,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Rooms List for Selected Floor
                val activeFloorId = selectedFloorId
                if (activeBuildingId != null && activeFloorId != null) {
                    item {
                        SectionHeader(
                            title = "غرف الطابق (${roomsForFloor.size})",
                            actionLabel = "+ إضافة غرفة",
                            onActionClick = {
                                onAddRoomClick(activeProperty.id, activeBuildingId, activeFloorId)
                            }
                        )
                    }

                    if (roomsForFloor.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                            RoundedCornerShape(18.dp)
                                        )
                                        .padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        "لا توجد غرف في هذا الطابق بعد",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            onAddRoomClick(activeProperty.id, activeBuildingId, activeFloorId)
                                        },
                                        modifier = Modifier.testTag("add_room_button")
                                    ) {
                                        Icon(Icons.Outlined.Add, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("إضافة غرفة")
                                    }
                                }
                            }
                        }
                    } else {
                        items(roomsForFloor, key = { it.id }) { room ->
                            val nodeCount = uiState.spatialNodes.count { it.roomId == room.id }
                            val itemCount = uiState.items.count { it.room?.id == room.id }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .testTag("room_card_${room.id}")
                                    .clickable { onOpenRoom(room.id) },
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Row(
                                    modifier = Modifier
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                            RoundedCornerShape(20.dp)
                                        )
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.secondaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = AtharIcons.roomTypeIcon(room.roomType),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(room.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${AtharIcons.roomTypeLabel(room.roomType)} • $nodeCount وحدة تخزين • $itemCount غرض",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Outlined.MeetingRoom,
                                        contentDescription = "فتح الغرفة",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (propertyToDelete != null) {
        AlertDialog(
            onDismissRequest = { propertyToDelete = null },
            title = { Text("حذف المكان") },
            text = { Text("سيؤدي حذف المكان إلى حذف جميع مبانيه وطوابقه وغرفه وصناديقه. هل أنت متأكد؟") },
            confirmButton = {
                Button(
                    onClick = {
                        propertyToDelete?.let(onDeleteProperty)
                        propertyToDelete = null
                    }
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { propertyToDelete = null }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
fun RoomDetailScreen(
    roomId: String,
    uiState: AtharUiState,
    onBack: () -> Unit,
    onDeleteRoom: (String) -> Unit,
    onAddSpatialNode: (roomId: String, parentNodeId: String?, defaultType: SpatialNodeType) -> Unit,
    onOpenContainer: (nodeId: String) -> Unit,
    onDeleteSpatialNode: (nodeId: String) -> Unit,
    onAddItemInRoom: (propertyId: String?, roomId: String, nodeId: String?) -> Unit,
    onOpenItem: (itemId: String) -> Unit,
    onOpenRoomIn3D: (roomId: String) -> Unit,
    onOpenRoomEditor: (roomId: String) -> Unit,
    onOpenRoomScan: (roomId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val room = uiState.rooms.find { it.id == roomId }
    if (room == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("الغرفة غير موجودة")
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = onBack) { Text("رجوع") }
        }
        return
    }

    val property = uiState.properties.find { it.id == room.propertyId }
    val building = uiState.buildings.find { it.id == room.buildingId }
    val floor = uiState.floors.find { it.id == room.floorId }
    val roomNodes = uiState.spatialNodes.filter { it.roomId == roomId }
    val roomItems = uiState.items.filter { it.room?.id == roomId }
    val directItems = roomItems.filter { it.item.spatialNodeId == null }
    var confirmDeleteRoom by remember { mutableStateOf(false) }

    val breadcrumb = listOfNotNull(
        property?.name,
        building?.name?.takeIf { it != property?.name },
        floor?.name,
        room.name
    ).joinToString(" ← ")

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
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
                        Text(room.name, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            AtharIcons.roomTypeLabel(room.roomType),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = { confirmDeleteRoom = true }) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "حذف الغرفة",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        item {
            LogicalPathChip(path = breadcrumb)
        }

        // Actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onAddItemInRoom(room.propertyId, room.id, null) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Outlined.PostAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تسجيل غرض هنا")
                    }
                    FilledTonalButton(
                        onClick = { onAddSpatialNode(room.id, null, SpatialNodeType.CONTAINER) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("وحدة / صندوق")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onOpenRoomIn3D(room.id) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Outlined.ViewInAr, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("عرض 3D", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onOpenRoomEditor(room.id) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Outlined.EditLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("محرر", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onOpenRoomScan(room.id) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Outlined.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("مسح", maxLines = 1)
                    }
                }
            }
        }

        // Hierarchy of Storage Units & Containers inside the Room
        item {
            SectionHeader(
                title = "وحدات التخزين والصناديق (${roomNodes.size})",
                actionLabel = "+ خزانة / رف / صندوق",
                onActionClick = { onAddSpatialNode(room.id, null, SpatialNodeType.STORAGE) }
            )
        }

        if (roomNodes.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "يمكنك إضافة خزائن، أرفف، أدراج، أو صناديق لتنظيم الأغراض بدقة داخل هذه الغرفة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            val orderedNodes = flattenNodeTree(roomNodes)
            items(orderedNodes, key = { it.first.id }) { (node, depth) ->
                val nodeItemsCount = roomItems.count { it.item.spatialNodeId == node.id }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = (depth * 18).dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenContainer(node.id) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                RoundedCornerShape(16.dp)
                            )
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = AtharIcons.nodeTypeIcon(node.nodeType),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = node.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "${AtharIcons.nodeTypeLabel(node.nodeType)} • $nodeItemsCount غرض",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onAddSpatialNode(room.id, node.id, SpatialNodeType.CONTAINER) }) {
                            Icon(Icons.Outlined.Add, contentDescription = "إضافة وحدة فرعية")
                        }
                        IconButton(onClick = { onDeleteSpatialNode(node.id) }) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "حذف الوحدة",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        // Direct items in room + all items in room
        item {
            SectionHeader(title = "أغراض الغرفة (${roomItems.size})")
        }

        if (roomItems.isEmpty()) {
            item {
                Text(
                    "لا توجد أغراض مسجلة في هذه الغرفة بعد.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            val orderedItems = directItems + roomItems.filter { it.item.spatialNodeId != null }
            items(orderedItems, key = { it.item.id }) { resolved ->
                ItemSummaryCard(
                    resolvedItem = resolved,
                    showLogicalPath = true,
                    onClick = { onOpenItem(resolved.item.id) }
                )
            }
        }
    }

    if (confirmDeleteRoom) {
        AlertDialog(
            onDismissRequest = { confirmDeleteRoom = false },
            title = { Text("حذف الغرفة") },
            text = { Text("هل تريد حذف «${room.name}»؟ ستبقى الأغراض المسجلة ولكن بدون ارتباط بهذه الغرفة.") },
            confirmButton = {
                Button(onClick = {
                    confirmDeleteRoom = false
                    onDeleteRoom(room.id)
                    onBack()
                }) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteRoom = false }) { Text("إلغاء") }
            }
        )
    }
}

private fun flattenNodeTree(nodes: List<SpatialNodeEntity>): List<Pair<SpatialNodeEntity, Int>> {
    val result = mutableListOf<Pair<SpatialNodeEntity, Int>>()
    val byParent = nodes.groupBy { it.parentNodeId }
    val visited = mutableSetOf<String>()

    fun dfs(parentId: String?, depth: Int) {
        byParent[parentId].orEmpty().forEach { node ->
            if (visited.add(node.id)) {
                result.add(node to depth.coerceAtMost(3))
                dfs(node.id, depth + 1)
            }
        }
    }

    dfs(null, 0)
    // Catch any orphan parent refs gracefully
    nodes.filter { it.id !in visited }.forEach { result.add(it to 0) }
    return result
}
