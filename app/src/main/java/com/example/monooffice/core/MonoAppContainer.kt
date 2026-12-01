package com.example.monooffice.core

import android.content.Context
import com.example.monooffice.core.database.MonoDatabase
import com.example.monooffice.core.database.MonoRepository
import com.example.monooffice.core.database.SuiteRepository
import com.example.monooffice.core.preferences.MonoPreferencesManager
import com.example.monooffice.core.storage.LocalStorageManager

class MonoAppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: MonoDatabase = MonoDatabase.getInstance(appContext)
    val storage: LocalStorageManager = LocalStorageManager(appContext)
    val preferences: MonoPreferencesManager = MonoPreferencesManager(appContext)
    val repository: MonoRepository = MonoRepository(database, storage)
    val suiteRepository: SuiteRepository = SuiteRepository(database, appContext)

    companion object {
        @Volatile
        private var INSTANCE: MonoAppContainer? = null

        fun getInstance(context: Context): MonoAppContainer {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: MonoAppContainer(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
