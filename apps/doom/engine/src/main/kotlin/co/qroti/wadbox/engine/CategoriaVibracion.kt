package co.qroti.wadbox.engine

/**
 * Categorías de vibración por sonido del motor. Las que tienen [sonidos] se aplican con el
 * SNDINFO generado por [SonidosVibracion] (`$rumble sonido patrón`); ARMAS_MODS e IMPACTO no
 * tienen sonido propio y van por CVAR del motor (parche 0008).
 *
 * Nivel 0 desactivada, 1 leve, 2 media, 3 fuerte; [porDefecto] es el nivel de fábrica.
 */
enum class CategoriaVibracion(val sonidos: List<String>, val porDefecto: Int) {
    PISTOLA(listOf("weapons/pistol"), 2),
    ESCOPETA(listOf("weapons/shotgf", "weapons/sshotf"), 2),
    AMETRALLADORA(listOf("weapons/chngun"), 2),
    COHETES(listOf("weapons/rocklf", "weapons/grenlf"), 2),
    ENERGIA(listOf("weapons/plasmaf", "weapons/bfgf", "weapons/railgf"), 2),
    CUERPO_A_CUERPO(
        listOf("weapons/sawup", "weapons/sawidle", "weapons/sawfull", "weapons/sawhit", "*fist"),
        3,
    ),
    OBJETOS(listOf("misc/w_pkup", "misc/p_pkup", "misc/i_pkup", "misc/k_pkup"), 1),
    PUERTAS(
        listOf("doors/dr1_open", "doors/dr1_clos", "doors/dr2_open", "doors/dr2_clos", "plats/pt1_strt", "plats/pt1_stop"),
        1,
    ),
    EXPLOSIONES(
        listOf("weapons/rocklx", "world/barrelx", "weapons/grenlx", "weapons/bfgx", "weapons/plasmax"),
        3,
    ),
    /** Sonidos de disparo de mods con sonidos propios (Brutal Doom): CVAR `wadbox_haptics_fire`. */
    ARMAS_MODS(emptyList(), 2),
    /** Golpe sobre el enemigo (sonido de dolor del monstruo): CVAR `wadbox_haptics_impact`. */
    IMPACTO(emptyList(), 1),
}
