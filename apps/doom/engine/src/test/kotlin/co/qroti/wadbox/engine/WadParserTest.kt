package co.qroti.wadbox.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class WadParserTest {

    @Test
    fun `parse un IWAD mínimo con dos lumps`() {
        val wad = wad("IWAD", listOf("E1M1" to 8, "THINGS" to 4))
        val result = WadParser.parse(ByteArrayInputStream(wad), wad.size.toLong())

        val info = (result as WadValidation.Valid).info
        assertThat(info.kind).isEqualTo(WadKind.IWAD)
        assertThat(info.lumps.map { it.name }).containsExactly("E1M1", "THINGS").inOrder()
        assertThat(info.has("E1M1")).isTrue()
        assertThat(info.has("MAP01")).isFalse()
    }

    @Test
    fun `parse un PWAD`() {
        val wad = wad("PWAD", listOf("MAP01" to 16))
        val result = WadParser.parse(ByteArrayInputStream(wad), wad.size.toLong())

        assertThat((result as WadValidation.Valid).info.kind).isEqualTo(WadKind.PWAD)
    }

    @Test
    fun `nombres de lumps en minúsculas o con relleno se normalizan a mayúsculas`() {
        val wad = wad("IWAD", listOf("e1m1" to 4, "MAP01" to 0))
        val info = (WadParser.parse(ByteArrayInputStream(wad), wad.size.toLong()) as WadValidation.Valid).info

        assertThat(info.lumpNames).containsExactly("E1M1", "MAP01")
    }

    @Test
    fun `un archivo sin cabecera WAD es inválido`() {
        val bytes = "ESTO NO ES UN WAD".toByteArray()

        val result = WadParser.parse(ByteArrayInputStream(bytes), bytes.size.toLong())

        assertThat(result).isInstanceOf(WadValidation.Invalid::class.java)
    }

    @Test
    fun `un archivo truncado en la cabecera es inválido`() {
        val result = WadParser.parse(ByteArrayInputStream(byteArrayOf(0x49, 0x57)), 2)

        assertThat(result).isInstanceOf(WadValidation.Invalid::class.java)
    }

    @Test
    fun `un directorio fuera del archivo es inválido`() {
        val header = ByteArray(12)
        "IWAD".toByteArray().copyInto(header)
        leInt(header, 4, 1)
        leInt(header, 8, 10_000)

        val result = WadParser.parse(ByteArrayInputStream(header), header.size.toLong())

        assertThat((result as WadValidation.Invalid).reason).contains("directorio")
    }

    @Test
    fun `un número de lumps absurdo es inválido`() {
        val header = ByteArray(12)
        "IWAD".toByteArray().copyInto(header)
        leInt(header, 4, -1)

        val result = WadParser.parse(ByteArrayInputStream(header), header.size.toLong())

        assertThat(result).isInstanceOf(WadValidation.Invalid::class.java)
    }

    @Test
    fun `un directorio truncado es inválido`() {
        val header = ByteArray(12)
        "IWAD".toByteArray().copyInto(header)
        leInt(header, 4, 3)
        leInt(header, 8, 12)

        val result = WadParser.parse(ByteArrayInputStream(header), header.size.toLong())

        assertThat((result as WadValidation.Invalid).reason).contains("directorio")
    }

    /** Construye un WAD válido en memoria: cabecera de 12 bytes + datos + directorio de entradas de 16 bytes. */
    private fun wad(kind: String, lumps: List<Pair<String, Int>>): ByteArray {
        val data = ByteArrayOutputStream()
        val header = ByteArray(12)
        kind.toByteArray(Charsets.US_ASCII).copyInto(header)
        leInt(header, 4, lumps.size)
        val dirOffset = 12 + lumps.sumOf { (_, size) -> size }
        leInt(header, 8, dirOffset)
        data.write(header)
        lumps.forEach { (_, size) -> data.write(ByteArray(size)) }
        lumps.forEachIndexed { index, (name, size) ->
            val entry = ByteArray(16)
            leInt(entry, 0, 12 + lumps.take(index).sumOf { (_, s) -> s })
            leInt(entry, 4, size)
            name.toByteArray(Charsets.US_ASCII).copyInto(entry, 8, 0, minOf(8, name.length))
            data.write(entry)
        }
        return data.toByteArray()
    }

    private fun leInt(bytes: ByteArray, offset: Int, value: Int) {
        bytes[offset] = (value and 0xFF).toByte()
        bytes[offset + 1] = ((value shr 8) and 0xFF).toByte()
        bytes[offset + 2] = ((value shr 16) and 0xFF).toByte()
        bytes[offset + 3] = ((value shr 24) and 0xFF).toByte()
    }
}
