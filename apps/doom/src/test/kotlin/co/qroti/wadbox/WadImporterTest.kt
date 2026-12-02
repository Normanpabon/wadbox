package co.qroti.wadbox

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.qroti.wadbox.data.WadImporter
import co.qroti.wadbox.engine.DoomGame
import co.qroti.wadbox.engine.ModFormat
import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WadImporterTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val importer = WadImporter(context)
    private val destino = File(context.filesDir, "iwads")

    @Test
    fun `importar un IWAD de doom2 lo copia valida y detecta el juego`() {
        val uri = uriDe(wadIwad("doom2.wad", listOf("MAP01", "RSKY1")))

        val resultado = importer.import(uri, destino, "doom2.wad", comoIwad = true)

        val exitoso = resultado as WadImporter.Result.Success
        assertThat(exitoso.format).isEqualTo(ModFormat.WAD)
        assertThat(exitoso.game).isEqualTo(DoomGame.DOOM2)
        assertThat(exitoso.file.exists()).isTrue()
        assertThat(exitoso.file.parentFile).isEqualTo(destino)
    }

    @Test
    fun `importar un PWAD como IWAD falla`() {
        val uri = uriDe(wadIwad("mod.wad", listOf("MAP01"), kind = "PWAD"))

        val resultado = importer.import(uri, destino, "mod.wad", comoIwad = true)

        assertThat((resultado as WadImporter.Result.Failure).reason)
            .isEqualTo(WadImporter.Reason.NO_ES_WAD)
    }

    @Test
    fun `importar basura como IWAD falla`() {
        val basura = File.createTempFile("basura", ".bin").apply { writeText("hola mundo"); deleteOnExit() }

        val resultado = importer.import(uriDe(basura), destino, "basura.bin", comoIwad = true)

        assertThat(resultado).isInstanceOf(WadImporter.Result.Failure::class.java)
    }

    @Test
    fun `importar un pk3 como mod pasa la validacion zip`() {
        val pk3 = File.createTempFile("brutalv21", ".pk3").apply {
            writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04) + ByteArray(64)); deleteOnExit()
        }

        val resultado = importer.import(uriDe(pk3), File(context.filesDir, "mods"), "brutalv21.pk3", comoIwad = false)

        val exitoso = resultado as WadImporter.Result.Success
        assertThat(exitoso.format).isEqualTo(ModFormat.PK3)
    }

    @Test
    fun `escanear iwads lista solo los IWAD validos`() {
        destino.mkdirs()
        wadIwad("doom.wad", listOf("E1M1")).copyTo(File(destino, "doom.wad"), overwrite = true)
        wadIwad("mod.wad", listOf("MAP01"), kind = "PWAD").copyTo(File(destino, "mod.wad"), overwrite = true)
        File(destino, "notas.txt").writeText("no es un wad")

        val iwads = importer.escanearIwads(destino)

        assertThat(iwads.map { it.nombre }).containsExactly("doom.wad")
    }

    @Test
    fun `importar dos veces el mismo archivo no lo pisa, crea una copia numerada`() {
        val uri = uriDe(wadIwad("doom2.wad", listOf("MAP01")))

        importer.import(uri, destino, "doom2.wad", comoIwad = true)
        val segundo = importer.import(uri, destino, "doom2.wad", comoIwad = true) as WadImporter.Result.Success

        assertThat(segundo.file.name).isEqualTo("doom2 (1).wad")
    }

    @Test
    fun `un IWAD sin extension wad queda visible en la lista`() {
        val uri = uriDe(wadIwad("doom2.wad", listOf("MAP01")))

        importer.import(uri, destino, "documento-123", comoIwad = true)

        assertThat(importer.escanearIwads(destino).map { it.nombre }).containsExactly("documento-123.wad")
    }

    private fun uriDe(archivo: File): android.net.Uri = android.net.Uri.fromFile(archivo)

    private fun wadIwad(nombre: String, lumps: List<String>, kind: String = "IWAD"): File {
        val data = java.io.ByteArrayOutputStream()
        val header = ByteArray(12)
        kind.toByteArray(Charsets.US_ASCII).copyInto(header)
        data.write(header)
        lumps.forEach { data.write(ByteArray(8)) }
        val directorio = data.size()
        lumps.forEachIndexed { index, name ->
            val entry = ByteArray(16)
            leInt(entry, 0, 12 + index * 8)
            leInt(entry, 4, 8)
            name.toByteArray(Charsets.US_ASCII).copyInto(entry, 8)
            data.write(entry)
        }
        val bytes = data.toByteArray()
        leInt(header, 4, lumps.size)
        leInt(header, 8, directorio)
        header.copyInto(bytes)
        val wad = File.createTempFile(nombre.substringBefore('.'), ".wad").apply { deleteOnExit() }
        wad.writeBytes(bytes)
        return wad
    }

    private fun leInt(bytes: ByteArray, offset: Int, value: Int) {
        bytes[offset] = (value and 0xFF).toByte()
        bytes[offset + 1] = ((value shr 8) and 0xFF).toByte()
        bytes[offset + 2] = ((value shr 16) and 0xFF).toByte()
        bytes[offset + 3] = ((value shr 24) and 0xFF).toByte()
    }
}
