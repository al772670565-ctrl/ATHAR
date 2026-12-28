package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PostAdd
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.repository.AtharRepository
import com.example.ui.components.AtharIcons
import com.example.ui.components.ItemSummaryCard
import com.example.ui.components.LogicalPathChip
import com.example.ui.components.SectionHeader
import com.example.ui.viewmodel.AtharUiState

@Composable
fun ContainersScreen(
    uiState: AtharUiState,
    onCreateContainerClick: () -> Unit,
    onOpenContainer: (nodeId: String) -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var filterQuery by remember { mutableStateOf("") }
    val filteredContainers = remember(uiState.containers, filterQuery) {
        val q = filterQuery.trim()
        if (q.isEmpty()) uiState.containers
        else uiState.containers.filter {
            it.node.name.contains(q, ignoreCase = true) ||
                it.node.code.contains(q, ignoreCase = true) ||
                it.logicalPath.contains(q, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("containers_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع"
                        )
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    SectionHeader(
                        title = "الصناديق والحاويات (${uiState.containers.size})",
                        actionLabel = "+ صندوق جديد",
                        onActionClick = onCreateContainerClick
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = filterQuery,
                onValueChange = { filterQuery = it },
                placeholder = { Text("ابحث باسم الصندوق أو رمزه أو الغرفة…") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (filteredContainers.isEmpty()) {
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
                            imageVector = Icons.Outlined.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = if (uiState.rooms.isEmpty()) "أضف مكانًا وغرفة أولًا لإنشاء الصناديق"
                            else "لا توجد صناديق مطابقة بعد",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (uiState.rooms.isNotEmpty()) {
                            Button(
                                onClick = onCreateContainerClick,
                                modifier = Modifier.testTag("containers_empty_create")
                            ) {
                                Text("إنشاء أول صندوق")
                            }
                        }
                    }
                }
            }
        } else {
            items(filteredContainers, key = { it.node.id }) { container ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .testTag("container_card_${container.node.id}")
                        .clickable { onOpenContainer(container.node.id) },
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
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Inventory2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = container.node.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (container.node.code.isNotBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = container.node.code,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            LogicalPathChip(path = container.logicalPath)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "${container.itemCount} غرض",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ContainerDetailScreen(
    nodeId: String,
    uiState: AtharUiState,
    onBack: () -> Unit,
    onDeleteNode: (String) -> Unit,
    onAddItemToContainer: (propertyId: String?, roomId: String, nodeId: String) -> Unit,
    onMoveExistingItemHere: (itemId: String, propertyId: String?, roomId: String, nodeId: String) -> Unit,
    onOpenItem: (itemId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val node = uiState.spatialNodes.find { it.id == nodeId }
    if (node == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("الوحدة غير موجودة")
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = onBack) { Text("رجوع") }
        }
        return
    }

    val room = uiState.rooms.find { it.id == node.roomId }
    val property = room?.propertyId?.let { pid -> uiState.properties.find { it.id == pid } }
    val building = room?.buildingId?.let { bid -> uiState.buildings.find { it.id == bid } }
    val floor = room?.floorId?.let { fid -> uiState.floors.find { it.id == fid } }
    val nodesMap = uiState.spatialNodes.associateBy { it.id }
    val nodeChain = AtharRepository.buildNodeChain(node.id, nodesMap)
    val logicalPath = AtharRepository.formatLogicalPath(property, building, floor, room, nodeChain)

    val contents = uiState.items.filter { it.item.spatialNodeId == node.id }
    val candidateItemsToMove = uiState.items.filter { it.item.spatialNodeId != node.id }
    var showPickExistingDialog by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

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
                        Text(node.name, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            AtharIcons.nodeTypeLabel(node.nodeType) +
                                if (node.code.isNotBlank()) " • ${node.code}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "حذف الوحدة",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        item {
            LogicalPathChip(path = logicalPath)
        }

        if (node.description.isNotBlank() || node.capacityHint.isNotBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (node.capacityHint.isNotBlank()) {
                            Text("السعة / الوصف: ${node.capacityHint}", style = MaterialTheme.typography.labelLarge)
                        }
                        if (node.description.isNotBlank()) {
                            Text(node.description, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onAddItemToContainer(room?.propertyId, node.roomId, node.id) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Outlined.PostAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إضافة غرض جديد")
                }
                FilledTonalButton(
                    onClick = { showPickExistingDialog = true },
                    enabled = candidateItemsToMove.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("نقل غرض إلى هنا")
                }
            }
        }

        item {
            SectionHeader(title = "المحتويات (${contents.size})")
        }

        if (contents.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "هذا الصندوق فارغ حاليًا. أضف غرضًا جديدًا أو انقل غرضًا موجودًا إلى داخله.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(contents, key = { it.item.id }) { resolved ->
                ItemSummaryCard(
                    resolvedItem = resolved,
                    showLogicalPath = false,
                    onClick = { onOpenItem(resolved.item.id) }
                )
            }
        }
    }

    if (showPickExistingDialog) {
        AlertDialog(
            onDismissRequest = { showPickExistingDialog = false },
            title = { Text("نقل غرض إلى «${node.name}»") },
            text = {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(candidateItemsToMove, key = { it.item.id }) { candidate ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onMoveExistingItemHere(
                                        candidate.item.id,
                                        room?.propertyId,
                                        node.roomId,
                                        node.id
                                    )
                                    showPickExistingDialog = false
                                },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(candidate.item.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "الموقع الحالي: ${candidate.logicalPath}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPickExistingDialog = false }) { Text("إغلاق") }
            }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("حذف الوحدة") },
            text = { Text("هل تريد حذف «${node.name}»؟ ستنتقل الأغراض بداخله إلى الغرفة مباشرة.") },
            confirmButton = {
                Button(onClick = {
                    confirmDelete = false
                    onDeleteNode(node.id)
                    onBack()
                }) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("إلغاء") }
            }
        )
    }
}
