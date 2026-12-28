package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AtharDatabase
import com.example.data.local.entity.AssetStatus
import com.example.data.local.entity.DocumentType
import com.example.data.local.entity.MaintenancePriority
import com.example.data.local.entity.MaintenanceStatus
import com.example.data.local.entity.PropertyType
import com.example.data.local.entity.PurchaseStatus
import com.example.data.local.entity.RoomType
import com.example.data.local.entity.StockCountStatus
import com.example.data.local.entity.StockTransactionType
import com.example.data.local.entity.StorageLocationType
import com.example.data.local.entity.WarehouseMode
import com.example.data.repository.AtharRepository
import com.example.data.repository.OperationsRepository
import com.example.data.repository.WarehouseRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AtharPlatformRobolectricTest {
    private lateinit var context: Context
    private lateinit var db: AtharDatabase
    private lateinit var atharRepo: AtharRepository
    private lateinit var warehouseRepo: WarehouseRepository
    private lateinit var opsRepo: OperationsRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AtharDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        atharRepo = AtharRepository(db)
        warehouseRepo = WarehouseRepository(db)
        opsRepo = OperationsRepository(db, warehouseRepo)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun migration1To2_createsAllV2TablesAndPreservesExistingV1Data() {
        val dbName = "migration_test_v1_v2.db"
        context.deleteDatabase(dbName)
        val rawFile = context.getDatabasePath(dbName)
        rawFile.parentFile?.mkdirs()

        // Build a minimal v1 SQLite database matching AtharDatabase v1 core tables
        val sqlite = SQLiteDatabase.openOrCreateDatabase(rawFile, null)
        sqlite.version = 1
        sqlite.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `properties` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `name` TEXT NOT NULL,
                `type` TEXT NOT NULL,
                `address` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        sqlite.execSQL(
            "INSERT INTO properties (id, name, type, address, notes, createdAt, updatedAt) VALUES ('prop_legacy', 'بيت قديم', 'HOME', 'الرياض', 'بيانات يجب حفظها', 1000, 1000)"
        )
        sqlite.close()

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                override fun onCreate(db: SupportSQLiteDatabase) {}
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                    AtharDatabase.MIGRATION_1_2.migrate(db)
                }
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val upgradedDb = helper.writableDatabase

        // 1. Existing v1 row is untouched
        val propCursor = upgradedDb.query("SELECT id, name FROM properties WHERE id = 'prop_legacy'")
        assertTrue(propCursor.moveToFirst())
        assertEquals("بيت قديم", propCursor.getString(1))
        propCursor.close()

        // 2. All expected v2 tables exist
        val expectedTables = listOf(
            "warehouses", "storage_locations", "inventory_items", "stock_balances",
            "stock_transactions", "stock_counts", "stock_count_lines", "suppliers",
            "purchase_records", "purchase_lines", "assets", "asset_history",
            "maintenance_records", "maintenance_schedules", "documents", "document_links",
            "projects", "project_tasks", "audit_logs", "ai_conversations", "ai_messages", "ai_settings"
        )
        expectedTables.forEach { table ->
            val c = upgradedDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='$table'")
            assertTrue("Missing table after MIGRATION_1_2: $table", c.moveToFirst())
            c.close()
        }

        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun warehouseLedger_enforcesIdempotencyNoNegativeStockTransferAndReversal() = runBlocking {
        val whMain = warehouseRepo.createWarehouse("المستودع الرئيسي", WarehouseMode.COMMERCIAL, branchName = "الفرع 1")
        val whSub = warehouseRepo.createWarehouse("مخزن المنزل", WarehouseMode.PERSONAL)
        val zone = warehouseRepo.addStorageLocation(whMain.id, StorageLocationType.ZONE, "منطقة أ", code = "Z-A")
        val shelf = warehouseRepo.addStorageLocation(whMain.id, StorageLocationType.SHELF, "رف 1", parentLocationId = zone.id, code = "S-1")

        val item = warehouseRepo.createInventoryItemWithInitialStock(
            name = "فلتر ماء",
            warehouseId = whMain.id,
            locationId = shelf.id,
            initialQty = 10.0,
            unit = "قطعة",
            sku = "FLT-01",
            barcode = "628100001",
            minStock = 4.0,
            isCommercial = true
        )

        // Idempotency: posting the exact same key twice must return original tx and NOT double-add
        val tx1 = warehouseRepo.recordStockTransaction(
            itemId = item.id,
            warehouseId = whMain.id,
            txType = StockTransactionType.ADD,
            quantity = 5.0,
            idempotencyKey = "dup_key_123",
            reason = "توريد"
        )
        val tx2 = warehouseRepo.recordStockTransaction(
            itemId = item.id,
            warehouseId = whMain.id,
            txType = StockTransactionType.ADD,
            quantity = 5.0,
            idempotencyKey = "dup_key_123",
            reason = "إعادة محاولة"
        )
        assertEquals(tx1.id, tx2.id)
        assertEquals(15.0, db.warehouseDao().getBalanceOnce(item.id, whMain.id)!!.onHandQty, 0.001)

        // Negative stock rejection
        try {
            warehouseRepo.recordStockTransaction(
                itemId = item.id,
                warehouseId = whMain.id,
                txType = StockTransactionType.ISSUE,
                quantity = 50.0,
                reason = "صرف غير مسموح"
            )
            fail("Expected negative stock to be rejected")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("سالب"))
        }

        // Reserve & prevent issuing reserved stock
        warehouseRepo.recordStockTransaction(item.id, whMain.id, StockTransactionType.RESERVE, 10.0, reason = "حجز طلب")
        assertEquals(5.0, db.warehouseDao().getBalanceOnce(item.id, whMain.id)!!.availableQty, 0.001)
        try {
            warehouseRepo.recordStockTransaction(item.id, whMain.id, StockTransactionType.ISSUE, 8.0, reason = "صرف محجوز")
            fail("Expected issuing reserved stock to fail")
        } catch (_: IllegalArgumentException) {}
        warehouseRepo.recordStockTransaction(item.id, whMain.id, StockTransactionType.UNRESERVE, 10.0, reason = "إلغاء حجز")

        // Atomic transfer between two warehouses
        warehouseRepo.transferStock(item.id, whMain.id, whSub.id, 6.0, reason = "نقل للمنزل")
        assertEquals(9.0, db.warehouseDao().getBalanceOnce(item.id, whMain.id)!!.onHandQty, 0.001)
        assertEquals(6.0, db.warehouseDao().getBalanceOnce(item.id, whSub.id)!!.onHandQty, 0.001)

        // Warehouse comparison
        val comparison = warehouseRepo.compareWarehouses(whMain.id, whSub.id)
        assertEquals(1, comparison.size)
        assertEquals(9.0, comparison[0].warehouseAQty, 0.001)
        assertEquals(6.0, comparison[0].warehouseBQty, 0.001)

        // Reversal preserves immutable ledger
        val txCountBefore = db.warehouseDao().getAllTransactionsOnce().size
        val revTx = warehouseRepo.reverseTransaction(tx1.id, reason = "عكس التوريد")
        val txCountAfter = db.warehouseDao().getAllTransactionsOnce().size
        assertEquals(txCountBefore + 1, txCountAfter)
        assertEquals(tx1.id, revTx.reversalOfTransactionId)
        assertEquals(4.0, db.warehouseDao().getBalanceOnce(item.id, whMain.id)!!.onHandQty, 0.001)

        // Low-stock check now catches item (4.0 <= minStock 4.0) with full location path!
        val low = warehouseRepo.getLowStockEntriesOnce()
        assertEquals(1, low.size)
        assertTrue(low[0].locationPath.contains("منطقة أ"))
        assertTrue(low[0].locationPath.contains("رف 1"))

        // SKU / barcode search
        val skuFound = db.warehouseDao().searchInventoryItems("FLT-01")
        assertEquals(1, skuFound.size)
        val bcFound = db.warehouseDao().searchInventoryItems("628100001")
        assertEquals(1, bcFound.size)
    }

    @Test
    fun purchaseDraft_doesNotAffectStockUntilReceivedAndNeverDoubles() = runBlocking {
        val wh = warehouseRepo.createWarehouse("مستودع التوريد", WarehouseMode.COMMERCIAL)
        val sup = warehouseRepo.createSupplier("مورد التقنية", phone = "0500000000")
        val item = warehouseRepo.createInventoryItemWithInitialStock("كابل شبكة", wh.id, initialQty = 5.0)

        val po = warehouseRepo.createPurchaseOrderDraft(
            warehouseId = wh.id,
            supplierId = sup.id,
            invoiceNumber = "INV-2026-01",
            lines = listOf(Triple(item.id, 20.0, 15.0))
        )
        assertEquals(PurchaseStatus.DRAFT.name, po.status)
        // Draft MUST NOT increase stock
        assertEquals(5.0, db.warehouseDao().getBalanceOnce(item.id, wh.id)!!.onHandQty, 0.001)

        // First receive adds exactly +20
        val received = warehouseRepo.receivePurchase(po.id, receiveBatchKey = "batch_1")
        assertEquals(PurchaseStatus.RECEIVED.name, received.status)
        assertEquals(25.0, db.warehouseDao().getBalanceOnce(item.id, wh.id)!!.onHandQty, 0.001)

        // Calling receive again MUST NOT double-add
        warehouseRepo.receivePurchase(po.id, receiveBatchKey = "batch_2")
        assertEquals(25.0, db.warehouseDao().getBalanceOnce(item.id, wh.id)!!.onHandQty, 0.001)
    }

    @Test
    fun stockCount_calculatesVarianceAndPostsAdjustmentsOnApproval() = runBlocking {
        val wh = warehouseRepo.createWarehouse("مخزن الجرد", WarehouseMode.PERSONAL)
        val item = warehouseRepo.createInventoryItemWithInitialStock("علبة مسامير", wh.id, initialQty = 12.0)

        val sc = warehouseRepo.createStockCount(wh.id, "جرد ربع سنوي", mapOf(item.id to 9.0))
        assertEquals(StockCountStatus.DRAFT.name, sc.status)
        val lines = db.warehouseDao().getLinesForStockCountOnce(sc.id)
        assertEquals(-3.0, lines.first().varianceQty, 0.001)

        // Draft does not alter balance
        assertEquals(12.0, db.warehouseDao().getBalanceOnce(item.id, wh.id)!!.onHandQty, 0.001)

        // Approve posts compensating variance adjustment
        val approved = warehouseRepo.approveStockCount(sc.id)
        assertEquals(StockCountStatus.APPROVED.name, approved.status)
        assertEquals(9.0, db.warehouseDao().getBalanceOnce(item.id, wh.id)!!.onHandQty, 0.001)
    }

    @Test
    fun operationsAndReports_computeStrictlyFromRealDatabase() = runBlocking {
        val prop = atharRepo.createProperty("الفيلا الرئيسية", PropertyType.HOME)
        val bld = atharRepo.createBuilding(prop.id, "المبنى الرئيسي")
        val flr = atharRepo.createFloor(bld.id, "الأرضي", 0)
        atharRepo.createRoom(prop.id, bld.id, flr.id, "المجلس", RoomType.LIVING)

        val wh = warehouseRepo.createWarehouse("مخزن الصيانة", WarehouseMode.PERSONAL)
        val bulb = warehouseRepo.createInventoryItemWithInitialStock("لمبة LED", wh.id, initialQty = 10.0)

        val asset = opsRepo.createAsset(
            name = "مكيف سبليت",
            assetType = "تكييف",
            serialNumber = "AC-99",
            locationLabel = "المجلس",
            recordedPrice = 2400.0,
            warrantyEndDate = System.currentTimeMillis() + 15L * 24L * 3600L * 1000L
        )
        opsRepo.updateAssetStatus(asset.id, AssetStatus.NEEDS_MAINTENANCE, "فحص سنوي")
        assertTrue(opsRepo.assetHistoryFlow.first().size >= 2)

        // Maintenance consumes 2 bulbs atomically from warehouse
        val mnt = opsRepo.createMaintenanceRecord(
            title = "تبديل إضاءة وصيانة مكيف",
            assetId = asset.id,
            priority = MaintenancePriority.HIGH,
            recordedCost = 350.0,
            sparePartItemId = bulb.id,
            sparePartWarehouseId = wh.id,
            sparePartQty = 2.0
        )
        assertEquals(8.0, db.warehouseDao().getBalanceOnce(bulb.id, wh.id)!!.onHandQty, 0.001)
        opsRepo.updateMaintenanceStatus(mnt.id, MaintenanceStatus.OPEN)

        val doc = opsRepo.saveDocument(
            title = "فاتورة المكيف",
            docType = DocumentType.INVOICE,
            filePath = "/tmp/fake.pdf",
            mimeType = "application/pdf",
            fileSizeBytes = 2048L,
            linkTargetType = "ASSET",
            linkTargetId = asset.id
        )
        assertNotNull(doc.id)

        val proj = opsRepo.createProject("تجديد الإضاءة")
        val t1 = opsRepo.addTask(proj.id, "شراء لمبات")
        opsRepo.addTask(proj.id, "التركيب")
        opsRepo.setTaskCompleted(t1, true)

        val report = opsRepo.generateReportSummary()
        assertEquals(1, report.propertiesCount)
        assertEquals(1, report.roomsCount)
        assertEquals(1, report.roomsMissingMeasurementsCount)
        assertEquals(1, report.warehousesCount)
        assertEquals(1, report.inventoryItemsCount)
        assertEquals(1, report.assetsCount)
        assertEquals(1, report.warrantiesExpiringSoonCount)
        assertEquals(1, report.openMaintenanceCount)
        assertEquals(350.0, report.totalMaintenanceCost, 0.001)
        assertEquals(1, report.projectsCount)
        assertEquals(2, report.totalTasksCount)
        assertEquals(1, report.completedTasksCount)
        assertEquals(1, report.documentsCount)
        assertFalse(report.stockTransactionsCount == 0)
    }
}
