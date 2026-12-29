package app.sofapeek.app

import android.content.Context
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import app.sofapeek.security.PasswordCipher
import app.sofapeek.settings.AppSettings
import app.sofapeek.settings.SettingsRepository
import app.sofapeek.settings.SettingsSerializer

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
