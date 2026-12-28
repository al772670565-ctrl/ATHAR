package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.repository.ResolvedItem
import com.example.ui.components.ItemSummaryCard
import com.example.ui.components.SectionHeader
import com.example.ui.viewmodel.AtharUiState

@Composable
fun SearchScreen(
    uiState: AtharUiState,
    onQueryChange: (String) -> Unit,
    onSelectCategoryFilter: (String?) -> Unit,
    onSelectPropertyFilter: (String?) -> Unit,
    onOpenItem: (String) -> Unit,
    onLocateIn3D: (String) -> Unit,
    onMoveItem: (
        itemId: String,
        toPropertyId: String?,
        toRoomId: String?,
        toNodeId: String?,
        note: String
    ) -> Unit,
    platformUiState: com.example.ui.viewmodel.PlatformUiState? = null,
    onOpenAiAssistant: () -> Unit = {},
    onOpenWarehouses: () -> Unit = {},
    onOpenAssets: () -> Unit = {},
    onOpenDocuments: () -> Unit = {},
    onOpenProjects: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var itemToMove by remember { mutableStateOf<ResolvedItem?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(title = "البحث المحلي الفوري")
        }

        item {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onQueryChange,
                placeholder = { Text(stringResource(R.string.search_hint)) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "مسح البحث")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_input")
            )
        }

        // Category Filters
        if (uiState.categories.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = uiState.selectedCategoryFilterId == null,
                        onClick = { onSelectCategoryFilter(null) },
                        label = { Text("كل التصنيفات") }
                    )
                    uiState.categories.forEach { category ->
                        FilterChip(
                            selected = uiState.selectedCategoryFilterId == category.id,
                            onClick = { onSelectCategoryFilter(category.id) },
                            label = { Text(category.name) }
                        )
                    }
                }
            }
        }

        // Property Filters (if multiple properties)
        if (uiState.properties.size > 1) {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = uiState.selectedPropertyFilterId == null,
                        onClick = { onSelectPropertyFilter(null) },
                        label = { Text("كل الأماكن") }
                    )
                    uiState.properties.forEach { prop ->
                        FilterChip(
                            selected = uiState.selectedPropertyFilterId == prop.id,
                            onClick = { onSelectPropertyFilter(prop.id) },
                            label = { Text(prop.name) }
                        )
                    }
                }
            }
        }

        item {
            FilledTonalButton(
                onClick = onOpenAiAssistant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("search_open_ai")
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("اسأل مساعد أثَر الذكي عن بياناتك")
            }
        }

        item {
            Text(
                text = "الأغراض المكانية (${uiState.filteredItems.size})",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (uiState.filteredItems.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = if (uiState.items.isEmpty()) "لم تسجل أي أغراض بعد" else "لا توجد نتائج مطابقة لبحثك",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "البحث يشمل الاسم والوصف والوسوم والتصنيف والصندوق والغرفة والمبنى محليًا بدون إنترنت.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(uiState.filteredItems, key = { it.item.id }) { resolved ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ItemSummaryCard(
                        resolvedItem = resolved,
                        showLogicalPath = true,
                        onClick = { onOpenItem(resolved.item.id) },
                        onQuickMove = { itemToMove = resolved }
                    )
                    if (resolved.room != null) {
                        TextButton(
                            onClick = { onLocateIn3D(resolved.item.id) },
                            modifier = Modifier.testTag("locate_in_3d_${resolved.item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ViewInAr,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("إبراز الموقع في المجسم ثلاثي الأبعاد")
                        }
                    }
                }
            }
        }

        val q = uiState.searchQuery.trim()
        if (platformUiState != null && q.length >= 2) {
            val invMatches = platformUiState.warehouse.inventoryItems.filter {
                it.name.contains(q, true) || it.sku.contains(q, true) || it.barcode.contains(q, true)
            }
            val whMatches = platformUiState.warehouse.warehouses.filter { it.name.contains(q, true) }
            val supMatches = platformUiState.warehouse.suppliers.filter { it.name.contains(q, true) }
            val assetMatches = platformUiState.operations.assets.filter {
                it.name.contains(q, true) || it.serialNumber.contains(q, true)
            }
            val mntMatches = platformUiState.operations.maintenanceRecords.filter { it.title.contains(q, true) }
            val docMatches = platformUiState.operations.documents.filter { it.title.contains(q, true) }
            val projMatches = platformUiState.operations.projects.filter { it.name.contains(q, true) }

            val totalExtra = invMatches.size + whMatches.size + supMatches.size +
                assetMatches.size + mntMatches.size + docMatches.size + projMatches.size
            if (totalExtra > 0) {
                item {
                    SectionHeader(title = "نتائج المنصة الشاملة ($totalExtra)")
                }
                items(whMatches, key = { "wh_${it.id}" }) { w ->
                    UnifiedSearchResultCard("مخزن", w.name, w.branchName.ifBlank { w.categoryLabel }, onOpenWarehouses)
                }
                items(invMatches, key = { "inv_${it.id}" }) { itm ->
                    UnifiedSearchResultCard("صنف مخزون", itm.name, listOf(itm.sku, itm.barcode).filter { s -> s.isNotBlank() }.joinToString(" • "), onOpenWarehouses)
                }
                items(supMatches, key = { "sup_${it.id}" }) { s ->
                    UnifiedSearchResultCard("مورد", s.name, s.phone, onOpenWarehouses)
                }
                items(assetMatches, key = { "ast_${it.id}" }) { a ->
                    UnifiedSearchResultCard("أصل ثابت", a.name, a.locationLabel.ifBlank { a.serialNumber }, onOpenAssets)
                }
                items(mntMatches, key = { "mnt_${it.id}" }) { m ->
                    UnifiedSearchResultCard("صيانة", m.title, m.description, onOpenAssets)
                }
                items(docMatches, key = { "doc_${it.id}" }) { d ->
                    UnifiedSearchResultCard("مستند", d.title, d.notes, onOpenDocuments)
                }
                items(projMatches, key = { "prj_${it.id}" }) { p ->
                    UnifiedSearchResultCard("مشروع", p.name, p.description, onOpenProjects)
                }
            }
        }
    }

    val moving = itemToMove
    if (moving != null) {
        MoveItemDialog(
            itemName = moving.item.name,
            properties = uiState.properties,
            buildings = uiState.buildings,
            floors = uiState.floors,
            rooms = uiState.rooms,
            nodes = uiState.spatialNodes,
            currentPropertyId = moving.item.propertyId,
            currentRoomId = moving.item.roomId,
            currentNodeId = moving.item.spatialNodeId,
            onDismiss = { itemToMove = null },
            onConfirm = { toProp, toRoom, toNode, note ->
                onMoveItem(moving.item.id, toProp, toRoom, toNode, note)
                itemToMove = null
            }
        )
    }
}

@Composable
private fun UnifiedSearchResultCard(
    badge: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(badge, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

