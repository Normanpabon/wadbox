package co.qroti.wadbox

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import co.qroti.wadbox.data.FreedoomInstaller
import co.qroti.wadbox.data.WadImporter
import co.qroti.wadbox.engine.EngineRunner
import co.qroti.wadbox.engine.LaunchConfig
import co.qroti.wadbox.engine.LaunchResult
import co.qroti.wadbox.engine.ProfileStore
import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class LauncherViewModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val iwads = File(context.filesDir, "iwads")
    private val mods = File(context.filesDir, "mods")
    private val lanzados = mutableListOf<LaunchConfig>()
    private val motor = object : EngineRunner {
        override fun launch(config: LaunchConfig): LaunchResult {
            lanzados += config
            return LaunchResult.Started
        }
    }

    private fun mod(nombre: String) = File(mods.apply { mkdirs() }, nombre).apply { writeText("PWAD") }

    private fun crear(): LauncherViewModel = LauncherViewModel(
        importer = WadImporter(context),
        freedoom = FreedoomInstaller(context, iwads),
        carpetaIwads = iwads,
        carpetaMods = mods,
        store = ProfileStore(File(context.filesDir, "perfiles.json")),
        runner = motor,
    ).also(::esperar)

    private fun esperar(viewModel: LauncherViewModel) {
        val limite = System.currentTimeMillis() + 30_000
        while (viewModel.state.value.cargando) {
            check(System.currentTimeMillis() < limite) { "La carga no terminó" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }

    @Test
    fun `el orden de los mods sobrevive al reinicio y a un refresco`() {
        mod("a.wad"); mod("b.wad")
        val primero = crear()
        primero.moverMod(1, -1)

        primero.refrescar()
        esperar(primero)
        assertThat(primero.state.value.mods.map { it.nombre }).containsExactly("b.wad", "a.wad").inOrder()

        mod("0-nuevo.wad")
        assertThat(crear().state.value.mods.map { it.nombre })
            .containsExactly("b.wad", "a.wad", "0-nuevo.wad").inOrder()
    }

    @Test
    fun `los temporales de una importacion cortada no aparecen como mods`() {
        mod("a.wad"); val temporal = mod("import123.tmp")

        assertThat(crear().state.value.mods.map { it.nombre }).containsExactly("a.wad")
        assertThat(temporal.exists()).isFalse()
    }

    @Test
    fun `pulsar jugar varias veces solo lanza una hasta volver al inicio`() {
        val viewModel = crear()

        viewModel.jugar()
        viewModel.jugar()
        assertThat(lanzados).hasSize(1)
        assertThat(viewModel.state.value.abriendo).isTrue()

        viewModel.alVolver()
        viewModel.jugar()
        assertThat(lanzados).hasSize(2)
    }

    @Test
    fun `un perfil con un mod borrado no se lanza y avisa`() {
        mod("a.wad")
        val viewModel = crear()
        viewModel.guardarPerfil("Con mod")
        viewModel.quitarMod(viewModel.state.value.mods.single().ruta)

        viewModel.lanzarPerfil(viewModel.state.value.perfiles.single())

        assertThat(lanzados).isEmpty()
        assertThat(viewModel.state.value.mensaje).isEqualTo(UiMessage.ARCHIVO_FALTANTE)
    }
}
