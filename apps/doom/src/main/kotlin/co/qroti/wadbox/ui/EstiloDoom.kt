package co.qroti.wadbox.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import co.qroti.core.ui.theme.QroColores
import co.qroti.core.ui.theme.QroTheme

// Paleta propia: negro, sangre y fuego. Sin arte ni tipografías del juego original.
object Doom {
    val Negro = Color(0xFF0A0605)
    val Panel = Color(0xFF1A100D)
    val Sangre = Color(0xFF8E0F0A)
    val Rojo = Color(0xFFE8402A)
    val Fuego = Color(0xFFFFB020)
    val Hueso = Color(0xFFEDE3D5)
    val Fondo = Brush.verticalGradient(listOf(Negro, Color(0xFF160705), Color(0xFF3A0B05)))
    val Titulo = Brush.verticalGradient(listOf(Color(0xFFFFE08A), Fuego, Rojo, Sangre))
    val Forma = CutCornerShape(10.dp)
}

private val Esquema = darkColorScheme(
    primary = Doom.Rojo,
    onPrimary = Color.White,
    secondary = Doom.Fuego,
    background = Doom.Negro,
    onBackground = Doom.Hueso,
    surface = Doom.Negro,
    onSurface = Doom.Hueso,
    surfaceVariant = Doom.Panel,
    onSurfaceVariant = Doom.Hueso,
    outline = Doom.Sangre,
    error = Doom.Fuego,
)

@Composable
fun TemaDoom(content: @Composable () -> Unit) {
    val base = Typography()
    val titulo = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
    val tipografia = base.copy(
        headlineMedium = base.headlineMedium.merge(titulo).merge(TextStyle(fontSize = 44.sp)),
        titleMedium = base.titleMedium.merge(titulo),
        labelLarge = base.labelLarge.merge(titulo),
    )
    QroTheme(darkTheme = true, colores = QroColores(Esquema, Esquema), tipografia = tipografia, content = content)
}

/** Título con degradado de fuego y sombra. */
@Composable
fun TituloDoom(texto: String, modifier: Modifier = Modifier) {
    Text(
        text = texto.uppercase(),
        modifier = modifier,
        maxLines = 1,
        style = MaterialTheme.typography.headlineMedium.copy(
            brush = Doom.Titulo,
            shadow = Shadow(Color.Black, Offset(6f, 6f), 2f),
        ),
    )
}

/** Opción de menú: bloque con esquinas cortadas; [principal] es el botón de jugar. */
@Composable
fun BotonDoom(
    texto: String,
    alPulsar: () -> Unit,
    modifier: Modifier = Modifier,
    principal: Boolean = false,
    activo: Boolean = true,
) {
    val fondo = if (principal) {
        Brush.verticalGradient(listOf(Doom.Rojo, Doom.Sangre))
    } else {
        Brush.verticalGradient(listOf(Doom.Panel, Doom.Panel))
    }
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .background(fondo, Doom.Forma)
            .border(if (principal) 2.dp else 1.dp, if (principal) Doom.Fuego else Doom.Sangre, Doom.Forma)
            .clickable(enabled = activo, role = Role.Button, onClick = alPulsar)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = texto.uppercase(),
            color = if (principal) Color.White else Doom.Hueso,
            style = MaterialTheme.typography.labelLarge,
            fontSize = if (principal) 18.sp else 13.sp,
            // Una línea: un texto largo se recorta en lugar de desbordarse del botón
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
