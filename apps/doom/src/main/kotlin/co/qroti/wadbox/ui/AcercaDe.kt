package co.qroti.wadbox.ui

import android.content.res.AssetManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import co.qroti.wadbox.R

const val URL_PRIVACIDAD = "https://qroti.org/privacidad/wadbox"

/** Avisos empaquetados, nombre visible → ruta en assets. Los del motor solo existen si se compiló. */
fun licencias(assets: AssetManager): List<Pair<String, String>> =
    listOf("Freedoom" to "freedoom-LICENSE.txt") +
        assets.list("licencias").orEmpty().sorted().map { it.removeSuffix(".txt") to "licencias/$it" }

/** Aviso legal, oferta del código fuente (GPLv3) y texto de cada licencia. */
@Composable
fun AcercaDe(alCerrar: () -> Unit) {
    val contexto = LocalContext.current
    val navegador = LocalUriHandler.current
    var abierta by rememberSaveable { mutableStateOf<String?>(null) }
    val version = remember { contexto.packageManager.getPackageInfo(contexto.packageName, 0).versionName.orEmpty() }
    val avisos = remember { licencias(contexto.assets) }

    BackHandler { if (abierta != null) abierta = null else alCerrar() }

    Column(modifier = Modifier.fillMaxSize().background(Doom.Fondo).safeDrawingPadding().padding(16.dp)) {
        BotonDoom(stringResource(R.string.volver), { if (abierta != null) abierta = null else alCerrar() })
        val ruta = abierta
        if (ruta != null) {
            // Por líneas: la GPL entera en un solo Text sería muy lenta
            val lineas = remember(ruta) { contexto.assets.open(ruta).bufferedReader().use { it.readLines() } }
            LazyColumn(modifier = Modifier.padding(top = 12.dp)) {
                items(lineas) { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        } else {
            LazyColumn(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { Text(stringResource(R.string.version_app, version), style = MaterialTheme.typography.titleMedium) }
                item { Text(stringResource(R.string.acerca_de_texto)) }
                item { Text(stringResource(R.string.acerca_de_licencia)) }
                item { Text(stringResource(R.string.acerca_de_fuente)) }
                item {
                    BotonDoom(stringResource(R.string.politica_privacidad), { navegador.openUri(URL_PRIVACIDAD) })
                }
                item {
                    Text(
                        stringResource(R.string.licencias).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = Doom.Fuego,
                    )
                }
                items(avisos) { (nombre, archivo) ->
                    TextButton(onClick = { abierta = archivo }, modifier = Modifier.fillMaxWidth()) { Text(nombre) }
                }
            }
        }
    }
}
