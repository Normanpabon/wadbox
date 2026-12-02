package co.qroti.wadbox.controles

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import co.qroti.wadbox.engine.Direction
import co.qroti.wadbox.engine.TouchAction
import co.qroti.wadbox.engine.TouchControl
import co.qroti.wadbox.engine.TouchLayout
import co.qroti.wadbox.engine.TouchStick
import kotlin.math.abs
import kotlin.math.hypot

/** Lo que los controles táctiles piden al motor. La variante con motor lo traduce a SDL. */
interface SalidaControles {
    fun tecla(codigo: Int, pulsada: Boolean)
    fun disparo(pulsado: Boolean)
    fun mirar(dx: Float, dy: Float)

    /** Un toque corto fuera de los botones: sirve para elegir en los menús del juego. */
    fun toque(x: Float, y: Float)

    /** Cambia de arma: +1 la siguiente, -1 la anterior. */
    fun arma(paso: Int)

    /** Hay un menú del juego abierto: se recorre con las flechas, no con las teclas de moverse. */
    fun enMenu(): Boolean
}

/** Etiqueta corta que se dibuja dentro de cada botón. */
fun TouchAction.etiqueta(): String = when (this) {
    TouchAction.MOVE -> "✥"
    TouchAction.FIRE -> "FIRE"
    TouchAction.USE -> "USE"
    TouchAction.JUMP -> "▲"
    TouchAction.CROUCH -> "▼"
    TouchAction.RELOAD -> "R"
    TouchAction.PREV_WEAPON -> "‹"
    TouchAction.NEXT_WEAPON -> "›"
    TouchAction.MAP -> "MAP"
    TouchAction.MENU -> "☰"
    TouchAction.CONFIRM -> "OK"
    TouchAction.CUSTOM_1 -> "C1"
    TouchAction.CUSTOM_2 -> "C2"
    TouchAction.CUSTOM_3 -> "C3"
    TouchAction.CUSTOM_4 -> "C4"
}

/** Etiqueta dibujada: la propia del botón personalizado si existe, si no la del tipo de acción. */
fun TouchControl.etiqueta(): String = label?.take(TouchLayout.MAX_ETIQUETA)?.ifBlank { null } ?: action.etiqueta()

/** Teclas de la configuración de fábrica del motor (WASD). */
private val TECLAS_DIRECCION = mapOf(
    Direction.FORWARD to KeyEvent.KEYCODE_W,
    Direction.BACK to KeyEvent.KEYCODE_S,
    Direction.LEFT to KeyEvent.KEYCODE_A,
    Direction.RIGHT to KeyEvent.KEYCODE_D,
)

private val FLECHAS = mapOf(
    Direction.FORWARD to KeyEvent.KEYCODE_DPAD_UP,
    Direction.BACK to KeyEvent.KEYCODE_DPAD_DOWN,
    Direction.LEFT to KeyEvent.KEYCODE_DPAD_LEFT,
    Direction.RIGHT to KeyEvent.KEYCODE_DPAD_RIGHT,
)

/** En un menú hay que inclinar el joystick más que jugando, para no saltar opciones sin querer. */
private const val ZONA_MUERTA_MENU = 0.4f
private const val ESPERA_REPETIR_MS = 400L
private const val REPETIR_MS = 180L

/** La vista no se entera de que el menú cambió: se refresca periódicamente mientras está adjunta. */
private const val REFRESCO_MENU_MS = 250L

private val TECLAS = mapOf(
    TouchAction.USE to KeyEvent.KEYCODE_E,
    TouchAction.JUMP to KeyEvent.KEYCODE_SPACE,
    TouchAction.CROUCH to KeyEvent.KEYCODE_CTRL_LEFT,
    TouchAction.RELOAD to KeyEvent.KEYCODE_R,
    TouchAction.MAP to KeyEvent.KEYCODE_TAB,
    TouchAction.MENU to KeyEvent.KEYCODE_ESCAPE,
    TouchAction.CONFIRM to KeyEvent.KEYCODE_ENTER,
    // Reservadas para los botones personalizados: el motor las liga con `+bind` al arrancar
    TouchAction.CUSTOM_1 to KeyEvent.KEYCODE_NUMPAD_1,
    TouchAction.CUSTOM_2 to KeyEvent.KEYCODE_NUMPAD_2,
    TouchAction.CUSTOM_3 to KeyEvent.KEYCODE_NUMPAD_3,
    TouchAction.CUSTOM_4 to KeyEvent.KEYCODE_NUMPAD_4,
)

/**
 * Capa de controles sobre el juego: joystick, botones y, en el resto de la pantalla,
 * arrastrar para mirar. Admite varios dedos a la vez.
 */
class ControlesView(
    context: Context,
    private val disposicion: TouchLayout,
    private val salida: SalidaControles,
) : View(context) {

    private class Dedo(
        val control: TouchControl?,
        val inicioX: Float,
        val inicioY: Float,
        val inicio: Long,
        /** Modo al pulsar: soltar con el mismo que se pulsó evita teclas atascadas si el menú cambia a mitad. */
        val enMenu: Boolean,
    ) {
        var x = inicioX
        var y = inicioY
        var arrastro = false
    }

    private val dedos = mutableMapOf<Int, Dedo>()
    private var direcciones = emptySet<Direction>()
    private var pasoMenu: Direction? = null
    private var enMenu = false
    private var disparando = false
    private val reloj = Handler(Looper.getMainLooper())
    private val repetir = object : Runnable {
        override fun run() {
            val paso = pasoMenu ?: return
            if (!salida.enMenu()) return
            pulsarFlecha(paso)
            reloj.postDelayed(this, REPETIR_MS)
        }
    }
    private val refresco = object : Runnable {
        override fun run() {
            refrescarMenu()
            reloj.postDelayed(this, REFRESCO_MENU_MS)
        }
    }
    private val margenToque = ViewConfiguration.get(context).scaledTouchSlop
    private val relleno = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borde = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val texto = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    private fun centroX(c: TouchControl) = c.x * width
    private fun centroY(c: TouchControl) = c.y * height
    private fun radio(c: TouchControl) = c.size * height / 2

    /** En un menú, CONFIRM y MENU existen aunque el usuario los haya ocultado: si no, quedaría atrapado. */
    private fun efectivo(control: TouchControl) =
        control.visible || (enMenu && (control.action == TouchAction.CONFIRM || control.action == TouchAction.MENU))

    private fun controlEn(x: Float, y: Float): TouchControl? = disposicion.controls
        .filter { efectivo(it) && hypot(x - centroX(it), y - centroY(it)) <= radio(it) }
        .minByOrNull { hypot(x - centroX(it), y - centroY(it)) }

    /** Detecta el cambio de modo y suelta lo pulsado al entrar en un menú. */
    private fun refrescarMenu() {
        val menu = salida.enMenu()
        if (menu == enMenu) return
        enMenu = menu
        if (menu) {
            moverEnMenu(null)
            cambiarDirecciones(emptySet())
            if (disparando) {
                disparando = false
                salida.disparo(false)
            }
        }
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        reloj.postDelayed(refresco, REFRESCO_MENU_MS)
    }

    override fun onDetachedFromWindow() {
        reloj.removeCallbacks(refresco)
        super.onDetachedFromWindow()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        // El ratón va directo al juego
        if (event.isFromSource(InputDevice.SOURCE_MOUSE)) return false
        refrescarMenu()
        val indice = event.actionIndex
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = event.getX(indice)
                val y = event.getY(indice)
                val dedo = Dedo(controlEn(x, y), x, y, event.eventTime, enMenu)
                dedos[event.getPointerId(indice)] = dedo
                dedo.control?.let { pulsar(it, dedo, true) }
            }
            MotionEvent.ACTION_MOVE -> for (i in 0 until event.pointerCount) {
                val dedo = dedos[event.getPointerId(i)] ?: continue
                arrastrar(dedo, event.getX(i), event.getY(i))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val dedo = dedos.remove(event.getPointerId(indice)) ?: return true
                val control = dedo.control
                if (control != null) {
                    pulsar(control, dedo, false)
                } else if (!enMenu && !dedo.arrastro &&
                    event.eventTime - dedo.inicio < ViewConfiguration.getLongPressTimeout()
                ) {
                    salida.toque(dedo.x, dedo.y)
                }
            }
            MotionEvent.ACTION_CANCEL -> soltarTodo()
        }
        invalidate()
        return true
    }

    private fun arrastrar(dedo: Dedo, x: Float, y: Float) {
        val dx = x - dedo.x
        val dy = y - dedo.y
        dedo.x = x
        dedo.y = y
        if (hypot(x - dedo.inicioX, y - dedo.inicioY) > margenToque) dedo.arrastro = true
        val control = dedo.control
        when {
            control?.action == TouchAction.MOVE -> moverJoystick(control, x, y)
            // Arrastrar desde el botón de disparo también apunta; en un menú la pantalla libre no hace nada
            !enMenu && (control == null && dedo.arrastro || control?.action == TouchAction.FIRE) ->
                salida.mirar(dx * disposicion.sensitivity, dy * disposicion.sensitivity)
        }
    }

    private fun pulsar(control: TouchControl, dedo: Dedo, pulsado: Boolean) {
        if (dedo.enMenu) {
            when (control.action) {
                TouchAction.MOVE ->
                    if (pulsado) {
                        moverJoystick(control, dedo.x, dedo.y)
                    } else {
                        moverEnMenu(null)
                        cambiarDirecciones(emptySet())
                    }
                // En los menús del motor Enter elige y Escape va hacia atrás
                TouchAction.FIRE, TouchAction.USE, TouchAction.CONFIRM -> salida.tecla(KeyEvent.KEYCODE_ENTER, pulsado)
                TouchAction.MENU -> salida.tecla(KeyEvent.KEYCODE_ESCAPE, pulsado)
                else -> {}
            }
            return
        }
        when (control.action) {
            TouchAction.MOVE ->
                if (pulsado) {
                    moverJoystick(control, dedo.x, dedo.y)
                } else {
                    moverEnMenu(null)
                    cambiarDirecciones(emptySet())
                }
            TouchAction.FIRE -> {
                disparando = pulsado
                salida.disparo(pulsado)
            }
            TouchAction.PREV_WEAPON -> if (pulsado) salida.arma(-1)
            TouchAction.NEXT_WEAPON -> if (pulsado) salida.arma(1)
            else -> TECLAS[control.action]?.let { salida.tecla(it, pulsado) }
        }
    }

    private fun moverJoystick(control: TouchControl, x: Float, y: Float) {
        val dx = (x - centroX(control)) / radio(control)
        val dy = (y - centroY(control)) / radio(control)
        if (salida.enMenu()) {
            cambiarDirecciones(emptySet())
            // Solo cuatro direcciones: la del eje en el que más se inclina
            val direcciones = TouchStick.directions(dx, dy, ZONA_MUERTA_MENU)
            val horizontal = abs(dx) > abs(dy)
            moverEnMenu(direcciones.firstOrNull { (it == Direction.LEFT || it == Direction.RIGHT) == horizontal })
        } else {
            moverEnMenu(null)
            cambiarDirecciones(TouchStick.directions(dx, dy))
        }
    }

    /** Un paso al inclinar; si se mantiene, repite tras una pausa. */
    private fun moverEnMenu(paso: Direction?) {
        if (paso == pasoMenu) return
        reloj.removeCallbacks(repetir)
        pasoMenu = paso
        if (paso != null) {
            pulsarFlecha(paso)
            reloj.postDelayed(repetir, ESPERA_REPETIR_MS)
        }
    }

    private fun pulsarFlecha(paso: Direction) {
        salida.tecla(FLECHAS.getValue(paso), true)
        salida.tecla(FLECHAS.getValue(paso), false)
    }

    private fun cambiarDirecciones(nuevas: Set<Direction>) {
        (direcciones - nuevas).forEach { salida.tecla(TECLAS_DIRECCION.getValue(it), false) }
        (nuevas - direcciones).forEach { salida.tecla(TECLAS_DIRECCION.getValue(it), true) }
        direcciones = nuevas
    }

    /** Suelta lo que esté pulsado: evita teclas atascadas al ocultar la capa o salir. */
    fun soltarTodo() {
        dedos.values.toList().also { dedos.clear() }.forEach { dedo ->
            dedo.control?.let { pulsar(it, dedo, false) }
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val pulsados = dedos.values.mapNotNull { it.control?.action }.toSet()
        disposicion.controls.filter { efectivo(it) }.forEach { control ->
            dibujarControl(canvas, control, control.action in pulsados)
        }
    }

    private fun dibujarControl(canvas: Canvas, control: TouchControl, pulsado: Boolean) {
        val alfa = (control.opacity * 255).toInt()
        val x = centroX(control)
        val y = centroY(control)
        val r = radio(control)
        relleno.color = if (pulsado) 0xFF8B0000.toInt() else 0xFF101010.toInt()
        relleno.alpha = alfa * 2 / 3
        canvas.drawCircle(x, y, r, relleno)
        borde.color = 0xFFE04030.toInt()
        borde.alpha = alfa
        borde.strokeWidth = r * 0.07f
        canvas.drawCircle(x, y, r, borde)
        texto.color = 0xFFFFFFFF.toInt()
        texto.alpha = alfa
        val etiqueta = control.etiqueta()
        texto.textSize = r * if (etiqueta.length > 1) 0.55f else 0.9f
        canvas.drawText(etiqueta, x, y - (texto.ascent() + texto.descent()) / 2, texto)
    }
}
