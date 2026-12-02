package de.borisbrock.mathkit

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.borisbrock.mathkit.core.I18n
import de.borisbrock.mathkit.core.Language
import de.borisbrock.mathkit.data.SettingsStore
import de.borisbrock.mathkit.data.ThemeMode
import de.borisbrock.mathkit.ui.MathKitApp
import de.borisbrock.mathkit.ui.theme.MathKitTheme

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(SettingsStore.get(newBase).wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyLanguage(resources.configuration)
        val store = SettingsStore.get(this)
        setContent {
            val settings by store.settings.collectAsStateWithLifecycle()
            val dark = when (settings.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // Status and navigation bar icons follow the app's theme, not only the phone's.
            DisposableEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            MathKitTheme(darkTheme = dark) {
                MathKitApp(settingsStore = store)
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyLanguage(newConfig)
    }

    /** The math core writes steps and messages in the app's language: German or English. */
    private fun applyLanguage(config: Configuration) {
        val lang = config.locales[0]?.language
        I18n.language = if (lang == "de") Language.DE else Language.EN
    }
}
