package co.qroti.wadbox

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.qroti.wadbox.data.FreedoomInstaller
import co.qroti.wadbox.data.WadImporter
import co.qroti.wadbox.engine.DoomGame
import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Usa los WAD reales de Freedoom que la build deja en assets. */
@RunWith(RobolectricTestRunner::class)
class FreedoomInstallerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val carpeta = File(context.filesDir, "iwads")
    private val installer = FreedoomInstaller(context, carpeta)

    @Test
    fun `instala los dos WAD reales y se detectan como Freedoom`() {
        installer.ensureInstalled()

        val juegos = WadImporter(context).escanearIwads(carpeta).associate { it.nombre to it.juego }

        assertThat(juegos).containsExactly(
            "freedoom1.wad", DoomGame.FREEDOOM1,
            "freedoom2.wad", DoomGame.FREEDOOM2,
        )
    }

    @Test
    fun `una copia a medias se vuelve a instalar completa`() {
        val completo = installer.ensureInstalled().first().length()
        File(carpeta, "freedoom1.wad").apply { writeBytes(readBytes().copyOf(1024)) }

        installer.ensureInstalled()

        assertThat(File(carpeta, "freedoom1.wad").length()).isEqualTo(completo)
    }
}
