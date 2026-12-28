package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AtharContainer
import com.example.data.local.entity.AssetEntity
import com.example.data.local.entity.AssetHistoryEntity
import com.example.data.local.entity.AssetStatus
import com.example.data.local.entity.AuditLogEntity
import com.example.data.local.entity.DocumentEntity
import com.example.data.local.entity.DocumentLinkEntity
import com.example.data.local.entity.DocumentType
import com.example.data.local.entity.InventoryItemEntity
import com.example.data.local.entity.MaintenancePriority
import com.example.data.local.entity.MaintenanceRecordEntity
import com.example.data.local.entity.MaintenanceScheduleEntity
import com.example.data.local.entity.MaintenanceStatus
import com.example.data.local.entity.ProjectEntity
import com.example.data.local.entity.ProjectTaskEntity
import com.example.data.local.entity.PurchaseLineEntity
import com.example.data.local.entity.PurchaseRecordEntity
import com.example.data.local.entity.StockBalanceEntity
import com.example.data.local.entity.StockCountEntity
import com.example.data.local.entity.StockCountLineEntity
import com.example.data.local.entity.StockTransactionEntity
import com.example.data.local.entity.StockTransactionType
import com.example.data.local.entity.StorageLocationEntity
import com.example.data.local.entity.StorageLocationType
import com.example.data.local.entity.SupplierEntity
import com.example.data.local.entity.WarehouseEntity
import com.example.data.local.entity.WarehouseMode
import com.example.data.repository.OperationsRepository
import com.example.data.repository.PlatformReportSummary
import com.example.data.repository.ResolvedStockEntry
import com.example.data.repository.WarehouseComparisonRow
import com.example.data.repository.WarehouseRepository
import com.example.data.storage.LocalDocumentManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WarehouseUiState(
    val warehouses: List<WarehouseEntity> = emptyList(),
    val locations: List<StorageLocationEntity> = emptyList(),
    val inventoryItems: List<InventoryItemEntity> = emptyList(),
    val balances: List<StockBalanceEntity> = emptyList(),
    val resolvedStock: List<ResolvedStockEntry> = emptyList(),
    val recentTransactions: List<StockTransactionEntity> = emptyList(),
    val stockCounts: List<StockCountEntity> = emptyList(),
    val stockCountLines: List<StockCountLineEntity> = emptyList(),
    val suppliers: List<SupplierEntity> = emptyList(),
    val purchases: List<PurchaseRecordEntity> = emptyList(),
    val purchaseLines: List<PurchaseLineEntity> = emptyList()
)

data class OperationsUiState(
    val assets: List<AssetEntity> = emptyList(),
    val assetHistory: List<AssetHistoryEntity> = emptyList(),
    val maintenanceRecords: List<MaintenanceRecordEntity> = emptyList(),
    val maintenanceSchedules: List<MaintenanceScheduleEntity> = emptyList(),
    val documents: List<DocumentEntity> = emptyList(),
    val documentLinks: List<DocumentLinkEntity> = emptyList(),
    val projects: List<ProjectEntity> = emptyList(),
    val tasks: List<ProjectTaskEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList()
)

data class PlatformUiState(
    val warehouse: WarehouseUiState = WarehouseUiState(),
    val operations: OperationsUiState = OperationsUiState(),
    val reportSummary: PlatformReportSummary? = null,
    val comparisonRows: List<WarehouseComparisonRow> = emptyList(),
    val comparisonLabel: String = ""
)

class PlatformViewModel(
    private val warehouseRepository: WarehouseRepository,
    private val operationsRepository: OperationsRepository,
    private val documentManager: LocalDocumentManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlatformUiState())
    val uiState: StateFlow<PlatformUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        observeWarehouseState()
        observeOperationsState()
        refreshReportSummary()
    }

    private fun observeWarehouseState() {
        viewModelScope.launch {
            val baseA = combine(
                warehouseRepository.warehousesFlow,
                warehouseRepository.locationsFlow,
                warehouseRepository.inventoryItemsFlow,
                warehouseRepository.stockBalancesFlow,
                warehouseRepository.resolvedStockFlow
            ) { whs, locs, items, balances, resolved ->
                WarehouseUiState(
                    warehouses = whs,
                    locations = locs,
                    inventoryItems = items,
                    balances = balances,
                    resolvedStock = resolved
                )
            }
            val baseB = combine(
                warehouseRepository.recentTransactionsFlow,
                warehouseRepository.stockCountsFlow,
                warehouseRepository.stockCountLinesFlow,
                warehouseRepository.suppliersFlow,
                warehouseRepository.purchasesFlow
            ) { txs, counts, countLines, suppliers, purchases ->
                Triple(txs, counts to countLines, suppliers to purchases)
            }
            combine(baseA, baseB, warehouseRepository.purchaseLinesFlow) { a, b, purchaseLines ->
                a.copy(
                    recentTransactions = b.first,
                    stockCounts = b.second.first,
                    stockCountLines = b.second.second,
                    suppliers = b.third.first,
                    purchases = b.third.second,
                    purchaseLines = purchaseLines
                )
            }.collect { whState ->
                _uiState.update { it.copy(warehouse = whState) }
                refreshReportSummary()
            }
        }
    }

    private fun observeOperationsState() {
        viewModelScope.launch {
            val partA = combine(
                operationsRepository.assetsFlow,
                operationsRepository.assetHistoryFlow,
                operationsRepository.maintenanceRecordsFlow,
                operationsRepository.maintenanceSchedulesFlow
            ) { assets, history, mnt, schedules ->
                OperationsUiState(
                    assets = assets,
                    assetHistory = history,
                    maintenanceRecords = mnt,
                    maintenanceSchedules = schedules
                )
            }
            val partB = combine(
                operationsRepository.documentsFlow,
                operationsRepository.documentLinksFlow,
                operationsRepository.projectsFlow,
                operationsRepository.tasksFlow,
                operationsRepository.auditLogsFlow
            ) { docs, links, projects, tasks, logs ->
                Pair(docs to links, Triple(projects, tasks, logs))
            }
            combine(partA, partB) { a, b ->
                a.copy(
                    documents = b.first.first,
                    documentLinks = b.first.second,
                    projects = b.second.first,
                    tasks = b.second.second,
                    auditLogs = b.second.third
                )
            }.collect { opsState ->
                _uiState.update { it.copy(operations = opsState) }
                refreshReportSummary()
            }
        }
    }

    fun refreshReportSummary() {
        viewModelScope.launch {
            runCatching { operationsRepository.generateReportSummary() }
                .onSuccess { summary -> _uiState.update { it.copy(reportSummary = summary) } }
        }
    }

    private fun launchSafe(successMsg: String? = null, block: suspend () -> Unit) {
        viewModelScope.launch {
            runCatching { block() }
                .onSuccess { if (successMsg != null) _messages.emit(successMsg) }
                .onFailure { err ->
                    _messages.emit(err.message?.takeIf { it.isNotBlank() } ?: "تعذّر تنفيذ العملية")
                }
        }
    }

    // ---- Warehouses & Locations ----
    fun createWarehouse(
        name: String,
        mode: WarehouseMode,
        categoryLabel: String = "",
        branchName: String = "",
        notes: String = ""
    ) = launchSafe("تم إنشاء ${mode.arabicLabel}") {
        require(name.isNotBlank()) { "يرجى إدخال اسم المخزن" }
        warehouseRepository.createWarehouse(
            name = name,
            mode = mode,
            categoryLabel = categoryLabel,
            branchName = branchName,
            notes = notes
        )
    }

    fun deleteWarehouse(warehouseId: String) = launchSafe("تم حذف المخزن") {
        warehouseRepository.deleteWarehouse(warehouseId)
    }

    fun addStorageLocation(
        warehouseId: String,
        locationType: StorageLocationType,
        name: String,
        parentLocationId: String? = null,
        code: String = ""
    ) = launchSafe("تمت إضافة موقع التخزين") {
        require(name.isNotBlank()) { "يرجى إدخال اسم الموقع" }
        warehouseRepository.addStorageLocation(warehouseId, locationType, name, parentLocationId, code)
    }

    // ---- Inventory & Stock Ledger ----
    fun addInventoryItem(
        name: String,
        warehouseId: String,
        locationId: String? = null,
        initialQty: Double,
        unit: String,
        sku: String = "",
        barcode: String = "",
        categoryName: String = "عام",
        minStock: Double = 0.0,
        unitPrice: Double? = null,
        expiryDate: Long? = null,
        isCommercial: Boolean = false
    ) = launchSafe("تمت إضافة الصنف وتسجيل الرصيد الافتتاحي") {
        warehouseRepository.createInventoryItemWithInitialStock(
            name = name,
            warehouseId = warehouseId,
            initialQty = initialQty,
            locationId = locationId,
            sku = sku,
            barcode = barcode,
            categoryName = categoryName,
            unit = unit,
            minStock = minStock,
            unitPrice = unitPrice,
            expiryDate = expiryDate,
            isCommercial = isCommercial
        )
    }

    fun recordStockTransaction(
        itemId: String,
        warehouseId: String,
        txType: StockTransactionType,
        quantity: Double,
        reason: String
    ) = launchSafe("تم تسجيل حركة ${txType.arabicLabel}") {
        warehouseRepository.recordStockTransaction(
            itemId = itemId,
            warehouseId = warehouseId,
            txType = txType,
            quantity = quantity,
            reason = reason
        )
    }

    fun transferStock(
        itemId: String,
        fromWarehouseId: String,
        toWarehouseId: String,
        quantity: Double,
        reason: String
    ) = launchSafe("تم التحويل بين المستودعين بنجاح") {
        warehouseRepository.transferStock(itemId, fromWarehouseId, toWarehouseId, quantity, reason = reason)
    }

    fun reverseTransaction(transactionId: String) = launchSafe("تم عكس الحركة دون حذف السجل") {
        warehouseRepository.reverseTransaction(transactionId)
    }

    fun compareWarehouses(warehouseAId: String, warehouseBId: String) {
        viewModelScope.launch {
            runCatching {
                val whs = _uiState.value.warehouse.warehouses
                val nameA = whs.find { it.id == warehouseAId }?.name ?: "مخزن أ"
                val nameB = whs.find { it.id == warehouseBId }?.name ?: "مخزن ب"
                val rows = warehouseRepository.compareWarehouses(warehouseAId, warehouseBId)
                _uiState.update { it.copy(comparisonRows = rows, comparisonLabel = "$nameA ↔ $nameB") }
            }.onFailure { err ->
                _messages.emit(err.message ?: "تعذّرت مقارنة المستودعين")
            }
        }
    }

    fun clearComparison() {
        _uiState.update { it.copy(comparisonRows = emptyList(), comparisonLabel = "") }
    }

    // ---- Suppliers & Purchases ----
    fun createSupplier(name: String, phone: String = "", email: String = "", notes: String = "") =
        launchSafe("تمت إضافة المورد") {
            warehouseRepository.createSupplier(name, phone, email, notes = notes)
        }

    fun createPurchaseDraft(
        warehouseId: String,
        supplierId: String?,
        invoiceNumber: String,
        itemId: String,
        qty: Double,
        unitPrice: Double,
        notes: String = ""
    ) = launchSafe("تم حفظ مسودة الشراء (لا يتغير المخزون قبل الاستلام)") {
        require(qty > 0.0) { "الكمية المطلوبة يجب أن تكون أكبر من صفر" }
        warehouseRepository.createPurchaseOrderDraft(
            warehouseId = warehouseId,
            supplierId = supplierId,
            invoiceNumber = invoiceNumber,
            lines = listOf(Triple(itemId, qty, unitPrice.coerceAtLeast(0.0))),
            notes = notes
        )
    }

    fun receivePurchase(purchaseId: String) = launchSafe("تم استلام المشتريات وإضافتها للمخزون") {
        warehouseRepository.receivePurchase(purchaseId)
    }

    // ---- Stock Counts ----
    fun createStockCount(warehouseId: String, title: String, actualCounts: Map<String, Double>, notes: String = "") =
        launchSafe("تم إنشاء مسودة الجرد") {
            require(actualCounts.isNotEmpty()) { "أدخل صنفًا واحدًا على الأقل للجرد" }
            warehouseRepository.createStockCount(warehouseId, title, actualCounts, isPartial = true, notes = notes)
        }

    fun approveStockCount(stockCountId: String) = launchSafe("تم اعتماد الجرد وتسوية الفروقات") {
        warehouseRepository.approveStockCount(stockCountId)
    }

    // ---- Assets ----
    fun createAsset(
        name: String,
        assetType: String,
        serialNumber: String = "",
        locationLabel: String = "",
        recordedPrice: Double? = null,
        warrantyProvider: String = "",
        warrantyDaysFromNow: Int? = null,
        notes: String = ""
    ) = launchSafe("تم تسجيل الأصل الثابت") {
        val warrantyEnd = warrantyDaysFromNow?.takeIf { it > 0 }?.let {
            System.currentTimeMillis() + it.toLong() * 24L * 3600L * 1000L
        }
        operationsRepository.createAsset(
            name = name,
            assetType = assetType,
            serialNumber = serialNumber,
            locationLabel = locationLabel,
            recordedPrice = recordedPrice,
            warrantyProvider = warrantyProvider,
            warrantyEndDate = warrantyEnd,
            notes = notes
        )
    }

    fun updateAssetStatus(assetId: String, status: AssetStatus) = launchSafe("تم تحديث حالة الأصل") {
        operationsRepository.updateAssetStatus(assetId, status, "تحديث من شاشة الأصول")
    }

    fun deleteAsset(assetId: String) = launchSafe("تم حذف الأصل") {
        operationsRepository.deleteAsset(assetId)
    }

    // ---- Maintenance ----
    fun createMaintenanceRecord(
        title: String,
        description: String = "",
        assetId: String? = null,
        priority: MaintenancePriority = MaintenancePriority.MEDIUM,
        technicianName: String = "",
        recordedCost: Double = 0.0,
        sparePartItemId: String? = null,
        sparePartWarehouseId: String? = null,
        sparePartQty: Double = 0.0
    ) = launchSafe(
        if (sparePartItemId != null && sparePartQty > 0.0)
            "تم فتح طلب الصيانة وصرف قطعة الغيار من المخزون"
        else "تم فتح طلب الصيانة"
    ) {
        operationsRepository.createMaintenanceRecord(
            title = title,
            description = description,
            assetId = assetId,
            priority = priority,
            technicianName = technicianName,
            recordedCost = recordedCost,
            sparePartItemId = sparePartItemId,
            sparePartWarehouseId = sparePartWarehouseId,
            sparePartQty = sparePartQty
        )
    }

    fun updateMaintenanceStatus(recordId: String, status: MaintenanceStatus) = launchSafe("تم تحديث حالة الصيانة") {
        operationsRepository.updateMaintenanceStatus(recordId, status)
    }

    fun addMaintenanceSchedule(title: String, intervalDays: Int, assetId: String? = null) =
        launchSafe("تمت جدولة الصيانة الوقائية") {
            require(title.isNotBlank()) { "عنوان الجدولة مطلوب" }
            operationsRepository.addMaintenanceSchedule(title, intervalDays, assetId)
        }

    // ---- Documents ----
    fun importAndSaveDocument(
        uri: Uri,
        title: String,
        docType: DocumentType,
        notes: String = "",
        linkTargetType: String? = null,
        linkTargetId: String? = null
    ) = launchSafe("تم حفظ المستند محليًا") {
        val imported = documentManager.importDocumentFromUri(uri)
            ?: throw IllegalStateException("تعذّرت قراءة الملف المختار")
        operationsRepository.saveDocument(
            title = title.ifBlank { imported.displayName },
            docType = docType,
            filePath = imported.filePath,
            mimeType = imported.mimeType,
            fileSizeBytes = imported.sizeBytes,
            notes = notes,
            linkTargetType = linkTargetType,
            linkTargetId = linkTargetId
        )
    }

    fun deleteDocument(doc: DocumentEntity) = launchSafe("تم حذف المستند") {
        documentManager.deleteDocumentFile(doc.filePath)
        operationsRepository.deleteDocument(doc.id)
    }

    // ---- Projects & Tasks ----
    fun createProject(name: String, description: String = "", dueDaysFromNow: Int? = null) =
        launchSafe("تم إنشاء المشروع") {
            val due = dueDaysFromNow?.takeIf { it > 0 }?.let {
                System.currentTimeMillis() + it.toLong() * 24L * 3600L * 1000L
            }
            operationsRepository.createProject(name, description, dueDate = due)
        }

    fun addTask(projectId: String, title: String, priority: MaintenancePriority = MaintenancePriority.MEDIUM, dueDaysFromNow: Int? = null) =
        launchSafe("تمت إضافة المهمة") {
            val due = dueDaysFromNow?.takeIf { it > 0 }?.let {
                System.currentTimeMillis() + it.toLong() * 24L * 3600L * 1000L
            }
            operationsRepository.addTask(projectId, title, priority = priority, dueDate = due)
        }

    fun toggleTaskCompleted(task: ProjectTaskEntity, completed: Boolean) = launchSafe {
        operationsRepository.setTaskCompleted(task, completed)
    }

    fun deleteProject(projectId: String) = launchSafe("تم حذف المشروع") {
        operationsRepository.deleteProject(projectId)
    }

    class Factory(private val container: AtharContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PlatformViewModel(
                warehouseRepository = container.warehouseRepository,
                operationsRepository = container.operationsRepository,
                documentManager = container.documentManager
            ) as T
        }
    }
}
