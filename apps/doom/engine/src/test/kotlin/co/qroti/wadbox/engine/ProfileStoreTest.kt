package co.qroti.wadbox.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File

class ProfileStoreTest {

    private val archivo = File.createTempFile("perfiles", ".json").apply { deleteOnExit() }
    private val store = ProfileStore(archivo)

    @Test
    fun `guardar y cargar perfiles conserva el orden de los mods`() {
        val perfiles = listOf(
            LaunchProfile("p1", "Brutal Doom", "/data/doom2.wad", listOf("/data/brutalv21.pk3")),
            LaunchProfile("p2", "Vanilla", "/data/doom.wad"),
        )

        store.saveProfiles(perfiles)

        assertThat(store.loadProfiles()).isEqualTo(perfiles)
    }

    @Test
    fun `la selección actual sobrevive al guardar y a un store nuevo`() {
        val brutal = LaunchProfile("p1", "Brutal Doom", "/data/doom2.wad", listOf("/data/brutalv21.pk3"))
        store.saveProfiles(listOf(brutal))
        store.saveCurrent(brutal)
        val reabierto = ProfileStore(archivo)

        assertThat(reabierto.loadCurrent()).isEqualTo(brutal)
    }

    @Test
    fun `guardar perfiles conserva la selección actual`() {
        val brutal = LaunchProfile("p1", "Brutal Doom", "/data/doom2.wad", listOf("/data/brutalv21.pk3"))
        store.saveProfiles(listOf(brutal))
        store.saveCurrent(brutal)

        store.saveProfiles(listOf(brutal, LaunchProfile("p2", "Vanilla", "/data/doom.wad")))

        assertThat(store.loadCurrent()).isEqualTo(brutal)
    }

    @Test
    fun `un store sin archivo no tiene perfiles ni selección`() {
        val vacio = ProfileStore(File(archivo.parentFile, "no-existe.json"))

        assertThat(vacio.loadProfiles()).isEmpty()
        assertThat(vacio.loadCurrent()).isNull()
    }

    @Test
    fun `un archivo corrupto se trata como store vacío`() {
        archivo.writeText("{ esto no es json")

        assertThat(store.loadProfiles()).isEmpty()
        assertThat(store.loadCurrent()).isNull()
    }

    @Test
    fun `el orden de mods se guarda sin tocar los perfiles`() {
        val file = java.io.File.createTempFile("perfiles", ".json").apply { delete(); deleteOnExit() }
        val store = ProfileStore(file)
        store.saveProfiles(listOf(LaunchProfile("1", "Uno", "/iwad.wad")))

        store.saveModOrder(listOf("/b.wad", "/a.wad"))

        assertThat(ProfileStore(file).loadModOrder()).containsExactly("/b.wad", "/a.wad").inOrder()
        assertThat(store.loadProfiles()).hasSize(1)
    }
}
