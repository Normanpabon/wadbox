package co.qroti.wadbox.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LaunchConfigTest {

    @Test
    fun `los argumentos van en orden iwad, mods y extra`() {
        val config = LaunchConfig(
            iwadPath = "/data/doom2.wad",
            mods = listOf("/data/brutalv21.pk3", "/data/musica.wad"),
            extraArgs = listOf("+vid_defwidth", "640"),
        )

        assertThat(config.toArgs()).containsExactly(
            "-iwad", "/data/doom2.wad",
            "-file", "/data/brutalv21.pk3",
            "-file", "/data/musica.wad",
            "+vid_defwidth", "640",
        ).inOrder()
    }

    @Test
    fun `una ruta con espacios queda como un solo argumento`() {
        val config = LaunchConfig("/data/Mis WADs/doom2.wad")

        assertThat(config.toArgs()).containsExactly("-iwad", "/data/Mis WADs/doom2.wad").inOrder()
    }

    @Test
    fun `sin mods solo se pasa el iwad`() {
        assertThat(LaunchConfig("/data/freedoom2.wad").toArgs())
            .containsExactly("-iwad", "/data/freedoom2.wad")
    }

    @Test
    fun `los binds de los botones personalizados van como argumentos extra`() {
        val binds = TouchLayout()
            .toggle(TouchAction.CUSTOM_1)
            .etiqueta(TouchAction.CUSTOM_1, "Patada")
            .comando(TouchAction.CUSTOM_1, "+user1")
            .bindArgs()
        val config = LaunchConfig(iwadPath = "/data/doom2.wad", extraArgs = binds)

        assertThat(config.toArgs()).containsExactly(
            "-iwad", "/data/doom2.wad",
            "+bind kp1 +user1",
        ).inOrder()
    }

    @Test(expected = IllegalArgumentException::class)
    fun `un iwad vacío no es válido`() {
        LaunchConfig(" ")
    }
}
