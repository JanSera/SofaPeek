package app.sofapeek.quickmenu

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.sofapeek.app.App
import app.sofapeek.overlay.OverlayService
import app.sofapeek.player.PlayerConstants
import app.sofapeek.settings.AppSettings
import app.sofapeek.settings.SettingsActivity
import app.sofapeek.settings.SettingsRepository
import app.sofapeek.ui.theme.SofaPeekTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.io.IOException

/** Quick menu over the movie while the service runs. Back finishes it. */
class QuickMenuActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = (application as App).container.settingsRepository
        val settingsFlow = repository.flow.catch { e ->
            if (e !is IOException) throw e
            Log.w(PlayerConstants.LOG_TAG, "settings read failed: io error")
            emit(AppSettings())
        }
        setContent {
            SofaPeekTheme {
                // The running service keeps the latest settings, so the menu draws on its first frame.
                val settings by settingsFlow.collectAsState(initial = repository.latest)
                settings?.let { current ->
                    QuickMenuScreen(
                        settings = current,
                        onSize = { size -> appScope.launch { save(repository) { it.copy(size = size) } } },
                        onCorner = { corner -> appScope.launch { save(repository) { it.copy(corner = corner) } } },
                        onSettings = {
                            startActivity(Intent(this, SettingsActivity::class.java))
                            finish()
                        },
                        onStop = {
                            if (OverlayService.running) {
                                startService(
                                    Intent(this, OverlayService::class.java).setAction(OverlayService.ACTION_STOP)
                                )
                            }
                            finish()
                        },
                    )
                }
            }
        }
    }

    private suspend fun save(repository: SettingsRepository, transform: (AppSettings) -> AppSettings) {
        try {
            repository.update(transform)
        } catch (e: IOException) {
            Log.w(PlayerConstants.LOG_TAG, "settings not written: io error")
        }
    }

    private companion object {
        // Lives as long as the process: a write must finish when Back follows a selection at once.
        val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    }
}
