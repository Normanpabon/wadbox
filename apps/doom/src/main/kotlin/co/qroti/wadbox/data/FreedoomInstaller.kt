package co.qroti.wadbox.data

import android.content.Context
import co.qroti.wadbox.engine.DoomGame
import co.qroti.wadbox.engine.WadParser
import co.qroti.wadbox.engine.WadValidation
import java.io.File
import java.io.IOException

/**
 * Copia los IWAD de Freedoom (incluidos en el APK) al almacenamiento de la app la primera vez.
 * Freedoom se redistribuye bajo su licencia BSD modificada; su aviso viaja junto a los WAD.
 */
class FreedoomInstaller(private val context: Context, private val carpetaIwads: File) {

    data class IwadFreedoom(val asset: String, val archivo: String, val juego: DoomGame)

    private val incluidos = listOf(
        IwadFreedoom("freedoom1.wad", "freedoom1.wad", DoomGame.FREEDOOM1),
        IwadFreedoom("freedoom2.wad", "freedoom2.wad", DoomGame.FREEDOOM2),
    )

    fun ensureInstalled(): List<File> = incluidos.map { iwad ->
        val destino = File(carpetaIwads.apply { mkdirs() }, iwad.archivo)
        if (!esWadCompleto(destino)) copiar(iwad.asset, destino)
        destino
    }

    /** El directorio va al final del WAD: una copia a medias no pasa esta validación. */
    private fun esWadCompleto(archivo: File): Boolean = archivo.isFile &&
        archivo.inputStream().use { WadParser.parse(it, archivo.length()) } is WadValidation.Valid

    private fun copiar(asset: String, destino: File) {
        val temporal = File(destino.path + ".tmp")
        try {
            context.assets.open(asset).use { entrada ->
                temporal.outputStream().use { salida -> entrada.copyTo(salida) }
            }
            if (!temporal.renameTo(destino)) throw IOException("No se pudo instalar ${destino.name}")
        } finally {
            temporal.delete()
        }
    }
}
