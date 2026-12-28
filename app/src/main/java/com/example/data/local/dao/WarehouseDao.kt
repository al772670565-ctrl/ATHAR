package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.example.data.local.entity.InventoryItemEntity
import com.example.data.local.entity.PurchaseLineEntity
import com.example.data.local.entity.PurchaseRecordEntity
import com.example.data.local.entity.StockBalanceEntity
import com.example.data.local.entity.StockCountEntity
import com.example.data.local.entity.StockCountLineEntity
import com.example.data.local.entity.StockTransactionEntity
import com.example.data.local.entity.StorageLocationEntity
import com.example.data.local.entity.SupplierEntity
import com.example.data.local.entity.WarehouseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WarehouseDao {
    // Warehouses
    @Query("SELECT * FROM warehouses ORDER BY updatedAt DESC")
    fun observeAllWarehouses(): Flow<List<WarehouseEntity>>

    @Query("SELECT * FROM warehouses ORDER BY updatedAt DESC")
    suspend fun getAllWarehousesOnce(): List<WarehouseEntity>

    @Query("SELECT * FROM warehouses WHERE id = :id")
    suspend fun getWarehouseById(id: String): WarehouseEntity?

    @Upsert
    suspend fun upsertWarehouse(warehouse: WarehouseEntity)

    @Query("DELETE FROM warehouses WHERE id = :id")
    suspend fun deleteWarehouseById(id: String)

    // Storage Locations
    @Query("SELECT * FROM storage_locations ORDER BY createdAt ASC")
    fun observeAllLocations(): Flow<List<StorageLocationEntity>>

    @Query("SELECT * FROM storage_locations WHERE warehouseId = :warehouseId ORDER BY createdAt ASC")
    suspend fun getLocationsForWarehouseOnce(warehouseId: String): List<StorageLocationEntity>

    @Query("SELECT * FROM storage_locations ORDER BY createdAt ASC")
    suspend fun getAllLocationsOnce(): List<StorageLocationEntity>

    @Upsert
    suspend fun upsertLocation(location: StorageLocationEntity)

    @Query("DELETE FROM storage_locations WHERE id = :id")
    suspend fun deleteLocationById(id: String)

    // Inventory Items
    @Query("SELECT * FROM inventory_items ORDER BY updatedAt DESC")
    fun observeAllInventoryItems(): Flow<List<InventoryItemEntity>>

    @Query("SELECT * FROM inventory_items ORDER BY updatedAt DESC")
    suspend fun getAllInventoryItemsOnce(): List<InventoryItemEntity>

    @Query("SELECT * FROM inventory_items WHERE id = :id")
    suspend fun getInventoryItemById(id: String): InventoryItemEntity?

    @Query("SELECT * FROM inventory_items WHERE name LIKE '%' || :query || '%' OR sku LIKE '%' || :query || '%' OR barcode LIKE '%' || :query || '%' OR categoryName LIKE '%' || :query || '%'")
    suspend fun searchInventoryItems(query: String): List<InventoryItemEntity>

    @Upsert
    suspend fun upsertInventoryItem(item: InventoryItemEntity)

    @Query("DELETE FROM inventory_items WHERE id = :id")
    suspend fun deleteInventoryItemById(id: String)

    // Stock Balances
    @Query("SELECT * FROM stock_balances ORDER BY updatedAt DESC")
    fun observeAllStockBalances(): Flow<List<StockBalanceEntity>>

    @Query("SELECT * FROM stock_balances WHERE itemId = :itemId AND warehouseId = :warehouseId LIMIT 1")
    suspend fun getBalanceOnce(itemId: String, warehouseId: String): StockBalanceEntity?

    @Query("SELECT * FROM stock_balances WHERE warehouseId = :warehouseId")
    suspend fun getBalancesForWarehouseOnce(warehouseId: String): List<StockBalanceEntity>

    @Query("SELECT * FROM stock_balances")
    suspend fun getAllBalancesOnce(): List<StockBalanceEntity>

    @Upsert
    suspend fun upsertStockBalance(balance: StockBalanceEntity)

    // Immutable Stock Transactions
    @Query("SELECT * FROM stock_transactions ORDER BY createdAt DESC LIMIT 500")
    fun observeRecentTransactions(): Flow<List<StockTransactionEntity>>

    @Query("SELECT * FROM stock_transactions ORDER BY createdAt DESC")
    suspend fun getAllTransactionsOnce(): List<StockTransactionEntity>

    @Query("SELECT * FROM stock_transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: String): StockTransactionEntity?

    @Query("SELECT * FROM stock_transactions WHERE idempotencyKey = :key LIMIT 1")
    suspend fun getTransactionByIdempotencyKey(key: String): StockTransactionEntity?

    @Query("SELECT * FROM stock_transactions WHERE itemId = :itemId ORDER BY createdAt DESC")
    suspend fun getTransactionsForItemOnce(itemId: String): List<StockTransactionEntity>

    @Query("SELECT * FROM stock_transactions WHERE warehouseId = :warehouseId ORDER BY createdAt DESC")
    suspend fun getTransactionsForWarehouseOnce(warehouseId: String): List<StockTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransaction(tx: StockTransactionEntity)

    // Stock Counts
    @Query("SELECT * FROM stock_counts ORDER BY createdAt DESC")
    fun observeAllStockCounts(): Flow<List<StockCountEntity>>

    @Query("SELECT * FROM stock_counts WHERE id = :id LIMIT 1")
    suspend fun getStockCountById(id: String): StockCountEntity?

    @Query("SELECT * FROM stock_count_lines ORDER BY id ASC")
    fun observeAllStockCountLines(): Flow<List<StockCountLineEntity>>

    @Query("SELECT * FROM stock_count_lines WHERE stockCountId = :countId")
    suspend fun getLinesForStockCountOnce(countId: String): List<StockCountLineEntity>

    @Upsert
    suspend fun upsertStockCount(stockCount: StockCountEntity)

    @Upsert
    suspend fun upsertStockCountLine(line: StockCountLineEntity)

    // Suppliers
    @Query("SELECT * FROM suppliers ORDER BY name ASC")
    fun observeAllSuppliers(): Flow<List<SupplierEntity>>

    @Query("SELECT * FROM suppliers ORDER BY name ASC")
    suspend fun getAllSuppliersOnce(): List<SupplierEntity>

    @Upsert
    suspend fun upsertSupplier(supplier: SupplierEntity)

    @Query("DELETE FROM suppliers WHERE id = :id")
    suspend fun deleteSupplierById(id: String)

    // Purchases
    @Query("SELECT * FROM purchase_records ORDER BY orderedAt DESC")
    fun observeAllPurchases(): Flow<List<PurchaseRecordEntity>>

    @Query("SELECT * FROM purchase_records WHERE id = :id LIMIT 1")
    suspend fun getPurchaseById(id: String): PurchaseRecordEntity?

    @Query("SELECT * FROM purchase_lines ORDER BY id ASC")
    fun observeAllPurchaseLines(): Flow<List<PurchaseLineEntity>>

    @Query("SELECT * FROM purchase_lines WHERE purchaseId = :purchaseId")
    suspend fun getLinesForPurchaseOnce(purchaseId: String): List<PurchaseLineEntity>

    @Upsert
    suspend fun upsertPurchase(purchase: PurchaseRecordEntity)

    @Upsert
    suspend fun upsertPurchaseLine(line: PurchaseLineEntity)
}
