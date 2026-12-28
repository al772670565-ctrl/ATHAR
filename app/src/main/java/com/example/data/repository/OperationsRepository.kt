package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AtharDatabase
import com.example.data.local.entity.AssetEntity
import com.example.data.local.entity.AssetHistoryEntity
import com.example.data.local.entity.AssetStatus
import com.example.data.local.entity.AuditLogEntity
import com.example.data.local.entity.DocumentEntity
import com.example.data.local.entity.DocumentLinkEntity
import com.example.data.local.entity.DocumentType
import com.example.data.local.entity.MaintenancePriority
import com.example.data.local.entity.MaintenanceRecordEntity
import com.example.data.local.entity.MaintenanceScheduleEntity
import com.example.data.local.entity.MaintenanceStatus
import com.example.data.local.entity.ProjectEntity
import com.example.data.local.entity.ProjectStatus
import com.example.data.local.entity.ProjectTaskEntity
import com.example.data.local.entity.StockTransactionType
import kotlinx.coroutines.flow.Flow
import java.util.UUID

data class PlatformReportSummary(
    val propertiesCount: Int,
    val buildingsCount: Int,
    val floorsCount: Int,
    val roomsCount: Int,
    val roomsMissingMeasurementsCount: Int,
    val warehousesCount: Int,
    val inventoryItemsCount: Int,
    val lowStockCount: Int,
    val expiringSoonCount: Int,
    val stockTransactionsCount: Int,
    val assetsCount: Int,
    val warrantiesExpiringSoonCount: Int,
    val openMaintenanceCount: Int,
    val completedMaintenanceCount: Int,
    val totalMaintenanceCost: Double,
    val dueSchedulesCount: Int,
    val projectsCount: Int,
    val totalTasksCount: Int,
    val completedTasksCount: Int,
    val overdueTasksCount: Int,
    val documentsCount: Int
)

class OperationsRepository(
    private val database: AtharDatabase,
    private val warehouseRepository: WarehouseRepository
) {
    private val dao = database.operationsDao()
    private val spatialDao = database.spatialDao()
    private val warehouseDao = database.warehouseDao()

    val assetsFlow: Flow<List<AssetEntity>> = dao.observeAllAssets()
    val assetHistoryFlow: Flow<List<AssetHistoryEntity>> = dao.observeAssetHistory()
    val maintenanceRecordsFlow: Flow<List<MaintenanceRecordEntity>> = dao.observeAllMaintenanceRecords()
    val maintenanceSchedulesFlow: Flow<List<MaintenanceScheduleEntity>> = dao.observeAllMaintenanceSchedules()
    val documentsFlow: Flow<List<DocumentEntity>> = dao.observeAllDocuments()
    val documentLinksFlow: Flow<List<DocumentLinkEntity>> = dao.observeAllDocumentLinks()
    val projectsFlow: Flow<List<ProjectEntity>> = dao.observeAllProjects()
    val tasksFlow: Flow<List<ProjectTaskEntity>> = dao.observeAllTasks()
    val auditLogsFlow: Flow<List<AuditLogEntity>> = dao.observeRecentAuditLogs()

    // Assets
    suspend fun createAsset(
        name: String,
        assetType: String,
        categoryName: String = "أصل ثابت",
        serialNumber: String = "",
        propertyId: String? = null,
        roomId: String? = null,
        warehouseId: String? = null,
        locationLabel: String = "",
        status: AssetStatus = AssetStatus.ACTIVE,
        recordedPrice: Double? = null,
        warrantyEndDate: Long? = null,
        warrantyProvider: String = "",
        photoPath: String? = null,
        notes: String = "",
        actor: String = "USER"
    ): AssetEntity {
        require(name.isNotBlank()) { "اسم الأصل مطلوب" }
        val now = System.currentTimeMillis()
        val asset = AssetEntity(
            id = "ast_${UUID.randomUUID().toString().take(10)}",
            name = name.trim(),
            assetType = assetType.trim().ifBlank { "أثاث" },
            categoryName = categoryName.trim(),
            serialNumber = serialNumber.trim(),
            propertyId = propertyId,
            roomId = roomId,
            warehouseId = warehouseId,
            locationLabel = locationLabel.trim(),
            status = status.name,
            recordedPrice = recordedPrice,
            warrantyEndDate = warrantyEndDate,
            warrantyProvider = warrantyProvider.trim(),
            photoPath = photoPath,
            notes = notes.trim(),
            createdAt = now,
            updatedAt = now
        )
        database.withTransaction {
            dao.upsertAsset(asset)
            dao.insertAssetHistory(
                AssetHistoryEntity(
                    id = "ah_${UUID.randomUUID().toString().take(12)}",
                    assetId = asset.id,
                    actionType = "CREATE",
                    toValue = locationLabel.ifBlank { status.arabicLabel },
                    note = "تسجيل الأصل"
                )
            )
            logAudit("ASSET", asset.id, "CREATE", "تسجيل أصل ثابت: ${asset.name}", actor)
        }
        return asset
    }

    suspend fun updateAssetStatus(assetId: String, newStatus: AssetStatus, note: String = "") {
        val existing = dao.getAssetById(assetId) ?: return
        database.withTransaction {
            dao.upsertAsset(existing.copy(status = newStatus.name, updatedAt = System.currentTimeMillis()))
            dao.insertAssetHistory(
                AssetHistoryEntity(
                    id = "ah_${UUID.randomUUID().toString().take(12)}",
                    assetId = assetId,
                    actionType = "STATUS_CHANGE",
                    fromValue = existing.status,
                    toValue = newStatus.name,
                    note = note
                )
            )
        }
    }

    suspend fun deleteAsset(assetId: String) {
        dao.deleteAssetById(assetId)
    }

    // Maintenance (spare part consumption atomically issues warehouse stock!)
    suspend fun createMaintenanceRecord(
        title: String,
        description: String = "",
        propertyId: String? = null,
        roomId: String? = null,
        assetId: String? = null,
        priority: MaintenancePriority = MaintenancePriority.MEDIUM,
        technicianName: String = "",
        recordedCost: Double = 0.0,
        sparePartItemId: String? = null,
        sparePartWarehouseId: String? = null,
        sparePartQty: Double = 0.0,
        invoiceRef: String = "",
        notes: String = "",
        actor: String = "USER"
    ): MaintenanceRecordEntity {
        require(title.isNotBlank()) { "عنوان طلب الصيانة مطلوب" }
        val recordId = "mnt_${UUID.randomUUID().toString().take(10)}"
        val record = MaintenanceRecordEntity(
            id = recordId,
            title = title.trim(),
            description = description.trim(),
            propertyId = propertyId,
            roomId = roomId,
            assetId = assetId,
            priority = priority.name,
            status = MaintenanceStatus.OPEN.name,
            technicianName = technicianName.trim(),
            recordedCost = recordedCost.coerceAtLeast(0.0),
            sparePartItemId = sparePartItemId,
            sparePartWarehouseId = sparePartWarehouseId,
            sparePartQty = sparePartQty.coerceAtLeast(0.0),
            invoiceRef = invoiceRef.trim(),
            notes = notes.trim()
        )
        database.withTransaction {
            if (sparePartItemId != null && sparePartWarehouseId != null && sparePartQty > 0.0) {
                warehouseRepository.recordStockTransaction(
                    itemId = sparePartItemId,
                    warehouseId = sparePartWarehouseId,
                    txType = StockTransactionType.MAINTENANCE_ISSUE,
                    quantity = sparePartQty,
                    idempotencyKey = "mnt_part_$recordId",
                    referenceId = recordId,
                    referenceType = "MAINTENANCE",
                    reason = "صرف قطعة غيار لأمر الصيانة: ${record.title}",
                    actor = actor
                )
            }
            dao.upsertMaintenanceRecord(record)
            if (assetId != null) {
                dao.insertAssetHistory(
                    AssetHistoryEntity(
                        id = "ah_${UUID.randomUUID().toString().take(12)}",
                        assetId = assetId,
                        actionType = "MAINTENANCE",
                        toValue = record.title,
                        note = "بلاغ عطل / صيانة"
                    )
                )
            }
            logAudit("MAINTENANCE", recordId, "CREATE", "فتح طلب صيانة: ${record.title}", actor)
        }
        return record
    }

    suspend fun updateMaintenanceStatus(recordId: String, status: MaintenanceStatus) {
        val existing = dao.getMaintenanceById(recordId) ?: return
        val completedAt = if (status == MaintenanceStatus.COMPLETED) System.currentTimeMillis() else existing.completedAt
        dao.upsertMaintenanceRecord(existing.copy(status = status.name, completedAt = completedAt))
    }

    suspend fun addMaintenanceSchedule(
        title: String,
        intervalDays: Int,
        assetId: String? = null,
        propertyId: String? = null,
        roomId: String? = null,
        notes: String = ""
    ): MaintenanceScheduleEntity {
        val safeDays = intervalDays.coerceAtLeast(1)
        val schedule = MaintenanceScheduleEntity(
            id = "ms_${UUID.randomUUID().toString().take(10)}",
            title = title.trim(),
            assetId = assetId,
            propertyId = propertyId,
            roomId = roomId,
            intervalDays = safeDays,
            nextDueAt = System.currentTimeMillis() + safeDays.toLong() * 24L * 3600L * 1000L,
            notes = notes.trim()
        )
        dao.upsertMaintenanceSchedule(schedule)
        return schedule
    }

    // Documents
    suspend fun saveDocument(
        title: String,
        docType: DocumentType,
        filePath: String,
        mimeType: String,
        fileSizeBytes: Long,
        extractedText: String = "",
        notes: String = "",
        linkTargetType: String? = null,
        linkTargetId: String? = null
    ): DocumentEntity {
        val doc = DocumentEntity(
            id = "doc_${UUID.randomUUID().toString().take(10)}",
            title = title.trim().ifBlank { "مستند" },
            docType = docType.name,
            filePath = filePath,
            mimeType = mimeType,
            fileSizeBytes = fileSizeBytes,
            extractedText = extractedText,
            notes = notes.trim()
        )
        database.withTransaction {
            dao.upsertDocument(doc)
            if (linkTargetType != null && linkTargetId != null) {
                dao.upsertDocumentLink(
                    DocumentLinkEntity(
                        id = "dl_${UUID.randomUUID().toString().take(10)}",
                        documentId = doc.id,
                        targetType = linkTargetType,
                        targetId = linkTargetId
                    )
                )
            }
        }
        return doc
    }

    suspend fun deleteDocument(documentId: String) {
        dao.deleteDocumentById(documentId)
    }

    // Projects & Tasks
    suspend fun createProject(
        name: String,
        description: String = "",
        propertyId: String? = null,
        dueDate: Long? = null,
        notes: String = "",
        actor: String = "USER"
    ): ProjectEntity {
        require(name.isNotBlank()) { "اسم المشروع مطلوب" }
        val now = System.currentTimeMillis()
        val project = ProjectEntity(
            id = "prj_${UUID.randomUUID().toString().take(10)}",
            name = name.trim(),
            description = description.trim(),
            propertyId = propertyId,
            status = ProjectStatus.NEW.name,
            startDate = now,
            dueDate = dueDate,
            notes = notes.trim(),
            createdAt = now,
            updatedAt = now
        )
        database.withTransaction {
            dao.upsertProject(project)
            logAudit("PROJECT", project.id, "CREATE", "إنشاء مشروع: ${project.name}", actor)
        }
        return project
    }

    suspend fun addTask(
        projectId: String,
        title: String,
        description: String = "",
        priority: MaintenancePriority = MaintenancePriority.MEDIUM,
        dueDate: Long? = null,
        actor: String = "USER"
    ): ProjectTaskEntity {
        require(title.isNotBlank()) { "عنوان المهمة مطلوب" }
        val task = ProjectTaskEntity(
            id = "tsk_${UUID.randomUUID().toString().take(10)}",
            projectId = projectId,
            title = title.trim(),
            description = description.trim(),
            priority = priority.name,
            status = ProjectStatus.NEW.name,
            dueDate = dueDate
        )
        database.withTransaction {
            dao.upsertTask(task)
            logAudit("TASK", task.id, "CREATE", "إضافة مهمة: ${task.title}", actor)
        }
        return task
    }

    suspend fun setTaskCompleted(task: ProjectTaskEntity, completed: Boolean) {
        dao.upsertTask(
            task.copy(
                status = if (completed) ProjectStatus.COMPLETED.name else ProjectStatus.IN_PROGRESS.name,
                completedAt = if (completed) System.currentTimeMillis() else null
            )
        )
    }

    suspend fun deleteProject(projectId: String) {
        dao.deleteProjectById(projectId)
    }

    // Real-DB Reports (NO mock or guessed numbers!)
    suspend fun generateReportSummary(): PlatformReportSummary {
        val now = System.currentTimeMillis()
        val thirtyDaysMs = 30L * 24L * 3600L * 1000L

        val properties = spatialDao.getAllPropertiesOnce()
        val buildings = spatialDao.getAllBuildingsOnce()
        val floors = spatialDao.getAllFloorsOnce()
        val rooms = spatialDao.getAllRoomsOnce()
        val missingMeasureRooms = rooms.count { it.widthMeters == null || it.lengthMeters == null }

        val warehouses = warehouseDao.getAllWarehousesOnce()
        val invItems = warehouseDao.getAllInventoryItemsOnce()
        val lowStock = warehouseRepository.getLowStockEntriesOnce().size
        val expiringSoon = warehouseRepository.getExpiringItemsOnce(30).size
        val txs = warehouseDao.getAllTransactionsOnce()

        val assets = dao.getAllAssetsOnce()
        val warrantiesSoon = assets.count {
            val w = it.warrantyEndDate
            w != null && w in now..(now + thirtyDaysMs)
        }

        val maintenance = dao.getAllMaintenanceRecordsOnce()
        val openMnt = maintenance.count {
            it.status == MaintenanceStatus.OPEN.name || it.status == MaintenanceStatus.IN_PROGRESS.name
        }
        val completedMnt = maintenance.count { it.status == MaintenanceStatus.COMPLETED.name }
        val totalMntCost = maintenance.sumOf { it.recordedCost }
        val dueSchedules = dao.getAllMaintenanceSchedulesOnce().count { it.isActive && it.nextDueAt <= now + sevenDaysMs }

        val projects = dao.getAllProjectsOnce()
        val tasks = dao.getAllTasksOnce()
        val completedTasks = tasks.count { it.status == ProjectStatus.COMPLETED.name }
        val overdueTasks = tasks.count {
            it.status != ProjectStatus.COMPLETED.name && it.dueDate != null && it.dueDate < now
        }

        val documents = dao.getAllDocumentsOnce()

        return PlatformReportSummary(
            propertiesCount = properties.size,
            buildingsCount = buildings.size,
            floorsCount = floors.size,
            roomsCount = rooms.size,
            roomsMissingMeasurementsCount = missingMeasureRooms,
            warehousesCount = warehouses.size,
            inventoryItemsCount = invItems.size,
            lowStockCount = lowStock,
            expiringSoonCount = expiringSoon,
            stockTransactionsCount = txs.size,
            assetsCount = assets.size,
            warrantiesExpiringSoonCount = warrantiesSoon,
            openMaintenanceCount = openMnt,
            completedMaintenanceCount = completedMnt,
            totalMaintenanceCost = totalMntCost,
            dueSchedulesCount = dueSchedules,
            projectsCount = projects.size,
            totalTasksCount = tasks.size,
            completedTasksCount = completedTasks,
            overdueTasksCount = overdueTasks,
            documentsCount = documents.size
        )
    }

    private suspend fun logAudit(
        entityType: String,
        entityId: String,
        action: String,
        summary: String,
        actor: String
    ) {
        dao.insertAuditLog(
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
        private const val sevenDaysMs = 7L * 24L * 3600L * 1000L
    }
}
