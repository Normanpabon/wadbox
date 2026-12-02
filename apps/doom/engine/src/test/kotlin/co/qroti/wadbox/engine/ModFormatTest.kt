package co.qroti.wadbox.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File

class ModFormatTest {

    @Test
    fun `un WAD se reconoce por su cabecera`() {
        assertThat(ModFormatDetector.detect("PWAD v21".toByteArray())).isEqualTo(ModFormat.WAD)
        assertThat(ModFormatDetector.detect("IWAD".toByteArray())).isEqualTo(ModFormat.WAD)
    }

    @Test
    fun `un pk3 de Brutal Doom se reconoce por la firma zip`() {
        val pk3 = byteArrayOf(0x50, 0x4B, 0x03, 0x04) + "brutal".toByteArray()

        assertThat(ModFormatDetector.detect(pk3)).isEqualTo(ModFormat.PK3)
    }

    @Test
    fun `un archivo cualquiera queda como formato desconocido`() {
        assertThat(ModFormatDetector.detect("HOLA".toByteArray())).isEqualTo(ModFormat.UNKNOWN)
        assertThat(ModFormatDetector.detect(ByteArray(2))).isEqualTo(ModFormat.UNKNOWN)
    }

    @Test
    fun `detect sobre archivos reales`() {
        val wad = File.createTempFile("juego", ".wad").apply {
            writeBytes("IWAD".toByteArray() + ByteArray(20)); deleteOnExit()
        }
        val pk3 = File.createTempFile("brutal", ".pk3").apply {
            writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04) + ByteArray(20)); deleteOnExit()
        }
        val texto = File.createTempFile("notas", ".txt").apply {
            writeText("hola"); deleteOnExit()
        }

        assertThat(ModFormatDetector.detect(wad)).isEqualTo(ModFormat.WAD)
        assertThat(ModFormatDetector.detect(pk3)).isEqualTo(ModFormat.PK3)
        assertThat(ModFormatDetector.detect(texto)).isEqualTo(ModFormat.UNKNOWN)
    }
}
