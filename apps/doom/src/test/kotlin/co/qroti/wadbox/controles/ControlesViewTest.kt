package co.qroti.wadbox.controles

import android.content.Context
import android.os.Looper
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import androidx.test.core.app.ApplicationProvider
import co.qroti.wadbox.engine.TouchAction
import co.qroti.wadbox.engine.TouchLayout
import com.google.common.truth.Truth.assertThat
import java.time.Duration
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class ControlesViewTest {

    private val eventos = mutableListOf<String>()
    private var menu = false
    private val salida = object : SalidaControles {
        override fun enMenu() = menu
        override fun tecla(codigo: Int, pulsada: Boolean) { eventos += "tecla $codigo $pulsada" }
        override fun disparo(pulsado: Boolean) { eventos += "disparo $pulsado" }
        override fun mirar(dx: Float, dy: Float) { eventos += "mirar ${dx.toInt()} ${dy.toInt()}" }
        override fun toque(x: Float, y: Float) { eventos += "toque ${x.toInt()} ${y.toInt()}" }
        override fun arma(paso: Int) { eventos += "arma $paso" }
    }
    private val disposicion = TouchLayout()
    private val vista = ControlesView(ApplicationProvider.getApplicationContext<Context>(), disposicion, salida).apply {
        measure(
            View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
        )
        layout(0, 0, 2000, 1000)
    }

    private fun centro(accion: TouchAction) = disposicion.control(accion).let { it.x * 2000 to it.y * 1000 }

    private fun enviar(accion: Int, x: Float, y: Float) {
        val evento = MotionEvent.obtain(0, 0, accion, x, y, 0)
        vista.dispatchTouchEvent(evento)
        evento.recycle()
    }

    @Test
    fun `el joystick pulsa y suelta la tecla de avance`() {
        val (x, y) = centro(TouchAction.MOVE)
        enviar(MotionEvent.ACTION_DOWN, x, y)
        enviar(MotionEvent.ACTION_MOVE, x, y - 150)
        enviar(MotionEvent.ACTION_UP, x, y - 150)

        assertThat(eventos).containsExactly(
            "tecla ${KeyEvent.KEYCODE_W} true", "tecla ${KeyEvent.KEYCODE_W} false",
        ).inOrder()
    }

    @Test
    fun `disparar y arrastrar apunta`() {
        val (x, y) = centro(TouchAction.FIRE)
        enviar(MotionEvent.ACTION_DOWN, x, y)
        enviar(MotionEvent.ACTION_MOVE, x + 40, y)
        enviar(MotionEvent.ACTION_UP, x + 40, y)

        assertThat(eventos).containsExactly("disparo true", "mirar 40 0", "disparo false").inOrder()
    }

    @Test
    fun `un toque libre elige y un arrastre libre solo mira`() {
        enviar(MotionEvent.ACTION_DOWN, 1000f, 500f)
        enviar(MotionEvent.ACTION_UP, 1000f, 500f)
        enviar(MotionEvent.ACTION_DOWN, 1000f, 500f)
        enviar(MotionEvent.ACTION_MOVE, 1100f, 500f)
        enviar(MotionEvent.ACTION_UP, 1100f, 500f)

        assertThat(eventos).containsExactly("toque 1000 500", "mirar 100 0").inOrder()
    }

    @Test
    fun `cancelar no deja teclas atascadas`() {
        val (x, y) = centro(TouchAction.USE)
        enviar(MotionEvent.ACTION_DOWN, x, y)
        vista.soltarTodo()

        assertThat(eventos).containsExactly(
            "tecla ${KeyEvent.KEYCODE_E} true", "tecla ${KeyEvent.KEYCODE_E} false",
        ).inOrder()
    }

    @Test
    fun `en un menu el joystick da un paso con las flechas y repite si se mantiene`() {
        menu = true
        val (x, y) = centro(TouchAction.MOVE)
        val paso = listOf("tecla ${KeyEvent.KEYCODE_DPAD_DOWN} true", "tecla ${KeyEvent.KEYCODE_DPAD_DOWN} false")

        enviar(MotionEvent.ACTION_DOWN, x, y)
        // En diagonal manda el eje dominante, y seguir inclinado no repite al instante
        enviar(MotionEvent.ACTION_MOVE, x + 90, y + 150)
        enviar(MotionEvent.ACTION_MOVE, x + 80, y + 160)
        assertThat(eventos).containsExactlyElementsIn(paso).inOrder()

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(450))
        assertThat(eventos).containsExactlyElementsIn(paso + paso).inOrder()

        enviar(MotionEvent.ACTION_UP, x, y + 160)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        assertThat(eventos).hasSize(4)
    }

    @Test
    fun `al abrirse un menu con el joystick inclinado suelta el avance`() {
        val (x, y) = centro(TouchAction.MOVE)
        enviar(MotionEvent.ACTION_DOWN, x, y)
        enviar(MotionEvent.ACTION_MOVE, x, y - 150)
        menu = true
        enviar(MotionEvent.ACTION_MOVE, x, y - 160)
        enviar(MotionEvent.ACTION_UP, x, y - 160)

        assertThat(eventos).containsExactly(
            "tecla ${KeyEvent.KEYCODE_W} true", "tecla ${KeyEvent.KEYCODE_W} false",
            "tecla ${KeyEvent.KEYCODE_DPAD_UP} true", "tecla ${KeyEvent.KEYCODE_DPAD_UP} false",
        ).inOrder()
    }
}
