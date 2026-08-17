package com.example

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp
import com.example.data.local.LifeSigmaDatabase
import com.example.data.repository.LifeSigmaRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class LifeSigmaApplication : Application() {

    lateinit var database: LifeSigmaDatabase
        private set

    lateinit var repository: LifeSigmaRepository
        private set

    override fun onCreate() {
        super.onCreate()

        try {
            if (FirebaseApp.getApps(this).isNotEmpty()) {
                Log.i("LifeSigmaApp", "Firebase initialized successfully.")
            } else {
                Log.i("LifeSigmaApp", "Firebase uninitialized. Local fallback active.")
            }
        } catch (e: Exception) {
            Log.w("LifeSigmaApp", "Firebase initialization check: ${e.message}")
        }

        database = LifeSigmaDatabase.getInstance(this)
        repository = LifeSigmaRepository(database)

        // Seed realistic sample data on first run if database is empty
        CoroutineScope(Dispatchers.IO).launch {
            val user = repository.userFlow.firstOrNull()
            if (user == null) {
                repository.seedSampleData()
            }
        }
    }
}
