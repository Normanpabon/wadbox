package co.qroti.wadbox.engine

/**
 * Configuración de un lanzamiento: IWAD, mods en orden de carga y argumentos extra.
 * En GZDoom los `-file` posteriores sobrescriben los lumps de los anteriores: el orden de
 * [mods] es el orden de carga, y el último mod de la lista gana si hay conflictos.
 */
data class LaunchConfig(
    val iwadPath: String,
    val mods: List<String> = emptyList(),
    val extraArgs: List<String> = emptyList(),
) {
    init {
        require(iwadPath.isNotBlank()) { "El IWAD es obligatorio" }
    }

    /** Argumentos para el motor. Cada ruta es un argumento aparte: no se construye una línea de shell. */
    fun toArgs(): List<String> = buildList {
        add("-iwad")
        add(iwadPath)
        mods.forEach { add("-file"); add(it) }
        addAll(extraArgs)
    }
}
