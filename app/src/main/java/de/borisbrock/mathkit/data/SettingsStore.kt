package de.borisbrock.mathkit.data

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import de.borisbrock.mathkit.core.NumberFormat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** The app's language: follow the phone, or always English or German. */
enum class AppLanguage(val tag: String) { SYSTEM(""), EN("en"), DE("de") }

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    /** Significant digits shown in decimal results. */
    val digits: Int = NumberFormat.SIGNIFICANT_DIGITS,
    /** Show calculator results as decimals first (0.5 instead of 1/2). */
    val decimalResults: Boolean = false,
    /** False until the short introduction has been shown once. */
    val introSeen: Boolean = false,
)

/**
 * App settings, kept in SharedPreferences. The angle unit lives with the
 * calculator's own saved state; the language is the app's per-app locale.
 */
class SettingsStore private constructor(context: Context) {

    private val prefs = context.let { it.applicationContext ?: it }.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    init {
        NumberFormat.significantDigits = _settings.value.digits
    }

    private fun load() = AppSettings(
        theme = prefs.getString(KEY_THEME, null)?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
        digits = prefs.getInt(KEY_DIGITS, NumberFormat.SIGNIFICANT_DIGITS),
        decimalResults = prefs.getBoolean(KEY_DECIMAL_RESULTS, false),
        introSeen = prefs.getBoolean(KEY_INTRO, false),
    )

    fun setTheme(theme: ThemeMode) {
        prefs.edit().putString(KEY_THEME, theme.name).apply()
        _settings.update { it.copy(theme = theme) }
    }

    fun setDigits(digits: Int) {
        prefs.edit().putInt(KEY_DIGITS, digits).apply()
        NumberFormat.significantDigits = digits
        _settings.update { it.copy(digits = digits) }
    }

    fun setDecimalResults(decimal: Boolean) {
        prefs.edit().putBoolean(KEY_DECIMAL_RESULTS, decimal).apply()
        _settings.update { it.copy(decimalResults = decimal) }
    }

    fun setIntroSeen(seen: Boolean) {
        prefs.edit().putBoolean(KEY_INTRO, seen).apply()
        _settings.update { it.copy(introSeen = seen) }
    }

    /** The chosen language. On Android 13 and later it is the system's per-app language setting. */
    fun language(context: Context): AppLanguage {
        val tag = if (Build.VERSION.SDK_INT >= 33) {
            context.getSystemService(LocaleManager::class.java).applicationLocales.get(0)?.language.orEmpty()
        } else {
            prefs.getString(KEY_LANGUAGE, "").orEmpty()
        }
        return AppLanguage.entries.firstOrNull { it.tag == tag && tag.isNotEmpty() } ?: AppLanguage.SYSTEM
    }

    /** Switches the language. The activity restarts to show it. */
    fun setLanguage(activity: Activity, language: AppLanguage) {
        if (Build.VERSION.SDK_INT >= 33) {
            activity.getSystemService(LocaleManager::class.java).applicationLocales =
                if (language == AppLanguage.SYSTEM) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(language.tag)
        } else {
            prefs.edit().putString(KEY_LANGUAGE, language.tag).commit()
            activity.recreate()
        }
    }

    /** Before Android 13, wraps [base] in the chosen language. Later versions do this themselves. */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= 33) return base
        val tag = prefs.getString(KEY_LANGUAGE, "").orEmpty()
        if (tag.isEmpty()) return base
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale.forLanguageTag(tag))
        return base.createConfigurationContext(config)
    }

    companion object {
        private const val KEY_THEME = "theme"
        private const val KEY_DIGITS = "digits"
        private const val KEY_DECIMAL_RESULTS = "decimal_results"
        private const val KEY_INTRO = "intro_seen"
        private const val KEY_LANGUAGE = "language"

        @Volatile
        private var instance: SettingsStore? = null

        fun get(context: Context): SettingsStore =
            instance ?: synchronized(this) { instance ?: SettingsStore(context).also { instance = it } }
    }
}
