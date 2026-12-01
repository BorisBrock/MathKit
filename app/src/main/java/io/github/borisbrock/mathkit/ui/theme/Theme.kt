package io.github.borisbrock.mathkit.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Quiet design: neutral surfaces and a single accent colour (see the project plan).
private val Accent = Color(0xFF3557D4)
private val AccentDark = Color(0xFFB4C3FF)

private val LightColors = lightColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE3FF),
    onPrimaryContainer = Color(0xFF0B1F66),
    secondary = Color(0xFF5B5E6B),
    secondaryContainer = Color(0xFFE3E4EC),
    onSecondaryContainer = Color(0xFF1A1C24),
    background = Color(0xFFFBFBFD),
    onBackground = Color(0xFF1A1C1F),
    surface = Color(0xFFFBFBFD),
    onSurface = Color(0xFF1A1C1F),
    onSurfaceVariant = Color(0xFF5F6168),
    surfaceContainerLow = Color(0xFFF4F4F7),
    surfaceContainer = Color(0xFFEFEFF3),
    surfaceContainerHigh = Color(0xFFE8E9EE),
    surfaceContainerHighest = Color(0xFFE1E2E8),
    outlineVariant = Color(0xFFD4D5DC),
    error = Color(0xFFBA1A1A),
)

private val DarkColors = darkColorScheme(
    primary = AccentDark,
    onPrimary = Color(0xFF0B1F66),
    primaryContainer = Color(0xFF26389A),
    onPrimaryContainer = Color(0xFFDDE3FF),
    secondary = Color(0xFFC4C6D0),
    secondaryContainer = Color(0xFF34363F),
    onSecondaryContainer = Color(0xFFE3E4EC),
    background = Color(0xFF121316),
    onBackground = Color(0xFFE3E3E7),
    surface = Color(0xFF121316),
    onSurface = Color(0xFFE3E3E7),
    onSurfaceVariant = Color(0xFFA9AAB2),
    surfaceContainerLow = Color(0xFF1A1B1F),
    surfaceContainer = Color(0xFF1E1F23),
    surfaceContainerHigh = Color(0xFF28292E),
    surfaceContainerHighest = Color(0xFF333439),
    outlineVariant = Color(0xFF44464D),
    error = Color(0xFFFFB4AB),
)

/** Typography for rendered math. A dedicated math font comes with the 2D renderer. */
object MathType {
    val input = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = 34.sp, lineHeight = 42.sp)
    val preview = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = 24.sp, lineHeight = 30.sp)
    val result = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 40.sp, lineHeight = 48.sp)
    val key = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = 24.sp)
    val keySmall = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = 18.sp)
    val stepMath = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 18.sp, lineHeight = 24.sp)
}

@Composable
fun MathKitTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography(),
        content = content,
    )
}
