package com.example.ui.platform

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Warehouse
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.StockTransactionType
import com.example.data.local.entity.StorageLocationType
import com.example.data.local.entity.WarehouseEntity
import com.example.data.local.entity.WarehouseMode
import com.example.data.repository.ResolvedStockEntry
import com.example.ui.components.SectionHeader
import com.example.ui.viewmodel.PlatformUiState
import com.example.ui.viewmodel.PlatformViewModel

@Composable
fun WarehousesScreen(
    uiState: PlatformUiState,
    platformViewModel: PlatformViewModel,
    onBack: () -> Unit,
    onAskAiForWarehouse: (warehouseId: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val whState = uiState.warehouse
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedModeFilter by remember { mutableStateOf<WarehouseMode?>(null) }
    var selectedWarehouseId by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    var showCreateWarehouseDialog by remember { mutableStateOf(false) }
    var showAddLocationDialog by remember { mutableStateOf<WarehouseEntity?>(null) }
    var showAddItemDialog by remember { mutableStateOf(false) }
    var txTargetEntry by remember { mutableStateOf<ResolvedStockEntry?>(null) }
    var transferTargetEntry by remember { mutableStateOf<ResolvedStockEntry?>(null) }
    var showCompareDialog by remember { mutableStateOf(false) }

    val filteredWarehouses = whState.warehouses.filter {
        selectedModeFilter == null || it.mode == selectedModeFilter?.name
    }
    val filteredStock = whState.resolvedStock.filter { entry ->
        val matchesWh = selectedWarehouseId == null || entry.warehouse.id == selectedWarehouseId
        val matchesMode = selectedModeFilter == null || entry.warehouse.mode == selectedModeFilter?.name
        val q = searchQuery.trim()
        val matchesQuery = q.isEmpty() ||
            entry.item.name.contains(q, true) ||
            entry.item.sku.contains(q, true) ||
            entry.item.barcode.contains(q, true) ||
            entry.locationPath.contains(q, true)
        matchesWh && matchesMode && matchesQuery
    }

    val tabs = listOf("المخازن والمخزون", "المشتريات والموردون", "الجرد", "سجل الحركات")

    Column(modifier = modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("warehouses_back_button")
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "رجوع")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("المخازن والمستودعات", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "${whState.warehouses.size} مخزن • ${whState.inventoryItems.size} صنف • ${whState.recentTransactions.size} حركة",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (whState.warehouses.size >= 2) {
                IconButton(
                    onClick = { showCompareDialog = true },
                    modifier = Modifier.testTag("warehouses_compare_button")
                ) {
                    Icon(Icons.Outlined.CompareArrows, contentDescription = "مقارنة مستودعين")
                }
            }
            IconButton(
                onClick = { showCreateWarehouseDialog = true },
                modifier = Modifier.testTag("warehouses_add_button")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "إنشاء مخزن")
            }
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 12.dp
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title, maxLines = 1) },
                    modifier = Modifier.testTag("warehouse_tab_$index")
                )
            }
        }

        when (selectedTab) {
            0 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedModeFilter == null,
                            onClick = { selectedModeFilter = null; selectedWarehouseId = null },
                            label = { Text("الكل") }
                        )
                        FilterChip(
                            selected = selectedModeFilter == WarehouseMode.PERSONAL,
                            onClick = { selectedModeFilter = WarehouseMode.PERSONAL; selectedWarehouseId = null },
                            label = { Text("مخازن شخصية ومنزلية") }
                        )
                        FilterChip(
                            selected = selectedModeFilter == WarehouseMode.COMMERCIAL,
                            onClick = { selectedModeFilter = WarehouseMode.COMMERCIAL; selectedWarehouseId = null },
                            label = { Text("مستودعات تجارية") }
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showCreateWarehouseDialog = true },
                            modifier = Modifier.weight(1f).testTag("create_warehouse_cta"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Outlined.Warehouse, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("مخزن جديد")
                        }
                        FilledTonalButton(
                            onClick = { showAddItemDialog = true },
                            enabled = whState.warehouses.isNotEmpty(),
                            modifier = Modifier.weight(1f).testTag("add_inventory_item_cta"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Outlined.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("إضافة صنف")
                        }
                    }
                }

                if (filteredWarehouses.isEmpty()) {
                    item {
                        EmptyPlatformCard(
                            icon = Icons.Outlined.Warehouse,
                            title = "لا توجد مخازن أو مستودعات بعد",
                            subtitle = "أنشئ مخزنًا منزليًا (مؤونة، عدة، ملابس موسمية) أو مستودعًا تجاريًا (SKU، باركود، جرد، موردين)."
                        )
                    }
                } else {
                    item { SectionHeader(title = "المخازن النشطة (${filteredWarehouses.size})") }
                    items(filteredWarehouses, key = { it.id }) { wh ->
                        val isSelected = selectedWarehouseId == wh.id
                        val locCount = whState.locations.count { it.warehouseId == wh.id }
                        val itemCount = whState.resolvedStock.count { it.warehouse.id == wh.id }
                        val modeLabel = runCatching { WarehouseMode.valueOf(wh.mode).arabicLabel }.getOrDefault(wh.mode)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedWarehouseId = if (isSelected) null else wh.id },
                            shape = RoundedCornerShape(18.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surface
                        ) {
                            Column(
                                modifier = Modifier
                                    .border(
                                        1.dp,
                                        if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant,
                                        RoundedCornerShape(18.dp)
                                    )
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Warehouse, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(wh.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = "$modeLabel • $itemCount صنف • $locCount موقع تخزين" +
                                                if (wh.branchName.isNotBlank()) " • فرع ${wh.branchName}" else "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { platformViewModel.deleteWarehouse(wh.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف المخزن")
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { showAddLocationDialog = wh }) {
                                        Text("إضافة رف / منطقة")
                                    }
                                    TextButton(onClick = { onAskAiForWarehouse(wh.id) }) {
                                        Text("تحليل بالمساعد الذكي")
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("بحث في المخزون (اسم، SKU، باركود، رف)") },
                        leadingIcon = { Icon(Icons.Outlined.QrCode2, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().testTag("warehouse_stock_search")
                    )
                }

                if (filteredStock.isNotEmpty()) {
                    item { SectionHeader(title = "الأرصدة الفعلية (${filteredStock.size})") }
                    items(filteredStock, key = { it.balance.id }) { entry ->
                        StockEntryCard(
                            entry = entry,
                            canTransfer = whState.warehouses.size >= 2,
                            onRecordTransaction = { txTargetEntry = entry },
                            onTransfer = { transferTargetEntry = entry }
                        )
                    }
                }
            }

            1 -> PurchasesAndSuppliersTab(
                uiState = whState,
                onCreateSupplier = platformViewModel::createSupplier,
                onCreatePurchaseDraft = platformViewModel::createPurchaseDraft,
                onReceivePurchase = platformViewModel::receivePurchase
            )

            2 -> StockCountsTab(
                uiState = whState,
                onCreateStockCount = platformViewModel::createStockCount,
                onApproveStockCount = platformViewModel::approveStockCount
            )

            3 -> TransactionsLedgerTab(
                uiState = whState,
                onReverseTransaction = platformViewModel::reverseTransaction
            )
        }
    }

    if (showCreateWarehouseDialog) {
        CreateWarehouseDialog(
            onDismiss = { showCreateWarehouseDialog = false },
            onConfirm = { name, mode, category, branch, notes ->
                platformViewModel.createWarehouse(name, mode, category, branch, notes)
                showCreateWarehouseDialog = false
            }
        )
    }

    showAddLocationDialog?.let { wh ->
        AddStorageLocationDialog(
            warehouse = wh,
            existingLocations = whState.locations.filter { it.warehouseId == wh.id },
            onDismiss = { showAddLocationDialog = null },
            onConfirm = { type, name, parentId, code ->
                platformViewModel.addStorageLocation(wh.id, type, name, parentId, code)
                showAddLocationDialog = null
            }
        )
    }

    if (showAddItemDialog) {
        AddInventoryItemDialog(
            warehouses = whState.warehouses,
            locations = whState.locations,
            defaultWarehouseId = selectedWarehouseId ?: whState.warehouses.firstOrNull()?.id.orEmpty(),
            onDismiss = { showAddItemDialog = false },
            onConfirm = { name, whId, locId, qty, unit, sku, barcode, category, minStock, price, isComm ->
                platformViewModel.addInventoryItem(
                    name = name,
                    warehouseId = whId,
                    locationId = locId,
                    initialQty = qty,
                    unit = unit,
                    sku = sku,
                    barcode = barcode,
                    categoryName = category,
                    minStock = minStock,
                    unitPrice = price,
                    isCommercial = isComm
                )
                showAddItemDialog = false
            }
        )
    }

    txTargetEntry?.let { entry ->
        StockTransactionDialog(
            entry = entry,
            onDismiss = { txTargetEntry = null },
            onConfirm = { txType, qty, reason ->
                platformViewModel.recordStockTransaction(entry.item.id, entry.warehouse.id, txType, qty, reason)
                txTargetEntry = null
            }
        )
    }

    transferTargetEntry?.let { entry ->
        TransferStockDialog(
            entry = entry,
            otherWarehouses = whState.warehouses.filter { it.id != entry.warehouse.id },
            onDismiss = { transferTargetEntry = null },
            onConfirm = { toWhId, qty, reason ->
                platformViewModel.transferStock(entry.item.id, entry.warehouse.id, toWhId, qty, reason)
                transferTargetEntry = null
            }
        )
    }

    if (showCompareDialog) {
        CompareWarehousesDialog(
            warehouses = whState.warehouses,
            comparisonLabel = uiState.comparisonLabel,
            rows = uiState.comparisonRows,
            onCompare = platformViewModel::compareWarehouses,
            onDismiss = {
                platformViewModel.clearComparison()
                showCompareDialog = false
            }
        )
    }
}

@Composable
private fun StockEntryCard(
    entry: ResolvedStockEntry,
    canTransfer: Boolean,
    onRecordTransaction: () -> Unit,
    onTransfer: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .border(
                    1.dp,
                    if (entry.isLowStock) MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                    else MaterialTheme.colorScheme.outlineVariant,
                    RoundedCornerShape(18.dp)
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(entry.item.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (entry.isLowStock) {
                            Icon(Icons.Outlined.WarningAmber, contentDescription = "مخزون منخفض", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        }
                    }
                    Text(
                        text = entry.locationPath,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (entry.item.sku.isNotBlank() || entry.item.barcode.isNotBlank()) {
                        Text(
                            text = listOfNotNull(
                                entry.item.sku.takeIf { it.isNotBlank() }?.let { "SKU: $it" },
                                entry.item.barcode.takeIf { it.isNotBlank() }?.let { "باركود: $it" }
                            ).joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${entry.balance.onHandQty.cleanQty()} ${entry.item.unit}",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (entry.isLowStock) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "متاح: ${entry.balance.availableQty.cleanQty()}" +
                            if (entry.balance.reservedQty > 0.0) " • محجوز: ${entry.balance.reservedQty.cleanQty()}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onRecordTransaction) {
                    Text("حركة مخزون")
                }
                if (canTransfer) {
                    OutlinedButton(onClick = onTransfer) {
                        Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تحويل")
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateWarehouseDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, WarehouseMode, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(WarehouseMode.PERSONAL) }
    var category by remember { mutableStateOf("") }
    var branch by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إنشاء مخزن / مستودع") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم المخزن") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("warehouse_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == WarehouseMode.PERSONAL,
                        onClick = { mode = WarehouseMode.PERSONAL },
                        label = { Text("شخصي / منزلي") }
                    )
                    FilterChip(
                        selected = mode == WarehouseMode.COMMERCIAL,
                        onClick = { mode = WarehouseMode.COMMERCIAL },
                        label = { Text("تجاري") }
                    )
                }
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("التصنيف (مؤونة، قطع غيار، بضائع)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (mode == WarehouseMode.COMMERCIAL) {
                    OutlinedTextField(value = branch, onValueChange = { branch = it }, label = { Text("الفرع / الموقع") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, mode, category, branch, notes) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_create_warehouse")
            ) { Text("إنشاء") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun AddStorageLocationDialog(
    warehouse: WarehouseEntity,
    existingLocations: List<com.example.data.local.entity.StorageLocationEntity>,
    onDismiss: () -> Unit,
    onConfirm: (StorageLocationType, String, String?, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var locType by remember { mutableStateOf(StorageLocationType.SHELF) }
    var parentId by remember { mutableStateOf<String?>(null) }
    var expandParent by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة موقع داخل ${warehouse.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StorageLocationType.entries.forEach { t ->
                        FilterChip(selected = locType == t, onClick = { locType = t }, label = { Text(t.arabicLabel) })
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم الموقع (مثال: رف A2)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("الرمز (اختياري)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (existingLocations.isNotEmpty()) {
                    OutlinedButton(onClick = { expandParent = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(existingLocations.find { it.id == parentId }?.name ?: "اختيار موقع أب (اختياري)")
                    }
                    DropdownMenu(expanded = expandParent, onDismissRequest = { expandParent = false }) {
                        DropdownMenuItem(text = { Text("مباشرة داخل المخزن") }, onClick = { parentId = null; expandParent = false })
                        existingLocations.forEach { loc ->
                            DropdownMenuItem(text = { Text(loc.name) }, onClick = { parentId = loc.id; expandParent = false })
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onConfirm(locType, name, parentId, code) }, enabled = name.isNotBlank()) { Text("إضافة") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun AddInventoryItemDialog(
    warehouses: List<WarehouseEntity>,
    locations: List<com.example.data.local.entity.StorageLocationEntity>,
    defaultWarehouseId: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String?, Double, String, String, String, String, Double, Double?, Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var whId by remember { mutableStateOf(defaultWarehouseId) }
    var locId by remember { mutableStateOf<String?>(null) }
    var qtyText by remember { mutableStateOf("1") }
    var unit by remember { mutableStateOf("قطعة") }
    var sku by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("عام") }
    var minStockText by remember { mutableStateOf("0") }
    var priceText by remember { mutableStateOf("") }
    var whExpanded by remember { mutableStateOf(false) }

    val selectedWh = warehouses.find { it.id == whId } ?: warehouses.firstOrNull()
    val whLocations = locations.filter { it.warehouseId == selectedWh?.id }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة صنف مخزني") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم الصنف") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("inv_item_name_input"))
                OutlinedButton(onClick = { whExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("المخزن: ${selectedWh?.name.orEmpty()}")
                }
                DropdownMenu(expanded = whExpanded, onDismissRequest = { whExpanded = false }) {
                    warehouses.forEach { w ->
                        DropdownMenuItem(text = { Text(w.name) }, onClick = { whId = w.id; locId = null; whExpanded = false })
                    }
                }
                if (whLocations.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        whLocations.forEach { l ->
                            FilterChip(selected = locId == l.id, onClick = { locId = if (locId == l.id) null else l.id }, label = { Text(l.name) })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = qtyText, onValueChange = { qtyText = it }, label = { Text("الكمية") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("الوحدة") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = sku, onValueChange = { sku = it }, label = { Text("SKU") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = barcode, onValueChange = { barcode = it }, label = { Text("الباركود") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = minStockText, onValueChange = { minStockText = it }, label = { Text("حد التنبيه") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = priceText, onValueChange = { priceText = it }, label = { Text("سعر الوحدة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safeWhId = selectedWh?.id ?: return@Button
                    val isComm = selectedWh.mode == WarehouseMode.COMMERCIAL.name
                    onConfirm(
                        name, safeWhId, locId,
                        qtyText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        unit.ifBlank { "قطعة" }, sku, barcode, category,
                        minStockText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        priceText.toDoubleOrNull(), isComm
                    )
                },
                enabled = name.isNotBlank() && selectedWh != null,
                modifier = Modifier.testTag("confirm_add_inv_item")
            ) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun StockTransactionDialog(
    entry: ResolvedStockEntry,
    onDismiss: () -> Unit,
    onConfirm: (StockTransactionType, Double, String) -> Unit
) {
    val allowedTypes = listOf(
        StockTransactionType.ADD,
        StockTransactionType.ISSUE,
        StockTransactionType.RETURN_IN,
        StockTransactionType.DAMAGE,
        StockTransactionType.EXPIRED,
        StockTransactionType.RESERVE,
        StockTransactionType.UNRESERVE
    )
    var selectedType by remember { mutableStateOf(StockTransactionType.ADD) }
    var qtyText by remember { mutableStateOf("1") }
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("حركة مخزون: ${entry.item.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("الرصيد الحالي: ${entry.balance.onHandQty.cleanQty()} • المتاح: ${entry.balance.availableQty.cleanQty()} ${entry.item.unit}", style = MaterialTheme.typography.bodySmall)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    allowedTypes.forEach { t ->
                        FilterChip(selected = selectedType == t, onClick = { selectedType = t }, label = { Text(t.arabicLabel) })
                    }
                }
                OutlinedTextField(value = qtyText, onValueChange = { qtyText = it }, label = { Text("الكمية") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("السبب / الملاحظة") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedType, qtyText.toDoubleOrNull() ?: 0.0, reason) },
                enabled = (qtyText.toDoubleOrNull() ?: 0.0) > 0.0
            ) { Text("تسجيل الحركة") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun TransferStockDialog(
    entry: ResolvedStockEntry,
    otherWarehouses: List<WarehouseEntity>,
    onDismiss: () -> Unit,
    onConfirm: (String, Double, String) -> Unit
) {
    var targetId by remember { mutableStateOf(otherWarehouses.firstOrNull()?.id.orEmpty()) }
    var qtyText by remember { mutableStateOf("1") }
    var reason by remember { mutableStateOf("تحويل داخلي") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تحويل: ${entry.item.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("من: ${entry.warehouse.name} (المتاح: ${entry.balance.availableQty.cleanQty()})", style = MaterialTheme.typography.bodySmall)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    otherWarehouses.forEach { w ->
                        FilterChip(selected = targetId == w.id, onClick = { targetId = w.id }, label = { Text(w.name) })
                    }
                }
                OutlinedTextField(value = qtyText, onValueChange = { qtyText = it }, label = { Text("الكمية المحولة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("السبب") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(targetId, qtyText.toDoubleOrNull() ?: 0.0, reason) },
                enabled = targetId.isNotBlank() && (qtyText.toDoubleOrNull() ?: 0.0) > 0.0
            ) { Text("تنفيذ التحويل") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun CompareWarehousesDialog(
    warehouses: List<WarehouseEntity>,
    comparisonLabel: String,
    rows: List<com.example.data.repository.WarehouseComparisonRow>,
    onCompare: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var whA by remember { mutableStateOf(warehouses.getOrNull(0)?.id.orEmpty()) }
    var whB by remember { mutableStateOf(warehouses.getOrNull(1)?.id.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("مقارنة بين مستودعين") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("المستودع الأول:", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    warehouses.forEach { w -> FilterChip(selected = whA == w.id, onClick = { whA = w.id }, label = { Text(w.name) }) }
                }
                Text("المستودع الثاني:", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    warehouses.forEach { w -> FilterChip(selected = whB == w.id, onClick = { whB = w.id }, label = { Text(w.name) }) }
                }
                Button(onClick = { onCompare(whA, whB) }, enabled = whA.isNotBlank() && whB.isNotBlank() && whA != whB, modifier = Modifier.fillMaxWidth()) {
                    Text("عرض المقارنة")
                }
                if (comparisonLabel.isNotBlank()) {
                    Text(comparisonLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    rows.forEach { r ->
                        Text("• ${r.itemName}: ${r.warehouseAQty.cleanQty()} مقابل ${r.warehouseBQty.cleanQty()} ${r.unit}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (rows.isEmpty()) Text("لا توجد أصناف مسجلة للمقارنة.", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } }
    )
}

@Composable
internal fun EmptyPlatformCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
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
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

internal fun Double.cleanQty(): String =
    if (this % 1.0 == 0.0) this.toLong().toString() else String.format(java.util.Locale.US, "%.2f", this)
