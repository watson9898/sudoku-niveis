package br.com.sudokuniveis

import android.Manifest
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import br.com.sudokuniveis.core.Reminder
import br.com.sudokuniveis.core.ThemeMode
import br.com.sudokuniveis.ui.AppState
import br.com.sudokuniveis.ui.Root
import br.com.sudokuniveis.ui.SudokuTheme

class MainActivity : ComponentActivity() {
    private lateinit var app: AppState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app = AppState(this)
        Reminder.ensureChannel(this)
        Reminder.apply(this)

        setContent {
            val dark = when (app.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            // Pede permissão de notificação (Android 13+) assim que há um jogador logado
            val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
                if (ok) Reminder.apply(this)
            }
            val logged = app.profile != null
            LaunchedEffect(logged) {
                if (logged && Build.VERSION.SDK_INT >= 33 && app.store.reminderEnabled && !Reminder.canNotify(this@MainActivity)) {
                    askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            BackHandler(enabled = true) {
                if (!app.goBack()) finish()
            }

            SudokuTheme(dark) {
                Root(app, requestNotifications = {
                    if (Build.VERSION.SDK_INT >= 33) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
                })
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (::app.isInitialized) {
            if (app.game != null && app.outcome == null) app.paused = true
            app.saveGame()
        }
    }
}
