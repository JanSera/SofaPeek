package com.example.keepaneyetv.app

import android.content.Context
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import com.example.keepaneyetv.security.PasswordCipher
import com.example.keepaneyetv.settings.AppSettings
import com.example.keepaneyetv.settings.SettingsRepository
import com.example.keepaneyetv.settings.SettingsSerializer

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(
            DataStoreFactory.create(
                serializer = SettingsSerializer,
                corruptionHandler = ReplaceFileCorruptionHandler { AppSettings() },
                produceFile = { appContext.dataStoreFile("settings.json") },
            )
        )
    }

    val passwordCipher: PasswordCipher by lazy { PasswordCipher() }
}
