package co.qroti.core.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Tema común de las apps QRO. Color dinámico en Android 12+, paleta propia antes.
private val LightColors = lightColorScheme(
    primary = Color(0xFF0B5FAE),
    secondary = Color(0xFF00897B),
    tertiary = Color(0xFFF2A900),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9CC9FF),
    secondary = Color(0xFF6FD8C9),
    tertiary = Color(0xFFFFD27A),
)

/** Paleta propia de una app: si se pasa a [QroTheme], gana sobre el color dinámico. */
class QroColores(val claro: ColorScheme, val oscuro: ColorScheme)

@Composable
fun QroTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    colores: QroColores? = null,
    tipografia: Typography = Typography(),
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        colores != null -> if (darkTheme) colores.oscuro else colores.claro
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colorScheme, typography = tipografia, content = content)
}
