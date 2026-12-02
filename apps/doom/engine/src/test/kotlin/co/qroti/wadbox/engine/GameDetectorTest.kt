package co.qroti.wadbox.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class GameDetectorTest {

    private fun info(vararg lumps: String): WadInfo =
        WadInfo(WadKind.IWAD, lumps.map { WadLump(it, 0, 0) })

    @Test
    fun `freedoom fase 2 tiene MAP01`() {
        assertThat(GameDetector.detect(info("FREEDOOM", "MAP01", "MAP02"), "freedoom2.wad"))
            .isEqualTo(DoomGame.FREEDOOM2)
    }

    @Test
    fun `freedoom fase 1 usa lumps EXMX`() {
        assertThat(GameDetector.detect(info("FREEDOOM", "E1M1"), "freedoom1.wad"))
            .isEqualTo(DoomGame.FREEDOOM1)
    }

    @Test
    fun `plutonia se distingue de doom2 por el lump CAVE1`() {
        assertThat(GameDetector.detect(info("MAP01", "CAVE1"), "otro-nombre.wad"))
            .isEqualTo(DoomGame.PLUTONIA)
    }

    @Test
    fun `tnt se distingue de doom2 por el lump REDTNT2`() {
        assertThat(GameDetector.detect(info("MAP01", "REDTNT2"), "otro-nombre.wad"))
            .isEqualTo(DoomGame.TNT)
    }

    @Test
    fun `el nombre del archivo identifica doom y doom2`() {
        assertThat(GameDetector.detect(info("E1M1"), "doom.wad")).isEqualTo(DoomGame.DOOM)
        assertThat(GameDetector.detect(info("MAP01"), "doom2.wad")).isEqualTo(DoomGame.DOOM2)
    }

    @Test
    fun `un wad sin marcadores queda como desconocido`() {
        assertThat(GameDetector.detect(info("OTROLUMP"), "raro.wad")).isEqualTo(DoomGame.UNKNOWN)
    }
}
