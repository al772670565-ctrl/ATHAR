package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Balcony
import androidx.compose.material.icons.outlined.Bed
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Desk
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.DoorSliding
import androidx.compose.material.icons.outlined.Garage
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Living
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PhotoAlbum
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.TableRows
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.Warehouse
import androidx.compose.material.icons.outlined.Weekend
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.local.entity.PropertyType
import com.example.data.local.entity.RoomType
import com.example.data.local.entity.SpatialNodeType

object AtharIcons {
    val categoryIconOptions: List<Pair<String, String>> = listOf(
        "description" to "وثائق",
        "devices" to "إلكترونيات",
        "build" to "أدوات ومفاتيح",
        "checkroom" to "ملابس",
        "photo_album" to "ذكريات",
        "kitchen" to "منزلية",
        "menu_book" to "كتب",
        "medical_services" to "طبية",
        "category" to "عام"
    )

    fun categoryIcon(key: String): ImageVector = when (key) {
        "description" -> Icons.Outlined.Description
        "devices" -> Icons.Outlined.Devices
        "build" -> Icons.Outlined.Build
        "checkroom" -> Icons.Outlined.Checkroom
        "photo_album" -> Icons.Outlined.PhotoAlbum
        "kitchen" -> Icons.Outlined.Kitchen
        "menu_book" -> Icons.Outlined.MenuBook
        "medical_services" -> Icons.Outlined.MedicalServices
        else -> Icons.Outlined.Category
    }

    fun propertyTypeIcon(type: String): ImageVector = when (runCatching { PropertyType.valueOf(type) }.getOrNull()) {
        PropertyType.HOME -> Icons.Outlined.Home
        PropertyType.OFFICE -> Icons.Outlined.Apartment
        PropertyType.WAREHOUSE -> Icons.Outlined.Warehouse
        PropertyType.DEPOT -> Icons.Outlined.Storefront
        null -> Icons.Outlined.Home
    }

    fun propertyTypeLabel(type: String): String =
        runCatching { PropertyType.valueOf(type).arabicLabel }.getOrDefault("مكان")

    fun roomTypeIcon(type: String): ImageVector = when (runCatching { RoomType.valueOf(type) }.getOrNull()) {
        RoomType.LIVING -> Icons.Outlined.Living
        RoomType.BEDROOM -> Icons.Outlined.Bed
        RoomType.KITCHEN -> Icons.Outlined.Kitchen
        RoomType.OFFICE -> Icons.Outlined.Computer
        RoomType.STORAGE -> Icons.Outlined.Inventory2
        RoomType.GARAGE -> Icons.Outlined.Garage
        RoomType.BALCONY -> Icons.Outlined.Balcony
        RoomType.OTHER, null -> Icons.Outlined.MeetingRoom
    }

    fun roomTypeLabel(type: String): String =
        runCatching { RoomType.valueOf(type).arabicLabel }.getOrDefault("غرفة")

    fun nodeTypeIcon(type: String): ImageVector = when (runCatching { SpatialNodeType.valueOf(type) }.getOrNull()) {
        SpatialNodeType.ZONE -> Icons.Outlined.GridView
        SpatialNodeType.FURNITURE -> Icons.Outlined.Weekend
        SpatialNodeType.STORAGE -> Icons.Outlined.DoorSliding
        SpatialNodeType.SHELF -> Icons.Outlined.TableRows
        SpatialNodeType.DRAWER -> Icons.Outlined.ViewColumn
        SpatialNodeType.CONTAINER -> Icons.Outlined.Inventory2
        null -> Icons.Outlined.Layers
    }

    fun nodeTypeLabel(type: String): String =
        runCatching { SpatialNodeType.valueOf(type).arabicLabel }.getOrDefault("وحدة")
}
