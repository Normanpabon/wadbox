package co.qroti.wadbox.engine

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Ajustes de juego: vibración del mando (CVARs `haptics_*` del motor) y asistencia al apuntar
 * (`wadbox_aimassist`, 0 desactivada, 1 baja, 2 media, 3 alta).
 */
@Serializable
data class AjustesJuego(
    val vibracion: Boolean = true,
    val fuerzaVibracion: Int = 7,
    val vibrarAccion: Boolean = true,
    val vibrarDano: Boolean = true,
    val vibrarMundo: Boolean = true,
    val vibrarMenus: Boolean = true,
    /** Mods con sonidos propios (Brutal Doom): sin esto el motor no sabe qué patrón darles y no vibran. */
    val vibrarMods: Boolean = true,
    val asistencia: Int = 0,
    /** Nivel (0–3) por categoría de vibración; clave = nombre de [CategoriaVibracion]. */
    val categorias: Map<String, Int> = emptyMap(),
) {
    /** Recorta los valores fuera de rango (archivo viejo o editado a mano). */
    fun normalizados(): AjustesJuego = copy(
        fuerzaVibracion = fuerzaVibracion.coerceIn(0, FUERZA_MAX),
        asistencia = asistencia.coerceIn(0, ASISTENCIA_MAX),
        // Claves desconocidas fuera; niveles a 0..3
        categorias = categorias
            .filterKeys { nombre -> CategoriaVibracion.entries.any { it.name == nombre } }
            .mapValues { (_, nivel) -> nivel.coerceIn(0, NIVEL_MAX) },
    )

    /** Nivel de una categoría: lo guardado o el de fábrica si falta. */
    fun nivel(categoria: CategoriaVibracion): Int =
        (categorias[categoria.name] ?: categoria.porDefecto).coerceIn(0, NIVEL_MAX)

    /** Copia con el nivel de una categoría cambiado. */
    fun conNivel(categoria: CategoriaVibracion, nivel: Int): AjustesJuego =
        copy(categorias = categorias + (categoria.name to nivel.coerceIn(0, NIVEL_MAX)))

    /**
     * Un argumento `+set cvar valor` por cada ajuste. Cada `+set` va **entero en un solo
     * argumento**: el motor corta la línea de comandos en cada argumento que empieza por
     * `+` o `-`. Sin vibración, fuerza y subopciones quedan a 0.
     */
    fun aArgumentos(): List<String> {
        val n = normalizados()
        val activa = if (n.vibracion) 1 else 0
        return listOf(
            "+set haptics_strength ${if (n.vibracion) n.fuerzaVibracion else 0}",
            "+set haptics_do_action ${if (n.vibrarAccion) activa else 0}",
            "+set haptics_do_damage ${if (n.vibrarDano) activa else 0}",
            "+set haptics_do_world ${if (n.vibrarMundo) activa else 0}",
            "+set haptics_do_menus ${if (n.vibrarMenus) activa else 0}",
            // 3 = el motor usa el patrón medio para el sonido de acción que no conoce; 2 = solo los conocidos
            "+set haptics_compat ${if (n.vibrarMods) 3 else 2}",
            // Vibrar al disparar aunque el mod no marque el sonido como acción del jugador (parche 0008)
            "+set wadbox_haptics_fire ${if (n.vibracion && n.vibrarAccion) n.nivel(CategoriaVibracion.ARMAS_MODS) else 0}",
            // Vibración leve al golpear a un enemigo (parche 0008)
            "+set wadbox_haptics_impact ${if (n.vibracion) n.nivel(CategoriaVibracion.IMPACTO) else 0}",
            "+set wadbox_aimassist ${n.asistencia}",
        )
    }

    companion object {
        const val FUERZA_MAX = 10
        const val ASISTENCIA_MAX = 3
        const val NIVEL_MAX = 3
    }
}

/** Ajustes de juego guardados en JSON. Un archivo corrupto o ausente devuelve los de fábrica. */
class AjustesJuegoStore(private val file: File) {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    fun load(): AjustesJuego = try {
        if (file.exists()) json.decodeFromString<AjustesJuego>(file.readText()).normalizados() else AjustesJuego()
    } catch (e: Exception) {
        AjustesJuego()
    }

    fun save(ajustes: AjustesJuego) {
        file.parentFile?.mkdirs()
        val temp = File(file.path + ".tmp")
        temp.writeText(json.encodeToString(ajustes))
        Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }

    companion object {
        const val FILE_NAME = "ajustes.json"
    }
}
