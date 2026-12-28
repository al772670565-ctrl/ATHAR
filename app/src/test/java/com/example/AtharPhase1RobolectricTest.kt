package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupManager
import com.example.data.local.AtharDatabase
import com.example.data.local.entity.PropertyType
import com.example.data.local.entity.RoomType
import com.example.data.local.entity.SpatialNodeType
import com.example.data.repository.AtharRepository
import com.example.data.storage.LocalPhotoManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AtharPhase1RobolectricTest {

    private lateinit var context: Context
    private lateinit var dbFileName: String
    private lateinit var database: AtharDatabase
    private lateinit var repository: AtharRepository
    private lateinit var photoManager: LocalPhotoManager
    private lateinit var backupManager: BackupManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbFileName = "athar_test_${System.nanoTime()}.db"
        database = openDatabase()
        repository = AtharRepository(database)
        photoManager = LocalPhotoManager(context)
        backupManager = BackupManager(context, repository, photoManager)
    }

    @After
    fun tearDown() {
        if (database.isOpen) {
            database.close()
        }
        context.deleteDatabase(dbFileName)
        photoManager.photosDir.listFiles()?.forEach { it.delete() }
        backupManager.backupsDir.listFiles()?.forEach { it.delete() }
    }

    private fun openDatabase(): AtharDatabase {
        return Room.databaseBuilder(context, AtharDatabase::class.java, dbFileName)
            .allowMainThreadQueries()
            .build()
    }

    @Test
    fun phase1_fullCoreLifecycle_persistsAcrossRestart_andRestoresFromBackup() = runBlocking {
        repository.ensureDefaultCategoriesSeeded()

        // 1. إضافة منزل
        val property = repository.createProperty(
            name = "منزل العائلة",
            type = PropertyType.HOME,
            address = "الرياض"
        )
        val buildings = repository.buildingsFlow.first().filter { it.propertyId == property.id }
        assertEquals(1, buildings.size)
        val building = buildings.first()
        val floors = repository.floorsFlow.first().filter { it.buildingId == building.id }
        assertEquals(1, floors.size)
        val floor = floors.first()

        // 2. إضافة غرفة
        val room = repository.createRoom(
            propertyId = property.id,
            buildingId = building.id,
            floorId = floor.id,
            name = "غرفة المكتب",
            roomType = RoomType.OFFICE
        )

        // إنشاء صندوق داخل الغرفة
        val box = repository.createSpatialNode(
            roomId = room.id,
            nodeType = SpatialNodeType.CONTAINER,
            name = "صندوق المفاتيح والأوراق",
            code = "B-01"
        )

        // 3 & 4. حفظ صورة محليًا وإضافة غرض
        val testBitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val savedPhotoPath = photoManager.saveBitmapAsPhoto(testBitmap, highQuality = false)
        assertTrue("Saved local photo file must exist", File(savedPhotoPath).exists())

        val item = repository.createItem(
            name = "مفاتيح السيارة الاحتياطية",
            description = "المفتاح الثاني مع ميدالية جلدية",
            categoryId = "cat_keys_tools",
            propertyId = property.id,
            roomId = room.id,
            spatialNodeId = null,
            quantity = 1,
            tags = "سيارة,مفتاح",
            photoPaths = listOf(savedPhotoPath)
        )

        // 5 & 6. إغلاق قاعدة البيانات وإعادة فتحها لمحاكاة إغلاق التطبيق وإعادة تشغيله
        database.close()
        database = openDatabase()
        repository = AtharRepository(database)
        backupManager = BackupManager(context, repository, photoManager)

        val persistedProperties = repository.propertiesFlow.first()
        assertEquals(1, persistedProperties.size)
        assertEquals("منزل العائلة", persistedProperties.first().name)

        // 7. البحث عن الغرض
        val resolvedAfterRestart = repository.resolvedItemsFlow.first()
        val searchMatches = resolvedAfterRestart.filter {
            it.item.name.contains("مفاتيح") || it.logicalPath.contains("غرفة المكتب")
        }
        assertEquals(1, searchMatches.size)
        val loadedItem = searchMatches.first()
        assertEquals(item.id, loadedItem.item.id)
        assertNotNull(loadedItem.item.primaryPhotoPath)
        assertTrue(File(loadedItem.item.primaryPhotoPath!!).exists())
        assertTrue(loadedItem.logicalPath.contains("غرفة المكتب"))

        // 8. نقل الغرض إلى صندوق
        repository.moveItem(
            itemId = item.id,
            toPropertyId = property.id,
            toRoomId = room.id,
            toSpatialNodeId = box.id,
            note = "حفظ في الصندوق المخصص"
        )

        val movedItem = repository.resolvedItemsFlow.first().first { it.item.id == item.id }
        assertEquals(box.id, movedItem.item.spatialNodeId)
        assertTrue(movedItem.logicalPath.contains("صندوق المفاتيح والأوراق"))

        // 9. استعراض سجل النقل
        val history = repository.moveHistoryFlow.first().filter { it.itemId == item.id }
        assertEquals(2, history.size)
        assertTrue(history.first().toLogicalPath.contains("صندوق المفاتيح والأوراق"))
        assertEquals("حفظ في الصندوق المخصص", history.first().note)

        // 10. إنشاء نسخة احتياطية ثم مسح البيانات والصور واستعادتها
        val backupInfo = backupManager.createLocalBackup()
        assertTrue(File(backupInfo.filePath).exists())

        // Wipe DB & delete photo file to prove restore reconstructs everything
        repository.deleteProperty(property.id)
        repository.deleteItem(item.id)
        File(savedPhotoPath).delete()
        assertFalse(File(savedPhotoPath).exists())
        assertTrue(repository.propertiesFlow.first().isEmpty())
        assertTrue(repository.itemsFlow.first().isEmpty())

        val summary = backupManager.restoreFromLocalFile(backupInfo.filePath)
        assertNotNull(summary)
        assertEquals(1, summary!!.propertiesCount)
        assertEquals(1, summary.roomsCount)
        assertEquals(1, summary.containersCount)
        assertEquals(1, summary.itemsCount)
        assertEquals(1, summary.photosRestored)

        val restoredItems = repository.resolvedItemsFlow.first()
        assertEquals(1, restoredItems.size)
        assertEquals("مفاتيح السيارة الاحتياطية", restoredItems.first().item.name)
        assertTrue(restoredItems.first().logicalPath.contains("صندوق المفاتيح والأوراق"))
        val restoredPhotoPath = restoredItems.first().item.primaryPhotoPath
        assertNotNull(restoredPhotoPath)
        assertTrue("Restored photo file must exist", File(restoredPhotoPath!!).exists())

        val restoredHistory = repository.moveHistoryFlow.first()
        assertEquals(2, restoredHistory.size)
    }
}
