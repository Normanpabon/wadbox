package co.qroti.wadbox.engine

import java.io.File

/** Formatos de mods aceptados: WAD del motor Doom y PK3 (zip) del motor ZDoom. */
enum class ModFormat { WAD, PK3, UNKNOWN }

object ModFormatDetector {

    /** Detecta el formato por los primeros 4 bytes: `IWAD`/`PWAD` para WAD, `PK\x03\x04` para PK3. */
    fun detect(header: ByteArray): ModFormat {
        if (header.size < 4) return ModFormat.UNKNOWN
        val magic = String(header, 0, 4, Charsets.US_ASCII)
        if (magic == "IWAD" || magic == "PWAD") return ModFormat.WAD
        if (header[0].toInt() == 0x50 && header[1].toInt() == 0x4B &&
            header[2].toInt() == 0x03 && header[3].toInt() == 0x04
        ) {
            return ModFormat.PK3
        }
        return ModFormat.UNKNOWN
    }

    fun detect(file: File): ModFormat = file.inputStream().use { input ->
        val header = ByteArray(4)
        var read = 0
        while (read < 4) {
            val n = input.read(header, read, 4 - read)
            if (n < 0) break
            read += n
        }
        detect(header)
    }
}
