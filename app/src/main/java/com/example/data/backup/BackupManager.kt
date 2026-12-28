package com.example.data.backup

import android.content.Context
import android.net.Uri
import com.example.data.local.entity.BuildingEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.FloorEntity
import com.example.data.local.entity.GeometricValidationState
import com.example.data.local.entity.ItemEntity
import com.example.data.local.entity.ItemPhotoEntity
import com.example.data.local.entity.MoveHistoryEntity
import com.example.data.local.entity.PropertyEntity
import com.example.data.local.entity.RoomEntity
import com.example.data.local.entity.SpatialModelEntity
import com.example.data.local.entity.SpatialNodeEntity
import com.example.data.repository.AtharRepository
import com.example.data.repository.AtharSnapshot
import com.example.data.storage.LocalPhotoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class LocalBackupInfo(
    val fileName: String,
    val filePath: String,
    val sizeBytes: Long,
    val createdAt: Long
)

data class RestoreSummary(
    val propertiesCount: Int,
    val roomsCount: Int,
    val containersCount: Int,
    val itemsCount: Int,
    val photosRestored: Int
)

class BackupManager(
    private val context: Context,
    private val repository: AtharRepository,
    private val photoManager: LocalPhotoManager
) {
    val backupsDir: File by lazy {
        File(context.filesDir, "athar_backups").apply { if (!exists()) mkdirs() }
    }

    suspend fun listLocalBackups(): List<LocalBackupInfo> = withContext(Dispatchers.IO) {
        backupsDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".zip") }
            ?.sortedByDescending { it.lastModified() }
            ?.map {
                LocalBackupInfo(
                    fileName = it.name,
                    filePath = it.absolutePath,
                    sizeBytes = it.length(),
                    createdAt = it.lastModified()
                )
            }
            .orEmpty()
    }

    suspend fun createLocalBackup(): LocalBackupInfo = withContext(Dispatchers.IO) {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(backupsDir, "athar_backup_$stamp.zip")
        FileOutputStream(outFile).use { fos ->
            exportToStream(fos)
        }
        LocalBackupInfo(
            fileName = outFile.name,
            filePath = outFile.absolutePath,
            sizeBytes = outFile.length(),
            createdAt = outFile.lastModified()
        )
    }

    suspend fun deleteLocalBackup(filePath: String) = withContext(Dispatchers.IO) {
        val file = File(filePath)
        if (file.exists() && file.parentFile?.absolutePath == backupsDir.absolutePath) {
            file.delete()
        }
    }

    suspend fun exportToUri(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                exportToStream(out)
                true
            } ?: false
        }.getOrDefault(false)
    }

    suspend fun restoreFromUri(uri: Uri): RestoreSummary? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                restoreFromStream(input)
            }
        }.getOrNull()
    }

    suspend fun restoreFromLocalFile(filePath: String): RestoreSummary? = withContext(Dispatchers.IO) {
        val file = File(filePath)
        if (!file.exists()) return@withContext null
        FileInputStream(file).use { input ->
            restoreFromStream(input)
        }
    }

    suspend fun exportToStream(outputStream: OutputStream) = withContext(Dispatchers.IO) {
        val snapshot = repository.exportSnapshot()
        val json = serializeSnapshot(snapshot)
        val referencedPhotos = repository.getAllReferencedPhotoPaths()

        ZipOutputStream(BufferedOutputStream(outputStream)).use { zip ->
            zip.putNextEntry(ZipEntry(BACKUP_JSON_ENTRY))
            zip.write(json.toString(2).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            val seenNames = mutableSetOf<String>()
            referencedPhotos.forEach { path ->
                val photoFile = File(path)
                if (photoFile.exists() && photoFile.isFile && seenNames.add(photoFile.name)) {
                    zip.putNextEntry(ZipEntry("photos/${photoFile.name}"))
                    FileInputStream(photoFile).use { fis ->
                        fis.copyTo(zip)
                    }
                    zip.closeEntry()
                }
            }
        }
    }

    suspend fun restoreFromStream(inputStream: InputStream): RestoreSummary = withContext(Dispatchers.IO) {
        var backupJsonText: String? = null
        val restoredPhotoMap = mutableMapOf<String, String>()

        ZipInputStream(BufferedInputStream(inputStream)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    when {
                        entry.name == BACKUP_JSON_ENTRY -> {
                            backupJsonText = zip.readBytes().toString(Charsets.UTF_8)
                        }
                        entry.name.startsWith("photos/") -> {
                            val safeName = File(entry.name).name
                            if (safeName.isNotBlank()) {
                                val targetFile = File(photoManager.photosDir, safeName)
                                FileOutputStream(targetFile).use { fos ->
                                    zip.copyTo(fos)
                                }
                                restoredPhotoMap[safeName] = targetFile.absolutePath
                            }
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val jsonText = backupJsonText
            ?: throw IllegalArgumentException("ملف النسخة الاحتياطية غير صالح أو لا يحتوي على بيانات أثَر")
        val rawSnapshot = deserializeSnapshot(JSONObject(jsonText), restoredPhotoMap)
        repository.restoreSnapshot(rawSnapshot)

        RestoreSummary(
            propertiesCount = rawSnapshot.properties.size,
            roomsCount = rawSnapshot.rooms.size,
            containersCount = rawSnapshot.spatialNodes.count { it.nodeType == "CONTAINER" },
            itemsCount = rawSnapshot.items.size,
            photosRestored = restoredPhotoMap.size
        )
    }

    private fun serializeSnapshot(snapshot: AtharSnapshot): JSONObject {
        val root = JSONObject()
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("exportedAt", System.currentTimeMillis())

        root.put("properties", JSONArray().apply {
            snapshot.properties.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("type", p.type)
                    put("address", p.address)
                    put("notes", p.notes)
                    put("isDefault", p.isDefault)
                    put("createdAt", p.createdAt)
                    put("updatedAt", p.updatedAt)
                })
            }
        })

        root.put("buildings", JSONArray().apply {
            snapshot.buildings.forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id)
                    put("propertyId", b.propertyId)
                    put("name", b.name)
                    put("sortOrder", b.sortOrder)
                    put("notes", b.notes)
                    put("createdAt", b.createdAt)
                })
            }
        })

        root.put("floors", JSONArray().apply {
            snapshot.floors.forEach { f ->
                put(JSONObject().apply {
                    put("id", f.id)
                    put("buildingId", f.buildingId)
                    put("name", f.name)
                    put("levelNumber", f.levelNumber)
                    put("sortOrder", f.sortOrder)
                    put("createdAt", f.createdAt)
                })
            }
        })

        root.put("rooms", JSONArray().apply {
            snapshot.rooms.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("floorId", r.floorId)
                    put("propertyId", r.propertyId)
                    put("buildingId", r.buildingId)
                    put("name", r.name)
                    put("roomType", r.roomType)
                    put("description", r.description)
                    put("colorTag", r.colorTag)
                    putOpt("modelId", r.modelId)
                    putOpt("modelVersion", r.modelVersion)
                    putOpt("widthMeters", r.widthMeters)
                    putOpt("lengthMeters", r.lengthMeters)
                    putOpt("heightMeters", r.heightMeters)
                    put("createdAt", r.createdAt)
                })
            }
        })

        root.put("spatialNodes", JSONArray().apply {
            snapshot.spatialNodes.forEach { n ->
                put(JSONObject().apply {
                    put("id", n.id)
                    put("roomId", n.roomId)
                    putOpt("parentNodeId", n.parentNodeId)
                    put("nodeType", n.nodeType)
                    put("name", n.name)
                    put("code", n.code)
                    put("description", n.description)
                    putOpt("photoFileName", n.photoPath?.let { File(it).name })
                    put("colorHex", n.colorHex)
                    put("capacityHint", n.capacityHint)
                    putOpt("modelId", n.modelId)
                    putOpt("modelVersion", n.modelVersion)
                    putOpt("localPosX", n.localPosX)
                    putOpt("localPosY", n.localPosY)
                    putOpt("localPosZ", n.localPosZ)
                    putOpt("rotX", n.rotX)
                    putOpt("rotY", n.rotY)
                    putOpt("rotZ", n.rotZ)
                    putOpt("scaleX", n.scaleX)
                    putOpt("scaleY", n.scaleY)
                    putOpt("scaleZ", n.scaleZ)
                    putOpt("anchorRef", n.anchorRef)
                    put("validationState", n.validationState)
                    put("createdAt", n.createdAt)
                    put("updatedAt", n.updatedAt)
                })
            }
        })

        root.put("spatialModels", JSONArray().apply {
            snapshot.spatialModels.forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id)
                    put("scopeType", m.scopeType)
                    put("scopeId", m.scopeId)
                    put("version", m.version)
                    put("sourceType", m.sourceType)
                    putOpt("meshFilePath", m.meshFilePath)
                    put("boundsJson", m.boundsJson)
                    put("isActive", m.isActive)
                    put("createdAt", m.createdAt)
                    put("updatedAt", m.updatedAt)
                })
            }
        })

        root.put("categories", JSONArray().apply {
            snapshot.categories.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("iconKey", c.iconKey)
                    put("colorHex", c.colorHex)
                    put("sortOrder", c.sortOrder)
                    put("isDefault", c.isDefault)
                    put("createdAt", c.createdAt)
                })
            }
        })

        root.put("items", JSONArray().apply {
            snapshot.items.forEach { i ->
                put(JSONObject().apply {
                    put("id", i.id)
                    put("name", i.name)
                    put("description", i.description)
                    putOpt("categoryId", i.categoryId)
                    putOpt("propertyId", i.propertyId)
                    putOpt("roomId", i.roomId)
                    putOpt("spatialNodeId", i.spatialNodeId)
                    put("quantity", i.quantity)
                    put("tags", i.tags)
                    putOpt("primaryPhotoFileName", i.primaryPhotoPath?.let { File(it).name })
                    putOpt("modelId", i.modelId)
                    putOpt("modelVersion", i.modelVersion)
                    putOpt("localPosX", i.localPosX)
                    putOpt("localPosY", i.localPosY)
                    putOpt("localPosZ", i.localPosZ)
                    putOpt("rotationX", i.rotationX)
                    putOpt("rotationY", i.rotationY)
                    putOpt("rotationZ", i.rotationZ)
                    putOpt("scaleX", i.scaleX)
                    putOpt("scaleY", i.scaleY)
                    putOpt("scaleZ", i.scaleZ)
                    putOpt("anchorReference", i.anchorReference)
                    put("validationState", i.validationState)
                    put("createdAt", i.createdAt)
                    put("updatedAt", i.updatedAt)
                })
            }
        })

        root.put("itemPhotos", JSONArray().apply {
            snapshot.itemPhotos.forEach { ph ->
                put(JSONObject().apply {
                    put("id", ph.id)
                    put("itemId", ph.itemId)
                    put("photoFileName", File(ph.filePath).name)
                    put("isPrimary", ph.isPrimary)
                    put("caption", ph.caption)
                    put("createdAt", ph.createdAt)
                })
            }
        })

        root.put("moveHistory", JSONArray().apply {
            snapshot.moveHistory.forEach { mh ->
                put(JSONObject().apply {
                    put("id", mh.id)
                    put("itemId", mh.itemId)
                    put("itemNameSnapshot", mh.itemNameSnapshot)
                    putOpt("fromPropertyId", mh.fromPropertyId)
                    putOpt("fromRoomId", mh.fromRoomId)
                    putOpt("fromSpatialNodeId", mh.fromSpatialNodeId)
                    put("fromLogicalPath", mh.fromLogicalPath)
                    putOpt("toPropertyId", mh.toPropertyId)
                    putOpt("toRoomId", mh.toRoomId)
                    putOpt("toSpatialNodeId", mh.toSpatialNodeId)
                    put("toLogicalPath", mh.toLogicalPath)
                    put("note", mh.note)
                    put("movedAt", mh.movedAt)
                })
            }
        })

        return root
    }

    private fun deserializeSnapshot(
        root: JSONObject,
        restoredPhotoMap: Map<String, String>
    ): AtharSnapshot {
        val properties = root.optJSONArray("properties").mapObjects { o ->
            PropertyEntity(
                id = o.getString("id"),
                name = o.getString("name"),
                type = o.optString("type", "HOME"),
                address = o.optString("address", ""),
                notes = o.optString("notes", ""),
                isDefault = o.optBoolean("isDefault", false),
                createdAt = o.optLong("createdAt"),
                updatedAt = o.optLong("updatedAt")
            )
        }

        val buildings = root.optJSONArray("buildings").mapObjects { o ->
            BuildingEntity(
                id = o.getString("id"),
                propertyId = o.getString("propertyId"),
                name = o.getString("name"),
                sortOrder = o.optInt("sortOrder", 0),
                notes = o.optString("notes", ""),
                createdAt = o.optLong("createdAt")
            )
        }

        val floors = root.optJSONArray("floors").mapObjects { o ->
            FloorEntity(
                id = o.getString("id"),
                buildingId = o.getString("buildingId"),
                name = o.getString("name"),
                levelNumber = o.optInt("levelNumber", 0),
                sortOrder = o.optInt("sortOrder", 0),
                createdAt = o.optLong("createdAt")
            )
        }

        val rooms = root.optJSONArray("rooms").mapObjects { o ->
            RoomEntity(
                id = o.getString("id"),
                floorId = o.getString("floorId"),
                propertyId = o.getString("propertyId"),
                buildingId = o.getString("buildingId"),
                name = o.getString("name"),
                roomType = o.optString("roomType", "OTHER"),
                description = o.optString("description", ""),
                colorTag = o.optLong("colorTag", 0xFF405B37L),
                modelId = o.optNullableString("modelId"),
                modelVersion = o.optNullableInt("modelVersion"),
                widthMeters = o.optNullableFloat("widthMeters"),
                lengthMeters = o.optNullableFloat("lengthMeters"),
                heightMeters = o.optNullableFloat("heightMeters"),
                createdAt = o.optLong("createdAt")
            )
        }

        val spatialNodes = root.optJSONArray("spatialNodes").mapObjects { o ->
            val photoName = o.optNullableString("photoFileName")
            SpatialNodeEntity(
                id = o.getString("id"),
                roomId = o.getString("roomId"),
                parentNodeId = o.optNullableString("parentNodeId"),
                nodeType = o.optString("nodeType", "CONTAINER"),
                name = o.getString("name"),
                code = o.optString("code", ""),
                description = o.optString("description", ""),
                photoPath = photoName?.let { restoredPhotoMap[it] },
                colorHex = o.optLong("colorHex", 0xFF82966BL),
                capacityHint = o.optString("capacityHint", ""),
                modelId = o.optNullableString("modelId"),
                modelVersion = o.optNullableInt("modelVersion"),
                localPosX = o.optNullableFloat("localPosX"),
                localPosY = o.optNullableFloat("localPosY"),
                localPosZ = o.optNullableFloat("localPosZ"),
                rotX = o.optNullableFloat("rotX"),
                rotY = o.optNullableFloat("rotY"),
                rotZ = o.optNullableFloat("rotZ"),
                scaleX = o.optNullableFloat("scaleX"),
                scaleY = o.optNullableFloat("scaleY"),
                scaleZ = o.optNullableFloat("scaleZ"),
                anchorRef = o.optNullableString("anchorRef"),
                validationState = o.optString("validationState", GeometricValidationState.LOGICAL_ONLY.name),
                createdAt = o.optLong("createdAt"),
                updatedAt = o.optLong("updatedAt")
            )
        }

        val spatialModels = root.optJSONArray("spatialModels").mapObjects { o ->
            SpatialModelEntity(
                id = o.getString("id"),
                scopeType = o.getString("scopeType"),
                scopeId = o.getString("scopeId"),
                version = o.optInt("version", 1),
                sourceType = o.optString("sourceType", "MANUAL"),
                meshFilePath = o.optNullableString("meshFilePath"),
                boundsJson = o.optString("boundsJson", ""),
                isActive = o.optBoolean("isActive", true),
                createdAt = o.optLong("createdAt"),
                updatedAt = o.optLong("updatedAt")
            )
        }

        val categories = root.optJSONArray("categories").mapObjects { o ->
            CategoryEntity(
                id = o.getString("id"),
                name = o.getString("name"),
                iconKey = o.optString("iconKey", "category"),
                colorHex = o.optLong("colorHex", 0xFF405B37L),
                sortOrder = o.optInt("sortOrder", 0),
                isDefault = o.optBoolean("isDefault", false),
                createdAt = o.optLong("createdAt")
            )
        }

        val items = root.optJSONArray("items").mapObjects { o ->
            val primaryPhotoName = o.optNullableString("primaryPhotoFileName")
            ItemEntity(
                id = o.getString("id"),
                name = o.getString("name"),
                description = o.optString("description", ""),
                categoryId = o.optNullableString("categoryId"),
                propertyId = o.optNullableString("propertyId"),
                roomId = o.optNullableString("roomId"),
                spatialNodeId = o.optNullableString("spatialNodeId"),
                quantity = o.optInt("quantity", 1),
                tags = o.optString("tags", ""),
                primaryPhotoPath = primaryPhotoName?.let { restoredPhotoMap[it] },
                modelId = o.optNullableString("modelId"),
                modelVersion = o.optNullableInt("modelVersion"),
                localPosX = o.optNullableFloat("localPosX"),
                localPosY = o.optNullableFloat("localPosY"),
                localPosZ = o.optNullableFloat("localPosZ"),
                rotationX = o.optNullableFloat("rotationX"),
                rotationY = o.optNullableFloat("rotationY"),
                rotationZ = o.optNullableFloat("rotationZ"),
                scaleX = o.optNullableFloat("scaleX"),
                scaleY = o.optNullableFloat("scaleY"),
                scaleZ = o.optNullableFloat("scaleZ"),
                anchorReference = o.optNullableString("anchorReference"),
                validationState = o.optString("validationState", GeometricValidationState.LOGICAL_ONLY.name),
                createdAt = o.optLong("createdAt"),
                updatedAt = o.optLong("updatedAt")
            )
        }

        val itemPhotos = root.optJSONArray("itemPhotos").mapObjectsNotNull { o ->
            val fileName = o.optString("photoFileName", "")
            val resolvedPath = restoredPhotoMap[fileName] ?: return@mapObjectsNotNull null
            ItemPhotoEntity(
                id = o.getString("id"),
                itemId = o.getString("itemId"),
                filePath = resolvedPath,
                isPrimary = o.optBoolean("isPrimary", false),
                caption = o.optString("caption", ""),
                createdAt = o.optLong("createdAt")
            )
        }

        val moveHistory = root.optJSONArray("moveHistory").mapObjects { o ->
            MoveHistoryEntity(
                id = o.getString("id"),
                itemId = o.getString("itemId"),
                itemNameSnapshot = o.getString("itemNameSnapshot"),
                fromPropertyId = o.optNullableString("fromPropertyId"),
                fromRoomId = o.optNullableString("fromRoomId"),
                fromSpatialNodeId = o.optNullableString("fromSpatialNodeId"),
                fromLogicalPath = o.optString("fromLogicalPath", ""),
                toPropertyId = o.optNullableString("toPropertyId"),
                toRoomId = o.optNullableString("toRoomId"),
                toSpatialNodeId = o.optNullableString("toSpatialNodeId"),
                toLogicalPath = o.optString("toLogicalPath", ""),
                note = o.optString("note", ""),
                movedAt = o.optLong("movedAt")
            )
        }

        return AtharSnapshot(
            properties = properties,
            buildings = buildings,
            floors = floors,
            rooms = rooms,
            spatialNodes = spatialNodes,
            spatialModels = spatialModels,
            categories = categories,
            items = items,
            itemPhotos = itemPhotos,
            moveHistory = moveHistory
        )
    }

    private inline fun <T> JSONArray?.mapObjects(transform: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        val list = ArrayList<T>(length())
        for (i in 0 until length()) {
            list.add(transform(getJSONObject(i)))
        }
        return list
    }

    private inline fun <T> JSONArray?.mapObjectsNotNull(transform: (JSONObject) -> T?): List<T> {
        if (this == null) return emptyList()
        val list = ArrayList<T>(length())
        for (i in 0 until length()) {
            transform(getJSONObject(i))?.let { list.add(it) }
        }
        return list
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotBlank() } else null

    private fun JSONObject.optNullableInt(key: String): Int? =
        if (has(key) && !isNull(key)) optInt(key) else null

    private fun JSONObject.optNullableFloat(key: String): Float? =
        if (has(key) && !isNull(key)) optDouble(key).toFloat() else null

    companion object {
        const val SCHEMA_VERSION = 1
        const val BACKUP_JSON_ENTRY = "athar_backup.json"
    }
}
