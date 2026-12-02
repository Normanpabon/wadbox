package co.qroti.wadbox.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import co.qroti.wadbox.R
import co.qroti.wadbox.engine.AjustesJuego

/** Nombres de los niveles de asistencia al apuntar, en el orden del CVAR `wadbox_aimassist`. */
private val NIVELES_ASISTENCIA = listOf(
    R.string.asistencia_desactivada,
    R.string.asistencia_baja,
    R.string.asistencia_media,
    R.string.asistencia_alta,
)

/**
 * Ajustes de juego: vibración del mando y asistencia al apuntar. «Volver» guarda los cambios.
 */
@Composable
fun Ajustes(
    inicial: AjustesJuego,
    alVolver: (AjustesJuego) -> Unit,
    alEditarControles: (AjustesJuego) -> Unit = {},
) {
    var vibracion by rememberSaveable { mutableStateOf(inicial.vibracion) }
    var fuerza by rememberSaveable { mutableStateOf(inicial.fuerzaVibracion) }
    var accion by rememberSaveable { mutableStateOf(inicial.vibrarAccion) }
    var dano by rememberSaveable { mutableStateOf(inicial.vibrarDano) }
    var mundo by rememberSaveable { mutableStateOf(inicial.vibrarMundo) }
    var menus by rememberSaveable { mutableStateOf(inicial.vibrarMenus) }
    var mods by rememberSaveable { mutableStateOf(inicial.vibrarMods) }
    var asistencia by rememberSaveable { mutableStateOf(inicial.asistencia) }
    var categorias by rememberSaveable { mutableStateOf(inicial.categorias) }
    // Pantalla de vibración por categorías: el estado de arriba se conserva al alternar
    var enVibracionAvanzada by rememberSaveable { mutableStateOf(false) }

    fun actuales() = AjustesJuego(vibracion, fuerza, accion, dano, mundo, menus, mods, asistencia, categorias).normalizados()
    fun guardar() = alVolver(actuales())
    BackHandler(enabled = !enVibracionAvanzada) { guardar() }

    if (enVibracionAvanzada) {
        AjustesVibracion(
            categorias = categorias,
            alVolver = {
                categorias = it
                enVibracionAvanzada = false
            },
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Doom.Fondo)
            .safeDrawingPadding()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TituloDoom(stringResource(R.string.ajustes))
        BotonDoom(stringResource(R.string.volver), { guardar() }, Modifier.fillMaxWidth())

        BotonDoom(stringResource(R.string.ajustes_controles), { alEditarControles(actuales()) }, Modifier.fillMaxWidth())

        Text(
            stringResource(R.string.ajustes_vibracion).uppercase(),
            style = MaterialTheme.typography.titleMedium,
            color = Doom.Fuego,
        )
        Interruptor(stringResource(R.string.ajustes_vibracion_mando), vibracion, { vibracion = it })
        if (vibracion) {
            Text(stringResource(R.string.ajustes_fuerza, fuerza))
            // Botones en lugar de un deslizador: el mando no se queda atrapado en él al bajar por la lista
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BotonDoom(
                    stringResource(R.string.ajustes_menos),
                    { fuerza = (fuerza - 1).coerceAtLeast(0) },
                    Modifier.weight(1f).testTag("fuerza_menos"),
                )
                BotonDoom(
                    stringResource(R.string.ajustes_mas),
                    { fuerza = (fuerza + 1).coerceAtMost(AjustesJuego.FUERZA_MAX) },
                    Modifier.weight(1f).testTag("fuerza_mas"),
                )
            }
            Interruptor(stringResource(R.string.ajustes_vibrar_accion), accion, { accion = it })
            Interruptor(stringResource(R.string.ajustes_vibrar_dano), dano, { dano = it })
            Interruptor(stringResource(R.string.ajustes_vibrar_mundo), mundo, { mundo = it })
            Interruptor(stringResource(R.string.ajustes_vibrar_menus), menus, { menus = it })
            Interruptor(stringResource(R.string.ajustes_vibrar_mods), mods, { mods = it })
            BotonDoom(
                stringResource(R.string.ajustes_vibracion_avanzada),
                { enVibracionAvanzada = true },
                Modifier.fillMaxWidth(),
            )
        }

        Text(
            stringResource(R.string.ajustes_asistencia).uppercase(),
            style = MaterialTheme.typography.titleMedium,
            color = Doom.Fuego,
        )
        Text(stringResource(R.string.ajustes_asistencia_nota), style = MaterialTheme.typography.bodySmall)
        NIVELES_ASISTENCIA.forEachIndexed { nivel, texto ->
            BotonDoom(
                stringResource(texto),
                { asistencia = nivel },
                Modifier.fillMaxWidth(),
                // El nivel elegido se resalta; todos siguen siendo pulsables
                principal = asistencia == nivel,
            )
        }
    }
}

@Composable
private fun Interruptor(texto: String, activo: Boolean, alCambiar: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = activo, role = Role.Switch, onValueChange = alCambiar)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(texto, modifier = Modifier.weight(1f).padding(end = 8.dp))
        // El estado va escrito y con color: el interruptor de Material casi no se distingue en el tema oscuro
        Text(
            stringResource(if (activo) R.string.ajustes_si else R.string.ajustes_no),
            color = if (activo) Doom.Fuego else Doom.Hueso,
            style = MaterialTheme.typography.titleMedium,
        )
        Switch(checked = activo, onCheckedChange = null, modifier = Modifier.padding(start = 12.dp))
    }
}
