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
    private var disposicion = TouchLayout()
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

    @Test
    fun `en un menu un toque o arrastre fuera de los botones no hace nada`() {
        menu = true
        enviar(MotionEvent.ACTION_DOWN, 1000f, 500f)
        enviar(MotionEvent.ACTION_UP, 1000f, 500f)
        enviar(MotionEvent.ACTION_DOWN, 1000f, 500f)
        enviar(MotionEvent.ACTION_MOVE, 1100f, 500f)
        enviar(MotionEvent.ACTION_UP, 1100f, 500f)

        assertThat(eventos).isEmpty()
    }

    @Test
    fun `en un menu FIRE USE y CONFIRM envian Enter`() {
        menu = true
        for (accion in listOf(TouchAction.FIRE, TouchAction.USE, TouchAction.CONFIRM)) {
            eventos.clear()
            val (x, y) = centro(accion)
            enviar(MotionEvent.ACTION_DOWN, x, y)
            enviar(MotionEvent.ACTION_UP, x, y)

            assertThat(eventos).containsExactly(
                "tecla ${KeyEvent.KEYCODE_ENTER} true", "tecla ${KeyEvent.KEYCODE_ENTER} false",
            ).inOrder()
        }
    }

    @Test
    fun `en un menu MENU envia Escape`() {
        menu = true
        val (x, y) = centro(TouchAction.MENU)
        enviar(MotionEvent.ACTION_DOWN, x, y)
        enviar(MotionEvent.ACTION_UP, x, y)

        assertThat(eventos).containsExactly(
            "tecla ${KeyEvent.KEYCODE_ESCAPE} true", "tecla ${KeyEvent.KEYCODE_ESCAPE} false",
        ).inOrder()
    }

    @Test
    fun `en un menu el resto de botones no hace nada`() {
        menu = true
        for (accion in listOf(TouchAction.JUMP, TouchAction.CROUCH, TouchAction.MAP, TouchAction.NEXT_WEAPON)) {
            eventos.clear()
            val (x, y) = centro(accion)
            enviar(MotionEvent.ACTION_DOWN, x, y)
            enviar(MotionEvent.ACTION_UP, x, y)

            assertThat(eventos).isEmpty()
        }
    }

    @Test
    fun `los botones ocultos CONFIRM y MENU responden en un menu`() {
        disposicion = disposicion
            .toggle(TouchAction.CONFIRM)
            .toggle(TouchAction.MENU)
        val vistaOculta = ControlesView(ApplicationProvider.getApplicationContext(), disposicion, salida).apply {
            measure(
                View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
            )
            layout(0, 0, 2000, 1000)
        }
        menu = true

        for ((accion, tecla) in listOf(TouchAction.CONFIRM to KeyEvent.KEYCODE_ENTER, TouchAction.MENU to KeyEvent.KEYCODE_ESCAPE)) {
            eventos.clear()
            val control = disposicion.control(accion)
            val x = control.x * 2000
            val y = control.y * 1000
            val bajar = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, x, y, 0)
            vistaOculta.dispatchTouchEvent(bajar)
            bajar.recycle()
            val subir = MotionEvent.obtain(0, 0, MotionEvent.ACTION_UP, x, y, 0)
            vistaOculta.dispatchTouchEvent(subir)
            subir.recycle()

            assertThat(eventos).containsExactly("tecla $tecla true", "tecla $tecla false").inOrder()
        }
    }

    @Test
    fun `al pasar a menu con un dedo en FIRE suelta el disparo`() {
        val (x, y) = centro(TouchAction.FIRE)
        enviar(MotionEvent.ACTION_DOWN, x, y)
        menu = true
        enviar(MotionEvent.ACTION_MOVE, x + 10, y)

        assertThat(eventos).containsExactly("disparo true", "disparo false").inOrder()
    }

    @Test
    fun `un boton pulsado en juego se suelta con su tecla aunque se abra un menu`() {
        val (x, y) = centro(TouchAction.USE)
        enviar(MotionEvent.ACTION_DOWN, x, y)
        menu = true
        enviar(MotionEvent.ACTION_UP, x, y)

        assertThat(eventos).containsExactly(
            "tecla ${KeyEvent.KEYCODE_E} true", "tecla ${KeyEvent.KEYCODE_E} false",
        ).inOrder()
    }

    @Test
    fun `un boton pulsado en un menu se suelta con Enter aunque el menu se cierre`() {
        menu = true
        val (x, y) = centro(TouchAction.USE)
        enviar(MotionEvent.ACTION_DOWN, x, y)
        menu = false
        enviar(MotionEvent.ACTION_UP, x, y)

        assertThat(eventos).containsExactly(
            "tecla ${KeyEvent.KEYCODE_ENTER} true", "tecla ${KeyEvent.KEYCODE_ENTER} false",
        ).inOrder()
    }

    @Test
    fun `pulsar un boton personalizado envia su tecla del teclado numerico`() {
        val personalizada = disposicion.toggle(TouchAction.CUSTOM_1).toggle(TouchAction.CUSTOM_2)
        val vistaCustom = ControlesView(ApplicationProvider.getApplicationContext(), personalizada, salida).apply {
            measure(
                View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
            )
            layout(0, 0, 2000, 1000)
        }
        for ((accion, tecla) in listOf(
            TouchAction.CUSTOM_1 to KeyEvent.KEYCODE_NUMPAD_1,
            TouchAction.CUSTOM_2 to KeyEvent.KEYCODE_NUMPAD_2,
        )) {
            eventos.clear()
            val control = personalizada.control(accion)
            val bajar = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, control.x * 2000, control.y * 1000, 0)
            vistaCustom.dispatchTouchEvent(bajar)
            bajar.recycle()
            val subir = MotionEvent.obtain(0, 0, MotionEvent.ACTION_UP, control.x * 2000, control.y * 1000, 0)
            vistaCustom.dispatchTouchEvent(subir)
            subir.recycle()

            assertThat(eventos).containsExactly("tecla $tecla true", "tecla $tecla false").inOrder()
        }
    }

    @Test
    fun `la etiqueta propia manda y sin ella es C1 a C4`() {
        val base = TouchLayout().control(TouchAction.CUSTOM_1)
        assertThat(base.copy(label = "Patada").etiqueta()).isEqualTo("Patada")
        assertThat(base.copy(label = "  ").etiqueta()).isEqualTo("C1")
        assertThat(base.etiqueta()).isEqualTo("C1")
        assertThat(TouchLayout().control(TouchAction.CUSTOM_4).etiqueta()).isEqualTo("C4")
    }

    @Test
    fun `en un menu los botones personalizados no hacen nada`() {
        menu = true
        val personalizada = disposicion.toggle(TouchAction.CUSTOM_1)
        val vistaCustom = ControlesView(ApplicationProvider.getApplicationContext(), personalizada, salida).apply {
            measure(
                View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
            )
            layout(0, 0, 2000, 1000)
        }
        val control = personalizada.control(TouchAction.CUSTOM_1)
        val bajar = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, control.x * 2000, control.y * 1000, 0)
        vistaCustom.dispatchTouchEvent(bajar)
        bajar.recycle()
        val subir = MotionEvent.obtain(0, 0, MotionEvent.ACTION_UP, control.x * 2000, control.y * 1000, 0)
        vistaCustom.dispatchTouchEvent(subir)
        subir.recycle()

        assertThat(eventos).isEmpty()
    }
}
