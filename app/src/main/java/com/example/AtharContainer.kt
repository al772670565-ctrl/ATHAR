package com.example

import android.content.Context
import com.example.data.backup.BackupManager
import com.example.data.local.AtharDatabase
import com.example.data.preferences.SettingsDataStore
import com.example.data.repository.AtharRepository
import com.example.data.repository.OperationsRepository
import com.example.data.repository.WarehouseRepository
import com.example.data.storage.LocalDocumentManager
import com.example.data.storage.LocalPhotoManager
import com.example.feature.ai.AIProvider
import com.example.feature.ai.AIRepository
import com.example.feature.ai.FirebaseAiProvider

class AtharContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val database: AtharDatabase by lazy { AtharDatabase.getInstance(appContext) }
    val repository: AtharRepository by lazy { AtharRepository(database) }
    val photoManager: LocalPhotoManager by lazy { LocalPhotoManager(appContext) }
    val documentManager: LocalDocumentManager by lazy { LocalDocumentManager(appContext) }
    val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(appContext) }
    val warehouseRepository: WarehouseRepository by lazy { WarehouseRepository(database) }
    val operationsRepository: OperationsRepository by lazy {
        OperationsRepository(database, warehouseRepository)
    }
    val aiProvider: AIProvider by lazy { FirebaseAiProvider() }
    val aiRepository: AIRepository by lazy {
        AIRepository(
            database = database,
            provider = aiProvider,
            atharRepository = repository,
            warehouseRepository = warehouseRepository,
            operationsRepository = operationsRepository
        )
    }
    val backupManager: BackupManager by lazy {
        BackupManager(appContext, repository, photoManager)
    }
}
