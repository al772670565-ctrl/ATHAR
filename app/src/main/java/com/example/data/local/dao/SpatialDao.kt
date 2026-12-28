package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.example.data.local.entity.BuildingEntity
import com.example.data.local.entity.FloorEntity
import com.example.data.local.entity.PropertyEntity
import com.example.data.local.entity.RoomEntity
import com.example.data.local.entity.SpatialModelEntity
import com.example.data.local.entity.SpatialNodeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SpatialDao {
    // Properties
    @Query("SELECT * FROM properties ORDER BY isDefault DESC, updatedAt DESC")
    fun observeAllProperties(): Flow<List<PropertyEntity>>

    @Query("SELECT * FROM properties ORDER BY isDefault DESC, updatedAt DESC")
    suspend fun getAllPropertiesOnce(): List<PropertyEntity>

    @Query("SELECT * FROM properties WHERE id = :id")
    suspend fun getPropertyById(id: String): PropertyEntity?

    @Upsert
    suspend fun upsertProperty(property: PropertyEntity)

    @Upsert
    suspend fun insertProperties(properties: List<PropertyEntity>)

    @Delete
    suspend fun deleteProperty(property: PropertyEntity)

    @Query("DELETE FROM properties WHERE id = :id")
    suspend fun deletePropertyById(id: String)

    // Buildings
    @Query("SELECT * FROM buildings ORDER BY sortOrder ASC, createdAt ASC")
    fun observeAllBuildings(): Flow<List<BuildingEntity>>

    @Query("SELECT * FROM buildings WHERE propertyId = :propertyId ORDER BY sortOrder ASC, createdAt ASC")
    fun observeBuildingsForProperty(propertyId: String): Flow<List<BuildingEntity>>

    @Query("SELECT * FROM buildings ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAllBuildingsOnce(): List<BuildingEntity>

    @Query("SELECT * FROM buildings WHERE propertyId = :propertyId ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getBuildingsForPropertyOnce(propertyId: String): List<BuildingEntity>

    @Upsert
    suspend fun upsertBuilding(building: BuildingEntity)

    @Upsert
    suspend fun insertBuildings(buildings: List<BuildingEntity>)

    @Query("DELETE FROM buildings WHERE id = :id")
    suspend fun deleteBuildingById(id: String)

    // Floors
    @Query("SELECT * FROM floors ORDER BY levelNumber ASC, sortOrder ASC, createdAt ASC")
    fun observeAllFloors(): Flow<List<FloorEntity>>

    @Query("SELECT * FROM floors WHERE buildingId = :buildingId ORDER BY levelNumber ASC, sortOrder ASC")
    fun observeFloorsForBuilding(buildingId: String): Flow<List<FloorEntity>>

    @Query("SELECT * FROM floors ORDER BY levelNumber ASC, sortOrder ASC")
    suspend fun getAllFloorsOnce(): List<FloorEntity>

    @Query("SELECT * FROM floors WHERE buildingId = :buildingId ORDER BY levelNumber ASC, sortOrder ASC")
    suspend fun getFloorsForBuildingOnce(buildingId: String): List<FloorEntity>

    @Upsert
    suspend fun upsertFloor(floor: FloorEntity)

    @Upsert
    suspend fun insertFloors(floors: List<FloorEntity>)

    @Query("DELETE FROM floors WHERE id = :id")
    suspend fun deleteFloorById(id: String)

    // Rooms
    @Query("SELECT * FROM rooms ORDER BY createdAt ASC")
    fun observeAllRooms(): Flow<List<RoomEntity>>

    @Query("SELECT * FROM rooms WHERE floorId = :floorId ORDER BY createdAt ASC")
    fun observeRoomsForFloor(floorId: String): Flow<List<RoomEntity>>

    @Query("SELECT * FROM rooms WHERE propertyId = :propertyId ORDER BY createdAt ASC")
    fun observeRoomsForProperty(propertyId: String): Flow<List<RoomEntity>>

    @Query("SELECT * FROM rooms WHERE id = :roomId")
    fun observeRoomById(roomId: String): Flow<RoomEntity?>

    @Query("SELECT * FROM rooms ORDER BY createdAt ASC")
    suspend fun getAllRoomsOnce(): List<RoomEntity>

    @Query("SELECT * FROM rooms WHERE id = :roomId")
    suspend fun getRoomById(roomId: String): RoomEntity?

    @Upsert
    suspend fun upsertRoom(room: RoomEntity)

    @Upsert
    suspend fun insertRooms(rooms: List<RoomEntity>)

    @Query("DELETE FROM rooms WHERE id = :id")
    suspend fun deleteRoomById(id: String)

    // Spatial Nodes (Zones, Furniture, Storage, Shelves, Drawers, Containers)
    @Query("SELECT * FROM spatial_nodes ORDER BY createdAt ASC")
    fun observeAllSpatialNodes(): Flow<List<SpatialNodeEntity>>

    @Query("SELECT * FROM spatial_nodes WHERE roomId = :roomId ORDER BY createdAt ASC")
    fun observeNodesForRoom(roomId: String): Flow<List<SpatialNodeEntity>>

    @Query("SELECT * FROM spatial_nodes WHERE nodeType = 'CONTAINER' ORDER BY updatedAt DESC")
    fun observeAllContainers(): Flow<List<SpatialNodeEntity>>

    @Query("SELECT * FROM spatial_nodes WHERE id = :nodeId")
    fun observeSpatialNodeById(nodeId: String): Flow<SpatialNodeEntity?>

    @Query("SELECT * FROM spatial_nodes ORDER BY createdAt ASC")
    suspend fun getAllSpatialNodesOnce(): List<SpatialNodeEntity>

    @Query("SELECT * FROM spatial_nodes WHERE id = :nodeId")
    suspend fun getSpatialNodeById(nodeId: String): SpatialNodeEntity?

    @Upsert
    suspend fun upsertSpatialNode(node: SpatialNodeEntity)

    @Upsert
    suspend fun insertSpatialNodes(nodes: List<SpatialNodeEntity>)

    @Update
    suspend fun updateSpatialNode(node: SpatialNodeEntity)

    @Query("DELETE FROM spatial_nodes WHERE id = :id")
    suspend fun deleteSpatialNodeById(id: String)

    // Spatial Models (Phase 2/3 readiness)
    @Query("SELECT * FROM spatial_models ORDER BY version DESC")
    fun observeAllSpatialModels(): Flow<List<SpatialModelEntity>>

    @Query("SELECT * FROM spatial_models WHERE scopeId = :scopeId ORDER BY version DESC")
    suspend fun getSpatialModelsForScopeOnce(scopeId: String): List<SpatialModelEntity>

    @Query("SELECT * FROM spatial_models")
    suspend fun getAllSpatialModelsOnce(): List<SpatialModelEntity>

    @Query("UPDATE spatial_models SET isActive = 0 WHERE scopeId = :scopeId")
    suspend fun deactivateModelsForScope(scopeId: String)

    @Upsert
    suspend fun upsertSpatialModel(model: SpatialModelEntity)

    @Upsert
    suspend fun insertSpatialModels(models: List<SpatialModelEntity>)

    @Query("DELETE FROM spatial_models WHERE scopeId IN (:scopeIds)")
    suspend fun deleteSpatialModelsForScopes(scopeIds: List<String>)

    @Query("DELETE FROM spatial_models")
    suspend fun clearSpatialModels()

    @Query("DELETE FROM spatial_nodes")
    suspend fun clearSpatialNodes()

    @Query("DELETE FROM rooms")
    suspend fun clearRooms()

    @Query("DELETE FROM floors")
    suspend fun clearFloors()

    @Query("DELETE FROM buildings")
    suspend fun clearBuildings()

    @Query("DELETE FROM properties")
    suspend fun clearProperties()
}
