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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import co.qroti.wadbox.R
import co.qroti.wadbox.engine.CategoriaVibracion

/** Nombres de las categorías, en el orden del enum. */
private val NOMBRES = mapOf(
    CategoriaVibracion.PISTOLA to R.string.vibr_pistola,
    CategoriaVibracion.ESCOPETA to R.string.vibr_escopeta,
    CategoriaVibracion.AMETRALLADORA to R.string.vibr_ametralladora,
    CategoriaVibracion.COHETES to R.string.vibr_cohetes,
    CategoriaVibracion.ENERGIA to R.string.vibr_energia,
    CategoriaVibracion.CUERPO_A_CUERPO to R.string.vibr_cuerpo_a_cuerpo,
    CategoriaVibracion.OBJETOS to R.string.vibr_objetos,
    CategoriaVibracion.PUERTAS to R.string.vibr_puertas,
    CategoriaVibracion.EXPLOSIONES to R.string.vibr_explosiones,
    CategoriaVibracion.ARMAS_MODS to R.string.vibr_armas_mods,
    CategoriaVibracion.IMPACTO to R.string.vibr_impacto,
)

/** Nombres de los niveles, en el orden 0..3. */
private val NIVELES = listOf(
    R.string.vibr_nivel_0,
    R.string.vibr_nivel_1,
    R.string.vibr_nivel_2,
    R.string.vibr_nivel_3,
)

/**
 * «Vibración avanzada»: nivel de vibración por categoría. Cada fila es un botón que recorre
 * Desactivada → Leve → Media → Fuerte. «Volver» guarda los cambios.
 */
@Composable
fun AjustesVibracion(
    categorias: Map<String, Int>,
    alVolver: (Map<String, Int>) -> Unit,
) {
    var niveles by rememberSaveable { mutableStateOf(categorias) }
    fun guardar() = alVolver(niveles)
    BackHandler { guardar() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Doom.Fondo)
            .safeDrawingPadding()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TituloDoom(stringResource(R.string.ajustes_vibracion_avanzada))
        BotonDoom(stringResource(R.string.volver), { guardar() }, Modifier.fillMaxWidth())

        CategoriaVibracion.entries.forEach { categoria ->
            val nivel = (niveles[categoria.name] ?: categoria.porDefecto).coerceIn(0, 3)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(NOMBRES.getValue(categoria)),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Doom.Hueso,
                )
                BotonDoom(
                    stringResource(NIVELES[nivel]),
                    { niveles = niveles + (categoria.name to (nivel + 1) % 4) },
                    Modifier.testTag("vibr_${categoria.name}"),
                )
            }
        }
    }
}
