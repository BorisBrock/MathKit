package io.github.borisbrock.mathkit

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.borisbrock.mathkit.core.I18n
import io.github.borisbrock.mathkit.core.Language
import io.github.borisbrock.mathkit.ui.MathKitApp
import io.github.borisbrock.mathkit.ui.theme.MathKitTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyLanguage(resources.configuration)
        enableEdgeToEdge()
        setContent {
            MathKitTheme {
                MathKitApp()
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
