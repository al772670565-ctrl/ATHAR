package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.entity.BuildingEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.FloorEntity
import com.example.data.local.entity.PropertyEntity
import com.example.data.local.entity.PropertyType
import com.example.data.local.entity.RoomEntity
import com.example.data.local.entity.RoomType
import com.example.data.local.entity.SpatialNodeEntity
import com.example.data.local.entity.SpatialNodeType
import com.example.ui.components.AtharIcons
import com.example.ui.components.LocalPhotoThumbnail
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddPropertyDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, type: PropertyType, address: String, notes: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(PropertyType.HOME) }
    var address by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة مكان جديد") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم المكان (مثال: منزل العائلة)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("property_name_input")
                )
                Text("نوع المكان", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PropertyType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.arabicLabel) },
                            leadingIcon = {
                                Icon(
                                    imageVector = AtharIcons.propertyTypeIcon(type.name),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("العنوان أو الحي (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات (اختياري)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, selectedType, address, notes) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_add_property")
            ) {
                Text("حفظ المكان")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun AddBuildingDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, notes: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة مبنى") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم المبنى (مثال: الملحق الخارجي)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات (اختياري)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name, notes) }, enabled = name.isNotBlank()) {
                Text("إضافة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun AddFloorDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, levelNumber: Int) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var level by remember { mutableIntStateOf(1) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة طابق") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم الطابق (مثال: الطابق الأول)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("رقم الدور", style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { level-- }) {
                            Icon(Icons.Outlined.Remove, contentDescription = "إنقاص رقم الطابق")
                        }
                        Text("$level", style = MaterialTheme.typography.titleMedium)
                        IconButton(onClick = { level++ }) {
                            Icon(Icons.Outlined.Add, contentDescription = "زيادة رقم الطابق")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name, level) }, enabled = name.isNotBlank()) {
                Text("إضافة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddRoomDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, roomType: RoomType, description: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(RoomType.LIVING) }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة غرفة جديدة") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم الغرفة (مثال: غرفة المكتب)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("room_name_input")
                )
                Text("نوع الغرفة", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RoomType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.arabicLabel) }
                        )
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("وصف مختصر (اختياري)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, selectedType, description) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_add_room")
            ) {
                Text("إضافة الغرفة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddSpatialNodeDialog(
    rooms: List<RoomEntity>,
    existingNodesInSelectedRoom: (String) -> List<SpatialNodeEntity>,
    initialRoomId: String? = null,
    initialNodeType: SpatialNodeType = SpatialNodeType.CONTAINER,
    initialParentNodeId: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (
        roomId: String,
        nodeType: SpatialNodeType,
        name: String,
        parentNodeId: String?,
        code: String,
        capacityHint: String,
        description: String
    ) -> Unit
) {
    var selectedRoomId by remember { mutableStateOf(initialRoomId ?: rooms.firstOrNull()?.id) }
    var nodeType by remember { mutableStateOf(initialNodeType) }
    var parentNodeId by remember { mutableStateOf(initialParentNodeId) }
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var capacityHint by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    val availableParents = remember(selectedRoomId) {
        selectedRoomId?.let { existingNodesInSelectedRoom(it) }.orEmpty()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إنشاء وحدة أو صندوق") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("الاسم (مثال: صندوق الأدوات / الدرج العلوي)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("node_name_input")
                )

                Text("نوع الوحدة", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SpatialNodeType.entries.forEach { type ->
                        FilterChip(
                            selected = nodeType == type,
                            onClick = { nodeType = type },
                            label = { Text(type.arabicLabel) }
                        )
                    }
                }

                if (rooms.isNotEmpty()) {
                    Text("الغرفة", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rooms.forEach { room ->
                            FilterChip(
                                selected = selectedRoomId == room.id,
                                onClick = {
                                    selectedRoomId = room.id
                                    parentNodeId = null
                                },
                                label = { Text(room.name) }
                            )
                        }
                    }
                }

                if (availableParents.isNotEmpty()) {
                    Text("داخل وحدة أخرى (اختياري)", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = parentNodeId == null,
                            onClick = { parentNodeId = null },
                            label = { Text("مباشرة في الغرفة") }
                        )
                        availableParents.forEach { node ->
                            FilterChip(
                                selected = parentNodeId == node.id,
                                onClick = { parentNodeId = node.id },
                                label = { Text(node.name) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("رمز مختصر أو رقم ملصق (مثال: B-04)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = capacityHint,
                    onValueChange = { capacityHint = it },
                    label = { Text("وصف الحجم أو السعة (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("ملاحظات إضافية (اختياري)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val targetRoomId = selectedRoomId ?: return@Button
                    onConfirm(targetRoomId, nodeType, name, parentNodeId, code, capacityHint, description)
                },
                enabled = name.isNotBlank() && selectedRoomId != null,
                modifier = Modifier.testTag("confirm_add_node")
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddItemDialog(
    properties: List<PropertyEntity>,
    rooms: List<RoomEntity>,
    nodes: List<SpatialNodeEntity>,
    categories: List<CategoryEntity>,
    initialPropertyId: String? = null,
    initialRoomId: String? = null,
    initialNodeId: String? = null,
    onImportPickedPhoto: suspend (Uri) -> String?,
    onCreateCameraUri: () -> Pair<Uri, File>,
    onImportCapturedPhoto: suspend (File) -> String?,
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        description: String,
        categoryId: String?,
        propertyId: String?,
        roomId: String?,
        nodeId: String?,
        quantity: Int,
        tags: String,
        photoPaths: List<String>
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("") }
    var quantity by remember { mutableIntStateOf(1) }
    var selectedCategoryId by remember { mutableStateOf(categories.firstOrNull()?.id) }

    val defaultRoom = initialRoomId?.let { id -> rooms.find { it.id == id } }
    var selectedPropertyId by remember {
        mutableStateOf(initialPropertyId ?: defaultRoom?.propertyId ?: properties.firstOrNull()?.id)
    }
    var selectedRoomId by remember {
        mutableStateOf(
            initialRoomId ?: rooms.firstOrNull { it.propertyId == selectedPropertyId }?.id
        )
    }
    var selectedNodeId by remember { mutableStateOf(initialNodeId) }
    val photoPaths = remember { mutableStateListOf<String>() }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = onImportPickedPhoto(uri)
                if (saved != null) photoPaths.add(saved)
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        if (success && file != null) {
            scope.launch {
                val saved = onImportCapturedPhoto(file)
                if (saved != null) photoPaths.add(saved)
            }
        }
        pendingCameraFile = null
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val (uri, file) = onCreateCameraUri()
            pendingCameraFile = file
            cameraLauncher.launch(uri)
        } else {
            pendingCameraFile = null
        }
    }

    val roomsForSelectedProperty = remember(selectedPropertyId, rooms) {
        if (selectedPropertyId == null) rooms else rooms.filter { it.propertyId == selectedPropertyId }
    }
    val nodesForSelectedRoom = remember(selectedRoomId, nodes) {
        if (selectedRoomId == null) emptyList() else nodes.filter { it.roomId == selectedRoomId }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تسجيل غرض جديد") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم الغرض *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("item_name_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("الوصف (اختياري)") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("item_desc_input")
                )

                // Quantity stepper
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("الكمية", style = MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { if (quantity > 1) quantity-- }) {
                            Icon(Icons.Outlined.Remove, contentDescription = "تقليل الكمية")
                        }
                        Text("$quantity", style = MaterialTheme.typography.titleMedium)
                        IconButton(onClick = { quantity++ }) {
                            Icon(Icons.Outlined.Add, contentDescription = "زيادة الكمية")
                        }
                    }
                }

                // Category selection
                if (categories.isNotEmpty()) {
                    Text("التصنيف", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategoryId == cat.id,
                                onClick = { selectedCategoryId = cat.id },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                }

                // Property -> Room -> Spatial Node
                if (properties.isNotEmpty()) {
                    Text("المكان", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        properties.forEach { prop ->
                            FilterChip(
                                selected = selectedPropertyId == prop.id,
                                onClick = {
                                    selectedPropertyId = prop.id
                                    selectedRoomId = rooms.firstOrNull { it.propertyId == prop.id }?.id
                                    selectedNodeId = null
                                },
                                label = { Text(prop.name) }
                            )
                        }
                    }
                }

                if (roomsForSelectedProperty.isNotEmpty()) {
                    Text("الغرفة", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        roomsForSelectedProperty.forEach { room ->
                            FilterChip(
                                selected = selectedRoomId == room.id,
                                onClick = {
                                    selectedRoomId = room.id
                                    selectedNodeId = null
                                },
                                label = { Text(room.name) }
                            )
                        }
                    }
                }

                if (nodesForSelectedRoom.isNotEmpty()) {
                    Text("الوحدة / الصندوق (اختياري)", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedNodeId == null,
                            onClick = { selectedNodeId = null },
                            label = { Text("مباشرة في الغرفة") }
                        )
                        nodesForSelectedRoom.forEach { node ->
                            FilterChip(
                                selected = selectedNodeId == node.id,
                                onClick = { selectedNodeId = node.id },
                                label = { Text(node.name) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text("وسوم البحث (اختياري، مفصولة بفاصلة)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Local photos section
                Text("صور الغرض (تُحفظ محليًا)", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("من المعرض")
                    }
                    OutlinedButton(
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                                PackageManager.PERMISSION_GRANTED
                            ) {
                                val (uri, file) = onCreateCameraUri()
                                pendingCameraFile = file
                                cameraLauncher.launch(uri)
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("التقاط صورة")
                    }
                }

                if (photoPaths.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        photoPaths.forEach { path ->
                            Box {
                                LocalPhotoThumbnail(
                                    photoPath = path,
                                    contentDescription = "صورة مرفقة",
                                    size = 68.dp,
                                    cornerRadius = 12.dp
                                )
                                IconButton(
                                    onClick = { photoPaths.remove(path) },
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.errorContainer
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "إزالة الصورة",
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier
                                                .padding(2.dp)
                                                .size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        name,
                        description,
                        selectedCategoryId,
                        selectedPropertyId,
                        selectedRoomId,
                        selectedNodeId,
                        quantity,
                        tags,
                        photoPaths.toList()
                    )
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_add_item")
            ) {
                Text("حفظ الغرض")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun MoveItemDialog(
    itemName: String,
    properties: List<PropertyEntity>,
    buildings: List<BuildingEntity>,
    floors: List<FloorEntity>,
    rooms: List<RoomEntity>,
    nodes: List<SpatialNodeEntity>,
    currentPropertyId: String?,
    currentRoomId: String?,
    currentNodeId: String?,
    onDismiss: () -> Unit,
    onConfirm: (toPropertyId: String?, toRoomId: String?, toNodeId: String?, note: String) -> Unit
) {
    var selectedPropertyId by remember { mutableStateOf(currentPropertyId ?: properties.firstOrNull()?.id) }
    var selectedRoomId by remember { mutableStateOf(currentRoomId) }
    var selectedNodeId by remember { mutableStateOf(currentNodeId) }
    var note by remember { mutableStateOf("") }

    val availableRooms = remember(selectedPropertyId, rooms) {
        if (selectedPropertyId == null) rooms else rooms.filter { it.propertyId == selectedPropertyId }
    }
    val availableNodes = remember(selectedRoomId, nodes) {
        if (selectedRoomId == null) emptyList() else nodes.filter { it.roomId == selectedRoomId }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("نقل «$itemName»") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (properties.isNotEmpty()) {
                    Text("المكان الجديد", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        properties.forEach { prop ->
                            FilterChip(
                                selected = selectedPropertyId == prop.id,
                                onClick = {
                                    selectedPropertyId = prop.id
                                    selectedRoomId = rooms.firstOrNull { it.propertyId == prop.id }?.id
                                    selectedNodeId = null
                                },
                                label = { Text(prop.name) }
                            )
                        }
                    }
                }

                Text("الغرفة", style = MaterialTheme.typography.labelLarge)
                if (availableRooms.isEmpty()) {
                    Text(
                        "لا توجد غرف في هذا المكان بعد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableRooms.forEach { room ->
                            val floorName = floors.find { it.id == room.floorId }?.name
                            val label = if (floorName != null) "${room.name} ($floorName)" else room.name
                            FilterChip(
                                selected = selectedRoomId == room.id,
                                onClick = {
                                    selectedRoomId = room.id
                                    selectedNodeId = null
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                if (availableNodes.isNotEmpty()) {
                    Text("الصندوق / الوحدة (اختياري)", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedNodeId == null,
                            onClick = { selectedNodeId = null },
                            label = { Text("مباشرة في الغرفة") }
                        )
                        availableNodes.forEach { node ->
                            FilterChip(
                                selected = selectedNodeId == node.id,
                                onClick = { selectedNodeId = node.id },
                                label = { Text(node.name) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("سبب أو ملاحظة النقل (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedPropertyId, selectedRoomId, selectedNodeId, note) },
                modifier = Modifier.testTag("confirm_move_item")
            ) {
                Text("تأكيد النقل")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryEditorDialog(
    initialCategory: CategoryEntity? = null,
    onDismiss: () -> Unit,
    onConfirm: (name: String, iconKey: String, colorHex: Long) -> Unit
) {
    var name by remember { mutableStateOf(initialCategory?.name ?: "") }
    var iconKey by remember { mutableStateOf(initialCategory?.iconKey ?: "category") }
    var colorHex by remember { mutableLongStateOf(initialCategory?.colorHex ?: 0xFF405B37L) }

    val colorChoices = listOf(
        0xFF405B37L,
        0xFF82966BL,
        0xFFB69B65L,
        0xFF5D7A51L,
        0xFF9C7B48L,
        0xFFA65446L
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialCategory == null) "إضافة تصنيف" else "تعديل التصنيف") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم التصنيف") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("الأيقونة", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AtharIcons.categoryIconOptions.forEach { (key, label) ->
                        FilterChip(
                            selected = iconKey == key,
                            onClick = { iconKey = key },
                            label = { Text(label) },
                            leadingIcon = {
                                Icon(
                                    imageVector = AtharIcons.categoryIcon(key),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
                Text("اللون", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    colorChoices.forEach { hex ->
                        val selected = colorHex == hex
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .then(
                                    if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, iconKey, colorHex) },
                enabled = name.isNotBlank()
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
