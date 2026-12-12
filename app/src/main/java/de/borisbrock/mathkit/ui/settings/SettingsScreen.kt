package de.borisbrock.mathkit.ui.settings

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.borisbrock.mathkit.BuildConfig
import de.borisbrock.mathkit.R
import de.borisbrock.mathkit.core.AngleUnit
import de.borisbrock.mathkit.data.AppLanguage
import de.borisbrock.mathkit.data.SettingsStore
import de.borisbrock.mathkit.data.ThemeMode

private const val SOURCE_URL = "https://github.com/BorisBrock/MathKit"

/** Digit choices for decimal results. */
private val DigitChoices = listOf(6, 8, 10, 12)

/**
 * Settings, in four short groups. Every choice is a segmented button, so the
 * whole screen is visible at once and needs no dialogs.
 */
@Composable
fun SettingsScreen(
    store: SettingsStore,
    angleUnit: AngleUnit,
    onAngleUnit: (AngleUnit) -> Unit,
    onShowIntro: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val settings by store.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val language = store.language(context)
    val uriHandler = LocalUriHandler.current

    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.titleLarge)
        }
        // On tablets the settings keep a readable width in the middle of the screen.
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Group(R.string.settings_appearance) {
                Choice(
                    R.string.settings_theme,
                    options = ThemeMode.entries,
                    selected = settings.theme,
                    label = {
                        when (it) {
                            ThemeMode.SYSTEM -> R.string.settings_system
                            ThemeMode.LIGHT -> R.string.settings_theme_light
                            ThemeMode.DARK -> R.string.settings_theme_dark
                        }.let { id -> stringResource(id) }
                    },
                    onSelect = store::setTheme,
                )
                Choice(
                    R.string.settings_language,
                    options = AppLanguage.entries,
                    selected = language,
                    label = {
                        when (it) {
                            AppLanguage.SYSTEM -> stringResource(R.string.settings_system)
                            // Language names are written in their own language.
                            AppLanguage.EN -> "English"
                            AppLanguage.DE -> "Deutsch"
                        }
                    },
                    onSelect = { (context as? Activity)?.let { a -> store.setLanguage(a, it) } },
                )
            }
            Group(R.string.settings_calculator) {
                Choice(
                    R.string.settings_angle,
                    options = AngleUnit.entries,
                    selected = angleUnit,
                    label = { stringResource(if (it == AngleUnit.DEGREES) R.string.settings_degrees else R.string.settings_radians) },
                    onSelect = onAngleUnit,
                )
                Choice(
                    R.string.settings_result_form,
                    options = listOf(false, true),
                    selected = settings.decimalResults,
                    label = { stringResource(if (it) R.string.settings_result_decimal else R.string.settings_result_exact) },
                    onSelect = store::setDecimalResults,
                    hint = stringResource(R.string.settings_result_form_hint),
                )
                Choice(
                    R.string.settings_digits,
                    options = DigitChoices,
                    selected = settings.digits.takeIf { it in DigitChoices } ?: DigitChoices.last(),
                    label = { it.toString() },
                    onSelect = store::setDigits,
                    hint = stringResource(R.string.settings_digits_hint),
                )
            }
            Group(R.string.settings_help) {
                LinkRow(Icons.Outlined.School, stringResource(R.string.settings_show_intro), onClick = onShowIntro)
            }
            Group(R.string.settings_about) {
                Text(
                    stringResource(R.string.settings_about_text, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LinkRow(Icons.AutoMirrored.Outlined.OpenInNew, stringResource(R.string.settings_source), onClick = { uriHandler.openUri(SOURCE_URL) })
            }
            Spacer(Modifier.height(16.dp))
        }
        }
    }
}

@Composable
private fun Group(@StringRes title: Int, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        content()
    }
}

@Composable
private fun <T> Choice(
    @StringRes title: Int,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    hint: String? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, option ->
                SegmentedButton(
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                ) {
                    Text(label(option), maxLines = 1)
                }
            }
        }
        if (hint != null) {
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LinkRow(icon: ImageVector, text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}
