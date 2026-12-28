package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.AiDao
import com.example.data.local.dao.CategoryDao
import com.example.data.local.dao.ItemDao
import com.example.data.local.dao.OperationsDao
import com.example.data.local.dao.SpatialDao
import com.example.data.local.dao.WarehouseDao
import com.example.data.local.entity.AiConversationEntity
import com.example.data.local.entity.AiMessageEntity
import com.example.data.local.entity.AiSettingsEntity
import com.example.data.local.entity.AssetEntity
import com.example.data.local.entity.AssetHistoryEntity
import com.example.data.local.entity.AuditLogEntity
import com.example.data.local.entity.BuildingEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DocumentEntity
import com.example.data.local.entity.DocumentLinkEntity
import com.example.data.local.entity.FloorEntity
import com.example.data.local.entity.InventoryItemEntity
import com.example.data.local.entity.ItemEntity
import com.example.data.local.entity.ItemPhotoEntity
import com.example.data.local.entity.MaintenanceRecordEntity
import com.example.data.local.entity.MaintenanceScheduleEntity
import com.example.data.local.entity.MoveHistoryEntity
import com.example.data.local.entity.ProjectEntity
import com.example.data.local.entity.ProjectTaskEntity
import com.example.data.local.entity.PropertyEntity
import com.example.data.local.entity.PurchaseLineEntity
import com.example.data.local.entity.PurchaseRecordEntity
import com.example.data.local.entity.RoomEntity
import com.example.data.local.entity.SpatialModelEntity
import com.example.data.local.entity.SpatialNodeEntity
import com.example.data.local.entity.StockBalanceEntity
import com.example.data.local.entity.StockCountEntity
import com.example.data.local.entity.StockCountLineEntity
import com.example.data.local.entity.StockTransactionEntity
import com.example.data.local.entity.StorageLocationEntity
import com.example.data.local.entity.SupplierEntity
import com.example.data.local.entity.WarehouseEntity

@Database(
    entities = [
        // Existing Core & Spatial tables (v1 — preserved intact)
        PropertyEntity::class,
        BuildingEntity::class,
        FloorEntity::class,
        RoomEntity::class,
        SpatialNodeEntity::class,
        SpatialModelEntity::class,
        CategoryEntity::class,
        ItemEntity::class,
        ItemPhotoEntity::class,
        MoveHistoryEntity::class,
        // Dual Warehouse & Inventory tables (v2)
        WarehouseEntity::class,
        StorageLocationEntity::class,
        InventoryItemEntity::class,
        StockBalanceEntity::class,
        StockTransactionEntity::class,
        StockCountEntity::class,
        StockCountLineEntity::class,
        SupplierEntity::class,
        PurchaseRecordEntity::class,
        PurchaseLineEntity::class,
        // Assets, Maintenance, Documents, Projects & Audit (v2)
        AssetEntity::class,
        AssetHistoryEntity::class,
        MaintenanceRecordEntity::class,
        MaintenanceScheduleEntity::class,
        DocumentEntity::class,
        DocumentLinkEntity::class,
        ProjectEntity::class,
        ProjectTaskEntity::class,
        AuditLogEntity::class,
        // Universal AI tables (v2)
        AiConversationEntity::class,
        AiMessageEntity::class,
        AiSettingsEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AtharDatabase : RoomDatabase() {
    abstract fun spatialDao(): SpatialDao
    abstract fun itemDao(): ItemDao
    abstract fun categoryDao(): CategoryDao
    abstract fun warehouseDao(): WarehouseDao
    abstract fun operationsDao(): OperationsDao
    abstract fun aiDao(): AiDao

    companion object {
        const val DATABASE_NAME = "athar_spatial_core.db"

        /**
         * Non-destructive migration from v1 to v2.
         * Keeps every existing property, room, spatial model, item, photo, and move history intact.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Warehouses
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `warehouses` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `mode` TEXT NOT NULL,
                        `categoryLabel` TEXT NOT NULL,
                        `propertyId` TEXT,
                        `roomId` TEXT,
                        `branchName` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `photoPath` TEXT,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_warehouses_propertyId` ON `warehouses` (`propertyId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_warehouses_mode` ON `warehouses` (`mode`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_warehouses_name` ON `warehouses` (`name`)")

                // Storage locations
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `storage_locations` (
                        `id` TEXT NOT NULL,
                        `warehouseId` TEXT NOT NULL,
                        `parentLocationId` TEXT,
                        `locationType` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `code` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`warehouseId`) REFERENCES `warehouses`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_storage_locations_warehouseId` ON `storage_locations` (`warehouseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_storage_locations_parentLocationId` ON `storage_locations` (`parentLocationId`)")

                // Inventory items
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `inventory_items` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `sku` TEXT NOT NULL,
                        `barcode` TEXT NOT NULL,
                        `qrCode` TEXT NOT NULL,
                        `categoryName` TEXT NOT NULL,
                        `unit` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `condition` TEXT NOT NULL,
                        `minStock` REAL NOT NULL,
                        `maxStock` REAL,
                        `unitPrice` REAL,
                        `purchaseDate` INTEGER,
                        `expiryDate` INTEGER,
                        `warrantyEndDate` INTEGER,
                        `serialNumber` TEXT NOT NULL,
                        `batchNumber` TEXT NOT NULL,
                        `photoPath` TEXT,
                        `notes` TEXT NOT NULL,
                        `isCommercial` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_inventory_items_name` ON `inventory_items` (`name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_inventory_items_sku` ON `inventory_items` (`sku`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_inventory_items_barcode` ON `inventory_items` (`barcode`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_inventory_items_categoryName` ON `inventory_items` (`categoryName`)")

                // Stock balances
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stock_balances` (
                        `id` TEXT NOT NULL,
                        `itemId` TEXT NOT NULL,
                        `warehouseId` TEXT NOT NULL,
                        `locationId` TEXT,
                        `onHandQty` REAL NOT NULL,
                        `reservedQty` REAL NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`itemId`) REFERENCES `inventory_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`warehouseId`) REFERENCES `warehouses`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_stock_balances_itemId_warehouseId` ON `stock_balances` (`itemId`, `warehouseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_balances_warehouseId` ON `stock_balances` (`warehouseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_balances_locationId` ON `stock_balances` (`locationId`)")

                // Stock transactions
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stock_transactions` (
                        `id` TEXT NOT NULL,
                        `idempotencyKey` TEXT NOT NULL,
                        `itemId` TEXT NOT NULL,
                        `warehouseId` TEXT NOT NULL,
                        `relatedWarehouseId` TEXT,
                        `locationId` TEXT,
                        `txType` TEXT NOT NULL,
                        `quantity` REAL NOT NULL,
                        `deltaOnHand` REAL NOT NULL,
                        `deltaReserved` REAL NOT NULL,
                        `balanceAfterOnHand` REAL NOT NULL,
                        `referenceId` TEXT,
                        `referenceType` TEXT,
                        `reversalOfTransactionId` TEXT,
                        `reason` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`itemId`) REFERENCES `inventory_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_stock_transactions_idempotencyKey` ON `stock_transactions` (`idempotencyKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_transactions_itemId` ON `stock_transactions` (`itemId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_transactions_warehouseId` ON `stock_transactions` (`warehouseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_transactions_createdAt` ON `stock_transactions` (`createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_transactions_txType` ON `stock_transactions` (`txType`)")

                // Stock counts & lines
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stock_counts` (
                        `id` TEXT NOT NULL,
                        `warehouseId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `isPartial` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `approvedAt` INTEGER,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`warehouseId`) REFERENCES `warehouses`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_counts_warehouseId` ON `stock_counts` (`warehouseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_counts_status` ON `stock_counts` (`status`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stock_count_lines` (
                        `id` TEXT NOT NULL,
                        `stockCountId` TEXT NOT NULL,
                        `itemId` TEXT NOT NULL,
                        `systemQty` REAL NOT NULL,
                        `actualQty` REAL NOT NULL,
                        `varianceQty` REAL NOT NULL,
                        `note` TEXT NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`stockCountId`) REFERENCES `stock_counts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`itemId`) REFERENCES `inventory_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_count_lines_stockCountId` ON `stock_count_lines` (`stockCountId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_count_lines_itemId` ON `stock_count_lines` (`itemId`)")

                // Suppliers
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `suppliers` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `email` TEXT NOT NULL,
                        `address` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_suppliers_name` ON `suppliers` (`name`)")

                // Purchases
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `purchase_records` (
                        `id` TEXT NOT NULL,
                        `invoiceNumber` TEXT NOT NULL,
                        `supplierId` TEXT,
                        `warehouseId` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `totalAmount` REAL NOT NULL,
                        `notes` TEXT NOT NULL,
                        `orderedAt` INTEGER NOT NULL,
                        `receivedAt` INTEGER,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_records_warehouseId` ON `purchase_records` (`warehouseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_records_supplierId` ON `purchase_records` (`supplierId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_records_status` ON `purchase_records` (`status`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `purchase_lines` (
                        `id` TEXT NOT NULL,
                        `purchaseId` TEXT NOT NULL,
                        `itemId` TEXT NOT NULL,
                        `orderedQty` REAL NOT NULL,
                        `receivedQty` REAL NOT NULL,
                        `unitPrice` REAL NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`purchaseId`) REFERENCES `purchase_records`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`itemId`) REFERENCES `inventory_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_lines_purchaseId` ON `purchase_lines` (`purchaseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_lines_itemId` ON `purchase_lines` (`itemId`)")

                // Assets & History
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `assets` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `assetType` TEXT NOT NULL,
                        `categoryName` TEXT NOT NULL,
                        `serialNumber` TEXT NOT NULL,
                        `propertyId` TEXT,
                        `roomId` TEXT,
                        `warehouseId` TEXT,
                        `locationLabel` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `purchaseDate` INTEGER,
                        `recordedPrice` REAL,
                        `warrantyEndDate` INTEGER,
                        `warrantyProvider` TEXT NOT NULL,
                        `photoPath` TEXT,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_assets_name` ON `assets` (`name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_assets_propertyId` ON `assets` (`propertyId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_assets_roomId` ON `assets` (`roomId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_assets_status` ON `assets` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_assets_serialNumber` ON `assets` (`serialNumber`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `asset_history` (
                        `id` TEXT NOT NULL,
                        `assetId` TEXT NOT NULL,
                        `actionType` TEXT NOT NULL,
                        `fromValue` TEXT NOT NULL,
                        `toValue` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`assetId`) REFERENCES `assets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_asset_history_assetId` ON `asset_history` (`assetId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_asset_history_createdAt` ON `asset_history` (`createdAt`)")

                // Maintenance Records & Schedules
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `maintenance_records` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `propertyId` TEXT,
                        `roomId` TEXT,
                        `assetId` TEXT,
                        `priority` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `technicianName` TEXT NOT NULL,
                        `recordedCost` REAL NOT NULL,
                        `sparePartItemId` TEXT,
                        `sparePartWarehouseId` TEXT,
                        `sparePartQty` REAL NOT NULL,
                        `photoPath` TEXT,
                        `invoiceRef` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `reportedAt` INTEGER NOT NULL,
                        `completedAt` INTEGER,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_maintenance_records_assetId` ON `maintenance_records` (`assetId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_maintenance_records_propertyId` ON `maintenance_records` (`propertyId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_maintenance_records_roomId` ON `maintenance_records` (`roomId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_maintenance_records_status` ON `maintenance_records` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_maintenance_records_reportedAt` ON `maintenance_records` (`reportedAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `maintenance_schedules` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `assetId` TEXT,
                        `propertyId` TEXT,
                        `roomId` TEXT,
                        `intervalDays` INTEGER NOT NULL,
                        `nextDueAt` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_maintenance_schedules_assetId` ON `maintenance_schedules` (`assetId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_maintenance_schedules_nextDueAt` ON `maintenance_schedules` (`nextDueAt`)")

                // Documents & Links
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `documents` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `docType` TEXT NOT NULL,
                        `filePath` TEXT NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `fileSizeBytes` INTEGER NOT NULL,
                        `extractedText` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_documents_title` ON `documents` (`title`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_documents_docType` ON `documents` (`docType`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_documents_createdAt` ON `documents` (`createdAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `document_links` (
                        `id` TEXT NOT NULL,
                        `documentId` TEXT NOT NULL,
                        `targetType` TEXT NOT NULL,
                        `targetId` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`documentId`) REFERENCES `documents`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_document_links_documentId` ON `document_links` (`documentId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_document_links_targetType_targetId` ON `document_links` (`targetType`, `targetId`)")

                // Projects & Tasks
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `projects` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `propertyId` TEXT,
                        `status` TEXT NOT NULL,
                        `startDate` INTEGER,
                        `dueDate` INTEGER,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_projects_propertyId` ON `projects` (`propertyId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_projects_status` ON `projects` (`status`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `project_tasks` (
                        `id` TEXT NOT NULL,
                        `projectId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `priority` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `dueDate` INTEGER,
                        `notes` TEXT NOT NULL,
                        `completedAt` INTEGER,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_project_tasks_projectId` ON `project_tasks` (`projectId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_project_tasks_status` ON `project_tasks` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_project_tasks_dueDate` ON `project_tasks` (`dueDate`)")

                // Audit log
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `audit_logs` (
                        `id` TEXT NOT NULL,
                        `entityType` TEXT NOT NULL,
                        `entityId` TEXT NOT NULL,
                        `action` TEXT NOT NULL,
                        `summary` TEXT NOT NULL,
                        `actor` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_audit_logs_entityType` ON `audit_logs` (`entityType`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_audit_logs_createdAt` ON `audit_logs` (`createdAt`)")

                // AI conversations, messages, settings
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_conversations` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `mode` TEXT NOT NULL,
                        `scopeType` TEXT,
                        `scopeId` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ai_conversations_mode` ON `ai_conversations` (`mode`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ai_conversations_updatedAt` ON `ai_conversations` (`updatedAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_messages` (
                        `id` TEXT NOT NULL,
                        `conversationId` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `modelUsed` TEXT NOT NULL,
                        `hasAttachment` INTEGER NOT NULL,
                        `attachmentLabel` TEXT,
                        `proposalJson` TEXT,
                        `proposalStatus` TEXT,
                        `isError` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`conversationId`) REFERENCES `ai_conversations`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ai_messages_conversationId` ON `ai_messages` (`conversationId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ai_messages_createdAt` ON `ai_messages` (`createdAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_settings` (
                        `id` TEXT NOT NULL,
                        `aiEnabled` INTEGER NOT NULL,
                        `allowImageAttachments` INTEGER NOT NULL,
                        `allowDocumentAttachments` INTEGER NOT NULL,
                        `allowLocalDataContext` INTEGER NOT NULL,
                        `dailyUsedCount` INTEGER NOT NULL,
                        `dailyQuotaLimit` INTEGER NOT NULL,
                        `lastQuotaDay` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var INSTANCE: AtharDatabase? = null

        fun getInstance(context: Context): AtharDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AtharDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        fun defaultCategories(): List<CategoryEntity> = listOf(
            CategoryEntity("cat_docs", "وثائق رسمية", "description", 0xFF405B37L, 1, true),
            CategoryEntity("cat_electronics", "إلكترونيات", "devices", 0xFF5D7A51L, 2, true),
            CategoryEntity("cat_keys_tools", "مفاتيح وأدوات", "build", 0xFFB69B65L, 3, true),
            CategoryEntity("cat_clothes", "ملابس وموسمية", "checkroom", 0xFF82966BL, 4, true),
            CategoryEntity("cat_memories", "مقتنيات وذكريات", "photo_album", 0xFF9C7B48L, 5, true),
            CategoryEntity("cat_home", "مستلزمات منزلية", "kitchen", 0xFF4F6B46L, 6, true),
            CategoryEntity("cat_books", "كتب ومكتبية", "menu_book", 0xFF6B7F5BL, 7, true),
            CategoryEntity("cat_medical", "طبية وطوارئ", "medical_services", 0xFFA65446L, 8, true)
        )
    }
}
