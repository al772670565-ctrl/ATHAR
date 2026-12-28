package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class PropertyType(val arabicLabel: String) {
    HOME("منزل"),
    OFFICE("مكتب"),
    WAREHOUSE("مستودع"),
    DEPOT("مخزن")
}

enum class RoomType(val arabicLabel: String) {
    LIVING("صالة / معيشة"),
    BEDROOM("غرفة نوم"),
    KITCHEN("مطبخ"),
    OFFICE("مكتب"),
    STORAGE("غرفة تخزين"),
    GARAGE("مرآب / كراج"),
    BALCONY("شرفة / سطح"),
    OTHER("مساحة أخرى")
}

enum class SpatialNodeType(val arabicLabel: String) {
    ZONE("منطقة"),
    FURNITURE("أثاث"),
    STORAGE("خزانة / وحدة تخزين"),
    SHELF("رف"),
    DRAWER("درج"),
    CONTAINER("صندوق")
}

enum class GeometricValidationState(val arabicLabel: String) {
    LOGICAL_ONLY("موقع منطقي فقط"),
    PENDING_VALIDATION("بانتظار المطابقة الهندسية"),
    VALIDATED("تم التحقق مكانيًا"),
    NEEDS_REALIGNMENT("يحتاج إعادة مواءمة")
}

@Entity(tableName = "properties")
data class PropertyEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String = PropertyType.HOME.name,
    val address: String = "",
    val notes: String = "",
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "buildings",
    foreignKeys = [
        ForeignKey(
            entity = PropertyEntity::class,
            parentColumns = ["id"],
            childColumns = ["propertyId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("propertyId")]
)
data class BuildingEntity(
    @PrimaryKey val id: String,
    val propertyId: String,
    val name: String,
    val sortOrder: Int = 0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "floors",
    foreignKeys = [
        ForeignKey(
            entity = BuildingEntity::class,
            parentColumns = ["id"],
            childColumns = ["buildingId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("buildingId")]
)
data class FloorEntity(
    @PrimaryKey val id: String,
    val buildingId: String,
    val name: String,
    val levelNumber: Int = 0,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "rooms",
    foreignKeys = [
        ForeignKey(
            entity = FloorEntity::class,
            parentColumns = ["id"],
            childColumns = ["floorId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("floorId"), Index("propertyId"), Index("buildingId")]
)
data class RoomEntity(
    @PrimaryKey val id: String,
    val floorId: String,
    val propertyId: String,
    val buildingId: String,
    val name: String,
    val roomType: String = RoomType.OTHER.name,
    val description: String = "",
    val colorTag: Long = 0xFF405B37L,
    // Phase 2 & 3 spatial model readiness (null until a 3D model is scanned/built)
    val modelId: String? = null,
    val modelVersion: Int? = null,
    val widthMeters: Float? = null,
    val lengthMeters: Float? = null,
    val heightMeters: Float? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "spatial_nodes",
    foreignKeys = [
        ForeignKey(
            entity = RoomEntity::class,
            parentColumns = ["id"],
            childColumns = ["roomId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("roomId"), Index("parentNodeId"), Index("nodeType")]
)
data class SpatialNodeEntity(
    @PrimaryKey val id: String,
    val roomId: String,
    val parentNodeId: String? = null,
    val nodeType: String = SpatialNodeType.CONTAINER.name,
    val name: String,
    val code: String = "",
    val description: String = "",
    val photoPath: String? = null,
    val colorHex: Long = 0xFF82966BL,
    val capacityHint: String = "",
    // Phase 2 & 3 3D geometric attributes separated from logical hierarchy
    val modelId: String? = null,
    val modelVersion: Int? = null,
    val localPosX: Float? = null,
    val localPosY: Float? = null,
    val localPosZ: Float? = null,
    val rotX: Float? = null,
    val rotY: Float? = null,
    val rotZ: Float? = null,
    val scaleX: Float? = null,
    val scaleY: Float? = null,
    val scaleZ: Float? = null,
    val anchorRef: String? = null,
    val validationState: String = GeometricValidationState.LOGICAL_ONLY.name,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "spatial_models",
    indices = [Index("scopeType"), Index("scopeId")]
)
data class SpatialModelEntity(
    @PrimaryKey val id: String,
    val scopeType: String, // PROPERTY, BUILDING, FLOOR, ROOM
    val scopeId: String,
    val version: Int = 1,
    val sourceType: String = "MANUAL", // MANUAL, SCAN, HYBRID
    val meshFilePath: String? = null,
    val boundsJson: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
