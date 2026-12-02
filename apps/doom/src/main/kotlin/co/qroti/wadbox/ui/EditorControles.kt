package co.qroti.wadbox.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import co.qroti.wadbox.R
import co.qroti.wadbox.controles.etiqueta
import co.qroti.wadbox.engine.TouchAction
import co.qroti.wadbox.engine.TouchControl
import co.qroti.wadbox.engine.TouchLayout
import kotlin.math.roundToInt

private const val PASO_TAMANO = 0.02f

/**
 * Editor a pantalla completa: arrastrar para mover; tocar para elegir y cambiar tamaño o visibilidad.
 * Las posiciones son fracciones de la pantalla, las mismas que usa la capa del juego.
 */
@Composable
fun EditorControles(inicial: TouchLayout, alGuardar: (TouchLayout) -> Unit, alCancelar: () -> Unit) {
    var disposicion by remember { mutableStateOf(inicial) }
    var elegido by remember { mutableStateOf(TouchAction.FIRE) }
    BackHandler(onBack = alCancelar)

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(Doom.Fondo)) {
        val ancho = constraints.maxWidth.toFloat()
        val alto = constraints.maxHeight.toFloat()

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .width(maxWidth * 0.42f)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val control = disposicion.control(elegido)
            Text(
                stringResource(R.string.editor_elegido, elegido.etiqueta()),
                style = MaterialTheme.typography.titleMedium,
                color = Doom.Fuego,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BotonDoom("−", { disposicion = disposicion.resize(elegido, -PASO_TAMANO) })
                BotonDoom("+", { disposicion = disposicion.resize(elegido, PASO_TAMANO) })
                BotonDoom(
                    stringResource(if (control.visible) R.string.ocultar else R.string.mostrar),
                    { disposicion = disposicion.toggle(elegido) },
                )
            }
            Text(
                stringResource(R.string.opacidad, (control.opacity * 100).roundToInt()),
                style = MaterialTheme.typography.bodySmall,
            )
            Slider(
                value = control.opacity,
                onValueChange = { disposicion = disposicion.fade(elegido, it) },
                valueRange = TouchLayout.MIN_OPACITY..1f,
                modifier = Modifier.testTag("opacidad"),
            )
            BotonDoom(
                stringResource(R.string.opacidad_a_todos),
                { disposicion = disposicion.fadeAll(disposicion.control(elegido).opacity) },
            )
            Text(stringResource(R.string.sensibilidad), style = MaterialTheme.typography.bodySmall)
            Slider(
                value = disposicion.sensitivity,
                onValueChange = { disposicion = disposicion.copy(sensitivity = it) },
                valueRange = TouchLayout.MIN_SENSITIVITY..TouchLayout.MAX_SENSITIVITY,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BotonDoom(stringResource(R.string.restablecer), { disposicion = TouchLayout() })
                BotonDoom(stringResource(R.string.cancelar), alCancelar)
            }
            BotonDoom(stringResource(R.string.guardar), { alGuardar(disposicion) }, principal = true)
        }

        disposicion.controls.forEach { control ->
            ControlEditable(
                control = control,
                elegido = control.action == elegido,
                ancho = ancho,
                alto = alto,
                alElegir = { elegido = control.action },
                alArrastrar = { dx, dy ->
                    val actual = disposicion.control(control.action)
                    disposicion = disposicion.move(control.action, actual.x + dx / ancho, actual.y + dy / alto)
                },
            )
        }
    }
}

@Composable
private fun ControlEditable(
    control: TouchControl,
    elegido: Boolean,
    ancho: Float,
    alto: Float,
    alElegir: () -> Unit,
    alArrastrar: (Float, Float) -> Unit,
) {
    val diametro = control.size * alto
    val elegir by rememberUpdatedState(alElegir)
    val arrastrar by rememberUpdatedState(alArrastrar)
    // Con un mínimo para no perder de vista en el editor un botón casi transparente
    val alfa = if (control.visible) control.opacity.coerceAtLeast(0.15f) else 0.15f
    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    (control.x * ancho - diametro / 2).roundToInt(),
                    (control.y * alto - diametro / 2).roundToInt(),
                )
            }
            .size(with(LocalDensity.current) { diametro.toDp() })
            .testTag("control-${control.action}")
            .background(Doom.Sangre.copy(alpha = alfa / 2), CircleShape)
            .border(if (elegido) 3.dp else 1.dp, if (elegido) Doom.Fuego else Doom.Rojo.copy(alpha = alfa), CircleShape)
            .clickable { elegir() }
            .pointerInput(control.action) {
                detectDragGestures(onDragStart = { elegir() }) { cambio, delta ->
                    cambio.consume()
                    arrastrar(delta.x, delta.y)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(control.action.etiqueta(), color = Doom.Hueso.copy(alpha = alfa.coerceAtLeast(0.35f)))
    }
}
