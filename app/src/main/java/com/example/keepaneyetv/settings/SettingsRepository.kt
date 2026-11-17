package com.example.keepaneyetv.settings

import androidx.datastore.core.DataStore
import kotlinx.coroutines.flow.Flow

class SettingsRepository(private val dataStore: DataStore<AppSettings>) {
    val flow: Flow<AppSettings> = dataStore.data

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        dataStore.updateData(transform)
    }
}
