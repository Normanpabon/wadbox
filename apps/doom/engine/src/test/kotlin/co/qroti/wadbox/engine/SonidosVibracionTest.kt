package co.qroti.wadbox.engine

import com.google.common.truth.Truth.assertThat
import java.io.File
import java.util.zip.ZipFile
import kotlin.io.path.createTempDirectory
import org.junit.Test

class SonidosVibracionTest {

    /** SNDINFO con los niveles por defecto: tres patrones y un `$rumble` por sonido. */
    @Test fun `sndinfo con niveles por defecto`() {
        val texto = SonidosVibracion.sndinfo(AjustesJuego())
        assertThat(texto).isEqualTo(
            """
            ${'$'}rumbledef WB_LEVE 2 .2 .3 .2 .2
            ${'$'}rumbledef WB_MEDIA 3 .4 .5 .4 .4
            ${'$'}rumbledef WB_FUERTE 5 .7 .8 .6 .6
            ${'$'}rumble	weapons/pistol	WB_MEDIA
            ${'$'}rumble	weapons/shotgf	WB_MEDIA
            ${'$'}rumble	weapons/sshotf	WB_MEDIA
            ${'$'}rumble	weapons/chngun	WB_MEDIA
            ${'$'}rumble	weapons/rocklf	WB_MEDIA
            ${'$'}rumble	weapons/grenlf	WB_MEDIA
            ${'$'}rumble	weapons/plasmaf	WB_MEDIA
            ${'$'}rumble	weapons/bfgf	WB_MEDIA
            ${'$'}rumble	weapons/railgf	WB_MEDIA
            ${'$'}rumble	weapons/sawup	WB_FUERTE
            ${'$'}rumble	weapons/sawidle	WB_FUERTE
            ${'$'}rumble	weapons/sawfull	WB_FUERTE
            ${'$'}rumble	weapons/sawhit	WB_FUERTE
            ${'$'}rumble	*fist	WB_FUERTE
            ${'$'}rumble	misc/w_pkup	WB_LEVE
            ${'$'}rumble	misc/p_pkup	WB_LEVE
            ${'$'}rumble	misc/i_pkup	WB_LEVE
            ${'$'}rumble	misc/k_pkup	WB_LEVE
            ${'$'}rumble	doors/dr1_open	WB_LEVE
            ${'$'}rumble	doors/dr1_clos	WB_LEVE
            ${'$'}rumble	doors/dr2_open	WB_LEVE
            ${'$'}rumble	doors/dr2_clos	WB_LEVE
            ${'$'}rumble	plats/pt1_strt	WB_LEVE
            ${'$'}rumble	plats/pt1_stop	WB_LEVE
            ${'$'}rumble	weapons/rocklx	WB_FUERTE
            ${'$'}rumble	world/barrelx	WB_FUERTE
            ${'$'}rumble	weapons/grenlx	WB_FUERTE
            ${'$'}rumble	weapons/bfgx	WB_FUERTE
            ${'$'}rumble	weapons/plasmax	WB_FUERTE
            """.trimIndent() + "\n",
        )
    }

    @Test fun `una categoria apagada deja sus sonidos en NONE`() {
        val ajustes = AjustesJuego().conNivel(CategoriaVibracion.PISTOLA, 0).conNivel(CategoriaVibracion.OBJETOS, 3)
        val texto = SonidosVibracion.sndinfo(ajustes)
        assertThat(texto).contains("\$rumble\tweapons/pistol\tNONE")
        assertThat(texto).contains("\$rumble\tmisc/w_pkup\tWB_FUERTE")
        // El resto no cambia
        assertThat(texto).contains("\$rumble\tweapons/shotgf\tWB_MEDIA")
    }

    @Test fun `el pk3 contiene un solo SNDINFO con ese texto`() {
        val carpeta = createTempDirectory("pk3").toFile()
        val destino = File(carpeta, "wadbox-vibracion.pk3")
        val ajustes = AjustesJuego().conNivel(CategoriaVibracion.ENERGIA, 1)

        SonidosVibracion.escribirPk3(destino, ajustes)

        ZipFile(destino).use { zip ->
            val entradas = zip.entries().toList()
            assertThat(entradas.map { it.name }).containsExactly("SNDINFO")
            zip.getInputStream(entradas.single()).use { entrada ->
                assertThat(entrada.readBytes().decodeToString()).isEqualTo(SonidosVibracion.sndinfo(ajustes))
            }
        }
        // La escritura es atómica: no queda un temporal
        assertThat(carpeta.listFiles()!!.map { it.name }).containsExactly("wadbox-vibracion.pk3")
    }
}
