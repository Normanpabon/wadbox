package co.qroti.wadbox.engine

import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test

class TouchLayoutTest {

    private fun tempFile() = File.createTempFile("controles", ".json").apply { delete(); deleteOnExit() }

    @Test
    fun `la disposicion de fabrica tiene un control por accion`() {
        assertThat(TouchLayout().controls.map { it.action }).containsExactlyElementsIn(TouchAction.entries)
    }

    @Test
    fun `mover redimensionar y ocultar sobreviven al guardado`() {
        val file = tempFile()
        val layout = TouchLayout()
            .move(TouchAction.FIRE, 0.5f, 2f)
            .resize(TouchAction.FIRE, 5f)
            .toggle(TouchAction.JUMP)

        TouchLayoutStore(file).save(layout)
        val loaded = TouchLayoutStore(file).load()

        assertThat(loaded.control(TouchAction.FIRE).y).isEqualTo(1f)
        assertThat(loaded.control(TouchAction.FIRE).size).isEqualTo(TouchLayout.MAX_SIZE)
        assertThat(loaded.control(TouchAction.JUMP).visible).isFalse()
    }

    @Test
    fun `cada boton tiene su opacidad y se puede aplicar a todos`() {
        val one = TouchLayout().fade(TouchAction.FIRE, 0.2f)
        assertThat(one.control(TouchAction.FIRE).opacity).isEqualTo(0.2f)
        assertThat(one.control(TouchAction.USE).opacity).isEqualTo(TouchLayout.DEFAULT_OPACITY)

        val all = one.fadeAll(0.9f)
        assertThat(all.controls.map { it.opacity }.toSet()).containsExactly(0.9f)
    }

    @Test
    fun `un archivo corrupto vuelve a la de fabrica y uno incompleto se completa`() {
        val file = tempFile().apply { writeText("{ roto") }
        assertThat(TouchLayoutStore(file).load()).isEqualTo(TouchLayout())

        file.writeText("""{"controls":[{"action":"FIRE","x":0.2,"y":0.3,"size":9,"opacity":0}]}""")
        val loaded = TouchLayoutStore(file).load()

        assertThat(loaded.controls).hasSize(TouchAction.entries.size)
        assertThat(loaded.control(TouchAction.FIRE).x).isEqualTo(0.2f)
        assertThat(loaded.control(TouchAction.FIRE).size).isEqualTo(TouchLayout.MAX_SIZE)
        assertThat(loaded.control(TouchAction.FIRE).opacity).isEqualTo(TouchLayout.MIN_OPACITY)
    }

    @Test
    fun `el joystick da ocho direcciones con zona muerta`() {
        assertThat(TouchStick.directions(0.1f, 0.1f)).isEmpty()
        assertThat(TouchStick.directions(0f, -1f)).containsExactly(Direction.FORWARD)
        assertThat(TouchStick.directions(1f, 0.1f)).containsExactly(Direction.RIGHT)
        assertThat(TouchStick.directions(-0.7f, 0.7f)).containsExactly(Direction.LEFT, Direction.BACK)
    }
}
