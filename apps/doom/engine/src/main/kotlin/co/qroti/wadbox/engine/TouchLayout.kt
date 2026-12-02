package co.qroti.wadbox.engine

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.math.abs
import kotlin.math.hypot
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Acciones que se pueden poner en pantalla. [MOVE] es el joystick; el resto son botones. */
enum class TouchAction {
    MOVE, FIRE, USE, JUMP, CROUCH, RELOAD, PREV_WEAPON, NEXT_WEAPON, MAP, MENU, CONFIRM,
    CUSTOM_1, CUSTOM_2, CUSTOM_3, CUSTOM_4,
}

/**
 * Un control en pantalla. [x] e [y] son el centro, como fracción del ancho y del alto;
 * [size] es el diámetro como fracción del alto: la disposición vale para cualquier pantalla.
 * Los botones personalizados ([TouchAction.CUSTOM_1]…) añaden [label] y [command]:
 * el botón pulsa una tecla reservada del motor y al arrancar se liga con `+bind`.
 */
@Serializable
data class TouchControl(
    val action: TouchAction,
    val x: Float,
    val y: Float,
    val size: Float,
    val visible: Boolean = true,
    val opacity: Float = TouchLayout.DEFAULT_OPACITY,
    val label: String? = null,
    val command: String? = null,
)

@Serializable
data class TouchLayout(
    val controls: List<TouchControl> = DEFAULT_CONTROLS,
    val sensitivity: Float = 1f,
) {
    fun control(action: TouchAction): TouchControl = controls.first { it.action == action }

    fun move(action: TouchAction, x: Float, y: Float) =
        edit(action) { it.copy(x = x.coerceIn(0f, 1f), y = y.coerceIn(0f, 1f)) }

    fun resize(action: TouchAction, delta: Float) =
        edit(action) { it.copy(size = (it.size + delta).coerceIn(MIN_SIZE, MAX_SIZE)) }

    fun toggle(action: TouchAction) = edit(action) { it.copy(visible = !it.visible) }

    fun fade(action: TouchAction, opacity: Float) =
        edit(action) { it.copy(opacity = opacity.coerceIn(MIN_OPACITY, 1f)) }

    fun fadeAll(opacity: Float) =
        copy(controls = controls.map { it.copy(opacity = opacity.coerceIn(MIN_OPACITY, 1f)) })

    /** Etiqueta del botón personalizado: se recorta a [MAX_ETIQUETA] caracteres. */
    fun etiqueta(action: TouchAction, etiqueta: String) =
        edit(action) { it.copy(label = etiqueta.trim().take(MAX_ETIQUETA).ifBlank { null }) }

    /** Comando del botón personalizado; uno inválido (o vacío) lo quita. */
    fun comando(action: TouchAction, comando: String) =
        edit(action) { it.copy(command = comando.trim().takeIf { comandoValido(it) }) }

    /**
     * Un argumento `+bind tecla comando` por cada botón personalizado visible con comando válido.
     * Cada bind va **entero en un solo argumento**: el motor corta la línea de comandos en cada
     * argumento que empieza por `+` o `-`, y muchos comandos (`+user1`) empiezan así.
     */
    fun bindArgs(): List<String> = buildList {
        controls.forEach { control ->
            val tecla = TECLAS_MOTOR[control.action] ?: return@forEach
            val comando = control.command?.trim()
            if (control.visible && !comando.isNullOrEmpty() && comandoValido(comando)) {
                add("+bind $tecla $comando")
            }
        }
    }

    /** Completa las acciones que falten y recorta valores fuera de rango (archivo viejo o editado). */
    fun normalized(): TouchLayout = TouchLayout(
        controls = DEFAULT_CONTROLS.map { base ->
            val saved = controls.firstOrNull { it.action == base.action } ?: base
            saved.copy(
                x = saved.x.coerceIn(0f, 1f),
                y = saved.y.coerceIn(0f, 1f),
                size = saved.size.coerceIn(MIN_SIZE, MAX_SIZE),
                opacity = saved.opacity.coerceIn(MIN_OPACITY, 1f),
                label = saved.label?.trim()?.take(MAX_ETIQUETA)?.ifBlank { null },
                command = saved.command?.trim()?.takeIf { comandoValido(it) },
            )
        },
        sensitivity = sensitivity.coerceIn(MIN_SENSITIVITY, MAX_SENSITIVITY),
    )

    private fun edit(action: TouchAction, change: (TouchControl) -> TouchControl) =
        copy(controls = controls.map { if (it.action == action) change(it) else it })

    companion object {
        const val MIN_SIZE = 0.08f
        const val MAX_SIZE = 0.5f
        const val MIN_OPACITY = 0.05f
        const val DEFAULT_OPACITY = 0.55f
        const val MIN_SENSITIVITY = 0.25f
        const val MAX_SENSITIVITY = 4f
        const val MAX_ETIQUETA = 6
        const val MAX_COMANDO = 40

        /** Teclas del motor reservadas para los botones personalizados. */
        val TECLAS_MOTOR = mapOf(
            TouchAction.CUSTOM_1 to "kp1",
            TouchAction.CUSTOM_2 to "kp2",
            TouchAction.CUSTOM_3 to "kp3",
            TouchAction.CUSTOM_4 to "kp4",
        )

        /**
         * Un comando de consola válido: ni vacío ni demasiado largo, y sin `;`, comillas,
         * saltos de línea ni caracteres de control (no se puede colar un segundo comando).
         */
        fun comandoValido(comando: String): Boolean {
            val limpio = comando.trim()
            return limpio.isNotEmpty() && limpio.length <= MAX_COMANDO &&
                limpio.none { it == ';' || it == '"' || it == '\n' || it == '\r' || it.isISOControl() }
        }

        val DEFAULT_CONTROLS = listOf(
            TouchControl(TouchAction.MOVE, 0.14f, 0.70f, 0.40f),
            TouchControl(TouchAction.FIRE, 0.88f, 0.66f, 0.24f),
            TouchControl(TouchAction.USE, 0.76f, 0.80f, 0.15f),
            TouchControl(TouchAction.JUMP, 0.94f, 0.40f, 0.14f),
            TouchControl(TouchAction.CROUCH, 0.66f, 0.90f, 0.13f),
            TouchControl(TouchAction.RELOAD, 0.80f, 0.45f, 0.12f, visible = false),
            TouchControl(TouchAction.PREV_WEAPON, 0.26f, 0.09f, 0.12f),
            TouchControl(TouchAction.NEXT_WEAPON, 0.74f, 0.09f, 0.12f),
            TouchControl(TouchAction.MAP, 0.92f, 0.10f, 0.12f),
            TouchControl(TouchAction.MENU, 0.06f, 0.10f, 0.12f),
            TouchControl(TouchAction.CONFIRM, 0.16f, 0.10f, 0.12f),
            TouchControl(TouchAction.CUSTOM_1, 0.06f, 0.34f, 0.12f, visible = false),
            TouchControl(TouchAction.CUSTOM_2, 0.06f, 0.50f, 0.12f, visible = false),
            TouchControl(TouchAction.CUSTOM_3, 0.20f, 0.34f, 0.12f, visible = false),
            TouchControl(TouchAction.CUSTOM_4, 0.20f, 0.50f, 0.12f, visible = false),
        )
    }
}

enum class Direction { FORWARD, BACK, LEFT, RIGHT }

object TouchStick {
    /** Direcciones activas para un desplazamiento relativo al radio del joystick (y crece hacia abajo). */
    fun directions(dx: Float, dy: Float, deadZone: Float = 0.25f): Set<Direction> {
        val distance = hypot(dx, dy)
        if (distance < deadZone) return emptySet()
        // Un eje cuenta si aporta al menos ~22° de la dirección: permite ocho direcciones
        val threshold = distance * 0.38f
        return buildSet {
            if (abs(dx) > threshold) add(if (dx > 0) Direction.RIGHT else Direction.LEFT)
            if (abs(dy) > threshold) add(if (dy > 0) Direction.BACK else Direction.FORWARD)
        }
    }
}

/** Disposición táctil guardada en JSON. Un archivo corrupto o ausente devuelve la de fábrica. */
class TouchLayoutStore(private val file: File) {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    fun load(): TouchLayout = try {
        if (file.exists()) json.decodeFromString<TouchLayout>(file.readText()).normalized() else TouchLayout()
    } catch (e: Exception) {
        TouchLayout()
    }

    fun save(layout: TouchLayout) {
        file.parentFile?.mkdirs()
        val temp = File(file.path + ".tmp")
        temp.writeText(json.encodeToString(layout))
        Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }

    companion object {
        const val FILE_NAME = "controles.json"
    }
}
