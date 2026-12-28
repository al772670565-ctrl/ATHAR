package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class AssetStatus(val arabicLabel: String) {
    ACTIVE("يعمل / نشط"),
    IN_STORAGE("مخزّن"),
    NEEDS_MAINTENANCE("يحتاج صيانة"),
    UNDER_REPAIR("قيد الإصلاح"),
    RETIRED("مُخرج من الخدمة")
}

enum class MaintenancePriority(val arabicLabel: String) {
    LOW("منخفضة"),
    MEDIUM("متوسطة"),
    HIGH("مرتفعة"),
    URGENT("عاجلة")
}

enum class MaintenanceStatus(val arabicLabel: String) {
    OPEN("مفتوح"),
    IN_PROGRESS("قيد التنفيذ"),
    COMPLETED("مكتمل"),
    CANCELLED("ملغي")
}

enum class DocumentType(val arabicLabel: String) {
    INVOICE("فاتورة شراء"),
    WARRANTY("شهادة ضمان"),
    FLOOR_PLAN("مخطط"),
    CONTRACT("عقد"),
    MAINTENANCE_REPORT("تقرير صيانة"),
    PROJECT_FILE("مستند مشروع"),
    PDF("ملف PDF"),
    IMAGE("صورة"),
    OTHER("أخرى")
}

enum class ProjectStatus(val arabicLabel: String) {
    NEW("جديد"),
    IN_PROGRESS("قيد التنفيذ"),
    PAUSED("متوقف"),
    COMPLETED("مكتمل"),
    POSTPONED("مؤجل")
}

@Entity(
    tableName = "assets",
    indices = [Index("name"), Index("propertyId"), Index("roomId"), Index("status"), Index("serialNumber")]
)
data class AssetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val assetType: String = "أثاث",
    val categoryName: String = "أصل ثابت",
    val serialNumber: String = "",
    val propertyId: String? = null,
    val roomId: String? = null,
    val warehouseId: String? = null,
    val locationLabel: String = "",
    val status: String = AssetStatus.ACTIVE.name,
    val purchaseDate: Long? = null,
    val recordedPrice: Double? = null,
    val warrantyEndDate: Long? = null,
    val warrantyProvider: String = "",
    val photoPath: String? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "asset_history",
    foreignKeys = [
        ForeignKey(
            entity = AssetEntity::class,
            parentColumns = ["id"],
            childColumns = ["assetId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("assetId"), Index("createdAt")]
)
data class AssetHistoryEntity(
    @PrimaryKey val id: String,
    val assetId: String,
    val actionType: String, // MOVE, STATUS_CHANGE, MAINTENANCE, NOTE
    val fromValue: String = "",
    val toValue: String = "",
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "maintenance_records",
    indices = [Index("assetId"), Index("propertyId"), Index("roomId"), Index("status"), Index("reportedAt")]
)
data class MaintenanceRecordEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String = "",
    val propertyId: String? = null,
    val roomId: String? = null,
    val assetId: String? = null,
    val priority: String = MaintenancePriority.MEDIUM.name,
    val status: String = MaintenanceStatus.OPEN.name,
    val technicianName: String = "",
    val recordedCost: Double = 0.0,
    val sparePartItemId: String? = null,
    val sparePartWarehouseId: String? = null,
    val sparePartQty: Double = 0.0,
    val photoPath: String? = null,
    val invoiceRef: String = "",
    val notes: String = "",
    val reportedAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)

@Entity(
    tableName = "maintenance_schedules",
    indices = [Index("assetId"), Index("nextDueAt")]
)
data class MaintenanceScheduleEntity(
    @PrimaryKey val id: String,
    val title: String,
    val assetId: String? = null,
    val propertyId: String? = null,
    val roomId: String? = null,
    val intervalDays: Int = 90,
    val nextDueAt: Long,
    val notes: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "documents",
    indices = [Index("title"), Index("docType"), Index("createdAt")]
)
data class DocumentEntity(
    @PrimaryKey val id: String,
    val title: String,
    val docType: String = DocumentType.OTHER.name,
    val filePath: String,
    val mimeType: String = "",
    val fileSizeBytes: Long = 0L,
    val extractedText: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "document_links",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("documentId"), Index(value = ["targetType", "targetId"])]
)
data class DocumentLinkEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val targetType: String, // PROPERTY, ROOM, WAREHOUSE, ITEM, ASSET, SUPPLIER, MAINTENANCE, PROJECT
    val targetId: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "projects",
    indices = [Index("propertyId"), Index("status")]
)
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val propertyId: String? = null,
    val status: String = ProjectStatus.NEW.name,
    val startDate: Long? = null,
    val dueDate: Long? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "project_tasks",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId"), Index("status"), Index("dueDate")]
)
data class ProjectTaskEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val title: String,
    val description: String = "",
    val priority: String = MaintenancePriority.MEDIUM.name,
    val status: String = ProjectStatus.NEW.name,
    val dueDate: Long? = null,
    val notes: String = "",
    val completedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "audit_logs",
    indices = [Index("entityType"), Index("createdAt")]
)
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val entityType: String,
    val entityId: String,
    val action: String,
    val summary: String,
    val actor: String = "USER", // USER, AI_CONFIRMED
    val createdAt: Long = System.currentTimeMillis()
)
