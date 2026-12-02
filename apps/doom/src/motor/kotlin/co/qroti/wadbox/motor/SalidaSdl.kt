package co.qroti.wadbox.motor

import android.view.MotionEvent
import co.qroti.wadbox.controles.SalidaControles
import org.libsdl.app.SDLActivity

/** Entrega los controles táctiles a SDL como si fueran teclado y ratón. */
object SalidaSdl : SalidaControles {

    private var botones = 0

    /** Implementada en el motor (parche 0006). */
    private external fun menuAbierto(): Boolean

    override fun enMenu() = menuAbierto()

    override fun tecla(codigo: Int, pulsada: Boolean) {
        if (pulsada) SDLActivity.onNativeKeyDown(codigo) else SDLActivity.onNativeKeyUp(codigo)
    }

    override fun disparo(pulsado: Boolean) {
        botones = if (pulsado) MotionEvent.BUTTON_PRIMARY else 0
        val accion = if (pulsado) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_UP
        SDLActivity.onNativeMouse(botones, accion, 0f, 0f, true)
    }

    override fun mirar(dx: Float, dy: Float) {
        SDLActivity.onNativeMouse(botones, MotionEvent.ACTION_MOVE, dx, dy, true)
    }

    override fun toque(x: Float, y: Float) {
        // Posición absoluta para los menús; durante la partida equivale a un disparo
        SDLActivity.onNativeMouse(MotionEvent.BUTTON_PRIMARY, MotionEvent.ACTION_DOWN, x, y, false)
        SDLActivity.onNativeMouse(0, MotionEvent.ACTION_UP, x, y, false)
    }

    override fun arma(paso: Int) {
        // La rueda del ratón cambia de arma en la configuración de fábrica
        SDLActivity.onNativeMouse(botones, MotionEvent.ACTION_SCROLL, 0f, -paso.toFloat(), false)
    }
}
