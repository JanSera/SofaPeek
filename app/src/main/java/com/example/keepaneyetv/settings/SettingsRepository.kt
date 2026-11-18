package com.example.keepaneyetv.settings

import androidx.datastore.core.DataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach

class SettingsRepository(private val dataStore: DataStore<AppSettings>) {
    /** The last settings any collector saw, or null before the first read. Lets a screen draw its first frame at once. */
    @Volatile
    var latest: AppSettings? = null
        private set

    val flow: Flow<AppSettings> = dataStore.data.onEach { latest = it }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        dataStore.updateData(transform)
    }
}
