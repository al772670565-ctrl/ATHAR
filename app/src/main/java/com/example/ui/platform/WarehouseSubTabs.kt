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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.PurchaseStatus
import com.example.data.local.entity.StockCountStatus
import com.example.data.local.entity.StockTransactionType
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatArabicTimestamp
import com.example.ui.viewmodel.WarehouseUiState

@Composable
internal fun PurchasesAndSuppliersTab(
    uiState: WarehouseUiState,
    onCreateSupplier: (String, String, String, String) -> Unit,
    onCreatePurchaseDraft: (String, String?, String, String, Double, Double, String) -> Unit,
    onReceivePurchase: (String) -> Unit
) {
    var showSupplierDialog by remember { mutableStateOf(false) }
    var showPurchaseDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { showSupplierDialog = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                    Text("إضافة مورد")
                }
                FilledTonalButton(
                    onClick = { showPurchaseDialog = true },
                    enabled = uiState.warehouses.isNotEmpty() && uiState.inventoryItems.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("مسودة شراء")
                }
            }
        }

        if (uiState.suppliers.isNotEmpty()) {
            item { SectionHeader(title = "الموردون (${uiState.suppliers.size})") }
            items(uiState.suppliers, key = { it.id }) { s ->
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                            .padding(12.dp)
                    ) {
                        Text(s.name, style = MaterialTheme.typography.titleMedium)
                        val meta = listOf(s.phone, s.email).filter { it.isNotBlank() }.joinToString(" • ")
                        if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        if (uiState.purchases.isEmpty()) {
            item {
                EmptyPlatformCard(
                    icon = Icons.Outlined.LocalShipping,
                    title = "لا توجد أوامر أو فواتير شراء",
                    subtitle = "إنشاء مسودة أو فاتورة شراء لا يغيّر المخزون أبدًا قبل تأكيد الاستلام الفعلي لمنع التكرار."
                )
            }
        } else {
            item { SectionHeader(title = "أوامر الشراء والاستلام (${uiState.purchases.size})") }
            items(uiState.purchases, key = { it.id }) { po ->
                val whName = uiState.warehouses.find { it.id == po.warehouseId }?.name ?: "مخزن"
                val supName = uiState.suppliers.find { it.id == po.supplierId }?.name ?: "بدون مورد"
                val statusLabel = runCatching { PurchaseStatus.valueOf(po.status).arabicLabel }.getOrDefault(po.status)
                val isReceived = po.status == PurchaseStatus.RECEIVED.name
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("فاتورة: ${po.invoiceNumber.ifBlank { po.id }} — $statusLabel", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("$whName • المورد: $supName • الإجمالي: ${po.totalAmount.cleanQty()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (!isReceived) {
                            Button(onClick = { onReceivePurchase(po.id) }, shape = RoundedCornerShape(12.dp)) {
                                Text("تأكيد الاستلام الفعلي وإضافة للمخزون")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSupplierDialog) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSupplierDialog = false },
            title = { Text("إضافة مورد") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم المورد") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("رقم الهاتف") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("البريد الإلكتروني") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = { onCreateSupplier(name, phone, email, ""); showSupplierDialog = false }, enabled = name.isNotBlank()) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { showSupplierDialog = false }) { Text("إلغاء") } }
        )
    }

    if (showPurchaseDialog) {
        var whId by remember { mutableStateOf(uiState.warehouses.firstOrNull()?.id.orEmpty()) }
        var supId by remember { mutableStateOf(uiState.suppliers.firstOrNull()?.id) }
        var itemId by remember { mutableStateOf(uiState.inventoryItems.firstOrNull()?.id.orEmpty()) }
        var invoiceNo by remember { mutableStateOf("") }
        var qtyText by remember { mutableStateOf("10") }
        var priceText by remember { mutableStateOf("0") }
        AlertDialog(
            onDismissRequest = { showPurchaseDialog = false },
            title = { Text("إنشاء مسودة شراء") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = invoiceNo, onValueChange = { invoiceNo = it }, label = { Text("رقم الفاتورة / الطلب") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("المخزن المستلم:", style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        uiState.warehouses.forEach { w -> FilterChip(selected = whId == w.id, onClick = { whId = w.id }, label = { Text(w.name) }) }
                    }
                    Text("الصنف:", style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        uiState.inventoryItems.forEach { item -> FilterChip(selected = itemId == item.id, onClick = { itemId = item.id }, label = { Text(item.name) }) }
                    }
                    if (uiState.suppliers.isNotEmpty()) {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            uiState.suppliers.forEach { s -> FilterChip(selected = supId == s.id, onClick = { supId = s.id }, label = { Text(s.name) }) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = qtyText, onValueChange = { qtyText = it }, label = { Text("الكمية") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = priceText, onValueChange = { priceText = it }, label = { Text("سعر الوحدة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreatePurchaseDraft(whId, supId, invoiceNo, itemId, qtyText.toDoubleOrNull() ?: 0.0, priceText.toDoubleOrNull() ?: 0.0, "")
                        showPurchaseDialog = false
                    },
                    enabled = whId.isNotBlank() && itemId.isNotBlank() && (qtyText.toDoubleOrNull() ?: 0.0) > 0.0
                ) { Text("حفظ المسودة") }
            },
            dismissButton = { TextButton(onClick = { showPurchaseDialog = false }) { Text("إلغاء") } }
        )
    }
}

@Composable
internal fun StockCountsTab(
    uiState: WarehouseUiState,
    onCreateStockCount: (String, String, Map<String, Double>, String) -> Unit,
    onApproveStockCount: (String) -> Unit
) {
    var showCreateCount by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(
                onClick = { showCreateCount = true },
                enabled = uiState.warehouses.isNotEmpty() && uiState.resolvedStock.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Outlined.Checklist, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("بدء جلسة جرد جديدة")
            }
        }
        if (uiState.stockCounts.isEmpty()) {
            item {
                EmptyPlatformCard(
                    icon = Icons.Outlined.Checklist,
                    title = "لا توجد جلسات جرد مسجلة",
                    subtitle = "أدخل الكميات الفعلية لتوليد فروقات الجرد واعتماد التسوية كحركات رسمية موثّقة."
                )
            }
        } else {
            items(uiState.stockCounts, key = { it.id }) { sc ->
                val whName = uiState.warehouses.find { it.id == sc.warehouseId }?.name ?: "مخزن"
                val lines = uiState.stockCountLines.filter { it.stockCountId == sc.id }
                val isApproved = sc.status == StockCountStatus.APPROVED.name
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("${sc.title} ($whName)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${if (isApproved) "معتمد" else "مسودة"} • ${lines.size} صنف • ${formatArabicTimestamp(sc.createdAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        lines.forEach { line ->
                            val itemName = uiState.inventoryItems.find { it.id == line.itemId }?.name ?: line.itemId
                            Text(
                                text = "• $itemName: نظامي ${line.systemQty.cleanQty()} / فعلي ${line.actualQty.cleanQty()} (فرق: ${line.varianceQty.cleanQty()})",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (!isApproved) {
                            Button(onClick = { onApproveStockCount(sc.id) }, shape = RoundedCornerShape(12.dp)) {
                                Text("اعتماد الجرد وتسوية الأرصدة")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateCount) {
        var whId by remember { mutableStateOf(uiState.warehouses.firstOrNull()?.id.orEmpty()) }
        var title by remember { mutableStateOf("جرد دوري") }
        val whEntries = uiState.resolvedStock.filter { it.warehouse.id == whId }
        val inputs = remember(whId) {
            mutableStateMapOf<String, String>().apply {
                whEntries.forEach { put(it.item.id, it.balance.onHandQty.cleanQty()) }
            }
        }
        AlertDialog(
            onDismissRequest = { showCreateCount = false },
            title = { Text("إنشاء جلسة جرد") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان الجرد") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        uiState.warehouses.forEach { w -> FilterChip(selected = whId == w.id, onClick = { whId = w.id }, label = { Text(w.name) }) }
                    }
                    whEntries.take(6).forEach { entry ->
                        OutlinedTextField(
                            value = inputs[entry.item.id] ?: entry.balance.onHandQty.cleanQty(),
                            onValueChange = { inputs[entry.item.id] = it },
                            label = { Text("${entry.item.name} (نظامي: ${entry.balance.onHandQty.cleanQty()})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val map = inputs.mapNotNull { (k, v) -> v.toDoubleOrNull()?.let { k to it } }.toMap()
                        onCreateStockCount(whId, title, map, "")
                        showCreateCount = false
                    },
                    enabled = whEntries.isNotEmpty()
                ) { Text("حفظ الجرد") }
            },
            dismissButton = { TextButton(onClick = { showCreateCount = false }) { Text("إلغاء") } }
        )
    }
}

@Composable
internal fun TransactionsLedgerTab(
    uiState: WarehouseUiState,
    onReverseTransaction: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (uiState.recentTransactions.isEmpty()) {
            item {
                EmptyPlatformCard(
                    icon = Icons.Outlined.History,
                    title = "سجل الحركات فارغ",
                    subtitle = "كل عملية إضافة أو صرف أو تحويل أو جرد تُسجل هنا كقيد محاسبي غير قابل للحذف."
                )
            }
        } else {
            item { SectionHeader(title = "سجل حركات المخزون (غير قابل للحذف)") }
            items(uiState.recentTransactions, key = { it.id }) { tx ->
                val itemName = uiState.inventoryItems.find { it.id == tx.itemId }?.name ?: tx.itemId
                val whName = uiState.warehouses.find { it.id == tx.warehouseId }?.name ?: tx.warehouseId
                val typeLabel = runCatching { StockTransactionType.valueOf(tx.txType).arabicLabel }.getOrDefault(tx.txType)
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("$typeLabel • $itemName", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "$whName • تغيّر: ${if (tx.deltaOnHand >= 0) "+" else ""}${tx.deltaOnHand.cleanQty()} • الرصيد بعد: ${tx.balanceAfterOnHand.cleanQty()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${tx.reason.ifBlank { "بدون ملاحظة" }} • ${formatArabicTimestamp(tx.createdAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (tx.reversalOfTransactionId == null) {
                            OutlinedButton(onClick = { onReverseTransaction(tx.id) }) {
                                Icon(Icons.Outlined.Undo, contentDescription = "عكس الحركة")
                            }
                        }
                    }
                }
            }
        }
    }
}
