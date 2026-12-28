package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.example.data.local.entity.AssetEntity
import com.example.data.local.entity.AssetHistoryEntity
import com.example.data.local.entity.AuditLogEntity
import com.example.data.local.entity.DocumentEntity
import com.example.data.local.entity.DocumentLinkEntity
import com.example.data.local.entity.MaintenanceRecordEntity
import com.example.data.local.entity.MaintenanceScheduleEntity
import com.example.data.local.entity.ProjectEntity
import com.example.data.local.entity.ProjectTaskEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface OperationsDao {
    // Assets
    @Query("SELECT * FROM assets ORDER BY updatedAt DESC")
    fun observeAllAssets(): Flow<List<AssetEntity>>

    @Query("SELECT * FROM assets ORDER BY updatedAt DESC")
    suspend fun getAllAssetsOnce(): List<AssetEntity>

    @Query("SELECT * FROM assets WHERE id = :id LIMIT 1")
    suspend fun getAssetById(id: String): AssetEntity?

    @Upsert
    suspend fun upsertAsset(asset: AssetEntity)

    @Query("DELETE FROM assets WHERE id = :id")
    suspend fun deleteAssetById(id: String)

    // Asset History
    @Query("SELECT * FROM asset_history ORDER BY createdAt DESC LIMIT 300")
    fun observeAssetHistory(): Flow<List<AssetHistoryEntity>>

    @Query("SELECT * FROM asset_history WHERE assetId = :assetId ORDER BY createdAt DESC")
    suspend fun getHistoryForAssetOnce(assetId: String): List<AssetHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAssetHistory(entry: AssetHistoryEntity)

    // Maintenance Records
    @Query("SELECT * FROM maintenance_records ORDER BY reportedAt DESC")
    fun observeAllMaintenanceRecords(): Flow<List<MaintenanceRecordEntity>>

    @Query("SELECT * FROM maintenance_records ORDER BY reportedAt DESC")
    suspend fun getAllMaintenanceRecordsOnce(): List<MaintenanceRecordEntity>

    @Query("SELECT * FROM maintenance_records WHERE id = :id LIMIT 1")
    suspend fun getMaintenanceById(id: String): MaintenanceRecordEntity?

    @Upsert
    suspend fun upsertMaintenanceRecord(record: MaintenanceRecordEntity)

    @Query("DELETE FROM maintenance_records WHERE id = :id")
    suspend fun deleteMaintenanceById(id: String)

    // Maintenance Schedules
    @Query("SELECT * FROM maintenance_schedules ORDER BY nextDueAt ASC")
    fun observeAllMaintenanceSchedules(): Flow<List<MaintenanceScheduleEntity>>

    @Query("SELECT * FROM maintenance_schedules ORDER BY nextDueAt ASC")
    suspend fun getAllMaintenanceSchedulesOnce(): List<MaintenanceScheduleEntity>

    @Upsert
    suspend fun upsertMaintenanceSchedule(schedule: MaintenanceScheduleEntity)

    @Query("DELETE FROM maintenance_schedules WHERE id = :id")
    suspend fun deleteMaintenanceScheduleById(id: String)

    // Documents & Links
    @Query("SELECT * FROM documents ORDER BY createdAt DESC")
    fun observeAllDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents ORDER BY createdAt DESC")
    suspend fun getAllDocumentsOnce(): List<DocumentEntity>

    @Query("SELECT * FROM document_links ORDER BY createdAt DESC")
    fun observeAllDocumentLinks(): Flow<List<DocumentLinkEntity>>

    @Upsert
    suspend fun upsertDocument(document: DocumentEntity)

    @Upsert
    suspend fun upsertDocumentLink(link: DocumentLinkEntity)

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deleteDocumentById(id: String)

    // Projects & Tasks
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    suspend fun getAllProjectsOnce(): List<ProjectEntity>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: String): ProjectEntity?

    @Upsert
    suspend fun upsertProject(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProjectById(id: String)

    @Query("SELECT * FROM project_tasks ORDER BY createdAt DESC")
    fun observeAllTasks(): Flow<List<ProjectTaskEntity>>

    @Query("SELECT * FROM project_tasks ORDER BY createdAt DESC")
    suspend fun getAllTasksOnce(): List<ProjectTaskEntity>

    @Query("SELECT * FROM project_tasks WHERE projectId = :projectId ORDER BY createdAt DESC")
    suspend fun getTasksForProjectOnce(projectId: String): List<ProjectTaskEntity>

    @Upsert
    suspend fun upsertTask(task: ProjectTaskEntity)

    @Query("DELETE FROM project_tasks WHERE id = :id")
    suspend fun deleteTaskById(id: String)

    // Audit Log
    @Query("SELECT * FROM audit_logs ORDER BY createdAt DESC LIMIT 200")
    fun observeRecentAuditLogs(): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAuditLog(entry: AuditLogEntity)
}
