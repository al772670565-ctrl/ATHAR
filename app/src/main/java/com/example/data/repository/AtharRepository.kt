package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AtharDatabase
import com.example.data.local.entity.BuildingEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.FloorEntity
import com.example.data.local.entity.GeometricValidationState
import com.example.data.local.entity.ItemEntity
import com.example.data.local.entity.ItemPhotoEntity
import com.example.data.local.entity.MoveHistoryEntity
import com.example.data.local.entity.PropertyEntity
import com.example.data.local.entity.PropertyType
import com.example.data.local.entity.RoomEntity
import com.example.data.local.entity.RoomType
import com.example.data.local.entity.SpatialModelEntity
import com.example.data.local.entity.SpatialNodeEntity
import com.example.data.local.entity.SpatialNodeType
import com.example.spatial.model.RoomGeometryModel
import com.example.spatial.model.SpatialModelCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.UUID
import kotlin.math.abs

data class AtharSnapshot(
    val properties: List<PropertyEntity>,
    val buildings: List<BuildingEntity>,
    val floors: List<FloorEntity>,
    val rooms: List<RoomEntity>,
    val spatialNodes: List<SpatialNodeEntity>,
    val spatialModels: List<SpatialModelEntity>,
    val categories: List<CategoryEntity>,
    val items: List<ItemEntity>,
    val itemPhotos: List<ItemPhotoEntity>,
    val moveHistory: List<MoveHistoryEntity>
)

data class ResolvedItem(
    val item: ItemEntity,
    val category: CategoryEntity?,
    val property: PropertyEntity?,
    val building: BuildingEntity?,
    val floor: FloorEntity?,
    val room: RoomEntity?,
    val nodeChain: List<SpatialNodeEntity>,
    val logicalPath: String,
    val photos: List<ItemPhotoEntity>
)

data class ResolvedContainer(
    val node: SpatialNodeEntity,
    val property: PropertyEntity?,
    val building: BuildingEntity?,
    val floor: FloorEntity?,
    val room: RoomEntity?,
    val logicalPath: String,
    val itemCount: Int
)

class AtharRepository(private val database: AtharDatabase) {
    private val spatialDao = database.spatialDao()
    private val itemDao = database.itemDao()
    private val categoryDao = database.categoryDao()

    val propertiesFlow: Flow<List<PropertyEntity>> = spatialDao.observeAllProperties()
    val buildingsFlow: Flow<List<BuildingEntity>> = spatialDao.observeAllBuildings()
    val floorsFlow: Flow<List<FloorEntity>> = spatialDao.observeAllFloors()
    val roomsFlow: Flow<List<RoomEntity>> = spatialDao.observeAllRooms()
    val spatialNodesFlow: Flow<List<SpatialNodeEntity>> = spatialDao.observeAllSpatialNodes()
    val containersFlow: Flow<List<SpatialNodeEntity>> = spatialDao.observeAllContainers()
    val categoriesFlow: Flow<List<CategoryEntity>> = categoryDao.observeAllCategories()
    val itemsFlow: Flow<List<ItemEntity>> = itemDao.observeAllItems()
    val itemPhotosFlow: Flow<List<ItemPhotoEntity>> = itemDao.observeAllPhotos()
    val moveHistoryFlow: Flow<List<MoveHistoryEntity>> = itemDao.observeAllMoveHistory()
    val spatialModelsFlow: Flow<List<SpatialModelEntity>> = spatialDao.observeAllSpatialModels()

    val roomGeometriesFlow: Flow<Map<String, RoomGeometryModel>> = combine(
        roomsFlow,
        spatialModelsFlow
    ) { rooms, models ->
        val activeModelByRoom = models
            .filter { it.scopeType == "ROOM" && it.isActive }
            .associateBy { it.scopeId }
        val roomsByFloor = rooms.groupBy { it.floorId }
        val result = LinkedHashMap<String, RoomGeometryModel>(rooms.size)
        roomsByFloor.values.forEach { floorRooms ->
            floorRooms.forEachIndexed { idx, room ->
                val activeModel = activeModelByRoom[room.id]
                val decoded = if (activeModel != null) {
                    SpatialModelCodec.decode(activeModel.boundsJson, room, idx)
                        ?.copy(modelId = activeModel.id, version = activeModel.version)
                } else {
                    SpatialModelCodec.buildDefaultRoomGeometry(room, idx)
                }
                if (decoded != null) {
                    result[room.id] = decoded
                }
            }
        }
        result
    }

    val resolvedItemsFlow: Flow<List<ResolvedItem>> = combine(
        itemsFlow,
        categoriesFlow,
        propertiesFlow,
        buildingsFlow,
        floorsFlow,
        roomsFlow,
        spatialNodesFlow,
        itemPhotosFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val items = values[0] as List<ItemEntity>
        @Suppress("UNCHECKED_CAST")
        val categories = (values[1] as List<CategoryEntity>).associateBy { it.id }
        @Suppress("UNCHECKED_CAST")
        val properties = (values[2] as List<PropertyEntity>).associateBy { it.id }
        @Suppress("UNCHECKED_CAST")
        val buildings = (values[3] as List<BuildingEntity>).associateBy { it.id }
        @Suppress("UNCHECKED_CAST")
        val floors = (values[4] as List<FloorEntity>).associateBy { it.id }
        @Suppress("UNCHECKED_CAST")
        val rooms = (values[5] as List<RoomEntity>).associateBy { it.id }
        @Suppress("UNCHECKED_CAST")
        val nodes = (values[6] as List<SpatialNodeEntity>).associateBy { it.id }
        @Suppress("UNCHECKED_CAST")
        val photosByItem = (values[7] as List<ItemPhotoEntity>).groupBy { it.itemId }

        items.map { item ->
            val room = item.roomId?.let { rooms[it] }
            val floor = room?.floorId?.let { floors[it] }
            val building = room?.buildingId?.let { buildings[it] } ?: floor?.buildingId?.let { buildings[it] }
            val property = (item.propertyId ?: room?.propertyId ?: building?.propertyId)?.let { properties[it] }
            val nodeChain = buildNodeChain(item.spatialNodeId, nodes)
            val logicalPath = formatLogicalPath(property, building, floor, room, nodeChain)
            ResolvedItem(
                item = item,
                category = item.categoryId?.let { categories[it] },
                property = property,
                building = building,
                floor = floor,
                room = room,
                nodeChain = nodeChain,
                logicalPath = logicalPath,
                photos = photosByItem[item.id].orEmpty()
            )
        }
    }

    val resolvedContainersFlow: Flow<List<ResolvedContainer>> = combine(
        containersFlow,
        propertiesFlow,
        buildingsFlow,
        floorsFlow,
        roomsFlow,
        spatialNodesFlow,
        itemsFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val containers = values[0] as List<SpatialNodeEntity>
        @Suppress("UNCHECKED_CAST")
        val properties = (values[1] as List<PropertyEntity>).associateBy { it.id }
        @Suppress("UNCHECKED_CAST")
        val buildings = (values[2] as List<BuildingEntity>).associateBy { it.id }
        @Suppress("UNCHECKED_CAST")
        val floors = (values[3] as List<FloorEntity>).associateBy { it.id }
        @Suppress("UNCHECKED_CAST")
        val rooms = (values[4] as List<RoomEntity>).associateBy { it.id }
        @Suppress("UNCHECKED_CAST")
        val allNodes = (values[5] as List<SpatialNodeEntity>).associateBy { it.id }
        @Suppress("UNCHECKED_CAST")
        val items = values[6] as List<ItemEntity>

        val countsByNode = items.mapNotNull { it.spatialNodeId }.groupingBy { it }.eachCount()
        containers.map { container ->
            val room = rooms[container.roomId]
            val floor = room?.floorId?.let { floors[it] }
            val building = room?.buildingId?.let { buildings[it] }
            val property = room?.propertyId?.let { properties[it] }
            val parentChain = buildNodeChain(container.parentNodeId, allNodes)
            val path = formatLogicalPath(property, building, floor, room, parentChain + container)
            ResolvedContainer(
                node = container,
                property = property,
                building = building,
                floor = floor,
                room = room,
                logicalPath = path,
                itemCount = countsByNode[container.id] ?: 0
            )
        }
    }

    suspend fun ensureDefaultCategoriesSeeded() {
        val existing = categoryDao.getAllCategoriesOnce()
        if (existing.isEmpty()) {
            categoryDao.insertCategories(AtharDatabase.defaultCategories())
        }
    }

    // Properties, Buildings, Floors, Rooms
    suspend fun createProperty(
        name: String,
        type: PropertyType,
        address: String = "",
        notes: String = "",
        createDefaultStructure: Boolean = true,
        defaultBuildingName: String = "المبنى الرئيسي",
        defaultFloorName: String = "الطابق الأرضي"
    ): PropertyEntity {
        val now = System.currentTimeMillis()
        val existingCount = spatialDao.getAllPropertiesOnce().size
        val property = PropertyEntity(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            type = type.name,
            address = address.trim(),
            notes = notes.trim(),
            isDefault = existingCount == 0,
            createdAt = now,
            updatedAt = now
        )
        database.withTransaction {
            spatialDao.upsertProperty(property)
            if (createDefaultStructure) {
                val building = BuildingEntity(
                    id = UUID.randomUUID().toString(),
                    propertyId = property.id,
                    name = defaultBuildingName,
                    sortOrder = 0,
                    createdAt = now
                )
                spatialDao.upsertBuilding(building)
                val floor = FloorEntity(
                    id = UUID.randomUUID().toString(),
                    buildingId = building.id,
                    name = defaultFloorName,
                    levelNumber = 0,
                    sortOrder = 0,
                    createdAt = now
                )
                spatialDao.upsertFloor(floor)
            }
        }
        return property
    }

    suspend fun updateProperty(property: PropertyEntity) {
        spatialDao.upsertProperty(property.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteProperty(propertyId: String) {
        database.withTransaction {
            val roomIds = spatialDao.getAllRoomsOnce()
                .filter { it.propertyId == propertyId }
                .map { it.id }
            val buildingIds = spatialDao.getBuildingsForPropertyOnce(propertyId).map { it.id }
            val scopeIds = (roomIds + buildingIds + propertyId).distinct()
            if (scopeIds.isNotEmpty()) {
                spatialDao.deleteSpatialModelsForScopes(scopeIds)
            }
            spatialDao.deletePropertyById(propertyId)
        }
    }

    suspend fun createBuilding(
        propertyId: String,
        name: String,
        notes: String = "",
        createDefaultFloor: Boolean = true
    ): BuildingEntity {
        val now = System.currentTimeMillis()
        val count = spatialDao.getBuildingsForPropertyOnce(propertyId).size
        val building = BuildingEntity(
            id = UUID.randomUUID().toString(),
            propertyId = propertyId,
            name = name.trim(),
            sortOrder = count,
            notes = notes.trim(),
            createdAt = now
        )
        database.withTransaction {
            spatialDao.upsertBuilding(building)
            if (createDefaultFloor) {
                val floor = FloorEntity(
                    id = UUID.randomUUID().toString(),
                    buildingId = building.id,
                    name = "الطابق الأرضي",
                    levelNumber = 0,
                    sortOrder = 0,
                    createdAt = now
                )
                spatialDao.upsertFloor(floor)
            }
        }
        return building
    }

    suspend fun deleteBuilding(buildingId: String) {
        database.withTransaction {
            val roomIds = spatialDao.getAllRoomsOnce()
                .filter { it.buildingId == buildingId }
                .map { it.id }
            val scopeIds = (roomIds + buildingId).distinct()
            if (scopeIds.isNotEmpty()) {
                spatialDao.deleteSpatialModelsForScopes(scopeIds)
            }
            spatialDao.deleteBuildingById(buildingId)
        }
    }

    suspend fun createFloor(
        buildingId: String,
        name: String,
        levelNumber: Int = 0
    ): FloorEntity {
        val count = spatialDao.getFloorsForBuildingOnce(buildingId).size
        val floor = FloorEntity(
            id = UUID.randomUUID().toString(),
            buildingId = buildingId,
            name = name.trim(),
            levelNumber = levelNumber,
            sortOrder = count,
            createdAt = System.currentTimeMillis()
        )
        spatialDao.upsertFloor(floor)
        return floor
    }

    suspend fun deleteFloor(floorId: String) {
        database.withTransaction {
            val roomIds = spatialDao.getAllRoomsOnce()
                .filter { it.floorId == floorId }
                .map { it.id }
            val scopeIds = (roomIds + floorId).distinct()
            if (scopeIds.isNotEmpty()) {
                spatialDao.deleteSpatialModelsForScopes(scopeIds)
            }
            spatialDao.deleteFloorById(floorId)
        }
    }

    suspend fun createRoom(
        propertyId: String,
        buildingId: String,
        floorId: String,
        name: String,
        roomType: RoomType,
        description: String = "",
        colorTag: Long = 0xFF405B37L
    ): RoomEntity {
        val room = RoomEntity(
            id = UUID.randomUUID().toString(),
            floorId = floorId,
            propertyId = propertyId,
            buildingId = buildingId,
            name = name.trim(),
            roomType = roomType.name,
            description = description.trim(),
            colorTag = colorTag,
            createdAt = System.currentTimeMillis()
        )
        spatialDao.upsertRoom(room)
        return room
    }

    suspend fun updateRoom(room: RoomEntity) {
        spatialDao.upsertRoom(room)
    }

    suspend fun deleteRoom(roomId: String) {
        database.withTransaction {
            spatialDao.deleteSpatialModelsForScopes(listOf(roomId))
            spatialDao.deleteRoomById(roomId)
        }
    }

    // Spatial Nodes & Containers
    suspend fun createSpatialNode(
        roomId: String,
        nodeType: SpatialNodeType,
        name: String,
        parentNodeId: String? = null,
        code: String = "",
        description: String = "",
        capacityHint: String = "",
        colorHex: Long = if (nodeType == SpatialNodeType.CONTAINER) 0xFFB69B65L else 0xFF82966BL,
        photoPath: String? = null
    ): SpatialNodeEntity {
        val now = System.currentTimeMillis()
        val node = SpatialNodeEntity(
            id = UUID.randomUUID().toString(),
            roomId = roomId,
            parentNodeId = parentNodeId,
            nodeType = nodeType.name,
            name = name.trim(),
            code = code.trim(),
            description = description.trim(),
            photoPath = photoPath,
            colorHex = colorHex,
            capacityHint = capacityHint.trim(),
            createdAt = now,
            updatedAt = now
        )
        spatialDao.upsertSpatialNode(node)
        return node
    }

    suspend fun updateSpatialNode(node: SpatialNodeEntity) {
        spatialDao.upsertSpatialNode(node.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteSpatialNode(nodeId: String) {
        database.withTransaction {
            itemDao.clearNodeReferenceFromItems(nodeId)
            // Re-parent child nodes to deleted node's parent or room root
            val allNodes = spatialDao.getAllSpatialNodesOnce()
            val target = allNodes.find { it.id == nodeId }
            allNodes.filter { it.parentNodeId == nodeId }.forEach { child ->
                spatialDao.upsertSpatialNode(child.copy(parentNodeId = target?.parentNodeId))
            }
            spatialDao.deleteSpatialNodeById(nodeId)
        }
    }

    // Categories
    suspend fun saveCategory(
        name: String,
        iconKey: String = "category",
        colorHex: Long = 0xFF405B37L,
        existingId: String? = null
    ): CategoryEntity {
        val existing = existingId?.let { categoryDao.getCategoryById(it) }
        val sortOrder = existing?.sortOrder ?: (categoryDao.getAllCategoriesOnce().size + 1)
        val category = CategoryEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            name = name.trim(),
            iconKey = iconKey,
            colorHex = colorHex,
            sortOrder = sortOrder,
            isDefault = existing?.isDefault ?: false,
            createdAt = existing?.createdAt ?: System.currentTimeMillis()
        )
        categoryDao.upsertCategory(category)
        return category
    }

    suspend fun deleteCategory(categoryId: String) {
        categoryDao.deleteCategoryById(categoryId)
    }

    // Items & Photos & Move History
    suspend fun createItem(
        name: String,
        description: String = "",
        categoryId: String? = null,
        propertyId: String? = null,
        roomId: String? = null,
        spatialNodeId: String? = null,
        quantity: Int = 1,
        tags: String = "",
        photoPaths: List<String> = emptyList(),
        initialNote: String = "تسجيل أولي للموقع"
    ): ItemEntity {
        val now = System.currentTimeMillis()
        val itemId = UUID.randomUUID().toString()
        val resolvedRoom = roomId?.let { spatialDao.getRoomById(it) }
        val effectivePropertyId = propertyId ?: resolvedRoom?.propertyId
        val item = ItemEntity(
            id = itemId,
            name = name.trim(),
            description = description.trim(),
            categoryId = categoryId,
            propertyId = effectivePropertyId,
            roomId = roomId,
            spatialNodeId = spatialNodeId,
            quantity = quantity.coerceAtLeast(1),
            tags = tags.trim(),
            primaryPhotoPath = photoPaths.firstOrNull(),
            validationState = GeometricValidationState.LOGICAL_ONLY.name,
            createdAt = now,
            updatedAt = now
        )
        val logicalPath = resolveLogicalPathOnce(effectivePropertyId, roomId, spatialNodeId)
        database.withTransaction {
            itemDao.upsertItem(item)
            photoPaths.forEachIndexed { index, path ->
                itemDao.upsertPhoto(
                    ItemPhotoEntity(
                        id = UUID.randomUUID().toString(),
                        itemId = itemId,
                        filePath = path,
                        isPrimary = index == 0,
                        createdAt = now + index
                    )
                )
            }
            itemDao.insertMoveHistory(
                MoveHistoryEntity(
                    id = UUID.randomUUID().toString(),
                    itemId = itemId,
                    itemNameSnapshot = item.name,
                    fromPropertyId = null,
                    fromRoomId = null,
                    fromSpatialNodeId = null,
                    fromLogicalPath = "غير مسجل سابقًا",
                    toPropertyId = effectivePropertyId,
                    toRoomId = roomId,
                    toSpatialNodeId = spatialNodeId,
                    toLogicalPath = logicalPath,
                    note = initialNote,
                    movedAt = now
                )
            )
        }
        return item
    }

    suspend fun updateItemDetails(
        itemId: String,
        name: String,
        description: String,
        categoryId: String?,
        quantity: Int,
        tags: String
    ) {
        val existing = itemDao.getItemById(itemId) ?: return
        itemDao.upsertItem(
            existing.copy(
                name = name.trim(),
                description = description.trim(),
                categoryId = categoryId,
                quantity = quantity.coerceAtLeast(1),
                tags = tags.trim(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun addPhotoToItem(itemId: String, filePath: String, makePrimary: Boolean = false) {
        val item = itemDao.getItemById(itemId) ?: return
        val existingPhotos = itemDao.getPhotosForItemOnce(itemId)
        val shouldBePrimary = makePrimary || existingPhotos.isEmpty() || item.primaryPhotoPath == null
        database.withTransaction {
            if (shouldBePrimary) {
                itemDao.clearPrimaryPhotoFlag(itemId)
                itemDao.upsertItem(
                    item.copy(
                        primaryPhotoPath = filePath,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
            itemDao.upsertPhoto(
                ItemPhotoEntity(
                    id = UUID.randomUUID().toString(),
                    itemId = itemId,
                    filePath = filePath,
                    isPrimary = shouldBePrimary
                )
            )
        }
    }

    suspend fun setPrimaryPhoto(itemId: String, photoId: String) {
        val item = itemDao.getItemById(itemId) ?: return
        val photos = itemDao.getPhotosForItemOnce(itemId)
        val target = photos.find { it.id == photoId } ?: return
        database.withTransaction {
            itemDao.clearPrimaryPhotoFlag(itemId)
            itemDao.upsertPhoto(target.copy(isPrimary = true))
            itemDao.upsertItem(
                item.copy(
                    primaryPhotoPath = target.filePath,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun deleteItemPhoto(itemId: String, photoId: String): String? {
        val item = itemDao.getItemById(itemId) ?: return null
        val photos = itemDao.getPhotosForItemOnce(itemId)
        val target = photos.find { it.id == photoId } ?: return null
        database.withTransaction {
            itemDao.deletePhotoById(photoId)
            val remaining = photos.filterNot { it.id == photoId }
            val newPrimary = remaining.firstOrNull { it.isPrimary } ?: remaining.firstOrNull()
            if (newPrimary != null && !newPrimary.isPrimary) {
                itemDao.upsertPhoto(newPrimary.copy(isPrimary = true))
            }
            itemDao.upsertItem(
                item.copy(
                    primaryPhotoPath = newPrimary?.filePath,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        return target.filePath
    }

    // Phase 2 — Spatial Model Versioning, 3D Node Placement, and 3D Item Pinning
    suspend fun saveRoomSpatialModel(
        roomId: String,
        geometry: RoomGeometryModel
    ): SpatialModelEntity? {
        val room = spatialDao.getRoomById(roomId) ?: return null
        val existingModels = spatialDao.getSpatialModelsForScopeOnce(roomId)
        val nextVersion = (existingModels.maxOfOrNull { it.version } ?: 0) + 1
        val modelId = geometry.modelId.ifBlank { "mdl_${UUID.randomUUID().toString().take(8)}" }
        val updatedGeometry = geometry.copy(
            roomId = roomId,
            modelId = modelId,
            version = nextVersion
        )
        val encodedJson = SpatialModelCodec.encode(updatedGeometry)
        val now = System.currentTimeMillis()
        val modelEntity = SpatialModelEntity(
            id = modelId,
            scopeType = "ROOM",
            scopeId = roomId,
            version = nextVersion,
            sourceType = updatedGeometry.sourceType,
            boundsJson = encodedJson,
            isActive = true,
            createdAt = now,
            updatedAt = now
        )

        val halfW = updatedGeometry.widthMeters * 0.5f + 0.25f
        val halfL = updatedGeometry.lengthMeters * 0.5f + 0.25f

        database.withTransaction {
            spatialDao.deactivateModelsForScope(roomId)
            spatialDao.upsertSpatialModel(modelEntity)
            spatialDao.upsertRoom(
                room.copy(
                    modelId = modelId,
                    modelVersion = nextVersion,
                    widthMeters = updatedGeometry.widthMeters,
                    lengthMeters = updatedGeometry.lengthMeters,
                    heightMeters = updatedGeometry.heightMeters
                )
            )

            // Preserve & validate existing pinned item coordinates without corrupting old positions
            val existingItems = itemDao.getAllItemsOnce().filter { it.roomId == roomId }
            existingItems.forEach { item ->
                if (item.localPosX != null && item.localPosZ != null) {
                    val withinBounds = abs(item.localPosX) <= halfW && abs(item.localPosZ) <= halfL
                    itemDao.upsertItem(
                        item.copy(
                            modelId = modelId,
                            modelVersion = nextVersion,
                            validationState = if (withinBounds) {
                                GeometricValidationState.PENDING_VALIDATION.name
                            } else {
                                GeometricValidationState.NEEDS_REALIGNMENT.name
                            },
                            updatedAt = now
                        )
                    )
                }
            }
        }
        return modelEntity
    }

    suspend fun pinItemIn3D(
        itemId: String,
        roomId: String,
        localPosX: Float,
        localPosY: Float,
        localPosZ: Float,
        anchorReference: String? = null,
        isValidated: Boolean = true
    ) {
        val item = itemDao.getItemById(itemId) ?: return
        val room = spatialDao.getRoomById(roomId) ?: return
        val now = System.currentTimeMillis()
        var modelId = room.modelId
        var modelVersion = room.modelVersion

        if (modelId == null || modelVersion == null) {
            val siblingRooms = spatialDao.getAllRoomsOnce().filter { it.floorId == room.floorId }
            val idx = siblingRooms.indexOfFirst { it.id == room.id }.coerceAtLeast(0)
            val defaultGeo = SpatialModelCodec.buildDefaultRoomGeometry(room, idx)
            val createdModel = saveRoomSpatialModel(roomId, defaultGeo)
            modelId = createdModel?.id ?: defaultGeo.modelId
            modelVersion = createdModel?.version ?: 1
        }

        val roomChanged = item.roomId != roomId
        val fromPath = if (roomChanged) {
            resolveLogicalPathOnce(item.propertyId, item.roomId, item.spatialNodeId)
        } else {
            null
        }
        val toPath = if (roomChanged) {
            resolveLogicalPathOnce(room.propertyId, roomId, item.spatialNodeId)
        } else {
            null
        }

        database.withTransaction {
            itemDao.upsertItem(
                item.copy(
                    propertyId = room.propertyId,
                    roomId = roomId,
                    modelId = modelId,
                    modelVersion = modelVersion,
                    localPosX = localPosX,
                    localPosY = localPosY,
                    localPosZ = localPosZ,
                    anchorReference = anchorReference,
                    validationState = if (isValidated) {
                        GeometricValidationState.VALIDATED.name
                    } else {
                        GeometricValidationState.PENDING_VALIDATION.name
                    },
                    updatedAt = now
                )
            )
            if (roomChanged && fromPath != null && toPath != null) {
                itemDao.insertMoveHistory(
                    MoveHistoryEntity(
                        id = UUID.randomUUID().toString(),
                        itemId = item.id,
                        itemNameSnapshot = item.name,
                        fromPropertyId = item.propertyId,
                        fromRoomId = item.roomId,
                        fromSpatialNodeId = item.spatialNodeId,
                        fromLogicalPath = fromPath,
                        toPropertyId = room.propertyId,
                        toRoomId = roomId,
                        toSpatialNodeId = item.spatialNodeId,
                        toLogicalPath = toPath,
                        note = "تثبيت الموضع في المجسم ثلاثي الأبعاد",
                        movedAt = now
                    )
                )
            }
        }
    }

    suspend fun updateSpatialNodeTransform3D(
        nodeId: String,
        localPosX: Float,
        localPosY: Float,
        localPosZ: Float,
        rotY: Float,
        scaleX: Float? = null,
        scaleY: Float? = null,
        scaleZ: Float? = null
    ) {
        val node = spatialDao.getSpatialNodeById(nodeId) ?: return
        val room = spatialDao.getRoomById(node.roomId)
        spatialDao.upsertSpatialNode(
            node.copy(
                modelId = room?.modelId ?: node.modelId,
                modelVersion = room?.modelVersion ?: node.modelVersion,
                localPosX = localPosX,
                localPosY = localPosY,
                localPosZ = localPosZ,
                rotY = rotY,
                scaleX = scaleX ?: node.scaleX,
                scaleY = scaleY ?: node.scaleY,
                scaleZ = scaleZ ?: node.scaleZ,
                validationState = GeometricValidationState.VALIDATED.name,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun moveItem(
        itemId: String,
        toPropertyId: String?,
        toRoomId: String?,
        toSpatialNodeId: String?,
        note: String = ""
    ) {
        val existing = itemDao.getItemById(itemId) ?: return
        val targetRoom = toRoomId?.let { spatialDao.getRoomById(it) }
        val effectiveToPropertyId = toPropertyId ?: targetRoom?.propertyId

        val fromPath = resolveLogicalPathOnce(
            existing.propertyId,
            existing.roomId,
            existing.spatialNodeId
        )
        val toPath = resolveLogicalPathOnce(
            effectiveToPropertyId,
            toRoomId,
            toSpatialNodeId
        )
        val now = System.currentTimeMillis()
        val roomChanged = existing.roomId != toRoomId
        val nextValidationState = when {
            existing.localPosX == null -> GeometricValidationState.LOGICAL_ONLY.name
            roomChanged -> GeometricValidationState.NEEDS_REALIGNMENT.name
            else -> existing.validationState
        }

        database.withTransaction {
            itemDao.upsertItem(
                existing.copy(
                    propertyId = effectiveToPropertyId,
                    roomId = toRoomId,
                    spatialNodeId = toSpatialNodeId,
                    // Clear stale geometric coordinates if moved to another room (per spec: never reuse old coords without realignment)
                    localPosX = if (roomChanged) null else existing.localPosX,
                    localPosY = if (roomChanged) null else existing.localPosY,
                    localPosZ = if (roomChanged) null else existing.localPosZ,
                    modelId = if (roomChanged) null else existing.modelId,
                    modelVersion = if (roomChanged) null else existing.modelVersion,
                    anchorReference = if (roomChanged) null else existing.anchorReference,
                    validationState = nextValidationState,
                    updatedAt = now
                )
            )
            itemDao.insertMoveHistory(
                MoveHistoryEntity(
                    id = UUID.randomUUID().toString(),
                    itemId = existing.id,
                    itemNameSnapshot = existing.name,
                    fromPropertyId = existing.propertyId,
                    fromRoomId = existing.roomId,
                    fromSpatialNodeId = existing.spatialNodeId,
                    fromLogicalPath = fromPath,
                    toPropertyId = effectiveToPropertyId,
                    toRoomId = toRoomId,
                    toSpatialNodeId = toSpatialNodeId,
                    toLogicalPath = toPath,
                    note = note.trim(),
                    movedAt = now
                )
            )
        }
    }

    suspend fun deleteItem(itemId: String): List<String> {
        val photos = itemDao.getPhotosForItemOnce(itemId).map { it.filePath }
        itemDao.deleteItemById(itemId)
        return photos
    }

    suspend fun getAllReferencedPhotoPaths(): Set<String> {
        val itemPhotos = itemDao.getAllPhotosOnce().map { it.filePath }
        val itemsPrimary = itemDao.getAllItemsOnce().mapNotNull { it.primaryPhotoPath }
        val nodePhotos = spatialDao.getAllSpatialNodesOnce().mapNotNull { it.photoPath }
        return (itemPhotos + itemsPrimary + nodePhotos).toSet()
    }

    suspend fun resolveLogicalPathOnce(
        propertyId: String?,
        roomId: String?,
        spatialNodeId: String?
    ): String {
        val properties = spatialDao.getAllPropertiesOnce().associateBy { it.id }
        val buildings = spatialDao.getAllBuildingsOnce().associateBy { it.id }
        val floors = spatialDao.getAllFloorsOnce().associateBy { it.id }
        val rooms = spatialDao.getAllRoomsOnce().associateBy { it.id }
        val nodes = spatialDao.getAllSpatialNodesOnce().associateBy { it.id }

        val room = roomId?.let { rooms[it] }
        val floor = room?.floorId?.let { floors[it] }
        val building = room?.buildingId?.let { buildings[it] }
        val property = (propertyId ?: room?.propertyId)?.let { properties[it] }
        val chain = buildNodeChain(spatialNodeId, nodes)
        return formatLogicalPath(property, building, floor, room, chain)
    }

    suspend fun exportSnapshot(): AtharSnapshot {
        return AtharSnapshot(
            properties = spatialDao.getAllPropertiesOnce(),
            buildings = spatialDao.getAllBuildingsOnce(),
            floors = spatialDao.getAllFloorsOnce(),
            rooms = spatialDao.getAllRoomsOnce(),
            spatialNodes = spatialDao.getAllSpatialNodesOnce(),
            spatialModels = spatialDao.getAllSpatialModelsOnce(),
            categories = categoryDao.getAllCategoriesOnce(),
            items = itemDao.getAllItemsOnce(),
            itemPhotos = itemDao.getAllPhotosOnce(),
            moveHistory = itemDao.getAllMoveHistoryOnce()
        )
    }

    suspend fun restoreSnapshot(snapshot: AtharSnapshot) {
        database.withTransaction {
            itemDao.clearMoveHistory()
            itemDao.clearItemPhotos()
            itemDao.clearItems()
            categoryDao.clearCategories()
            spatialDao.clearSpatialModels()
            spatialDao.clearSpatialNodes()
            spatialDao.clearRooms()
            spatialDao.clearFloors()
            spatialDao.clearBuildings()
            spatialDao.clearProperties()

            spatialDao.insertProperties(snapshot.properties)
            spatialDao.insertBuildings(snapshot.buildings)
            spatialDao.insertFloors(snapshot.floors)
            spatialDao.insertRooms(snapshot.rooms)
            spatialDao.insertSpatialNodes(snapshot.spatialNodes)
            spatialDao.insertSpatialModels(snapshot.spatialModels)
            categoryDao.insertCategories(
                snapshot.categories.ifEmpty { AtharDatabase.defaultCategories() }
            )
            itemDao.insertItems(snapshot.items)
            itemDao.insertPhotos(snapshot.itemPhotos)
            itemDao.insertMoveHistories(snapshot.moveHistory)
        }
    }

    companion object {
        fun buildNodeChain(
            leafNodeId: String?,
            nodesMap: Map<String, SpatialNodeEntity>
        ): List<SpatialNodeEntity> {
            if (leafNodeId == null) return emptyList()
            val chain = mutableListOf<SpatialNodeEntity>()
            val visited = mutableSetOf<String>()
            var currentId: String? = leafNodeId
            while (currentId != null && currentId !in visited) {
                visited.add(currentId)
                val node = nodesMap[currentId] ?: break
                chain.add(node)
                currentId = node.parentNodeId
            }
            return chain.reversed()
        }

        fun formatLogicalPath(
            property: PropertyEntity?,
            building: BuildingEntity?,
            floor: FloorEntity?,
            room: RoomEntity?,
            nodeChain: List<SpatialNodeEntity>
        ): String {
            val parts = mutableListOf<String>()
            property?.let { parts.add(it.name) }
            // Show building/floor when present to keep hierarchy crystal clear
            building?.let {
                if (it.name.isNotBlank() && it.name != property?.name) {
                    parts.add(it.name)
                }
            }
            floor?.let {
                if (it.name.isNotBlank()) parts.add(it.name)
            }
            room?.let { parts.add(it.name) }
            nodeChain.forEach { parts.add(it.name) }
            return if (parts.isEmpty()) "موقع غير محدد" else parts.joinToString(" ← ")
        }
    }
}
