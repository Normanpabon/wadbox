package co.qroti.wadbox.data

import android.content.Context
import android.net.Uri
import co.qroti.wadbox.engine.DoomGame
import co.qroti.wadbox.engine.GameDetector
import co.qroti.wadbox.engine.ModFormat
import co.qroti.wadbox.engine.ModFormatDetector
import co.qroti.wadbox.engine.WadKind
import co.qroti.wadbox.engine.WadParser
import co.qroti.wadbox.engine.WadValidation
import java.io.File

/**
 * Copia un WAD o PK3 elegido con el file picker (SAF) al almacenamiento de la app y lo valida.
 * El original nunca se modifica ni se mueve: se trabaja sobre una copia en `filesDir`.
 */
class WadImporter(private val context: Context) {

    sealed interface Result {
        data class Success(val file: File, val format: ModFormat, val game: DoomGame) : Result
        data class Failure(val reason: Reason) : Result
    }

    enum class Reason { NO_ES_WAD, IO }

    /**
     * @param comoIwad si es verdadero, exige que el archivo sea un IWAD (un juego completo).
     */
    fun import(uri: Uri, destino: File, nombreSugerido: String, comoIwad: Boolean): Result {
        val nombre = nombreLimpio(nombreSugerido)
        val temporal = File.createTempFile("import", ".tmp", destino.apply { mkdirs() })
        try {
            context.contentResolver.openInputStream(uri)?.use { entrada ->
                temporal.outputStream().use { salida -> entrada.copyTo(salida) }
            } ?: return Result.Failure(Reason.IO)
            when (ModFormatDetector.detect(temporal)) {
                ModFormat.WAD -> {
                    val validacion = temporal.inputStream().use {
                        WadParser.parse(it, temporal.length())
                    }
                    if (validacion !is WadValidation.Valid) {
                        return fallo(temporal, Reason.NO_ES_WAD)
                    }
                    if (comoIwad && validacion.info.kind != WadKind.IWAD) {
                        return fallo(temporal, Reason.NO_ES_WAD)
                    }
                    val game = if (comoIwad) GameDetector.detect(validacion.info, nombre) else DoomGame.UNKNOWN
                    // La lista de juegos solo muestra archivos .wad
                    val conExtension = if (comoIwad && !nombre.endsWith(".wad", ignoreCase = true)) "$nombre.wad" else nombre
                    return mover(temporal, File(destino, conExtension).sinColision(), ModFormat.WAD, game)
                }
                ModFormat.PK3 -> {
                    if (comoIwad) return fallo(temporal, Reason.NO_ES_WAD)
                    return mover(temporal, File(destino, nombre).sinColision(), ModFormat.PK3, DoomGame.UNKNOWN)
                }
                ModFormat.UNKNOWN -> return fallo(temporal, Reason.NO_ES_WAD)
            }
        } catch (e: Exception) {
            temporal.delete()
            return Result.Failure(Reason.IO)
        }
    }

    private fun mover(temporal: File, definitivo: File, formato: ModFormat, juego: DoomGame): Result =
        if (temporal.renameTo(definitivo)) {
            Result.Success(definitivo, formato, juego)
        } else {
            fallo(temporal, Reason.IO)
        }

    private fun fallo(temporal: File, reason: Reason): Result.Failure {
        temporal.delete()
        return Result.Failure(reason)
    }

    /** Escanea una carpeta de IWADs y devuelve los reconocidos, con el juego detectado. */
    fun escanearIwads(carpeta: File): List<IwadEntry> =
        carpeta.listFiles { f -> f.isFile && f.extension.lowercase() == "wad" }
            ?.mapNotNull { archivo ->
                val validacion = archivo.inputStream().use { WadParser.parse(it, archivo.length()) }
                val info = (validacion as? WadValidation.Valid)?.info ?: return@mapNotNull null
                if (info.kind != WadKind.IWAD) return@mapNotNull null
                IwadEntry(
                    nombre = archivo.name,
                    ruta = archivo.absolutePath,
                    juego = GameDetector.detect(info, archivo.name),
                    incluido = false,
                )
            }
            ?.sortedBy { it.juego.displayName } ?: emptyList()
}

data class IwadEntry(val nombre: String, val ruta: String, val juego: DoomGame, val incluido: Boolean)

data class ModEntry(val nombre: String, val ruta: String)

private fun File.sinColision(): File {
    if (!exists()) return this
    val base = nameWithoutExtension
    val ext = extension
    var i = 1
    var candidato = File(parentFile, "$base ($i).$ext")
    while (candidato.exists()) {
        i++
        candidato = File(parentFile, "$base ($i).$ext")
    }
    return candidato
}

private fun nombreLimpio(nombre: String): String {
    val limpio = nombre.substringAfterLast('/').substringAfterLast('\\')
        .replace(Regex("[^A-Za-z0-9._ ()-]"), "_").trim().trimStart('.')
    return when {
        limpio.isEmpty() -> "import.wad"
        limpio.endsWith(".tmp", ignoreCase = true) -> "$limpio.wad"
        else -> limpio
    }
}
