package com.aistudio.aihotelos

import android.app.Application
import com.aistudio.aihotelos.data.AppDatabase
import com.aistudio.aihotelos.data.GemmaRuntimeManager
import com.aistudio.aihotelos.data.HotelRepository
import com.aistudio.aihotelos.data.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class HotelOsApp : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database by lazy { AppDatabase.getInstance(this) }
    val repository by lazy { HotelRepository(database) }
    val preferences by lazy { PreferencesRepository(this) }
    val gemmaRuntimeManager by lazy { GemmaRuntimeManager(this, preferences) }

    override fun onCreate() {
        super.onCreate()
        // NOTE: App Check MUST be configured in MainActivity.onCreate(this, intent), never here.
        applicationScope.launch {
            repository.ensureSeeded()
            gemmaRuntimeManager.restoreSavedModelState()
        }
    }
}
