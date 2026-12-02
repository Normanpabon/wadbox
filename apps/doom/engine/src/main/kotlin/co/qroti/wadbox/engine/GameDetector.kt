package co.qroti.wadbox.engine

/**
 * Juegos reconocidos por la app en la versión 0.1.0: la familia Doom y Freedoom.
 * Heretic, Hexen y Strife los ejecuta el motor, pero la UI todavía no los expone.
 */
enum class DoomGame(val displayName: String) {
    DOOM("Doom"),
    DOOM2("Doom II"),
    TNT("Final Doom: TNT"),
    PLUTONIA("Final Doom: Plutonia"),
    FREEDOOM1("Freedoom: Fase 1"),
    FREEDOOM2("Freedoom: Fase 2"),
    UNKNOWN("WAD no reconocido"),
}

object GameDetector {

    /**
     * Detecta el juego de un IWAD por sus lumps marcadores, con el nombre del archivo como ayuda.
     * Freedoom incluye un lump `FREEDOOM`; TNT y Plutonia traen lumps propios que los distinguen de Doom II.
     */
    fun detect(info: WadInfo, fileName: String = ""): DoomGame {
        if (info.has("FREEDOOM")) {
            return if (info.has("MAP01")) DoomGame.FREEDOOM2 else DoomGame.FREEDOOM1
        }
        when (fileName.lowercase()) {
            "doom.wad", "doom1.wad" -> if (info.has("E1M1")) return DoomGame.DOOM
            "doom2.wad" -> if (info.has("MAP01")) return DoomGame.DOOM2
            "tnt.wad" -> if (info.has("MAP01")) return DoomGame.TNT
            "plutonia.wad" -> if (info.has("MAP01")) return DoomGame.PLUTONIA
        }
        if (info.has("CAVE1")) return DoomGame.PLUTONIA
        if (info.has("REDTNT1") || info.has("REDTNT2")) return DoomGame.TNT
        if (info.has("MAP01")) return DoomGame.DOOM2
        if (info.has("E1M1")) return DoomGame.DOOM
        return DoomGame.UNKNOWN
    }
}
