package com.example.ui.platform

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Chair
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Schedule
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AssetStatus
import com.example.data.local.entity.MaintenancePriority
import com.example.data.local.entity.MaintenanceStatus
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatArabicTimestamp
import com.example.ui.viewmodel.PlatformUiState
import com.example.ui.viewmodel.PlatformViewModel

@Composable
fun AssetsScreen(
    uiState: PlatformUiState,
    platformViewModel: PlatformViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val assets = uiState.operations.assets
    val history = uiState.operations.assetHistory
    var showCreateDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("assets_back_button")) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "رجوع")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("الأصول الثابتة والأجهزة", style = MaterialTheme.typography.titleLarge)
                Text(
                    "منفصلة عن المخزون الاستهلاكي • ${assets.size} أصل",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { showCreateDialog = true }, modifier = Modifier.testTag("assets_add_button")) {
                Icon(Icons.Outlined.Add, contentDescription = "إضافة أصل")
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (assets.isEmpty()) {
                item {
                    EmptyPlatformCard(
                        icon = Icons.Outlined.Chair,
                        title = "لا توجد أصول ثابتة مسجلة",
                        subtitle = "سجّل الأثاث والأجهزة والمعدات مع الرقم التسلسلي والضمان وتاريخ الصيانة."
                    )
                }
            } else {
                items(assets, key = { it.id }) { asset ->
                    val statusEnum = runCatching { AssetStatus.valueOf(asset.status) }.getOrDefault(AssetStatus.ACTIVE)
                    val assetHist = history.filter { it.assetId == asset.id }.take(2)
                    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Chair, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(asset.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "${asset.assetType} • ${asset.locationLabel.ifBlank { "بدون موقع محدد" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { platformViewModel.deleteAsset(asset.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف الأصل")
                                }
                            }
                            val meta = buildList {
                                if (asset.serialNumber.isNotBlank()) add("S/N: ${asset.serialNumber}")
                                asset.recordedPrice?.let { add("السعر المسجل: ${it.cleanQty()}") }
                                asset.warrantyEndDate?.let { add("نهاية الضمان: ${formatArabicTimestamp(it)}") }
                            }.joinToString(" • ")
                            if (meta.isNotBlank()) {
                                Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                            }
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AssetStatus.entries.forEach { st ->
                                    FilterChip(
                                        selected = statusEnum == st,
                                        onClick = { platformViewModel.updateAssetStatus(asset.id, st) },
                                        label = { Text(st.arabicLabel) }
                                    )
                                }
                            }
                            if (assetHist.isNotEmpty()) {
                                assetHist.forEach { h ->
                                    Text("• ${h.note.ifBlank { h.actionType }} (${formatArabicTimestamp(h.createdAt)})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("أجهزة كهربائية") }
        var serial by remember { mutableStateOf("") }
        var location by remember { mutableStateOf("") }
        var priceText by remember { mutableStateOf("") }
        var warrantyDaysText by remember { mutableStateOf("365") }
        var provider by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("تسجيل أصل ثابت جديد") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم الأصل / الجهاز") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("asset_name_input"))
                    OutlinedTextField(value = type, onValueChange = { type = it }, label = { Text("النوع (أثاث، تكييف، حاسوب)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = serial, onValueChange = { serial = it }, label = { Text("الرقم التسلسلي") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("الموقع الحالي") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = priceText, onValueChange = { priceText = it }, label = { Text("السعر") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = warrantyDaysText, onValueChange = { warrantyDaysText = it }, label = { Text("أيام الضمان") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = provider, onValueChange = { provider = it }, label = { Text("جهة الضمان") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        platformViewModel.createAsset(
                            name = name,
                            assetType = type,
                            serialNumber = serial,
                            locationLabel = location,
                            recordedPrice = priceText.toDoubleOrNull(),
                            warrantyProvider = provider,
                            warrantyDaysFromNow = warrantyDaysText.toIntOrNull()
                        )
                        showCreateDialog = false
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.testTag("confirm_create_asset")
                ) { Text("حفظ الأصل") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("إلغاء") } }
        )
    }
}

@Composable
fun MaintenanceScreen(
    uiState: PlatformUiState,
    platformViewModel: PlatformViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ops = uiState.operations
    val stock = uiState.warehouse.resolvedStock
    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("maintenance_back_button")) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "رجوع")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("الصيانة والأعطال", style = MaterialTheme.typography.titleLarge)
                Text(
                    "${ops.maintenanceRecords.size} بلاغ • ${ops.maintenanceSchedules.size} جدولة وقائية",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = { if (selectedTab == 0) showCreateDialog = true else showScheduleDialog = true },
                modifier = Modifier.testTag("maintenance_add_button")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "إضافة صيانة")
            }
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("البلاغات والأعطال") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("الصيانة الوقائية") })
        }

        when (selectedTab) {
            0 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (ops.maintenanceRecords.isEmpty()) {
                    item {
                        EmptyPlatformCard(
                            icon = Icons.Outlined.Build,
                            title = "لا توجد بلاغات صيانة",
                            subtitle = "افتح طلب صيانة واربطه بأصل أو قطعة غيار تُصرف تلقائيًا من المخزون."
                        )
                    }
                } else {
                    items(ops.maintenanceRecords, key = { it.id }) { m ->
                        val statusEnum = runCatching { MaintenanceStatus.valueOf(m.status) }.getOrDefault(MaintenanceStatus.OPEN)
                        val priorityLabel = runCatching { MaintenancePriority.valueOf(m.priority).arabicLabel }.getOrDefault(m.priority)
                        val assetName = ops.assets.find { it.id == m.assetId }?.name
                        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(m.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "الأولوية: $priorityLabel • التكلفة المسجلة: ${m.recordedCost.cleanQty()}" +
                                        (assetName?.let { " • الأصل: $it" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (m.sparePartQty > 0.0) {
                                    Text("تم صرف ${m.sparePartQty.cleanQty()} قطعة غيار من المخزون.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MaintenanceStatus.entries.forEach { st ->
                                        FilterChip(
                                            selected = statusEnum == st,
                                            onClick = { platformViewModel.updateMaintenanceStatus(m.id, st) },
                                            label = { Text(st.arabicLabel) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    FilledTonalButton(onClick = { showScheduleDialog = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إضافة جدولة دورية")
                    }
                }
                if (ops.maintenanceSchedules.isEmpty()) {
                    item {
                        EmptyPlatformCard(
                            icon = Icons.Outlined.Schedule,
                            title = "لا توجد جداول صيانة وقائية",
                            subtitle = "جدول تنظيف الفلاتر أو فحص المكيفات والمعدات بشكل دوري."
                        )
                    }
                } else {
                    items(ops.maintenanceSchedules, key = { it.id }) { sch ->
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                                    .padding(14.dp)
                            ) {
                                Text(sch.title, style = MaterialTheme.typography.titleMedium)
                                Text("كل ${sch.intervalDays} يوم • الموعد القادم: ${formatArabicTimestamp(sch.nextDueAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var tech by remember { mutableStateOf("") }
        var costText by remember { mutableStateOf("0") }
        var priority by remember { mutableStateOf(MaintenancePriority.MEDIUM) }
        var selectedAssetId by remember { mutableStateOf<String?>(null) }
        var spareStockKey by remember { mutableStateOf<String?>(null) }
        var spareQtyText by remember { mutableStateOf("1") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("بلاغ عطل / طلب صيانة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان العطل") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("الوصف") }, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MaintenancePriority.entries.forEach { p ->
                            FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.arabicLabel) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = tech, onValueChange = { tech = it }, label = { Text("الفني") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = costText, onValueChange = { costText = it }, label = { Text("التكلفة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                    if (ops.assets.isNotEmpty()) {
                        Text("الأصل المرتبط (اختياري):", style = MaterialTheme.typography.labelMedium)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ops.assets.take(6).forEach { a ->
                                FilterChip(selected = selectedAssetId == a.id, onClick = { selectedAssetId = if (selectedAssetId == a.id) null else a.id }, label = { Text(a.name) })
                            }
                        }
                    }
                    if (stock.isNotEmpty()) {
                        Text("صرف قطعة غيار من المخزون (اختياري):", style = MaterialTheme.typography.labelMedium)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            stock.take(6).forEach { s ->
                                FilterChip(selected = spareStockKey == s.balance.id, onClick = { spareStockKey = if (spareStockKey == s.balance.id) null else s.balance.id }, label = { Text("${s.item.name} (${s.balance.availableQty.cleanQty()})") })
                            }
                        }
                        if (spareStockKey != null) {
                            OutlinedTextField(value = spareQtyText, onValueChange = { spareQtyText = it }, label = { Text("كمية القطعة المصروفة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val spareEntry = stock.find { it.balance.id == spareStockKey }
                        platformViewModel.createMaintenanceRecord(
                            title = title,
                            description = desc,
                            assetId = selectedAssetId,
                            priority = priority,
                            technicianName = tech,
                            recordedCost = costText.toDoubleOrNull() ?: 0.0,
                            sparePartItemId = spareEntry?.item?.id,
                            sparePartWarehouseId = spareEntry?.warehouse?.id,
                            sparePartQty = if (spareEntry != null) spareQtyText.toDoubleOrNull() ?: 0.0 else 0.0
                        )
                        showCreateDialog = false
                    },
                    enabled = title.isNotBlank()
                ) { Text("حفظ البلاغ") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("إلغاء") } }
        )
    }

    if (showScheduleDialog) {
        var title by remember { mutableStateOf("") }
        var daysText by remember { mutableStateOf("90") }
        AlertDialog(
            onDismissRequest = { showScheduleDialog = false },
            title = { Text("جدولة صيانة وقائية") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان الصيانة الدورية") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = daysText, onValueChange = { daysText = it }, label = { Text("كل كم يوم؟") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = { platformViewModel.addMaintenanceSchedule(title, daysText.toIntOrNull() ?: 90); showScheduleDialog = false }, enabled = title.isNotBlank()) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { showScheduleDialog = false }) { Text("إلغاء") } }
        )
    }
}
