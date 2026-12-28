package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AtharDatabase
import com.example.data.local.entity.AuditLogEntity
import com.example.data.local.entity.InventoryItemEntity
import com.example.data.local.entity.PurchaseLineEntity
import com.example.data.local.entity.PurchaseRecordEntity
import com.example.data.local.entity.PurchaseStatus
import com.example.data.local.entity.StockBalanceEntity
import com.example.data.local.entity.StockCountEntity
import com.example.data.local.entity.StockCountLineEntity
import com.example.data.local.entity.StockCountStatus
import com.example.data.local.entity.StockTransactionEntity
import com.example.data.local.entity.StockTransactionType
import com.example.data.local.entity.StorageLocationEntity
import com.example.data.local.entity.StorageLocationType
import com.example.data.local.entity.SupplierEntity
import com.example.data.local.entity.WarehouseEntity
import com.example.data.local.entity.WarehouseMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.UUID
import kotlin.math.abs

data class ResolvedStockEntry(
    val balance: StockBalanceEntity,
    val item: InventoryItemEntity,
    val warehouse: WarehouseEntity,
    val locationPath: String
) {
    val isLowStock: Boolean get() = item.minStock > 0.0 && balance.availableQty <= item.minStock
}

data class WarehouseComparisonRow(
    val itemName: String,
    val unit: String,
    val warehouseAQty: Double,
    val warehouseBQty: Double
)

class WarehouseRepository(private val database: AtharDatabase) {
    private val dao = database.warehouseDao()
    private val opsDao = database.operationsDao()

    val warehousesFlow: Flow<List<WarehouseEntity>> = dao.observeAllWarehouses()
    val locationsFlow: Flow<List<StorageLocationEntity>> = dao.observeAllLocations()
    val inventoryItemsFlow: Flow<List<InventoryItemEntity>> = dao.observeAllInventoryItems()
    val stockBalancesFlow: Flow<List<StockBalanceEntity>> = dao.observeAllStockBalances()
    val recentTransactionsFlow: Flow<List<StockTransactionEntity>> = dao.observeRecentTransactions()
    val stockCountsFlow: Flow<List<StockCountEntity>> = dao.observeAllStockCounts()
    val stockCountLinesFlow: Flow<List<StockCountLineEntity>> = dao.observeAllStockCountLines()
    val suppliersFlow: Flow<List<SupplierEntity>> = dao.observeAllSuppliers()
    val purchasesFlow: Flow<List<PurchaseRecordEntity>> = dao.observeAllPurchases()
    val purchaseLinesFlow: Flow<List<PurchaseLineEntity>> = dao.observeAllPurchaseLines()

    val resolvedStockFlow: Flow<List<ResolvedStockEntry>> = combine(
        stockBalancesFlow,
        inventoryItemsFlow,
        warehousesFlow,
        locationsFlow
    ) { balances, items, warehouses, locations ->
        val itemMap = items.associateBy { it.id }
        val whMap = warehouses.associateBy { it.id }
        val locMap = locations.associateBy { it.id }
        balances.mapNotNull { bal ->
            val item = itemMap[bal.itemId] ?: return@mapNotNull null
            val wh = whMap[bal.warehouseId] ?: return@mapNotNull null
            ResolvedStockEntry(
                balance = bal,
                item = item,
                warehouse = wh,
                locationPath = buildLocationPath(wh.name, bal.locationId, locMap)
            )
        }
    }

    suspend fun createWarehouse(
        name: String,
        mode: WarehouseMode,
        categoryLabel: String = "",
        propertyId: String? = null,
        roomId: String? = null,
        branchName: String = "",
        description: String = "",
        notes: String = "",
        actor: String = "USER"
    ): WarehouseEntity {
        val now = System.currentTimeMillis()
        val wh = WarehouseEntity(
            id = "wh_${UUID.randomUUID().toString().take(10)}",
            name = name.trim(),
            mode = mode.name,
            categoryLabel = categoryLabel.trim(),
            propertyId = propertyId,
            roomId = roomId,
            branchName = branchName.trim(),
            description = description.trim(),
            notes = notes.trim(),
            createdAt = now,
            updatedAt = now
        )
        database.withTransaction {
            dao.upsertWarehouse(wh)
            logAudit("WAREHOUSE", wh.id, "CREATE", "إنشاء ${mode.arabicLabel}: ${wh.name}", actor)
        }
        return wh
    }

    suspend fun deleteWarehouse(warehouseId: String) {
        database.withTransaction {
            dao.deleteWarehouseById(warehouseId)
            logAudit("WAREHOUSE", warehouseId, "DELETE", "حذف مخزن", "USER")
        }
    }

    suspend fun addStorageLocation(
        warehouseId: String,
        locationType: StorageLocationType,
        name: String,
        parentLocationId: String? = null,
        code: String = ""
    ): StorageLocationEntity {
        val loc = StorageLocationEntity(
            id = "loc_${UUID.randomUUID().toString().take(10)}",
            warehouseId = warehouseId,
            parentLocationId = parentLocationId,
            locationType = locationType.name,
            name = name.trim(),
            code = code.trim()
        )
        dao.upsertLocation(loc)
        return loc
    }

    suspend fun createInventoryItemWithInitialStock(
        name: String,
        warehouseId: String,
        initialQty: Double = 0.0,
        locationId: String? = null,
        sku: String = "",
        barcode: String = "",
        qrCode: String = "",
        categoryName: String = "عام",
        unit: String = "قطعة",
        description: String = "",
        condition: String = "جيد",
        minStock: Double = 0.0,
        maxStock: Double? = null,
        unitPrice: Double? = null,
        expiryDate: Long? = null,
        warrantyEndDate: Long? = null,
        serialNumber: String = "",
        batchNumber: String = "",
        notes: String = "",
        isCommercial: Boolean = false,
        actor: String = "USER"
    ): InventoryItemEntity {
        require(name.isNotBlank()) { "اسم الصنف مطلوب" }
        require(initialQty >= 0.0) { "الكمية الابتدائية لا يمكن أن تكون سالبة" }
        val now = System.currentTimeMillis()
        val item = InventoryItemEntity(
            id = "inv_${UUID.randomUUID().toString().take(10)}",
            name = name.trim(),
            sku = sku.trim(),
            barcode = barcode.trim(),
            qrCode = qrCode.trim(),
            categoryName = categoryName.trim().ifBlank { "عام" },
            unit = unit.trim().ifBlank { "قطعة" },
            description = description.trim(),
            condition = condition.trim().ifBlank { "جيد" },
            minStock = minStock.coerceAtLeast(0.0),
            maxStock = maxStock,
            unitPrice = unitPrice,
            expiryDate = expiryDate,
            warrantyEndDate = warrantyEndDate,
            serialNumber = serialNumber.trim(),
            batchNumber = batchNumber.trim(),
            notes = notes.trim(),
            isCommercial = isCommercial,
            createdAt = now,
            updatedAt = now
        )
        database.withTransaction {
            dao.upsertInventoryItem(item)
            if (initialQty > 0.0) {
                recordStockTransactionInternal(
                    itemId = item.id,
                    warehouseId = warehouseId,
                    txType = StockTransactionType.ADD,
                    quantity = initialQty,
                    locationId = locationId,
                    idempotencyKey = "init_${item.id}_$warehouseId",
                    reason = "رصيد افتتاحي عند إنشاء الصنف",
                    actor = actor
                )
            } else {
                dao.upsertStockBalance(
                    StockBalanceEntity(
                        id = "bal_${item.id}_$warehouseId",
                        itemId = item.id,
                        warehouseId = warehouseId,
                        locationId = locationId,
                        onHandQty = 0.0,
                        reservedQty = 0.0,
                        updatedAt = now
                    )
                )
            }
            logAudit("INVENTORY_ITEM", item.id, "CREATE", "إضافة صنف: ${item.name}", actor)
        }
        return item
    }

    /**
     * Mandatory transactional stock ledger engine.
     * - Prevents direct balance edits without a documented transaction.
     * - Enforces idempotency so retries never double-post.
     * - Prevents unauthorized negative stock.
     */
    suspend fun recordStockTransaction(
        itemId: String,
        warehouseId: String,
        txType: StockTransactionType,
        quantity: Double,
        locationId: String? = null,
        idempotencyKey: String = "tx_${UUID.randomUUID()}",
        referenceId: String? = null,
        referenceType: String? = null,
        relatedWarehouseId: String? = null,
        signedCountDeltaOverride: Double? = null,
        reversalOfTransactionId: String? = null,
        reason: String = "",
        actor: String = "USER"
    ): StockTransactionEntity {
        return database.withTransaction {
            recordStockTransactionInternal(
                itemId = itemId,
                warehouseId = warehouseId,
                txType = txType,
                quantity = quantity,
                locationId = locationId,
                idempotencyKey = idempotencyKey,
                referenceId = referenceId,
                referenceType = referenceType,
                relatedWarehouseId = relatedWarehouseId,
                signedCountDeltaOverride = signedCountDeltaOverride,
                reversalOfTransactionId = reversalOfTransactionId,
                reason = reason,
                actor = actor
            )
        }
    }

    private suspend fun recordStockTransactionInternal(
        itemId: String,
        warehouseId: String,
        txType: StockTransactionType,
        quantity: Double,
        locationId: String? = null,
        idempotencyKey: String,
        referenceId: String? = null,
        referenceType: String? = null,
        relatedWarehouseId: String? = null,
        signedCountDeltaOverride: Double? = null,
        reversalOfTransactionId: String? = null,
        reason: String = "",
        actor: String = "USER"
    ): StockTransactionEntity {
        val existing = dao.getTransactionByIdempotencyKey(idempotencyKey)
        if (existing != null) return existing

        require(quantity >= 0.0) { "كمية الحركة يجب أن تكون موجبة" }
        if (txType != StockTransactionType.COUNT_ADJUST) {
            require(quantity > 0.0) { "الكمية يجب أن تكون أكبر من صفر" }
        }

        val currentBalance = dao.getBalanceOnce(itemId, warehouseId) ?: StockBalanceEntity(
            id = "bal_${itemId}_$warehouseId",
            itemId = itemId,
            warehouseId = warehouseId,
            locationId = locationId,
            onHandQty = 0.0,
            reservedQty = 0.0
        )

        var deltaOnHand = 0.0
        var deltaReserved = 0.0

        when (txType) {
            StockTransactionType.ADD,
            StockTransactionType.RECEIVE_PURCHASE,
            StockTransactionType.TRANSFER_IN,
            StockTransactionType.RETURN_IN -> deltaOnHand = quantity

            StockTransactionType.ISSUE,
            StockTransactionType.TRANSFER_OUT,
            StockTransactionType.DAMAGE,
            StockTransactionType.EXPIRED,
            StockTransactionType.MAINTENANCE_ISSUE -> deltaOnHand = -quantity

            StockTransactionType.COUNT_ADJUST -> {
                deltaOnHand = signedCountDeltaOverride ?: (quantity - currentBalance.onHandQty)
            }

            StockTransactionType.RESERVE -> {
                require(currentBalance.availableQty >= quantity) {
                    "الكمية المتاحة غير كافية للحجز (المتاح: ${currentBalance.availableQty})"
                }
                deltaReserved = quantity
            }

            StockTransactionType.UNRESERVE -> {
                require(currentBalance.reservedQty >= quantity) {
                    "الكمية المحجوزة أقل من المطلوب إلغاؤه (${currentBalance.reservedQty})"
                }
                deltaReserved = -quantity
            }
        }

        val newOnHand = currentBalance.onHandQty + deltaOnHand
        val newReserved = (currentBalance.reservedQty + deltaReserved).coerceAtLeast(0.0)

        require(newOnHand >= -1e-6) {
            "لا يُسمح برصيد سالب. الرصيد الحالي: ${currentBalance.onHandQty}، المطلوب: ${abs(deltaOnHand)}"
        }
        val cleanOnHand = if (abs(newOnHand) < 1e-6) 0.0 else newOnHand
        require(cleanOnHand >= newReserved - 1e-6) {
            "لا يمكن صرف كمية محجوزة. المتاح للصرف: ${currentBalance.availableQty}"
        }

        val now = System.currentTimeMillis()
        val tx = StockTransactionEntity(
            id = "stx_${UUID.randomUUID().toString().take(12)}",
            idempotencyKey = idempotencyKey,
            itemId = itemId,
            warehouseId = warehouseId,
            relatedWarehouseId = relatedWarehouseId,
            locationId = locationId ?: currentBalance.locationId,
            txType = txType.name,
            quantity = abs(if (txType == StockTransactionType.COUNT_ADJUST) deltaOnHand else quantity),
            deltaOnHand = deltaOnHand,
            deltaReserved = deltaReserved,
            balanceAfterOnHand = cleanOnHand,
            referenceId = referenceId,
            referenceType = referenceType,
            reversalOfTransactionId = reversalOfTransactionId,
            reason = reason.trim(),
            createdAt = now
        )

        dao.upsertStockBalance(
            currentBalance.copy(
                locationId = locationId ?: currentBalance.locationId,
                onHandQty = cleanOnHand,
                reservedQty = newReserved,
                updatedAt = now
            )
        )
        dao.insertTransaction(tx)
        logAudit(
            entityType = "STOCK_TX",
            entityId = tx.id,
            action = txType.name,
            summary = "${txType.arabicLabel} (${tx.quantity}) — الرصيد بعد الحركة: $cleanOnHand",
            actor = actor
        )
        return tx
    }

    suspend fun transferStock(
        itemId: String,
        fromWarehouseId: String,
        toWarehouseId: String,
        quantity: Double,
        toLocationId: String? = null,
        idempotencyKey: String = "tr_${UUID.randomUUID()}",
        reason: String = "تحويل بين مستودعات",
        actor: String = "USER"
    ): Pair<StockTransactionEntity, StockTransactionEntity> {
        require(fromWarehouseId != toWarehouseId) { "يجب اختيار مستودعين مختلفين للتحويل" }
        require(quantity > 0.0) { "كمية التحويل يجب أن تكون أكبر من صفر" }

        return database.withTransaction {
            val outTx = recordStockTransactionInternal(
                itemId = itemId,
                warehouseId = fromWarehouseId,
                relatedWarehouseId = toWarehouseId,
                txType = StockTransactionType.TRANSFER_OUT,
                quantity = quantity,
                idempotencyKey = "${idempotencyKey}_out",
                referenceType = "TRANSFER",
                reason = reason,
                actor = actor
            )
            val inTx = recordStockTransactionInternal(
                itemId = itemId,
                warehouseId = toWarehouseId,
                relatedWarehouseId = fromWarehouseId,
                locationId = toLocationId,
                txType = StockTransactionType.TRANSFER_IN,
                quantity = quantity,
                idempotencyKey = "${idempotencyKey}_in",
                referenceId = outTx.id,
                referenceType = "TRANSFER",
                reason = reason,
                actor = actor
            )
            outTx to inTx
        }
    }

    /**
     * Reverses a posted transaction without deleting ledger history.
     */
    suspend fun reverseTransaction(
        transactionId: String,
        reason: String = "تصحيح حركة سابقة",
        actor: String = "USER"
    ): StockTransactionEntity {
        val original = dao.getTransactionById(transactionId)
            ?: throw IllegalArgumentException("الحركة غير موجودة")
        val reverseKey = "rev_$transactionId"
        return database.withTransaction {
            val existingRev = dao.getTransactionByIdempotencyKey(reverseKey)
            if (existingRev != null) return@withTransaction existingRev

            val compensatingDelta = -original.deltaOnHand
            val compensatingType = when {
                original.txType == StockTransactionType.RESERVE.name -> StockTransactionType.UNRESERVE
                original.txType == StockTransactionType.UNRESERVE.name -> StockTransactionType.RESERVE
                else -> StockTransactionType.COUNT_ADJUST
            }
            recordStockTransactionInternal(
                itemId = original.itemId,
                warehouseId = original.warehouseId,
                txType = compensatingType,
                quantity = original.quantity,
                idempotencyKey = reverseKey,
                referenceId = original.id,
                referenceType = "REVERSAL",
                signedCountDeltaOverride = if (compensatingType == StockTransactionType.COUNT_ADJUST) compensatingDelta else null,
                reversalOfTransactionId = original.id,
                reason = reason,
                actor = actor
            )
        }
    }

    // Suppliers & Purchases (Invoice creation NEVER increases stock until actual receiving!)
    suspend fun createSupplier(
        name: String,
        phone: String = "",
        email: String = "",
        address: String = "",
        notes: String = ""
    ): SupplierEntity {
        require(name.isNotBlank()) { "اسم المورد مطلوب" }
        val supplier = SupplierEntity(
            id = "sup_${UUID.randomUUID().toString().take(10)}",
            name = name.trim(),
            phone = phone.trim(),
            email = email.trim(),
            address = address.trim(),
            notes = notes.trim()
        )
        dao.upsertSupplier(supplier)
        return supplier
    }

    suspend fun createPurchaseOrderDraft(
        warehouseId: String,
        supplierId: String?,
        invoiceNumber: String,
        lines: List<Triple<String, Double, Double>>, // itemId, orderedQty, unitPrice
        notes: String = "",
        status: PurchaseStatus = PurchaseStatus.DRAFT,
        actor: String = "USER"
    ): PurchaseRecordEntity {
        require(lines.isNotEmpty()) { "يجب إضافة صنف واحد على الأقل لأمر الشراء" }
        val purchaseId = "po_${UUID.randomUUID().toString().take(10)}"
        val total = lines.sumOf { it.second * it.third }
        val record = PurchaseRecordEntity(
            id = purchaseId,
            invoiceNumber = invoiceNumber.trim(),
            supplierId = supplierId,
            warehouseId = warehouseId,
            status = status.name,
            totalAmount = total,
            notes = notes.trim()
        )
        database.withTransaction {
            dao.upsertPurchase(record)
            lines.forEachIndexed { idx, (itemId, qty, price) ->
                dao.upsertPurchaseLine(
                    PurchaseLineEntity(
                        id = "pol_${purchaseId}_$idx",
                        purchaseId = purchaseId,
                        itemId = itemId,
                        orderedQty = qty,
                        receivedQty = 0.0,
                        unitPrice = price
                    )
                )
            }
            logAudit("PURCHASE", purchaseId, "CREATE_DRAFT", "إنشاء فاتورة/مسودة شراء (دون تعديل المخزون قبل الاستلام)", actor)
        }
        return record
    }

    suspend fun receivePurchase(
        purchaseId: String,
        receiveBatchKey: String = "rcv_${UUID.randomUUID()}",
        actor: String = "USER"
    ): PurchaseRecordEntity {
        return database.withTransaction {
            val purchase = dao.getPurchaseById(purchaseId)
                ?: throw IllegalArgumentException("طلب الشراء غير موجود")
            if (purchase.status == PurchaseStatus.RECEIVED.name) return@withTransaction purchase

            val lines = dao.getLinesForPurchaseOnce(purchaseId)
            val now = System.currentTimeMillis()
            lines.forEach { line ->
                val remaining = (line.orderedQty - line.receivedQty).coerceAtLeast(0.0)
                if (remaining > 0.0) {
                    recordStockTransactionInternal(
                        itemId = line.itemId,
                        warehouseId = purchase.warehouseId,
                        txType = StockTransactionType.RECEIVE_PURCHASE,
                        quantity = remaining,
                        idempotencyKey = "${receiveBatchKey}_${line.id}",
                        referenceId = purchase.id,
                        referenceType = "PURCHASE",
                        reason = "استلام فعلي لطلب الشراء ${purchase.invoiceNumber.ifBlank { purchase.id }}",
                        actor = actor
                    )
                    dao.upsertPurchaseLine(line.copy(receivedQty = line.orderedQty))
                }
            }
            val updated = purchase.copy(
                status = PurchaseStatus.RECEIVED.name,
                receivedAt = now
            )
            dao.upsertPurchase(updated)
            logAudit("PURCHASE", purchaseId, "RECEIVE", "تم الاستلام الفعلي وإضافة الكميات للمخزون", actor)
            updated
        }
    }

    // Stock Counts (Draft -> Approved adjustment transactions)
    suspend fun createStockCount(
        warehouseId: String,
        title: String,
        actualCountsByItemId: Map<String, Double>,
        isPartial: Boolean = false,
        notes: String = ""
    ): StockCountEntity {
        val countId = "sc_${UUID.randomUUID().toString().take(10)}"
        val count = StockCountEntity(
            id = countId,
            warehouseId = warehouseId,
            title = title.trim().ifBlank { "جرد مخزون" },
            isPartial = isPartial,
            status = StockCountStatus.DRAFT.name,
            notes = notes.trim()
        )
        database.withTransaction {
            val balancesByItem = dao.getBalancesForWarehouseOnce(warehouseId).associateBy { it.itemId }
            dao.upsertStockCount(count)
            actualCountsByItemId.entries.forEachIndexed { idx, (itemId, actualQty) ->
                val systemQty = balancesByItem[itemId]?.onHandQty ?: 0.0
                dao.upsertStockCountLine(
                    StockCountLineEntity(
                        id = "scl_${countId}_$idx",
                        stockCountId = countId,
                        itemId = itemId,
                        systemQty = systemQty,
                        actualQty = actualQty.coerceAtLeast(0.0),
                        varianceQty = actualQty.coerceAtLeast(0.0) - systemQty
                    )
                )
            }
        }
        return count
    }

    suspend fun approveStockCount(stockCountId: String, actor: String = "USER"): StockCountEntity {
        return database.withTransaction {
            val count = dao.getStockCountById(stockCountId)
                ?: throw IllegalArgumentException("عملية الجرد غير موجودة")
            if (count.status == StockCountStatus.APPROVED.name) return@withTransaction count

            val lines = dao.getLinesForStockCountOnce(stockCountId)
            lines.forEach { line ->
                if (abs(line.varianceQty) > 1e-6) {
                    recordStockTransactionInternal(
                        itemId = line.itemId,
                        warehouseId = count.warehouseId,
                        txType = StockTransactionType.COUNT_ADJUST,
                        quantity = abs(line.varianceQty),
                        idempotencyKey = "sc_adj_${stockCountId}_${line.id}",
                        referenceId = stockCountId,
                        referenceType = "STOCK_COUNT",
                        signedCountDeltaOverride = line.varianceQty,
                        reason = "اعتماد تسوية جرد: ${count.title}",
                        actor = actor
                    )
                }
            }
            val updated = count.copy(
                status = StockCountStatus.APPROVED.name,
                approvedAt = System.currentTimeMillis()
            )
            dao.upsertStockCount(updated)
            logAudit("STOCK_COUNT", stockCountId, "APPROVE", "اعتماد الجرد وتسوية الفروقات", actor)
            updated
        }
    }

    suspend fun compareWarehouses(warehouseAId: String, warehouseBId: String): List<WarehouseComparisonRow> {
        val items = dao.getAllInventoryItemsOnce().associateBy { it.id }
        val balA = dao.getBalancesForWarehouseOnce(warehouseAId).associateBy { it.itemId }
        val balB = dao.getBalancesForWarehouseOnce(warehouseBId).associateBy { it.itemId }
        val itemIds = (balA.keys + balB.keys).distinct()
        return itemIds.mapNotNull { id ->
            val item = items[id] ?: return@mapNotNull null
            WarehouseComparisonRow(
                itemName = item.name,
                unit = item.unit,
                warehouseAQty = balA[id]?.onHandQty ?: 0.0,
                warehouseBQty = balB[id]?.onHandQty ?: 0.0
            )
        }
    }

    suspend fun getLowStockEntriesOnce(warehouseId: String? = null): List<ResolvedStockEntry> {
        val items = dao.getAllInventoryItemsOnce().associateBy { it.id }
        val whs = dao.getAllWarehousesOnce().associateBy { it.id }
        val locs = (if (warehouseId != null) dao.getLocationsForWarehouseOnce(warehouseId) else dao.getAllLocationsOnce()).associateBy { it.id }
        val balances = if (warehouseId != null) dao.getBalancesForWarehouseOnce(warehouseId) else dao.getAllBalancesOnce()
        return balances.mapNotNull { b ->
            val item = items[b.itemId] ?: return@mapNotNull null
            val wh = whs[b.warehouseId] ?: return@mapNotNull null
            if (item.minStock <= 0.0 || b.availableQty > item.minStock) return@mapNotNull null
            ResolvedStockEntry(b, item, wh, buildLocationPath(wh.name, b.locationId, locs))
        }
    }

    suspend fun getExpiringItemsOnce(withinDays: Int = 30): List<InventoryItemEntity> {
        val now = System.currentTimeMillis()
        val limit = now + withinDays.toLong() * 24L * 3600L * 1000L
        return dao.getAllInventoryItemsOnce().filter { item ->
            val exp = item.expiryDate
            exp != null && exp <= limit
        }.sortedBy { it.expiryDate }
    }

    private suspend fun logAudit(
        entityType: String,
        entityId: String,
        action: String,
        summary: String,
        actor: String
    ) {
        opsDao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(12)}",
                entityType = entityType,
                entityId = entityId,
                action = action,
                summary = summary,
                actor = actor
            )
        )
    }

    companion object {
        fun buildLocationPath(
            warehouseName: String,
            locationId: String?,
            locationsMap: Map<String, StorageLocationEntity>
        ): String {
            if (locationId == null) return warehouseName
            val chain = mutableListOf<StorageLocationEntity>()
            val visited = mutableSetOf<String>()
            var currentId: String? = locationId
            while (currentId != null && currentId !in visited) {
                visited.add(currentId)
                val loc = locationsMap[currentId] ?: break
                chain.add(loc)
                currentId = loc.parentLocationId
            }
            return (listOf(warehouseName) + chain.reversed().map { it.name }).joinToString(" ← ")
        }
    }
}
