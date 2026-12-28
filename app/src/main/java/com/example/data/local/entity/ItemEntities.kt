package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val iconKey: String = "category",
    val colorHex: Long = 0xFF405B37L,
    val sortOrder: Int = 0,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "items",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = RoomEntity::class,
            parentColumns = ["id"],
            childColumns = ["roomId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = SpatialNodeEntity::class,
            parentColumns = ["id"],
            childColumns = ["spatialNodeId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("categoryId"),
        Index("propertyId"),
        Index("roomId"),
        Index("spatialNodeId"),
        Index("name")
    ]
)
data class ItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val categoryId: String? = null,
    val propertyId: String? = null,
    val roomId: String? = null,
    val spatialNodeId: String? = null,
    val quantity: Int = 1,
    val tags: String = "",
    val primaryPhotoPath: String? = null,
    // Geometric 3D location separated from logical location (ready for Phase 2 & 3)
    val modelId: String? = null,
    val modelVersion: Int? = null,
    val localPosX: Float? = null,
    val localPosY: Float? = null,
    val localPosZ: Float? = null,
    val rotationX: Float? = null,
    val rotationY: Float? = null,
    val rotationZ: Float? = null,
    val scaleX: Float? = null,
    val scaleY: Float? = null,
    val scaleZ: Float? = null,
    val anchorReference: String? = null,
    val validationState: String = GeometricValidationState.LOGICAL_ONLY.name,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "item_photos",
    foreignKeys = [
        ForeignKey(
            entity = ItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("itemId")]
)
data class ItemPhotoEntity(
    @PrimaryKey val id: String,
    val itemId: String,
    val filePath: String,
    val isPrimary: Boolean = false,
    val caption: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "move_history",
    foreignKeys = [
        ForeignKey(
            entity = ItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("itemId"), Index("movedAt")]
)
data class MoveHistoryEntity(
    @PrimaryKey val id: String,
    val itemId: String,
    val itemNameSnapshot: String,
    val fromPropertyId: String? = null,
    val fromRoomId: String? = null,
    val fromSpatialNodeId: String? = null,
    val fromLogicalPath: String,
    val toPropertyId: String? = null,
    val toRoomId: String? = null,
    val toSpatialNodeId: String? = null,
    val toLogicalPath: String,
    val note: String = "",
    val movedAt: Long = System.currentTimeMillis()
)
