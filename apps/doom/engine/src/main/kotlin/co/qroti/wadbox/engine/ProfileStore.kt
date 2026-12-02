package co.qroti.wadbox.engine

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Perfil de lanzamiento guardado: una combinación de IWAD, mods y nombre, lista para jugar. */
@Serializable
data class LaunchProfile(
    val id: String,
    val name: String,
    val iwadPath: String,
    val mods: List<String> = emptyList(),
) {
    fun toConfig(): LaunchConfig = LaunchConfig(iwadPath, mods)
}

/**
 * Perfiles y selección actual en un archivo JSON del almacenamiento de la app.
 * Un archivo corrupto o ausente no es un error: se pierden los perfiles y se empieza de cero.
 */
class ProfileStore(private val file: File) {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    fun loadProfiles(): List<LaunchProfile> = read().profiles

    fun saveProfiles(profiles: List<LaunchProfile>) = write(read().copy(profiles = profiles))

    fun loadCurrent(): LaunchProfile? {
        val state = read()
        return state.currentId?.let { id -> state.profiles.find { it.id == id } }
    }

    fun saveCurrent(profile: LaunchProfile?) = write(read().copy(currentId = profile?.id))

    /** Rutas de los mods en el orden de carga elegido por el usuario. */
    fun loadModOrder(): List<String> = read().modOrder

    fun saveModOrder(paths: List<String>) = write(read().copy(modOrder = paths))

    /** Escribe en un temporal y renombra: un corte a media escritura no borra lo guardado. */
    private fun write(state: State) {
        file.parentFile?.mkdirs()
        val temp = File(file.path + ".tmp")
        temp.writeText(json.encodeToString(state))
        Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }

    private fun read(): State = try {
        if (file.exists()) json.decodeFromString<State>(file.readText()) else State()
    } catch (e: Exception) {
        State()
    }

    @Serializable
    private data class State(
        val profiles: List<LaunchProfile> = emptyList(),
        val currentId: String? = null,
        val modOrder: List<String> = emptyList(),
    )
}
