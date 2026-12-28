package com.example

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AtharApplication : Application() {
    lateinit var container: AtharContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AtharContainer(this)
        appScope.launch {
            container.repository.ensureDefaultCategoriesSeeded()
        }
    }
}
