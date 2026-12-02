package co.qroti.wadbox

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.qroti.wadbox.data.FreedoomInstaller
import co.qroti.wadbox.data.IwadEntry
import co.qroti.wadbox.data.ModEntry
import co.qroti.wadbox.data.WadImporter
import co.qroti.wadbox.engine.DoomGame
import co.qroti.wadbox.engine.EngineRunner
import co.qroti.wadbox.engine.LaunchConfig
import co.qroti.wadbox.engine.LaunchProfile
import co.qroti.wadbox.engine.LaunchResult
import co.qroti.wadbox.engine.ProfileStore
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class UiMessage { NO_ES_WAD, ERROR_IMPORTACION, FALTA_IWAD, FALTA_NOMBRE, MOTOR_PENDIENTE, ARCHIVO_FALTANTE, ERROR_FREEDOOM }

data class LauncherState(
    val cargando: Boolean = false,
    val iwads: List<IwadEntry> = emptyList(),
    val iwadSeleccionado: String? = null,
    val mods: List<ModEntry> = emptyList(),
    val perfiles: List<LaunchProfile> = emptyList(),
    val mensaje: UiMessage? = null,
    /** El motor tarda más de un segundo en aparecer: mientras, no se admite otro lanzamiento. */
    val abriendo: Boolean = false,
)

class LauncherViewModel(
    private val importer: WadImporter,
    private val freedoom: FreedoomInstaller,
    private val carpetaIwads: File,
    private val carpetaMods: File,
    private val store: ProfileStore,
    private val runner: EngineRunner,
) : ViewModel() {

    private val _state = MutableStateFlow(LauncherState())
    val state: StateFlow<LauncherState> = _state

    init {
        carpetaMods.listFiles { f -> f.extension == "tmp" }?.forEach { it.delete() }
        carpetaIwads.listFiles { f -> f.extension == "tmp" }?.forEach { it.delete() }
        refrescar()
    }

    fun refrescar() {
        _state.update { it.copy(cargando = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val instalacion = runCatching { freedoom.ensureInstalled() }
            val incluidos = instalacion.getOrDefault(emptyList())
            val iwads = importer.escanearIwads(carpetaIwads).map { entrada ->
                entrada.copy(incluido = incluidos.any { it.absolutePath == entrada.ruta })
            }
            val orden = store.loadModOrder()
            val mods = carpetaMods.listFiles { f -> f.isFile && f.extension != "tmp" }
                ?.sortedWith(
                    compareBy<File> { orden.indexOf(it.absolutePath).takeIf { i -> i >= 0 } ?: Int.MAX_VALUE }
                        .thenBy { it.name },
                )
                ?.map { ModEntry(it.name, it.absolutePath) }
                ?: emptyList()
            val perfiles = store.loadProfiles()
            withContext(Dispatchers.Main) {
                _state.update { actual ->
                    actual.copy(
                        cargando = false,
                        iwads = iwads,
                        mods = mods,
                        perfiles = perfiles,
                        mensaje = if (instalacion.isFailure) UiMessage.ERROR_FREEDOOM else actual.mensaje,
                        iwadSeleccionado = actual.iwadSeleccionado
                            ?: perfiles.firstOrNull { it.iwadPath in iwads.map { iwad -> iwad.ruta } }?.iwadPath
                            ?: iwads.firstOrNull { it.juego != DoomGame.UNKNOWN }?.ruta,
                    )
                }
            }
        }
    }

    fun seleccionarIwad(ruta: String) = _state.update { it.copy(iwadSeleccionado = ruta, mensaje = null) }

    fun importarIwad(uri: Uri, nombre: String) = importar(uri, nombre, comoIwad = true)

    fun importarMod(uri: Uri, nombre: String) = importar(uri, nombre, comoIwad = false)

    private fun importar(uri: Uri, nombre: String, comoIwad: Boolean) {
        _state.update { it.copy(cargando = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val destino = if (comoIwad) carpetaIwads else carpetaMods
            val resultado = importer.import(uri, destino, nombre, comoIwad)
            withContext(Dispatchers.Main) {
                when (resultado) {
                    is WadImporter.Result.Success -> {
                        _state.update { it.copy(cargando = false, mensaje = null) }
                        refrescar()
                    }
                    is WadImporter.Result.Failure -> _state.update {
                        it.copy(
                            cargando = false,
                            mensaje = if (resultado.reason == WadImporter.Reason.NO_ES_WAD) {
                                UiMessage.NO_ES_WAD
                            } else {
                                UiMessage.ERROR_IMPORTACION
                            },
                        )
                    }
                }
            }
        }
    }

    fun moverMod(index: Int, delta: Int) {
        val mods = _state.value.mods
        val destino = index + delta
        if (index !in mods.indices || destino !in mods.indices) return
        val ordenados = mods.toMutableList().apply { add(destino, removeAt(index)) }
        _state.update { it.copy(mods = ordenados) }
        store.saveModOrder(ordenados.map { it.ruta })
    }

    fun quitarMod(ruta: String) {
        File(ruta).delete()
        _state.update { actual -> actual.copy(mods = actual.mods.filterNot { it.ruta == ruta }) }
    }

    fun guardarPerfil(nombre: String) {
        val iwad = _state.value.iwadSeleccionado
        if (nombre.isBlank()) {
            _state.update { it.copy(mensaje = UiMessage.FALTA_NOMBRE) }
            return
        }
        if (iwad == null) {
            _state.update { it.copy(mensaje = UiMessage.FALTA_IWAD) }
            return
        }
        val perfil = LaunchProfile(
            id = UUID.randomUUID().toString(),
            name = nombre.trim(),
            iwadPath = iwad,
            mods = _state.value.mods.map { it.ruta },
        )
        store.saveProfiles(_state.value.perfiles + perfil)
        _state.update { it.copy(perfiles = store.loadProfiles(), mensaje = null) }
    }

    fun eliminarPerfil(id: String) {
        store.saveProfiles(_state.value.perfiles.filterNot { it.id == id })
        _state.update { it.copy(perfiles = store.loadProfiles()) }
    }

    fun lanzarPerfil(perfil: LaunchProfile) = lanzar(perfil.toConfig())

    fun jugar() {
        val actual = _state.value
        if (actual.iwadSeleccionado == null) {
            _state.update { it.copy(mensaje = UiMessage.FALTA_IWAD) }
            return
        }
        lanzar(LaunchConfig(actual.iwadSeleccionado, actual.mods.map { it.ruta }))
    }

    /** La pantalla de inicio vuelve a estar delante. */
    fun alVolver() = _state.update { it.copy(abriendo = false) }

    private fun lanzar(config: LaunchConfig) {
        if (_state.value.abriendo) return
        if ((config.mods + config.iwadPath).any { !File(it).isFile }) {
            _state.update { it.copy(mensaje = UiMessage.ARCHIVO_FALTANTE) }
            return
        }
        when (runner.launch(config)) {
            is LaunchResult.Started -> _state.update { it.copy(mensaje = null, abriendo = true) }
            is LaunchResult.Pending -> _state.update { it.copy(mensaje = UiMessage.MOTOR_PENDIENTE) }
        }
    }

    fun limpiarMensaje() = _state.update { it.copy(mensaje = null) }
}
