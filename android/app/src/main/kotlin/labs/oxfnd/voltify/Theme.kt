package labs.oxfnd.voltify.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF00E676), // Hijau Neon
    secondary = Color(0xFF2979FF),
    background = Color.Black, // AMOLED Black
    surface = Color(0xFF121212),
    onBackground = Color.White,
    onSurface = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF00C853),
    secondary = Color(0xFF2962FF),
    background = Color(0xFFF5F5F5),
    surface = Color.White,
    onBackground = Color.Black,
    onSurface = Color.Black
)

@Composable
fun VoltifyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isAmoled: Boolean = true, // Bisa diatur via setting nanti
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        darkTheme -> if (isAmoled) DarkColorScheme else DarkColorScheme.copy(background = Color(0xFF121212))
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(),
        content = content
    )
}