package com.example.vocards

import android.app.Application
import com.example.vocards.data.VocadDatabase
import com.example.vocards.data.VocadRepository
import com.example.vocards.data.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class VocadsApplication : Application() {
    val database: VocadDatabase by lazy { VocadDatabase.getDatabase(this) }
    val repository: VocadRepository by lazy { VocadRepository(database.vocadDao()) }
    val userPreferences: UserPreferences by lazy { UserPreferences(this) }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            try {
                userPreferences.migrateLegacySecrets()
            } catch (e: Exception) {
                android.util.Log.w("VocadsApplication", "Secret migration failed", e)
            }
        }
        try {
            com.google.firebase.FirebaseApp.initializeApp(this)
        } catch (e: Exception) {
            // Firebase initialization failed
        }
    }
}
