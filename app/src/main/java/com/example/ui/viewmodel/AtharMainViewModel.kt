package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AtharContainer
import com.example.data.backup.LocalBackupInfo
import com.example.data.local.entity.BuildingEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.FloorEntity
import com.example.data.local.entity.MoveHistoryEntity
import com.example.data.local.entity.PropertyEntity
import com.example.data.local.entity.PropertyType
import com.example.data.local.entity.RoomEntity
import com.example.data.local.entity.RoomType
import com.example.data.local.entity.SpatialNodeEntity
import com.example.data.local.entity.SpatialNodeType
import com.example.data.preferences.AppSettings
import com.example.data.preferences.ThemeMode
import com.example.data.repository.ResolvedContainer
import com.example.data.repository.ResolvedItem
import com.example.data.storage.LocalMediaStats
import com.example.spatial.model.GraphicsQuality
import com.example.spatial.model.RoomGeometryModel
import com.example.spatial.scan.CameraScanProcessor
import com.example.spatial.scan.DeviceScanCapability
import com.example.spatial.scan.DeviceScanInspector
import com.example.spatial.scan.ScanSectorSample
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class AtharUiState(
    val properties: List<PropertyEntity> = emptyList(),
    val buildings: List<BuildingEntity> = emptyList(),
    val floors: List<FloorEntity> = emptyList(),
    val rooms: List<RoomEntity> = emptyList(),
    val spatialNodes: List<SpatialNodeEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val items: List<ResolvedItem> = emptyList(),
    val containers: List<ResolvedContainer> = emptyList(),
    val moveHistory: List<MoveHistoryEntity> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val searchQuery: String = "",
    val selectedCategoryFilterId: String? = null,
    val selectedPropertyFilterId: String? = null,
    val filteredItems: List<ResolvedItem> = emptyList(),
    val mediaStats: LocalMediaStats = LocalMediaStats(0, 0L, 0),
    val localBackups: List<LocalBackupInfo> = emptyList(),
    val isBusy: Boolean = false,
    val roomGeometries: Map<String, RoomGeometryModel> = emptyMap()
)

class AtharMainViewModel(private val container: AtharContainer) : ViewModel() {
    private val repository = container.repository
    private val photoManager = container.photoManager
    private val settingsDataStore = container.settingsDataStore
    private val backupManager = container.backupManager

    private val _searchQuery = MutableStateFlow("")
    private val _selectedCategoryFilter = MutableStateFlow<String?>(null)
    private val _selectedPropertyFilter = MutableStateFlow<String?>(null)
    private val _mediaStats = MutableStateFlow(LocalMediaStats(0, 0L, 0))
    private val _localBackups = MutableStateFlow<List<LocalBackupInfo>>(emptyList())
    private val _isBusy = MutableStateFlow(false)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val settingsFlow: StateFlow<AppSettings> = settingsDataStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val baseDataFlow = combine(
        repository.propertiesFlow,
        repository.buildingsFlow,
        repository.floorsFlow,
        repository.roomsFlow,
        repository.spatialNodesFlow,
        repository.categoriesFlow,
        repository.resolvedItemsFlow,
        repository.resolvedContainersFlow,
        repository.moveHistoryFlow,
        settingsDataStore.settingsFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        AtharUiState(
            properties = values[0] as List<PropertyEntity>,
            buildings = values[1] as List<BuildingEntity>,
            floors = values[2] as List<FloorEntity>,
            rooms = values[3] as List<RoomEntity>,
            spatialNodes = values[4] as List<SpatialNodeEntity>,
            categories = values[5] as List<CategoryEntity>,
            items = values[6] as List<ResolvedItem>,
            containers = values[7] as List<ResolvedContainer>,
            moveHistory = values[8] as List<MoveHistoryEntity>,
            settings = values[9] as AppSettings
        )
    }

    val uiState: StateFlow<AtharUiState> = combine(
        baseDataFlow,
        _searchQuery,
        _selectedCategoryFilter,
        _selectedPropertyFilter,
        _mediaStats,
        _localBackups,
        _isBusy,
        repository.roomGeometriesFlow
    ) { values ->
        val base = values[0] as AtharUiState
        val query = values[1] as String
        val categoryId = values[2] as String?
        val propertyId = values[3] as String?
        val media = values[4] as LocalMediaStats
        @Suppress("UNCHECKED_CAST")
        val backups = values[5] as List<LocalBackupInfo>
        val busy = values[6] as Boolean
        @Suppress("UNCHECKED_CAST")
        val geometries = values[7] as Map<String, RoomGeometryModel>

        val trimmed = query.trim()
        val filtered = base.items.filter { resolved ->
            val matchesCategory = categoryId == null || resolved.item.categoryId == categoryId
            val matchesProperty = propertyId == null || resolved.property?.id == propertyId
            val matchesQuery = if (trimmed.isEmpty()) {
                true
            } else {
                resolved.item.name.contains(trimmed, ignoreCase = true) ||
                    resolved.item.description.contains(trimmed, ignoreCase = true) ||
                    resolved.item.tags.contains(trimmed, ignoreCase = true) ||
                    resolved.logicalPath.contains(trimmed, ignoreCase = true) ||
                    (resolved.category?.name?.contains(trimmed, ignoreCase = true) == true)
            }
            matchesCategory && matchesProperty && matchesQuery
        }

        base.copy(
            searchQuery = query,
            selectedCategoryFilterId = categoryId,
            selectedPropertyFilterId = propertyId,
            filteredItems = filtered,
            mediaStats = media,
            localBackups = backups,
            isBusy = busy,
            roomGeometries = geometries
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AtharUiState())

    init {
        viewModelScope.launch {
            repository.ensureDefaultCategoriesSeeded()
            refreshStorageAndBackups()
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategoryFilter(categoryId: String?) {
        _selectedCategoryFilter.value = if (_selectedCategoryFilter.value == categoryId) null else categoryId
    }

    fun selectPropertyFilter(propertyId: String?) {
        _selectedPropertyFilter.value = if (_selectedPropertyFilter.value == propertyId) null else propertyId
    }

    fun refreshStorageAndBackups() {
        viewModelScope.launch {
            val referenced = repository.getAllReferencedPhotoPaths()
            _mediaStats.value = photoManager.getMediaStats(referenced)
            _localBackups.value = backupManager.listLocalBackups()
        }
    }

    // Properties, Buildings, Floors, Rooms
    fun addProperty(
        name: String,
        type: PropertyType,
        address: String,
        notes: String,
        onCreated: (PropertyEntity) -> Unit = {}
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val created = repository.createProperty(name, type, address, notes)
            _messages.tryEmit("تمت إضافة المكان «${created.name}»")
            onCreated(created)
        }
    }

    fun updateProperty(property: PropertyEntity) {
        viewModelScope.launch {
            repository.updateProperty(property)
            _messages.tryEmit("تم تحديث بيانات «${property.name}»")
        }
    }

    fun deleteProperty(propertyId: String) {
        viewModelScope.launch {
            repository.deleteProperty(propertyId)
            refreshStorageAndBackups()
            _messages.tryEmit("تم حذف المكان")
        }
    }

    fun addBuilding(propertyId: String, name: String, notes: String = "") {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createBuilding(propertyId, name, notes)
            _messages.tryEmit("تمت إضافة المبنى «${name.trim()}»")
        }
    }

    fun deleteBuilding(buildingId: String) {
        viewModelScope.launch {
            repository.deleteBuilding(buildingId)
            _messages.tryEmit("تم حذف المبنى")
        }
    }

    fun addFloor(buildingId: String, name: String, levelNumber: Int) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createFloor(buildingId, name, levelNumber)
            _messages.tryEmit("تمت إضافة الطابق «${name.trim()}»")
        }
    }

    fun deleteFloor(floorId: String) {
        viewModelScope.launch {
            repository.deleteFloor(floorId)
            _messages.tryEmit("تم حذف الطابق")
        }
    }

    fun addRoom(
        propertyId: String,
        buildingId: String,
        floorId: String,
        name: String,
        roomType: RoomType,
        description: String = "",
        onCreated: (RoomEntity) -> Unit = {}
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val room = repository.createRoom(
                propertyId = propertyId,
                buildingId = buildingId,
                floorId = floorId,
                name = name,
                roomType = roomType,
                description = description
            )
            _messages.tryEmit("تمت إضافة الغرفة «${room.name}»")
            onCreated(room)
        }
    }

    fun deleteRoom(roomId: String) {
        viewModelScope.launch {
            repository.deleteRoom(roomId)
            _messages.tryEmit("تم حذف الغرفة")
        }
    }

    // Spatial Nodes & Containers
    fun addSpatialNode(
        roomId: String,
        nodeType: SpatialNodeType,
        name: String,
        parentNodeId: String? = null,
        code: String = "",
        description: String = "",
        capacityHint: String = "",
        onCreated: (SpatialNodeEntity) -> Unit = {}
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val node = repository.createSpatialNode(
                roomId = roomId,
                nodeType = nodeType,
                name = name,
                parentNodeId = parentNodeId,
                code = code,
                description = description,
                capacityHint = capacityHint
            )
            _messages.tryEmit("تم إنشاء ${nodeType.arabicLabel} «${node.name}»")
            onCreated(node)
        }
    }

    fun updateSpatialNode(node: SpatialNodeEntity) {
        viewModelScope.launch {
            repository.updateSpatialNode(node)
            _messages.tryEmit("تم تحديث «${node.name}»")
        }
    }

    fun deleteSpatialNode(nodeId: String) {
        viewModelScope.launch {
            repository.deleteSpatialNode(nodeId)
            _messages.tryEmit("تم حذف الوحدة")
        }
    }

    // Categories
    fun saveCategory(name: String, iconKey: String, colorHex: Long, existingId: String? = null) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.saveCategory(name, iconKey, colorHex, existingId)
            _messages.tryEmit(if (existingId == null) "تمت إضافة التصنيف" else "تم تعديل التصنيف")
        }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch {
            repository.deleteCategory(categoryId)
            _messages.tryEmit("تم حذف التصنيف")
        }
    }

    // Items & Photos
    suspend fun importPickedPhoto(uri: Uri): String? {
        val highQuality = settingsFlow.value.highQualityPhotos
        val path = photoManager.importPhotoFromUri(uri, highQuality)
        refreshStorageAndBackups()
        return path
    }

    fun createCameraUri(): Pair<Uri, File> = photoManager.createCameraCaptureUri()

    suspend fun importCapturedPhoto(file: File): String? {
        val highQuality = settingsFlow.value.highQualityPhotos
        val path = photoManager.importPhotoFromFile(file, highQuality)
        refreshStorageAndBackups()
        return path
    }

    fun addItem(
        name: String,
        description: String,
        categoryId: String?,
        propertyId: String?,
        roomId: String?,
        spatialNodeId: String?,
        quantity: Int,
        tags: String,
        photoPaths: List<String>,
        onCreated: (String) -> Unit = {}
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val item = repository.createItem(
                name = name,
                description = description,
                categoryId = categoryId,
                propertyId = propertyId,
                roomId = roomId,
                spatialNodeId = spatialNodeId,
                quantity = quantity,
                tags = tags,
                photoPaths = photoPaths
            )
            refreshStorageAndBackups()
            _messages.tryEmit("تم تسجيل الغرض «${item.name}»")
            onCreated(item.id)
        }
    }

    fun updateItem(
        itemId: String,
        name: String,
        description: String,
        categoryId: String?,
        quantity: Int,
        tags: String
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.updateItemDetails(itemId, name, description, categoryId, quantity, tags)
            _messages.tryEmit("تم حفظ تعديلات الغرض")
        }
    }

    fun addPhotoToItem(itemId: String, uri: Uri) {
        viewModelScope.launch {
            val path = importPickedPhoto(uri)
            if (path != null) {
                repository.addPhotoToItem(itemId, path)
                refreshStorageAndBackups()
                _messages.tryEmit("تمت إضافة الصورة محليًا")
            } else {
                _messages.tryEmit("تعذّر حفظ الصورة")
            }
        }
    }

    fun addCameraPhotoToItem(itemId: String, file: File) {
        viewModelScope.launch {
            val path = importCapturedPhoto(file)
            if (path != null) {
                repository.addPhotoToItem(itemId, path)
                refreshStorageAndBackups()
                _messages.tryEmit("تم حفظ الصورة الملتقطة محليًا")
            }
        }
    }

    fun setPrimaryPhoto(itemId: String, photoId: String) {
        viewModelScope.launch {
            repository.setPrimaryPhoto(itemId, photoId)
            _messages.tryEmit("تم تعيين الصورة الرئيسية")
        }
    }

    fun deletePhotoFromItem(itemId: String, photoId: String) {
        viewModelScope.launch {
            val deletedPath = repository.deleteItemPhoto(itemId, photoId)
            photoManager.deletePhotoFile(deletedPath)
            refreshStorageAndBackups()
            _messages.tryEmit("تم حذف الصورة")
        }
    }

    fun moveItem(
        itemId: String,
        toPropertyId: String?,
        toRoomId: String?,
        toSpatialNodeId: String?,
        note: String
    ) {
        viewModelScope.launch {
            repository.moveItem(itemId, toPropertyId, toRoomId, toSpatialNodeId, note)
            _messages.tryEmit("تم نقل الغرض وتوثيق السجل")
        }
    }

    fun deleteItem(itemId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            val photoPaths = repository.deleteItem(itemId)
            photoPaths.forEach { photoManager.deletePhotoFile(it) }
            refreshStorageAndBackups()
            _messages.tryEmit("تم حذف الغرض")
            onDeleted()
        }
    }

    // Settings, Local Media, Backup & Restore
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsDataStore.setThemeMode(mode) }
    }

    fun setHighQualityPhotos(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setHighQualityPhotos(enabled) }
    }

    fun setShowLogicalPath(show: Boolean) {
        viewModelScope.launch { settingsDataStore.setShowLogicalPath(show) }
    }

    fun setGraphicsQuality(quality: GraphicsQuality) {
        viewModelScope.launch { settingsDataStore.setGraphicsQuality(quality) }
    }

    // Phase 2 — Spatial Engine, 3D Model Editing, Scan Processing, and Item Pinning
    fun inspectDeviceScanCapability(): DeviceScanCapability {
        return DeviceScanInspector.inspect(container.appContext)
    }

    fun saveRoomGeometryModel(
        roomId: String,
        geometry: RoomGeometryModel,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveRoomSpatialModel(roomId, geometry)
            _messages.tryEmit("تم حفظ النموذج المكاني (الإصدار ${geometry.version + 1})")
            onSaved()
        }
    }

    fun createAndSaveScanDraft(
        roomId: String,
        samples: List<ScanSectorSample>,
        capability: DeviceScanCapability,
        onDraftReady: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val currentGeo = uiState.value.roomGeometries[roomId]
            val draft = CameraScanProcessor.buildDraftFromScanSamples(
                roomId = roomId,
                existingModelId = currentGeo?.modelId,
                existingVersion = currentGeo?.version ?: 0,
                samples = samples,
                capability = capability
            )
            repository.saveRoomSpatialModel(roomId, draft)
            _messages.tryEmit(
                if (draft.incompleteParts.isEmpty()) "تم إنشاء النموذج من المسح المكاني"
                else "تم حفظ مسودة المسح (${draft.incompleteParts.size} أجزاء بحاجة لإكمال يدوي)"
            )
            onDraftReady()
        }
    }

    fun pinItemIn3D(
        itemId: String,
        roomId: String,
        localPosX: Float,
        localPosY: Float,
        localPosZ: Float,
        anchorRef: String? = null,
        isValidated: Boolean = true
    ) {
        viewModelScope.launch {
            repository.pinItemIn3D(
                itemId = itemId,
                roomId = roomId,
                localPosX = localPosX,
                localPosY = localPosY,
                localPosZ = localPosZ,
                anchorReference = anchorRef,
                isValidated = isValidated
            )
            _messages.tryEmit("تم ربط موضع الغرض في المجسم ثلاثي الأبعاد")
        }
    }

    fun updateSpatialNodeTransform3D(
        nodeId: String,
        localPosX: Float,
        localPosY: Float,
        localPosZ: Float,
        rotY: Float,
        scaleX: Float? = null,
        scaleY: Float? = null,
        scaleZ: Float? = null
    ) {
        viewModelScope.launch {
            repository.updateSpatialNodeTransform3D(
                nodeId = nodeId,
                localPosX = localPosX,
                localPosY = localPosY,
                localPosZ = localPosZ,
                rotY = rotY,
                scaleX = scaleX,
                scaleY = scaleY,
                scaleZ = scaleZ
            )
            _messages.tryEmit("تم حفظ موضع الوحدة واتجاهها")
        }
    }

    fun cleanupOrphanedPhotos() {
        viewModelScope.launch {
            val referenced = repository.getAllReferencedPhotoPaths()
            val deleted = photoManager.cleanupOrphanedPhotos(referenced)
            refreshStorageAndBackups()
            _messages.tryEmit(
                if (deleted > 0) "تم تنظيف $deleted صورة غير مستخدمة"
                else "لا توجد صور غير مرتبطة لحذفها"
            )
        }
    }

    fun createLocalBackup() {
        viewModelScope.launch {
            _isBusy.value = true
            runCatching {
                val info = backupManager.createLocalBackup()
                settingsDataStore.recordBackupTimestamp(info.createdAt)
                refreshStorageAndBackups()
                _messages.tryEmit("تم إنشاء نسخة احتياطية: ${info.fileName}")
            }.onFailure {
                _messages.tryEmit("تعذّر إنشاء النسخة الاحتياطية")
            }
            _isBusy.value = false
        }
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val ok = backupManager.exportToUri(uri)
            if (ok) {
                settingsDataStore.recordBackupTimestamp(System.currentTimeMillis())
                _messages.tryEmit("تم تصدير النسخة الاحتياطية بنجاح")
            } else {
                _messages.tryEmit("فشل تصدير ملف النسخة الاحتياطية")
            }
            _isBusy.value = false
        }
    }

    fun restoreFromLocalBackup(filePath: String) {
        viewModelScope.launch {
            _isBusy.value = true
            runCatching {
                val summary = backupManager.restoreFromLocalFile(filePath)
                if (summary != null) {
                    refreshStorageAndBackups()
                    _messages.tryEmit(
                        "تمت الاستعادة: ${summary.propertiesCount} مكان • ${summary.itemsCount} غرض • ${summary.photosRestored} صورة"
                    )
                } else {
                    _messages.tryEmit("تعذّر قراءة ملف النسخة الاحتياطية")
                }
            }.onFailure {
                _messages.tryEmit("ملف النسخة الاحتياطية غير صالح")
            }
            _isBusy.value = false
        }
    }

    fun restoreBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val summary = backupManager.restoreFromUri(uri)
            if (summary != null) {
                refreshStorageAndBackups()
                _messages.tryEmit(
                    "تمت الاستعادة: ${summary.propertiesCount} مكان • ${summary.itemsCount} غرض • ${summary.photosRestored} صورة"
                )
            } else {
                _messages.tryEmit("تعذّر استعادة النسخة الاحتياطية من الملف المختار")
            }
            _isBusy.value = false
        }
    }

    fun deleteLocalBackup(filePath: String) {
        viewModelScope.launch {
            backupManager.deleteLocalBackup(filePath)
            refreshStorageAndBackups()
            _messages.tryEmit("تم حذف النسخة المحلية")
        }
    }

    class Factory(private val container: AtharContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AtharMainViewModel(container) as T
        }
    }
}
