package com.example

import android.app.Application
import com.example.data.SongBinderRepository
import com.example.data.local.PreferencesStore
import com.example.data.local.SongBinderDatabase

class AppContainer(application: Application) {
    val database: SongBinderDatabase by lazy { SongBinderDatabase.getInstance(application) }
    val repository: SongBinderRepository by lazy { SongBinderRepository(database) }
    val preferences: PreferencesStore by lazy { PreferencesStore(application) }
}

class SongBinderApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
