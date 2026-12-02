package co.qroti.wadbox.engine

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Genera el SNDINFO de vibración por sonido y lo empaqueta en un pk3 que se pasa al motor con
 * `-file`. Los patrones son los tres de fábrica (leve, media, fuerte) y cada sonido lógico de
 * cada categoría recibe el de su nivel, o `NONE` si está desactivada.
 */
object SonidosVibracion {

    /** Texto del lump SNDINFO para estos ajustes. Separador: tabulador. */
    fun sndinfo(ajustes: AjustesJuego): String {
        val n = ajustes.normalizados()
        val lineas = mutableListOf(
            "\$rumbledef WB_LEVE 2 .2 .3 .2 .2",
            "\$rumbledef WB_MEDIA 3 .4 .5 .4 .4",
            "\$rumbledef WB_FUERTE 5 .7 .8 .6 .6",
        )
        for (categoria in CategoriaVibracion.entries) {
            val patron = when (n.nivel(categoria)) {
                0 -> "NONE"
                1 -> "WB_LEVE"
                2 -> "WB_MEDIA"
                else -> "WB_FUERTE"
            }
            for (sonido in categoria.sonidos) lineas += "\$rumble\t$sonido\t$patron"
        }
        return lineas.joinToString("\n", postfix = "\n")
    }

    /** Escribe el pk3 (un zip con un único `SNDINFO` en la raíz) de forma atómica. */
    fun escribirPk3(destino: File, ajustes: AjustesJuego) {
        destino.parentFile?.mkdirs()
        val temp = File(destino.path + ".tmp")
        ZipOutputStream(temp.outputStream().buffered()).use { zip ->
            zip.putNextEntry(ZipEntry("SNDINFO"))
            zip.write(sndinfo(ajustes).toByteArray())
            zip.closeEntry()
        }
        Files.move(temp.toPath(), destino.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }
}
