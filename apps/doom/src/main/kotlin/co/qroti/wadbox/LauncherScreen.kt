package co.qroti.wadbox

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.qroti.wadbox.data.IwadEntry
import co.qroti.wadbox.data.ModEntry
import co.qroti.wadbox.engine.DoomGame
import co.qroti.wadbox.engine.LaunchProfile
import co.qroti.wadbox.ui.BotonDoom
import co.qroti.wadbox.ui.Doom
import co.qroti.wadbox.ui.TituloDoom

@Composable
fun LauncherScreen(viewModel: LauncherViewModel, alEditarControles: () -> Unit = {}) {
    val estado by viewModel.state.collectAsStateWithLifecycle()
    val contexto = LocalContext.current
    var nombrePerfil by rememberSaveable { mutableStateOf("") }
    var mostrarAcercaDe by rememberSaveable { mutableStateOf(false) }

    val selectorIwad = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.importarIwad(it, nombreVisible(contexto, it)) }
    }
    val selectorMod = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.importarMod(it, nombreVisible(contexto, it)) }
    }

    LifecycleResumeEffect(viewModel) {
        viewModel.alVolver()
        onPauseOrDispose {}
    }

    // Cabecera y acciones quedan siempre a la vista; solo la lista se desplaza
    val cabecera: @Composable () -> Unit = {
        TituloDoom(stringResource(R.string.app_name))
        if (estado.cargando) {
            CircularProgressIndicator(modifier = Modifier.padding(top = 8.dp))
        }
        estado.mensaje?.let { mensaje ->
            Text(
                text = textoDeMensaje(mensaje),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp),
            )
            TextButton(onClick = viewModel::limpiarMensaje) {
                Text(stringResource(R.string.quitar))
            }
        }
    }
    val acciones: @Composable () -> Unit = {
        BotonDoom(
            stringResource(if (estado.abriendo) R.string.abriendo else R.string.jugar),
            viewModel::jugar,
            Modifier.fillMaxWidth(),
            principal = true,
            activo = !estado.abriendo,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotonDoom(stringResource(R.string.editar_controles), alEditarControles, Modifier.weight(1f))
            BotonDoom(stringResource(R.string.acerca_de), { mostrarAcercaDe = true }, Modifier.weight(1f))
        }
    }
    val lista: @Composable (Modifier) -> Unit = { modifier ->
        LazyColumn(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Seccion(stringResource(R.string.seccion_juegos))
                if (estado.iwads.isEmpty()) {
                    Text(stringResource(R.string.sin_iwad), style = MaterialTheme.typography.bodyMedium)
                }
            }
            items(estado.iwads, key = { it.ruta }) { iwad ->
                FilaIwad(
                    iwad = iwad,
                    seleccionado = iwad.ruta == estado.iwadSeleccionado,
                    alElegir = { viewModel.seleccionarIwad(iwad.ruta) },
                )
            }
            item {
                BotonDoom(stringResource(R.string.importar_iwad), { selectorIwad.launch(arrayOf("*/*")) })
            }

            item {
                Seccion(stringResource(R.string.seccion_mods))
                if (estado.mods.isEmpty()) {
                    Text(stringResource(R.string.sin_mods), style = MaterialTheme.typography.bodyMedium)
                }
            }
            items(estado.mods, key = { it.ruta }) { mod ->
                val index = estado.mods.indexOf(mod)
                FilaMod(
                    mod = mod,
                    alSubir = { viewModel.moverMod(index, -1) },
                    alBajar = { viewModel.moverMod(index, +1) },
                    alQuitar = { viewModel.quitarMod(mod.ruta) },
                )
            }
            item {
                BotonDoom(stringResource(R.string.importar_mod), { selectorMod.launch(arrayOf("*/*")) })
            }

            item {
                Seccion(stringResource(R.string.seccion_perfiles))
                if (estado.perfiles.isEmpty()) {
                    Text(stringResource(R.string.sin_perfiles), style = MaterialTheme.typography.bodyMedium)
                }
            }
            items(estado.perfiles, key = { it.id }) { perfil ->
                FilaPerfil(
                    perfil = perfil,
                    alLanzar = { viewModel.lanzarPerfil(perfil) },
                    alEliminar = { viewModel.eliminarPerfil(perfil.id) },
                )
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nombrePerfil,
                        onValueChange = { nombrePerfil = it },
                        label = { Text(stringResource(R.string.nombre_del_perfil)) },
                        modifier = Modifier.weight(1f),
                    )
                    BotonDoom(stringResource(R.string.guardar_perfil), { viewModel.guardarPerfil(nombrePerfil) })
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(Doom.Fondo).safeDrawingPadding().padding(16.dp)) {
        if (maxWidth > maxHeight) {
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column(
                    modifier = Modifier.weight(2f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    cabecera()
                    acciones()
                }
                lista(Modifier.weight(3f).fillMaxHeight())
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                cabecera()
                lista(Modifier.weight(1f).fillMaxWidth())
                acciones()
            }
        }
    }

    if (mostrarAcercaDe) {
        AlertDialog(
            onDismissRequest = { mostrarAcercaDe = false },
            confirmButton = {
                TextButton(onClick = { mostrarAcercaDe = false }) { Text(stringResource(R.string.cerrar)) }
            },
            title = { Text(stringResource(R.string.acerca_de)) },
            text = { Text(stringResource(R.string.acerca_de_texto)) },
        )
    }
}

@Composable
private fun Seccion(titulo: String) {
    Column(modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)) {
        Text(titulo.uppercase(), style = MaterialTheme.typography.titleMedium, color = Doom.Fuego)
        HorizontalDivider(color = Doom.Sangre, thickness = 2.dp)
    }
}

private fun nombreVisible(contexto: android.content.Context, uri: android.net.Uri): String {
    contexto.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val columna = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
        if (columna >= 0 && cursor.moveToFirst()) {
            cursor.getString(columna)?.let { return it }
        }
    }
    return uri.lastPathSegment ?: "import.wad"
}

@Composable
private fun FilaIwad(iwad: IwadEntry, seleccionado: Boolean, alElegir: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (seleccionado) Doom.Sangre.copy(alpha = 0.45f) else Doom.Panel, Doom.Forma)
            .border(if (seleccionado) 2.dp else 1.dp, if (seleccionado) Doom.Fuego else Doom.Sangre, Doom.Forma)
            .selectable(selected = seleccionado, role = Role.RadioButton, onClick = alElegir)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (seleccionado) "▶" else " ", color = Doom.Fuego, modifier = Modifier.width(24.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(iwad.nombre, style = MaterialTheme.typography.titleMedium)
            Text(
                text = if (iwad.incluido) {
                    stringResource(R.string.bundle_freedoom)
                } else {
                    iwad.juego.displayName
                },
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun FilaMod(mod: ModEntry, alSubir: () -> Unit, alBajar: () -> Unit, alQuitar: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(mod.nombre, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        TextButton(onClick = alSubir) { Text(stringResource(R.string.subir)) }
        TextButton(onClick = alBajar) { Text(stringResource(R.string.bajar)) }
        TextButton(onClick = alQuitar) { Text(stringResource(R.string.quitar)) }
    }
}

@Composable
private fun FilaPerfil(perfil: LaunchProfile, alLanzar: () -> Unit, alEliminar: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(perfil.name, style = MaterialTheme.typography.bodyLarge)
                Text(perfil.iwadPath.substringAfterLast('/'), style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = alLanzar) { Text(stringResource(R.string.jugar)) }
            TextButton(onClick = alEliminar) { Text(stringResource(R.string.eliminar_perfil)) }
        }
    }
}

@Composable
private fun textoDeMensaje(mensaje: UiMessage): String = when (mensaje) {
    UiMessage.NO_ES_WAD -> stringResource(R.string.error_no_es_wad)
    UiMessage.ERROR_IMPORTACION -> stringResource(R.string.error_importacion)
    UiMessage.FALTA_IWAD -> stringResource(R.string.sin_iwad)
    UiMessage.FALTA_NOMBRE -> stringResource(R.string.error_nombre_perfil)
    UiMessage.MOTOR_PENDIENTE -> stringResource(R.string.motor_pendiente)
    UiMessage.ARCHIVO_FALTANTE -> stringResource(R.string.error_archivo_faltante)
    UiMessage.ERROR_FREEDOOM -> stringResource(R.string.error_freedoom)
}
