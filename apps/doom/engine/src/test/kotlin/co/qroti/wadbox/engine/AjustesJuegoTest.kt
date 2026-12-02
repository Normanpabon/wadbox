package co.qroti.wadbox.engine

import com.google.common.truth.Truth.assertThat
import java.io.File
import kotlin.io.path.createTempDirectory
import org.junit.Test

class AjustesJuegoTest {

    @Test fun `los valores fuera de rango se recortan`() {
        val ajustes = AjustesJuego(fuerzaVibracion = 42, asistencia = 9).normalizados()
        assertThat(ajustes.fuerzaVibracion).isEqualTo(10)
        assertThat(ajustes.asistencia).isEqualTo(3)

        val negativos = AjustesJuego(fuerzaVibracion = -3, asistencia = -1).normalizados()
        assertThat(negativos.fuerzaVibracion).isEqualTo(0)
        assertThat(negativos.asistencia).isEqualTo(0)
    }

    @Test fun `por defecto genera los set esperados`() {
        val args = AjustesJuego().aArgumentos()
        assertThat(args).containsExactly(
            "+set haptics_strength 7",
            "+set haptics_do_action 1",
            "+set haptics_do_damage 1",
            "+set haptics_do_world 1",
            "+set haptics_do_menus 1",
            "+set haptics_compat 3",
            "+set wadbox_haptics_fire 2",
            "+set wadbox_haptics_impact 1",
            "+set wadbox_aimassist 0",
        ).inOrder()
    }

    @Test fun `sin vibracion todo queda a cero`() {
        val args = AjustesJuego(vibracion = false, fuerzaVibracion = 7, vibrarMenus = true).aArgumentos()
        assertThat(args).containsExactly(
            "+set haptics_strength 0",
            "+set haptics_do_action 0",
            "+set haptics_do_damage 0",
            "+set haptics_do_world 0",
            "+set haptics_do_menus 0",
            "+set haptics_compat 3",
            "+set wadbox_haptics_fire 0",
            "+set wadbox_haptics_impact 0",
            "+set wadbox_aimassist 0",
        ).inOrder()
    }

    @Test fun `cada set va entero en un solo argumento`() {
        // El motor corta la línea de comandos en cada argumento que empieza por + o -
        AjustesJuego(asistencia = 2, vibrarAccion = false).aArgumentos().forEach { arg ->
            assertThat(arg.startsWith("+set ")).isTrue()
            assertThat(arg.split(" ")).hasSize(3)
        }
        assertThat(AjustesJuego(asistencia = 2, vibrarAccion = false).aArgumentos()).containsExactly(
            "+set haptics_strength 7",
            "+set haptics_do_action 0",
            "+set haptics_do_damage 1",
            "+set haptics_do_world 1",
            "+set haptics_do_menus 1",
            "+set haptics_compat 3",
            "+set wadbox_haptics_fire 0",
            "+set wadbox_haptics_impact 1",
            "+set wadbox_aimassist 2",
        ).inOrder()
    }

    @Test fun `el nivel de categorias va en los cvar de mods e impacto`() {
        val ajustes = AjustesJuego()
            .conNivel(CategoriaVibracion.ARMAS_MODS, 3)
            .conNivel(CategoriaVibracion.IMPACTO, 0)
        assertThat(ajustes.aArgumentos()).containsAtLeast("+set wadbox_haptics_fire 3", "+set wadbox_haptics_impact 0")

        // Sin vibrar accion, el disparo de mods queda a 0 aunque la categoria tenga nivel
        assertThat(ajustes.copy(vibrarAccion = false).aArgumentos()).contains("+set wadbox_haptics_fire 0")
    }

    @Test fun `nivel devuelve lo guardado o el por defecto`() {
        val ajustes = AjustesJuego().conNivel(CategoriaVibracion.PISTOLA, 0)
        assertThat(ajustes.nivel(CategoriaVibracion.PISTOLA)).isEqualTo(0)
        assertThat(ajustes.nivel(CategoriaVibracion.ESCOPETA)).isEqualTo(2)
        assertThat(ajustes.nivel(CategoriaVibracion.CUERPO_A_CUERPO)).isEqualTo(3)
        assertThat(ajustes.nivel(CategoriaVibracion.IMPACTO)).isEqualTo(1)
    }

    @Test fun `normalizados recorta niveles e ignora claves desconocidas`() {
        val ajustes = AjustesJuego(
            categorias = mapOf("PISTOLA" to 9, "EXPLOSIONES" to -2, "NO_EXISTE" to 3),
        ).normalizados()
        assertThat(ajustes.categorias).containsExactly("PISTOLA", 3, "EXPLOSIONES", 0)
        assertThat(ajustes.nivel(CategoriaVibracion.PISTOLA)).isEqualTo(3)
    }

    @Test fun `el store devuelve valores por defecto si falta o esta corrupto el archivo`() {
        val carpeta = createTempDirectory("ajustes").toFile()
        val store = AjustesJuegoStore(File(carpeta, AjustesJuegoStore.FILE_NAME))

        assertThat(store.load()).isEqualTo(AjustesJuego())

        store.save(AjustesJuego(vibracion = false, asistencia = 3))
        assertThat(store.load()).isEqualTo(AjustesJuego(vibracion = false, asistencia = 3))

        File(carpeta, AjustesJuegoStore.FILE_NAME).writeText("{no es json")
        assertThat(store.load()).isEqualTo(AjustesJuego())
    }

    @Test fun `un archivo viejo sin categorias sigue cargando`() {
        val carpeta = createTempDirectory("ajustes").toFile()
        val archivo = File(carpeta, AjustesJuegoStore.FILE_NAME)
        archivo.writeText("""{"vibracion": false, "asistencia": 2}""")

        val cargados = AjustesJuegoStore(archivo).load()
        assertThat(cargados.vibracion).isFalse()
        assertThat(cargados.asistencia).isEqualTo(2)
        assertThat(cargados.categorias).isEmpty()
        assertThat(cargados.nivel(CategoriaVibracion.PISTOLA)).isEqualTo(2)
    }
}
