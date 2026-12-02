package co.qroti.wadbox.engine

/**
 * Punto único entre la app y el motor nativo (GZDoom).
 * La Fase 0 del SDD reemplaza [MotorPendiente] por la implementación JNI real.
 */
interface EngineRunner {
    fun launch(config: LaunchConfig): LaunchResult
}

sealed interface LaunchResult {
    data object Started : LaunchResult
    data class Pending(val reason: String) : LaunchResult
}

object MotorPendiente : EngineRunner {
    override fun launch(config: LaunchConfig): LaunchResult =
        LaunchResult.Pending("El motor todavía no está integrado (Fase 0 del SDD)")
}
