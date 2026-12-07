package ph.dfaslots.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = NavyLight,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = NavyLightContainer,
    onPrimaryContainer = NavyLightOnContainer,
    secondary = TealLight,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = TealLightContainer,
    onSecondaryContainer = TealLightOnContainer,
    tertiary = GoldLight,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = GoldLightContainer,
    onTertiaryContainer = GoldLightOnContainer,
    background = BgLight,
    onBackground = Color(0xFF191C20),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF191C20),
    surfaceVariant = Color(0xFFE7EBF3),
    onSurfaceVariant = Color(0xFF44474E),
    outline = Color(0xFF74777F),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val DarkColors = darkColorScheme(
    primary = NavyDark,
    onPrimary = Color(0xFF002B75),
    primaryContainer = NavyDarkContainer,
    onPrimaryContainer = NavyDarkOnContainer,
    secondary = TealDark,
    onSecondary = Color(0xFF003731),
    secondaryContainer = TealDarkContainer,
    onSecondaryContainer = TealDarkOnContainer,
    tertiary = GoldDark,
    onTertiary = Color(0xFF492800),
    tertiaryContainer = GoldDarkContainer,
    onTertiaryContainer = GoldDarkOnContainer,
    background = BgDark,
    onBackground = Color(0xFFE1E2E8),
    surface = Color(0xFF16191E),
    onSurface = Color(0xFFE1E2E8),
    surfaceVariant = Color(0xFF33373D),
    onSurfaceVariant = Color(0xFFC5C6CE),
    outline = Color(0xFF8E9099),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

val LocalAvailabilityColors = staticCompositionLocalOf { LightAvailability }

@Composable
fun DfaSlotsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) DarkColors else LightColors
    val availability = if (darkTheme) DarkAvailability else LightAvailability
    CompositionLocalProvider(LocalAvailabilityColors provides availability) {
        MaterialTheme(
            colorScheme = scheme,
            typography = Typography,
            content = content
        )
    }
}
