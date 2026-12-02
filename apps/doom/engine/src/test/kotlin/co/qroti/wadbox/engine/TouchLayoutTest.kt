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
    fun `los botones personalizados existen ocultos y sin comando por defecto`() {
        val personalizados = TouchLayout().controls.filter { it.action.name.startsWith("CUSTOM_") }
        assertThat(personalizados.map { it.action }).containsExactly(
            TouchAction.CUSTOM_1, TouchAction.CUSTOM_2, TouchAction.CUSTOM_3, TouchAction.CUSTOM_4,
        ).inOrder()
        personalizados.forEach {
            assertThat(it.visible).isFalse()
            assertThat(it.label).isNull()
            assertThat(it.command).isNull()
        }
    }

    @Test
    fun `la etiqueta y el comando de un boton personalizado sobreviven al guardado`() {
        val file = tempFile()
        val layout = TouchLayout()
            .toggle(TouchAction.CUSTOM_1)
            .etiqueta(TouchAction.CUSTOM_1, "Patada")
            .comando(TouchAction.CUSTOM_1, "+user1")

        TouchLayoutStore(file).save(layout)
        val loaded = TouchLayoutStore(file).load()

        assertThat(loaded.control(TouchAction.CUSTOM_1).visible).isTrue()
        assertThat(loaded.control(TouchAction.CUSTOM_1).label).isEqualTo("Patada")
        assertThat(loaded.control(TouchAction.CUSTOM_1).command).isEqualTo("+user1")
    }

    @Test
    fun `la etiqueta se recorta a seis caracteres`() {
        val layout = TouchLayout().etiqueta(TouchAction.CUSTOM_2, "Insulto largo")
        assertThat(layout.control(TouchAction.CUSTOM_2).label).isEqualTo("Insulto largo".take(TouchLayout.MAX_ETIQUETA))
    }

    @Test
    fun `un archivo viejo sin botones personalizados se completa ocultos`() {
        val file = tempFile().apply {
            writeText("""{"controls":[{"action":"FIRE","x":0.2,"y":0.3,"size":0.24}],"sensitivity":2}""")
        }
        val loaded = TouchLayoutStore(file).load()

        assertThat(loaded.controls).hasSize(TouchAction.entries.size)
        assertThat(loaded.control(TouchAction.CUSTOM_1).visible).isFalse()
        assertThat(loaded.control(TouchAction.CUSTOM_1).command).isNull()
        assertThat(loaded.sensitivity).isEqualTo(2f)
    }

    @Test
    fun `un comando invalido no se guarda`() {
        for (invalido in listOf("", "   ", "a;b", "a\"b", "a\nb", "a\rb", "a\u0001b", "a".repeat(41))) {
            assertThat(TouchLayout.comandoValido(invalido)).isFalse()
            assertThat(TouchLayout().comando(TouchAction.CUSTOM_1, invalido).control(TouchAction.CUSTOM_1).command).isNull()
        }
        assertThat(TouchLayout.comandoValido("+user1")).isTrue()
        assertThat(TouchLayout.comandoValido("a".repeat(40))).isTrue()
    }

    @Test
    fun `bindArgs genera un bind por boton visible con comando valido`() {
        val layout = TouchLayout()
            .toggle(TouchAction.CUSTOM_1).comando(TouchAction.CUSTOM_1, "+user1")
            .toggle(TouchAction.CUSTOM_2).comando(TouchAction.CUSTOM_2, "+zoom")
            .toggle(TouchAction.CUSTOM_3).comando(TouchAction.CUSTOM_3, "crouch")
            .toggle(TouchAction.CUSTOM_4).comando(TouchAction.CUSTOM_4, "+altattack")

        assertThat(layout.bindArgs()).containsExactly(
            "+bind kp1 +user1",
            "+bind kp2 +zoom",
            "+bind kp3 crouch",
            "+bind kp4 +altattack",
        ).inOrder()
    }

    @Test
    fun `bindArgs se salta ocultos, vacios e invalidos`() {
        val layout = TouchLayout()
            // Oculto con comando: no genera bind
            .comando(TouchAction.CUSTOM_1, "+user1")
            // Visible pero sin comando: no genera bind
            .toggle(TouchAction.CUSTOM_2)
            // Comando invalido: no genera bind
            .toggle(TouchAction.CUSTOM_3).comando(TouchAction.CUSTOM_3, "a;b")

        assertThat(layout.bindArgs()).isEmpty()
    }

    @Test
    fun `el joystick da ocho direcciones con zona muerta`() {
        assertThat(TouchStick.directions(0.1f, 0.1f)).isEmpty()
        assertThat(TouchStick.directions(0f, -1f)).containsExactly(Direction.FORWARD)
        assertThat(TouchStick.directions(1f, 0.1f)).containsExactly(Direction.RIGHT)
        assertThat(TouchStick.directions(-0.7f, 0.7f)).containsExactly(Direction.LEFT, Direction.BACK)
    }
}
