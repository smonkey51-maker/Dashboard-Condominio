package app.euganeo

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Light = lightColorScheme(
    background = Color(0xFFF5F2EC), onBackground = Color(0xFF1E211F),
    surface = Color(0xFFF5F2EC), onSurface = Color(0xFF1E211F),
    surfaceVariant = Color(0xFFE9E5DC), onSurfaceVariant = Color(0xFF4F544F),
    primary = Color(0xFF0F3D34), onPrimary = Color(0xFFF5F2EC),
    outline = Color(0xFF737872), error = Color(0xFFB3261E),
)

private val Dark = darkColorScheme(
    background = Color(0xFF121714), onBackground = Color(0xFFE8E6E0),
    surface = Color(0xFF121714), onSurface = Color(0xFFE8E6E0),
    surfaceVariant = Color(0xFF1D2420), onSurfaceVariant = Color(0xFFAEB4AE),
    primary = Color(0xFF8CC9B6), onPrimary = Color(0xFF0B1A15),
    outline = Color(0xFF879088), error = Color(0xFFFF8A7A),
)

@Composable
fun EuganeoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
