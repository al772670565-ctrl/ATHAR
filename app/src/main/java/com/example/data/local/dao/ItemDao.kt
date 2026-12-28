package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.example.data.local.entity.ItemEntity
import com.example.data.local.entity.ItemPhotoEntity
import com.example.data.local.entity.MoveHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ItemDao {
    @Query("SELECT * FROM items ORDER BY updatedAt DESC")
    fun observeAllItems(): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items WHERE id = :itemId")
    fun observeItemById(itemId: String): Flow<ItemEntity?>

    @Query("SELECT * FROM items WHERE roomId = :roomId ORDER BY updatedAt DESC")
    fun observeItemsForRoom(roomId: String): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items WHERE spatialNodeId = :nodeId ORDER BY updatedAt DESC")
    fun observeItemsForNode(nodeId: String): Flow<List<ItemEntity>>

    @Query(
        """
        SELECT * FROM items
        WHERE name LIKE '%' || :query || '%'
           OR description LIKE '%' || :query || '%'
           OR tags LIKE '%' || :query || '%'
        ORDER BY updatedAt DESC
        """
    )
    fun searchItemsDirect(query: String): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items ORDER BY updatedAt DESC")
    suspend fun getAllItemsOnce(): List<ItemEntity>

    @Query("SELECT * FROM items WHERE id = :itemId")
    suspend fun getItemById(itemId: String): ItemEntity?

    @Upsert
    suspend fun upsertItem(item: ItemEntity)

    @Upsert
    suspend fun insertItems(items: List<ItemEntity>)

    @Query("DELETE FROM items WHERE id = :itemId")
    suspend fun deleteItemById(itemId: String)

    @Query("UPDATE items SET spatialNodeId = NULL WHERE spatialNodeId = :nodeId")
    suspend fun clearNodeReferenceFromItems(nodeId: String)

    // Item Photos
    @Query("SELECT * FROM item_photos ORDER BY isPrimary DESC, createdAt ASC")
    fun observeAllPhotos(): Flow<List<ItemPhotoEntity>>

    @Query("SELECT * FROM item_photos WHERE itemId = :itemId ORDER BY isPrimary DESC, createdAt ASC")
    fun observePhotosForItem(itemId: String): Flow<List<ItemPhotoEntity>>

    @Query("SELECT * FROM item_photos WHERE itemId = :itemId ORDER BY isPrimary DESC, createdAt ASC")
    suspend fun getPhotosForItemOnce(itemId: String): List<ItemPhotoEntity>

    @Query("SELECT * FROM item_photos")
    suspend fun getAllPhotosOnce(): List<ItemPhotoEntity>

    @Upsert
    suspend fun upsertPhoto(photo: ItemPhotoEntity)

    @Upsert
    suspend fun insertPhotos(photos: List<ItemPhotoEntity>)

    @Query("UPDATE item_photos SET isPrimary = 0 WHERE itemId = :itemId")
    suspend fun clearPrimaryPhotoFlag(itemId: String)

    @Query("DELETE FROM item_photos WHERE id = :photoId")
    suspend fun deletePhotoById(photoId: String)

    // Move History
    @Query("SELECT * FROM move_history ORDER BY movedAt DESC")
    fun observeAllMoveHistory(): Flow<List<MoveHistoryEntity>>

    @Query("SELECT * FROM move_history WHERE itemId = :itemId ORDER BY movedAt DESC")
    fun observeMoveHistoryForItem(itemId: String): Flow<List<MoveHistoryEntity>>

    @Query("SELECT * FROM move_history ORDER BY movedAt DESC")
    suspend fun getAllMoveHistoryOnce(): List<MoveHistoryEntity>

    @Upsert
    suspend fun insertMoveHistory(history: MoveHistoryEntity)

    @Upsert
    suspend fun insertMoveHistories(histories: List<MoveHistoryEntity>)

    @Query("DELETE FROM move_history")
    suspend fun clearMoveHistory()

    @Query("DELETE FROM item_photos")
    suspend fun clearItemPhotos()

    @Query("DELETE FROM items")
    suspend fun clearItems()
}
