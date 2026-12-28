package com.example.ui.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.local.entity.AiAssistantMode
import com.example.data.local.entity.SpatialNodeType
import com.example.feature.ai.AIAssistantViewModel
import com.example.feature.ai.AIChatScreen
import com.example.ui.platform.AssetsScreen
import com.example.ui.platform.DocumentsScreen
import com.example.ui.platform.MaintenanceScreen
import com.example.ui.platform.ProjectsScreen
import com.example.ui.platform.ReportsScreen
import com.example.ui.platform.WarehousesScreen
import com.example.ui.screens.AddBuildingDialog
import com.example.ui.screens.AddFloorDialog
import com.example.ui.screens.AddItemDialog
import com.example.ui.screens.AddPropertyDialog
import com.example.ui.screens.AddRoomDialog
import com.example.ui.screens.AddSpatialNodeDialog
import com.example.ui.screens.ContainerDetailScreen
import com.example.ui.screens.ContainersScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ItemDetailScreen
import com.example.ui.screens.PlacesScreen
import com.example.ui.screens.RoomDetailScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.spatial.CameraScanScreen
import com.example.ui.spatial.Dollhouse3DScreen
import com.example.ui.spatial.SpatialEditorScreen
import com.example.ui.viewmodel.AtharMainViewModel
import com.example.ui.viewmodel.PlatformViewModel

object AtharRoutes {
    const val HOME = "home"
    const val SPATIAL = "spatial"
    const val PLACES = "places"
    const val CONTAINERS = "containers"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val WAREHOUSES = "warehouses"
    const val ASSETS = "assets"
    const val MAINTENANCE = "maintenance"
    const val DOCUMENTS = "documents"
    const val PROJECTS = "projects"
    const val REPORTS = "reports"
    const val AI_CHAT = "ai_chat"
    const val ROOM_DETAIL = "room_detail/{roomId}"
    const val CONTAINER_DETAIL = "container_detail/{nodeId}"
    const val ITEM_DETAIL = "item_detail/{itemId}"
    const val SPATIAL_EDITOR = "spatial_editor/{roomId}"
    const val CAMERA_SCAN = "camera_scan/{roomId}"

    fun roomDetail(roomId: String) = "room_detail/$roomId"
    fun containerDetail(nodeId: String) = "container_detail/$nodeId"
    fun itemDetail(itemId: String) = "item_detail/$itemId"
    fun spatialEditor(roomId: String) = "spatial_editor/$roomId"
    fun cameraScan(roomId: String) = "camera_scan/$roomId"
}

private data class TopDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val topDestinations = listOf(
    TopDestination(AtharRoutes.HOME, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    TopDestination(AtharRoutes.SPATIAL, R.string.nav_spatial, Icons.Filled.ViewInAr, Icons.Outlined.ViewInAr, "nav_spatial"),
    TopDestination(AtharRoutes.PLACES, R.string.nav_places, Icons.Filled.Apartment, Icons.Outlined.Apartment, "nav_places"),
    TopDestination(AtharRoutes.SEARCH, R.string.nav_search, Icons.Filled.Search, Icons.Outlined.Search, "nav_search"),
    TopDestination(AtharRoutes.SETTINGS, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
)

private data class RoomCreationTarget(
    val propertyId: String,
    val buildingId: String,
    val floorId: String
)

private data class NodeCreationTarget(
    val roomId: String?,
    val parentNodeId: String?,
    val defaultType: SpatialNodeType
)

private data class ItemCreationTarget(
    val propertyId: String?,
    val roomId: String?,
    val nodeId: String?
)

@Composable
fun AtharApp(
    viewModel: AtharMainViewModel,
    platformViewModel: PlatformViewModel,
    aiViewModel: AIAssistantViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val platformUiState by platformViewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedPropertyForPlaces by remember { mutableStateOf<String?>(null) }
    var spatialTargetRoomId by remember { mutableStateOf<String?>(null) }
    var spatialHighlightedItemId by remember { mutableStateOf<String?>(null) }

    var showAddPropertyDialog by remember { mutableStateOf(false) }
    var buildingDialogPropertyId by remember { mutableStateOf<String?>(null) }
    var floorDialogBuildingId by remember { mutableStateOf<String?>(null) }
    var roomDialogTarget by remember { mutableStateOf<RoomCreationTarget?>(null) }
    var nodeDialogTarget by remember { mutableStateOf<NodeCreationTarget?>(null) }
    var itemDialogTarget by remember { mutableStateOf<ItemCreationTarget?>(null) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }
    LaunchedEffect(Unit) {
        platformViewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }
    LaunchedEffect(Unit) {
        aiViewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val isTopLevel = topDestinations.any { it.route == currentRoute }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openSpatialSearchForItem(itemId: String) {
        spatialTargetRoomId = null
        spatialHighlightedItemId = itemId
        navigateTopLevel(AtharRoutes.SPATIAL)
    }

    fun openRoomIn3D(roomId: String) {
        spatialHighlightedItemId = null
        spatialTargetRoomId = roomId
        navigateTopLevel(AtharRoutes.SPATIAL)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (isTopLevel && !useNavRail) {
                    NavigationBar {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (currentRoute == AtharRoutes.HOME || currentRoute == AtharRoutes.SEARCH) {
                    FloatingActionButton(
                        onClick = { itemDialogTarget = ItemCreationTarget(null, null, null) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_add_item")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "تسجيل غرض جديد")
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isTopLevel && useNavRail) {
                    NavigationRail {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = AtharRoutes.HOME,
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 760.dp)
                        .align(Alignment.Top)
                ) {
                    composable(AtharRoutes.HOME) {
                        HomeScreen(
                            uiState = uiState,
                            onOpenSearch = { navigateTopLevel(AtharRoutes.SEARCH) },
                            onOpenPlaces = { propId ->
                                selectedPropertyForPlaces = propId
                                navigateTopLevel(AtharRoutes.PLACES)
                            },
                            onOpenContainers = { navController.navigate(AtharRoutes.CONTAINERS) },
                            onOpenSpatial3D = {
                                spatialTargetRoomId = null
                                spatialHighlightedItemId = null
                                navigateTopLevel(AtharRoutes.SPATIAL)
                            },
                            onOpenItem = { itemId ->
                                navController.navigate(AtharRoutes.itemDetail(itemId))
                            },
                            onAddPropertyClick = { showAddPropertyDialog = true },
                            onAddItemClick = { itemDialogTarget = ItemCreationTarget(null, null, null) },
                            onAddContainerClick = {
                                nodeDialogTarget = NodeCreationTarget(
                                    roomId = uiState.rooms.firstOrNull()?.id,
                                    parentNodeId = null,
                                    defaultType = SpatialNodeType.CONTAINER
                                )
                            },
                            onOpenWarehouses = { navController.navigate(AtharRoutes.WAREHOUSES) },
                            onOpenAssets = { navController.navigate(AtharRoutes.ASSETS) },
                            onOpenMaintenance = { navController.navigate(AtharRoutes.MAINTENANCE) },
                            onOpenDocuments = { navController.navigate(AtharRoutes.DOCUMENTS) },
                            onOpenProjects = { navController.navigate(AtharRoutes.PROJECTS) },
                            onOpenReports = { navController.navigate(AtharRoutes.REPORTS) },
                            onOpenAiAssistant = { navController.navigate(AtharRoutes.AI_CHAT) }
                        )
                    }

                    composable(AtharRoutes.WAREHOUSES) {
                        WarehousesScreen(
                            uiState = platformUiState,
                            platformViewModel = platformViewModel,
                            onBack = { navController.popBackStack() },
                            onAskAiForWarehouse = { whId ->
                                aiViewModel.startNewConversation(
                                    mode = AiAssistantMode.SPECIALIST,
                                    scopeType = "WAREHOUSE",
                                    scopeId = whId
                                )
                                navController.navigate(AtharRoutes.AI_CHAT)
                            }
                        )
                    }

                    composable(AtharRoutes.ASSETS) {
                        AssetsScreen(
                            uiState = platformUiState,
                            platformViewModel = platformViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(AtharRoutes.MAINTENANCE) {
                        MaintenanceScreen(
                            uiState = platformUiState,
                            platformViewModel = platformViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(AtharRoutes.DOCUMENTS) {
                        DocumentsScreen(
                            uiState = platformUiState,
                            platformViewModel = platformViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(AtharRoutes.PROJECTS) {
                        ProjectsScreen(
                            uiState = platformUiState,
                            platformViewModel = platformViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(AtharRoutes.REPORTS) {
                        ReportsScreen(
                            uiState = platformUiState,
                            platformViewModel = platformViewModel,
                            onBack = { navController.popBackStack() },
                            onAskAiReport = {
                                aiViewModel.startNewConversation(mode = AiAssistantMode.SPECIALIST)
                                navController.navigate(AtharRoutes.AI_CHAT)
                            }
                        )
                    }

                    composable(AtharRoutes.AI_CHAT) {
                        AIChatScreen(
                            viewModel = aiViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(AtharRoutes.SPATIAL) {
                        Dollhouse3DScreen(
                            uiState = uiState,
                            initialRoomId = spatialTargetRoomId,
                            highlightedItemId = spatialHighlightedItemId,
                            onClearHighlight = {
                                spatialHighlightedItemId = null
                                spatialTargetRoomId = null
                            },
                            onOpenManualEditor = { roomId ->
                                navController.navigate(AtharRoutes.spatialEditor(roomId))
                            },
                            onOpenCameraScan = { roomId ->
                                navController.navigate(AtharRoutes.cameraScan(roomId))
                            },
                            onOpenContainerDetail = { nodeId ->
                                navController.navigate(AtharRoutes.containerDetail(nodeId))
                            },
                            onOpenItemDetail = { itemId ->
                                navController.navigate(AtharRoutes.itemDetail(itemId))
                            },
                            onPinItemIn3D = { itemId, roomId, x, y, z ->
                                viewModel.pinItemIn3D(itemId, roomId, x, y, z)
                            },
                            onSetGraphicsQuality = viewModel::setGraphicsQuality,
                            onCreatePropertyClick = { showAddPropertyDialog = true },
                            onCreateRoomClick = { propId, buildingId, floorId ->
                                roomDialogTarget = RoomCreationTarget(propId, buildingId, floorId)
                            }
                        )
                    }

                    composable(AtharRoutes.PLACES) {
                        PlacesScreen(
                            uiState = uiState,
                            initialSelectedPropertyId = selectedPropertyForPlaces,
                            onAddPropertyClick = { showAddPropertyDialog = true },
                            onDeleteProperty = viewModel::deleteProperty,
                            onAddBuildingClick = { propId -> buildingDialogPropertyId = propId },
                            onDeleteBuilding = viewModel::deleteBuilding,
                            onAddFloorClick = { buildingId -> floorDialogBuildingId = buildingId },
                            onDeleteFloor = viewModel::deleteFloor,
                            onAddRoomClick = { propId, buildingId, floorId ->
                                roomDialogTarget = RoomCreationTarget(propId, buildingId, floorId)
                            },
                            onOpenRoom = { roomId ->
                                navController.navigate(AtharRoutes.roomDetail(roomId))
                            }
                        )
                    }

                    composable(AtharRoutes.CONTAINERS) {
                        ContainersScreen(
                            uiState = uiState,
                            onCreateContainerClick = {
                                nodeDialogTarget = NodeCreationTarget(
                                    roomId = uiState.rooms.firstOrNull()?.id,
                                    parentNodeId = null,
                                    defaultType = SpatialNodeType.CONTAINER
                                )
                            },
                            onOpenContainer = { nodeId ->
                                navController.navigate(AtharRoutes.containerDetail(nodeId))
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(AtharRoutes.SEARCH) {
                        SearchScreen(
                            uiState = uiState,
                            onQueryChange = viewModel::updateSearchQuery,
                            onSelectCategoryFilter = viewModel::selectCategoryFilter,
                            onSelectPropertyFilter = viewModel::selectPropertyFilter,
                            onOpenItem = { itemId ->
                                navController.navigate(AtharRoutes.itemDetail(itemId))
                            },
                            onLocateIn3D = ::openSpatialSearchForItem,
                            onMoveItem = viewModel::moveItem,
                            platformUiState = platformUiState,
                            onOpenAiAssistant = { navController.navigate(AtharRoutes.AI_CHAT) },
                            onOpenWarehouses = { navController.navigate(AtharRoutes.WAREHOUSES) },
                            onOpenAssets = { navController.navigate(AtharRoutes.ASSETS) },
                            onOpenDocuments = { navController.navigate(AtharRoutes.DOCUMENTS) },
                            onOpenProjects = { navController.navigate(AtharRoutes.PROJECTS) }
                        )
                    }

                    composable(AtharRoutes.SETTINGS) {
                        SettingsScreen(
                            uiState = uiState,
                            onSetThemeMode = viewModel::setThemeMode,
                            onSetHighQualityPhotos = viewModel::setHighQualityPhotos,
                            onSetShowLogicalPath = viewModel::setShowLogicalPath,
                            onSaveCategory = viewModel::saveCategory,
                            onDeleteCategory = viewModel::deleteCategory,
                            onCleanupOrphanedPhotos = viewModel::cleanupOrphanedPhotos,
                            onCreateLocalBackup = viewModel::createLocalBackup,
                            onExportBackupToUri = viewModel::exportBackupToUri,
                            onRestoreBackupFromUri = viewModel::restoreBackupFromUri,
                            onRestoreLocalBackup = viewModel::restoreFromLocalBackup,
                            onDeleteLocalBackup = viewModel::deleteLocalBackup
                        )
                    }

                    composable(
                        route = AtharRoutes.ROOM_DETAIL,
                        arguments = listOf(navArgument("roomId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val roomId = backStackEntry.arguments?.getString("roomId").orEmpty()
                        RoomDetailScreen(
                            roomId = roomId,
                            uiState = uiState,
                            onBack = { navController.popBackStack() },
                            onDeleteRoom = viewModel::deleteRoom,
                            onAddSpatialNode = { rId, parentId, type ->
                                nodeDialogTarget = NodeCreationTarget(rId, parentId, type)
                            },
                            onOpenContainer = { nodeId ->
                                navController.navigate(AtharRoutes.containerDetail(nodeId))
                            },
                            onDeleteSpatialNode = viewModel::deleteSpatialNode,
                            onAddItemInRoom = { propId, rId, nId ->
                                itemDialogTarget = ItemCreationTarget(propId, rId, nId)
                            },
                            onOpenItem = { itemId ->
                                navController.navigate(AtharRoutes.itemDetail(itemId))
                            },
                            onOpenRoomIn3D = ::openRoomIn3D,
                            onOpenRoomEditor = { rId ->
                                navController.navigate(AtharRoutes.spatialEditor(rId))
                            },
                            onOpenRoomScan = { rId ->
                                navController.navigate(AtharRoutes.cameraScan(rId))
                            }
                        )
                    }

                    composable(
                        route = AtharRoutes.CONTAINER_DETAIL,
                        arguments = listOf(navArgument("nodeId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val nodeId = backStackEntry.arguments?.getString("nodeId").orEmpty()
                        ContainerDetailScreen(
                            nodeId = nodeId,
                            uiState = uiState,
                            onBack = { navController.popBackStack() },
                            onDeleteNode = viewModel::deleteSpatialNode,
                            onAddItemToContainer = { propId, rId, nId ->
                                itemDialogTarget = ItemCreationTarget(propId, rId, nId)
                            },
                            onMoveExistingItemHere = { itemId, propId, rId, nId ->
                                viewModel.moveItem(itemId, propId, rId, nId, "نقل إلى داخل الصندوق")
                            },
                            onOpenItem = { itemId ->
                                navController.navigate(AtharRoutes.itemDetail(itemId))
                            }
                        )
                    }

                    composable(
                        route = AtharRoutes.ITEM_DETAIL,
                        arguments = listOf(navArgument("itemId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val itemId = backStackEntry.arguments?.getString("itemId").orEmpty()
                        ItemDetailScreen(
                            itemId = itemId,
                            uiState = uiState,
                            onBack = { navController.popBackStack() },
                            onCreateCameraUri = viewModel::createCameraUri,
                            onAddGalleryPhoto = viewModel::addPhotoToItem,
                            onAddCameraPhoto = viewModel::addCameraPhotoToItem,
                            onSetPrimaryPhoto = viewModel::setPrimaryPhoto,
                            onDeletePhoto = viewModel::deletePhotoFromItem,
                            onUpdateItem = viewModel::updateItem,
                            onMoveItem = viewModel::moveItem,
                            onOpenIn3D = ::openSpatialSearchForItem,
                            onDeleteItem = { id -> viewModel.deleteItem(id) }
                        )
                    }

                    composable(
                        route = AtharRoutes.SPATIAL_EDITOR,
                        arguments = listOf(navArgument("roomId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val roomId = backStackEntry.arguments?.getString("roomId").orEmpty()
                        SpatialEditorScreen(
                            roomId = roomId,
                            uiState = uiState,
                            onBack = { navController.popBackStack() },
                            onSaveRoomModel = { rId, geo -> viewModel.saveRoomGeometryModel(rId, geo) },
                            onAddSpatialNode = { rId, type, name ->
                                viewModel.addSpatialNode(rId, type, name)
                            },
                            onUpdateNodeTransform = { nodeId, x, y, z, rotY ->
                                viewModel.updateSpatialNodeTransform3D(nodeId, x, y, z, rotY)
                            },
                            onDeleteNode = viewModel::deleteSpatialNode,
                            onAddNewRoomClick = { propId, bId, fId ->
                                roomDialogTarget = RoomCreationTarget(propId, bId, fId)
                            }
                        )
                    }

                    composable(
                        route = AtharRoutes.CAMERA_SCAN,
                        arguments = listOf(navArgument("roomId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val roomId = backStackEntry.arguments?.getString("roomId").orEmpty()
                        val capability = remember { viewModel.inspectDeviceScanCapability() }
                        CameraScanScreen(
                            roomId = roomId,
                            uiState = uiState,
                            capability = capability,
                            onBack = { navController.popBackStack() },
                            onFinishScanAndMerge = { rId, samples, cap ->
                                viewModel.createAndSaveScanDraft(rId, samples, cap) {
                                    navController.navigate(AtharRoutes.spatialEditor(rId)) {
                                        popUpTo(AtharRoutes.CAMERA_SCAN) { inclusive = true }
                                    }
                                }
                            },
                            onOpenManualEditor = { rId ->
                                navController.navigate(AtharRoutes.spatialEditor(rId)) {
                                    popUpTo(AtharRoutes.CAMERA_SCAN) { inclusive = true }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    // Global Dialogs
    if (showAddPropertyDialog) {
        AddPropertyDialog(
            onDismiss = { showAddPropertyDialog = false },
            onConfirm = { name, type, address, notes ->
                viewModel.addProperty(name, type, address, notes) { created ->
                    selectedPropertyForPlaces = created.id
                }
                showAddPropertyDialog = false
            }
        )
    }

    val targetPropertyForBuilding = buildingDialogPropertyId
    if (targetPropertyForBuilding != null) {
        AddBuildingDialog(
            onDismiss = { buildingDialogPropertyId = null },
            onConfirm = { name, notes ->
                viewModel.addBuilding(targetPropertyForBuilding, name, notes)
                buildingDialogPropertyId = null
            }
        )
    }

    val targetBuildingForFloor = floorDialogBuildingId
    if (targetBuildingForFloor != null) {
        AddFloorDialog(
            onDismiss = { floorDialogBuildingId = null },
            onConfirm = { name, level ->
                viewModel.addFloor(targetBuildingForFloor, name, level)
                floorDialogBuildingId = null
            }
        )
    }

    val targetRoom = roomDialogTarget
    if (targetRoom != null) {
        AddRoomDialog(
            onDismiss = { roomDialogTarget = null },
            onConfirm = { name, roomType, description ->
                viewModel.addRoom(
                    propertyId = targetRoom.propertyId,
                    buildingId = targetRoom.buildingId,
                    floorId = targetRoom.floorId,
                    name = name,
                    roomType = roomType,
                    description = description
                )
                roomDialogTarget = null
            }
        )
    }

    val targetNode = nodeDialogTarget
    if (targetNode != null) {
        AddSpatialNodeDialog(
            rooms = uiState.rooms,
            existingNodesInSelectedRoom = { roomId ->
                uiState.spatialNodes.filter { it.roomId == roomId }
            },
            initialRoomId = targetNode.roomId,
            initialNodeType = targetNode.defaultType,
            initialParentNodeId = targetNode.parentNodeId,
            onDismiss = { nodeDialogTarget = null },
            onConfirm = { roomId, nodeType, name, parentNodeId, code, capacity, desc ->
                viewModel.addSpatialNode(
                    roomId = roomId,
                    nodeType = nodeType,
                    name = name,
                    parentNodeId = parentNodeId,
                    code = code,
                    description = desc,
                    capacityHint = capacity
                )
                nodeDialogTarget = null
            }
        )
    }

    val targetItem = itemDialogTarget
    if (targetItem != null) {
        AddItemDialog(
            properties = uiState.properties,
            rooms = uiState.rooms,
            nodes = uiState.spatialNodes,
            categories = uiState.categories,
            initialPropertyId = targetItem.propertyId,
            initialRoomId = targetItem.roomId,
            initialNodeId = targetItem.nodeId,
            onImportPickedPhoto = viewModel::importPickedPhoto,
            onCreateCameraUri = viewModel::createCameraUri,
            onImportCapturedPhoto = viewModel::importCapturedPhoto,
            onDismiss = { itemDialogTarget = null },
            onConfirm = { name, desc, catId, propId, roomId, nodeId, qty, tags, photos ->
                viewModel.addItem(
                    name = name,
                    description = desc,
                    categoryId = catId,
                    propertyId = propId,
                    roomId = roomId,
                    spatialNodeId = nodeId,
                    quantity = qty,
                    tags = tags,
                    photoPaths = photos
                )
                itemDialogTarget = null
            }
        )
    }
}
