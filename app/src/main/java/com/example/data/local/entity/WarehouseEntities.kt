package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class WarehouseMode(val arabicLabel: String) {
    PERSONAL("مخزن شخصي / منزلي"),
    COMMERCIAL("مستودع تجاري")
}

enum class StorageLocationType(val arabicLabel: String) {
    ZONE("منطقة"),
    AISLE("ممر"),
    SHELF("رف"),
    BIN("صندوق / خانة")
}

enum class StockTransactionType(val arabicLabel: String, val deltaSign: Int) {
    ADD("إضافة مخزون", 1),
    ISSUE("صرف مخزون", -1),
    RECEIVE_PURCHASE("استلام مشتريات", 1),
    TRANSFER_OUT("تحويل صادر", -1),
    TRANSFER_IN("تحويل وارد", 1),
    RETURN_IN("مرتجع وارد", 1),
    COUNT_ADJUST("تسوية جرد", 0),
    DAMAGE("تسجيل تلف", -1),
    EXPIRED("انتهاء صلاحية", -1),
    RESERVE("حجز كمية", 0),
    UNRESERVE("إلغاء حجز", 0),
    MAINTENANCE_ISSUE("صرف لصيانة", -1)
}

enum class StockCountStatus(val arabicLabel: String) {
    DRAFT("مسودة"),
    APPROVED("معتمد")
}

enum class PurchaseStatus(val arabicLabel: String) {
    DRAFT("مسودة طلب"),
    ORDERED("مطلوب"),
    PARTIALLY_RECEIVED("استلام جزئي"),
    RECEIVED("مستلم بالكامل"),
    CANCELLED("ملغي")
}

@Entity(
    tableName = "warehouses",
    indices = [Index("propertyId"), Index("mode"), Index("name")]
)
data class WarehouseEntity(
    @PrimaryKey val id: String,
    val name: String,
    val mode: String = WarehouseMode.PERSONAL.name,
    val categoryLabel: String = "",
    val propertyId: String? = null,
    val roomId: String? = null,
    val branchName: String = "",
    val description: String = "",
    val photoPath: String? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "storage_locations",
    foreignKeys = [
        ForeignKey(
            entity = WarehouseEntity::class,
            parentColumns = ["id"],
            childColumns = ["warehouseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("warehouseId"), Index("parentLocationId")]
)
data class StorageLocationEntity(
    @PrimaryKey val id: String,
    val warehouseId: String,
    val parentLocationId: String? = null,
    val locationType: String = StorageLocationType.SHELF.name,
    val name: String,
    val code: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "inventory_items",
    indices = [Index("name"), Index("sku"), Index("barcode"), Index("categoryName")]
)
data class InventoryItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val sku: String = "",
    val barcode: String = "",
    val qrCode: String = "",
    val categoryName: String = "عام",
    val unit: String = "قطعة",
    val description: String = "",
    val condition: String = "جيد",
    val minStock: Double = 0.0,
    val maxStock: Double? = null,
    val unitPrice: Double? = null,
    val purchaseDate: Long? = null,
    val expiryDate: Long? = null,
    val warrantyEndDate: Long? = null,
    val serialNumber: String = "",
    val batchNumber: String = "",
    val photoPath: String? = null,
    val notes: String = "",
    val isCommercial: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "stock_balances",
    foreignKeys = [
        ForeignKey(
            entity = InventoryItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = WarehouseEntity::class,
            parentColumns = ["id"],
            childColumns = ["warehouseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["itemId", "warehouseId"], unique = true),
        Index("warehouseId"),
        Index("locationId")
    ]
)
data class StockBalanceEntity(
    @PrimaryKey val id: String,
    val itemId: String,
    val warehouseId: String,
    val locationId: String? = null,
    val onHandQty: Double = 0.0,
    val reservedQty: Double = 0.0,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val availableQty: Double get() = onHandQty - reservedQty
}

@Entity(
    tableName = "stock_transactions",
    foreignKeys = [
        ForeignKey(
            entity = InventoryItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["idempotencyKey"], unique = true),
        Index("itemId"),
        Index("warehouseId"),
        Index("createdAt"),
        Index("txType")
    ]
)
data class StockTransactionEntity(
    @PrimaryKey val id: String,
    val idempotencyKey: String,
    val itemId: String,
    val warehouseId: String,
    val relatedWarehouseId: String? = null,
    val locationId: String? = null,
    val txType: String,
    val quantity: Double, // Always positive magnitude; signed effect applied by txType or deltaQty
    val deltaOnHand: Double,
    val deltaReserved: Double = 0.0,
    val balanceAfterOnHand: Double,
    val referenceId: String? = null, // Purchase ID, StockCount ID, Maintenance ID, etc.
    val referenceType: String? = null,
    val reversalOfTransactionId: String? = null,
    val reason: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "stock_counts",
    foreignKeys = [
        ForeignKey(
            entity = WarehouseEntity::class,
            parentColumns = ["id"],
            childColumns = ["warehouseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("warehouseId"), Index("status")]
)
data class StockCountEntity(
    @PrimaryKey val id: String,
    val warehouseId: String,
    val title: String,
    val isPartial: Boolean = false,
    val status: String = StockCountStatus.DRAFT.name,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val approvedAt: Long? = null
)

@Entity(
    tableName = "stock_count_lines",
    foreignKeys = [
        ForeignKey(
            entity = StockCountEntity::class,
            parentColumns = ["id"],
            childColumns = ["stockCountId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = InventoryItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("stockCountId"), Index("itemId")]
)
data class StockCountLineEntity(
    @PrimaryKey val id: String,
    val stockCountId: String,
    val itemId: String,
    val systemQty: Double,
    val actualQty: Double,
    val varianceQty: Double,
    val note: String = ""
)

@Entity(
    tableName = "suppliers",
    indices = [Index("name")]
)
data class SupplierEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "purchase_records",
    indices = [Index("warehouseId"), Index("supplierId"), Index("status")]
)
data class PurchaseRecordEntity(
    @PrimaryKey val id: String,
    val invoiceNumber: String = "",
    val supplierId: String? = null,
    val warehouseId: String,
    val status: String = PurchaseStatus.DRAFT.name,
    val totalAmount: Double = 0.0,
    val notes: String = "",
    val orderedAt: Long = System.currentTimeMillis(),
    val receivedAt: Long? = null
)

@Entity(
    tableName = "purchase_lines",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseRecordEntity::class,
            parentColumns = ["id"],
            childColumns = ["purchaseId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = InventoryItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("purchaseId"), Index("itemId")]
)
data class PurchaseLineEntity(
    @PrimaryKey val id: String,
    val purchaseId: String,
    val itemId: String,
    val orderedQty: Double,
    val receivedQty: Double = 0.0,
    val unitPrice: Double = 0.0
)
