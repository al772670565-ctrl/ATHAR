package com.example

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupManager
import com.example.data.local.AtharDatabase
import com.example.data.local.entity.GeometricValidationState
import com.example.data.local.entity.PropertyType
import com.example.data.local.entity.RoomType
import com.example.data.local.entity.SpatialNodeType
import com.example.data.repository.AtharRepository
import com.example.data.storage.LocalPhotoManager
import com.example.spatial.engine.HitKind
import com.example.spatial.engine.SpatialCamera3D
import com.example.spatial.engine.SpatialMath3D
import com.example.spatial.model.OpeningType
import com.example.spatial.model.SpatialModelCodec
import com.example.spatial.model.SpatialOpening
import com.example.spatial.model.SpatialWall
import com.example.spatial.model.Vec3
import com.example.spatial.scan.ArCoreSupportStatus
import com.example.spatial.scan.CameraScanProcessor
import com.example.spatial.scan.DeviceScanCapability
import com.example.spatial.scan.DeviceScanInspector
import com.example.spatial.scan.ScanSectorSample
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AtharPhase2RobolectricTest {

    private lateinit var context: Context
    private lateinit var dbFileName: String
    private lateinit var database: AtharDatabase
    private lateinit var repository: AtharRepository
    private lateinit var photoManager: LocalPhotoManager
    private lateinit var backupManager: BackupManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbFileName = "athar_phase2_test_${System.nanoTime()}.db"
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
    fun phase2_deviceScanInspection_andHybridDraftMarkingIncompleteParts() {
        val inspected = DeviceScanInspector.inspect(context)
        // On JVM Robolectric, ARCore/Depth must safely report unavailable rather than falsely claiming support
        assertFalse(inspected.depthApiSupported)
        assertFalse(inspected.canUseFullArCore)

        // Simulate partial 3-sector scan without Depth API
        val partialSamples = listOf(
            ScanSectorSample(sectorIndex = 0, pitchDeg = 0f, estimatedWallDistanceMeters = 2.4f, hasArPlaneOrDepth = false),
            ScanSectorSample(sectorIndex = 1, pitchDeg = 2f, estimatedWallDistanceMeters = 2.1f, hasArPlaneOrDepth = false),
            ScanSectorSample(sectorIndex = 4, pitchDeg = -3f, estimatedWallDistanceMeters = 2.3f, hasArPlaneOrDepth = false)
        )
        val noDepthCapability = DeviceScanCapability(
            hasCamera = true,
            arCoreStatus = ArCoreSupportStatus.UNSUPPORTED,
            depthApiSupported = false
        )

        val draft = CameraScanProcessor.buildDraftFromScanSamples(
            roomId = "room_scan_01",
            existingModelId = null,
            existingVersion = 0,
            samples = partialSamples,
            capability = noDepthCapability
        )

        assertEquals("HYBRID", draft.sourceType)
        assertEquals(1, draft.version)
        assertEquals(37, draft.scanCoveragePercent)
        assertFalse(draft.hasDepthData)
        assertTrue("Partial/no-depth scan must flag incomplete walls honestly", draft.incompleteParts.isNotEmpty())
        assertTrue(draft.walls.all { it.isIncomplete })
    }

    @Test
    fun phase2_manualEdit_3DPinning_modelVersioning_andBackupRestore() = runBlocking {
        repository.ensureDefaultCategoriesSeeded()

        val property = repository.createProperty("منزل أثَر", PropertyType.HOME)
        val building = repository.buildingsFlow.first().first { it.propertyId == property.id }
        val floor = repository.floorsFlow.first().first { it.buildingId == building.id }
        val room = repository.createRoom(
            propertyId = property.id,
            buildingId = building.id,
            floorId = floor.id,
            name = "الصالة الرئيسية",
            roomType = RoomType.LIVING
        )

        // Add furniture / cabinet & update its 3D transform
        val cabinet = repository.createSpatialNode(
            roomId = room.id,
            nodeType = SpatialNodeType.STORAGE,
            name = "خزانة الكتب"
        )
        repository.updateSpatialNodeTransform3D(
            nodeId = cabinet.id,
            localPosX = 1.1f,
            localPosY = 0f,
            localPosZ = -0.9f,
            rotY = 90f,
            scaleX = 1.2f,
            scaleY = 2.0f,
            scaleZ = 0.55f
        )

        // Create & save initial RoomGeometryModel (v1) via manual editor
        val initialGeo = SpatialModelCodec.buildDefaultRoomGeometry(room, indexOnFloor = 0)
        val resizedGeo = SpatialModelCodec.rebuildRectangularWallsPreservingOpenings(
            base = initialGeo,
            newWidth = 5.4f,
            newLength = 4.2f,
            newHeight = 3.0f
        ).copy(
            openings = initialGeo.openings + SpatialOpening(
                id = "op_custom_win",
                wallId = initialGeo.walls[1].id,
                type = OpeningType.WINDOW,
                offsetRatio = 0.4f,
                widthMeters = 1.1f,
                heightMeters = 1.0f,
                sillHeightMeters = 1.0f
            ),
            walls = initialGeo.walls + SpatialWall(
                id = "w_partition_1",
                startX = -0.5f,
                startZ = -1.0f,
                endX = 0.5f,
                endZ = -1.0f,
                height = 2.4f,
                isIncomplete = false
            )
        )

        val savedV1 = repository.saveRoomSpatialModel(room.id, resizedGeo)
        assertNotNull(savedV1)
        assertEquals(1, savedV1!!.version)

        // Pin two items in 3D: one near center, one near far corner (+2.4m, +1.8m)
        val centerItem = repository.createItem(
            name = "مفاتيح البيت",
            categoryId = "cat_keys_tools",
            propertyId = property.id,
            roomId = room.id
        )
        val cornerItem = repository.createItem(
            name = "صندوق الذكريات",
            categoryId = "cat_memories",
            propertyId = property.id,
            roomId = room.id
        )
        repository.pinItemIn3D(centerItem.id, room.id, localPosX = 0.4f, localPosY = 0.85f, localPosZ = -0.3f)
        repository.pinItemIn3D(cornerItem.id, room.id, localPosX = 2.45f, localPosY = 0.2f, localPosZ = 1.85f)

        // Close and reopen DB to prove persistence of 3D geometry, node transforms, and item coordinates
        database.close()
        database = openDatabase()
        repository = AtharRepository(database)
        backupManager = BackupManager(context, repository, photoManager)

        val geometries = repository.roomGeometriesFlow.first()
        val loadedGeo = geometries[room.id]
        assertNotNull(loadedGeo)
        assertEquals(5.4f, loadedGeo!!.widthMeters, 0.01f)
        assertEquals(4.2f, loadedGeo.lengthMeters, 0.01f)
        assertEquals(3, loadedGeo.openings.size)
        assertEquals(1, loadedGeo.version)

        val loadedCenter = repository.itemsFlow.first().first { it.id == centerItem.id }
        assertEquals(0.4f, loadedCenter.localPosX ?: -1f, 0.001f)
        assertEquals(0.85f, loadedCenter.localPosY ?: -1f, 0.001f)
        assertEquals(-0.3f, loadedCenter.localPosZ ?: 0f, 0.001f)
        assertEquals(savedV1.id, loadedCenter.modelId)
        assertEquals(1, loadedCenter.modelVersion)
        assertEquals(GeometricValidationState.VALIDATED.name, loadedCenter.validationState)

        // Update room dimensions (v2) to shrink width to 2.2m -> centerItem stays inside (PENDING_VALIDATION),
        // cornerItem (x=2.45m) falls outside halfWidth+0.25 (NEEDS_REALIGNMENT), coordinates preserved!
        val shrunkGeo = SpatialModelCodec.rebuildRectangularWallsPreservingOpenings(
            base = loadedGeo,
            newWidth = 2.2f,
            newLength = 2.2f,
            newHeight = 2.8f
        )
        val savedV2 = repository.saveRoomSpatialModel(room.id, shrunkGeo)
        assertNotNull(savedV2)
        assertEquals(2, savedV2!!.version)

        val itemsAfterV2 = repository.itemsFlow.first().associateBy { it.id }
        assertEquals(GeometricValidationState.PENDING_VALIDATION.name, itemsAfterV2[centerItem.id]!!.validationState)
        assertEquals(GeometricValidationState.NEEDS_REALIGNMENT.name, itemsAfterV2[cornerItem.id]!!.validationState)
        // Verify coordinates were NOT wiped or corrupted by model update
        assertEquals(2.45f, itemsAfterV2[cornerItem.id]!!.localPosX ?: -1f, 0.001f)

        // Backup ZIP export -> wipe -> restore preserves SpatialModels & 3D coordinates
        val backup = backupManager.createLocalBackup()
        repository.deleteProperty(property.id)
        repository.deleteItem(centerItem.id)
        repository.deleteItem(cornerItem.id)
        assertTrue(repository.spatialModelsFlow.first().isEmpty())

        val summary = backupManager.restoreFromLocalFile(backup.filePath)
        assertNotNull(summary)
        assertEquals(1, summary!!.roomsCount)
        assertEquals(2, summary.itemsCount)

        val restoredGeo = repository.roomGeometriesFlow.first()[room.id]
        assertNotNull(restoredGeo)
        assertEquals(2.2f, restoredGeo!!.widthMeters, 0.01f)
        assertEquals(2, restoredGeo.version)

        val restoredItems = repository.itemsFlow.first().associateBy { it.id }
        assertEquals(0.4f, restoredItems[centerItem.id]!!.localPosX ?: -1f, 0.001f)
        assertEquals(0.85f, restoredItems[centerItem.id]!!.localPosY ?: -1f, 0.001f)
        assertEquals(GeometricValidationState.NEEDS_REALIGNMENT.name, restoredItems[cornerItem.id]!!.validationState)

        // Moving pinned item to a new room clears stale 3D coordinates safely
        val room2 = repository.createRoom(property.id, building.id, floor.id, "المخزن", RoomType.STORAGE)
        repository.moveItem(centerItem.id, property.id, room2.id, null, "نقل للمخزن")
        val movedItem = repository.itemsFlow.first().first { it.id == centerItem.id }
        assertNull(movedItem.localPosX)
        assertEquals(GeometricValidationState.NEEDS_REALIGNMENT.name, movedItem.validationState)
    }

    @Test
    fun phase2_spatialMath3D_projection_raycast_andHitTestingAreConsistent() {
        val camera = SpatialCamera3D(
            target = Vec3(0f, 0.8f, 0f),
            yawDeg = 35f,
            pitchDeg = 32f,
            distance = 8.0f
        )
        val width = 1080f
        val height = 1920f

        val worldPoint = Vec3(1.25f, 0.85f, -0.75f)
        val projected = SpatialMath3D.project(worldPoint, camera, width, height)
        assertNotNull(projected)

        // Raycast from projected screen point back to horizontal plane y = 0.85f
        val rayHit = SpatialMath3D.raycastHorizontalPlane(
            tapX = projected!!.x,
            tapY = projected.y,
            camera = camera,
            viewportWidth = width,
            viewportHeight = height,
            planeY = 0.85f
        )
        assertNotNull(rayHit)
        assertEquals(worldPoint.x, rayHit!!.x, 0.03f)
        assertEquals(worldPoint.y, rayHit.y, 0.001f)
        assertEquals(worldPoint.z, rayHit.z, 0.03f)

        // Cuboid quad builder generates 6 faces for a 3D box
        val quads = SpatialMath3D.buildCuboidQuads(
            center = worldPoint,
            sizeX = 0.8f,
            sizeY = 1.2f,
            sizeZ = 0.6f,
            rotYDeg = 15f,
            baseColor = Color(0xFF405B37),
            strokeColor = Color.Black,
            camera = camera,
            viewportWidth = width,
            viewportHeight = height
        )
        assertEquals(6, quads.size)

        // Hit-testing selects nearest target cleanly
        val farRoom = SpatialMath3D.buildBoundingHitTarget(
            id = "room_far",
            kind = HitKind.ROOM,
            center = Vec3(-2f, 1.0f, -3f),
            sizeX = 3f,
            sizeY = 2f,
            sizeZ = 3f,
            camera = camera,
            viewportWidth = width,
            viewportHeight = height
        )
        val nearPin = SpatialMath3D.buildBoundingHitTarget(
            id = "pin_near",
            kind = HitKind.ITEM_PIN,
            center = worldPoint,
            sizeX = 0.3f,
            sizeY = 0.3f,
            sizeZ = 0.3f,
            camera = camera,
            viewportWidth = width,
            viewportHeight = height
        )
        assertNotNull(farRoom)
        assertNotNull(nearPin)

        val picked = SpatialMath3D.pickHitTarget(
            tap = Offset(projected.x, projected.y),
            targets = listOf(farRoom!!, nearPin!!)
        )
        assertNotNull(picked)
        assertEquals("pin_near", picked!!.id)
    }
}
