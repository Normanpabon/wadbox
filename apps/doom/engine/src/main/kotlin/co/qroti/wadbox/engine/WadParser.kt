package co.qroti.wadbox.engine

import java.io.EOFException
import java.io.InputStream

/** Tipo de WAD según su cabecera: IWAD es un juego completo, PWAD es un mod. */
enum class WadKind { IWAD, PWAD }

/** Un lump del directorio del WAD: el nombre llega en mayúsculas, sin el relleno de bytes nulos. */
data class WadLump(val name: String, val size: Int, val offset: Int)

/** Cabecera y directorio de un WAD. Solo se leen estos datos: el resto del archivo queda en disco. */
data class WadInfo(val kind: WadKind, val lumps: List<WadLump>) {
    val lumpNames: Set<String> by lazy { lumps.map { it.name }.toSet() }
    fun has(vararg names: String): Boolean = names.all { it in lumpNames }
}

sealed interface WadValidation {
    data class Valid(val info: WadInfo) : WadValidation
    data class Invalid(val reason: String) : WadValidation
}

/**
 * Lee y valida la cabecera y el directorio de un WAD del motor Doom.
 * No carga el archivo completo en memoria: lee 12 bytes de cabecera y `numLumps` entradas de 16 bytes.
 */
object WadParser {

    private const val HEADER_SIZE = 12
    private const val ENTRY_SIZE = 16
    private const val MAX_LUMPS = 100_000

    fun parse(input: InputStream, fileSize: Long = Long.MAX_VALUE): WadValidation {
        val header = try {
            readFully(input, HEADER_SIZE)
        } catch (e: EOFException) {
            return WadValidation.Invalid("El archivo es más corto que la cabecera de un WAD")
        }
        val kind = when (String(header, 0, 4, Charsets.US_ASCII)) {
            "IWAD" -> WadKind.IWAD
            "PWAD" -> WadKind.PWAD
            else -> return WadValidation.Invalid("La cabecera no es IWAD ni PWAD")
        }
        val numLumps = leInt(header, 4)
        val dirOffset = leInt(header, 8)
        if (numLumps < 0 || numLumps > MAX_LUMPS) {
            return WadValidation.Invalid("Número de lumps imposible: $numLumps")
        }
        if (dirOffset < HEADER_SIZE || dirOffset.toLong() + numLumps.toLong() * ENTRY_SIZE > fileSize) {
            return WadValidation.Invalid("El directorio queda fuera del archivo")
        }
        skipFully(input, dirOffset - HEADER_SIZE)
        val directory = try {
            readFully(input, numLumps * ENTRY_SIZE)
        } catch (e: EOFException) {
            return WadValidation.Invalid("El directorio está truncado")
        }
        val lumps = List(numLumps) { i ->
            val base = i * ENTRY_SIZE
            WadLump(
                name = lumpName(directory, base + 8),
                size = leInt(directory, base + 4),
                offset = leInt(directory, base),
            )
        }
        return WadValidation.Valid(WadInfo(kind, lumps))
    }

    private fun lumpName(bytes: ByteArray, start: Int): String {
        var end = start + 8
        while (end > start && bytes[end - 1].toInt() == 0) end--
        return String(bytes, start, end - start, Charsets.US_ASCII).uppercase()
    }

    private fun leInt(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)

    private fun readFully(input: InputStream, count: Int): ByteArray {
        val out = ByteArray(count)
        var read = 0
        while (read < count) {
            val n = input.read(out, read, count - read)
            if (n < 0) throw EOFException()
            read += n
        }
        return out
    }

    private fun skipFully(input: InputStream, count: Int) {
        var remaining = count
        while (remaining > 0) {
            val n = input.skip(remaining.toLong())
            if (n <= 0) throw EOFException()
            remaining -= n.toInt()
        }
    }
}
