package co.qroti.wadbox.engine

import android.content.Context

/** Build sin motor nativo (por defecto y en CI). Con `-Pwadbox.motor` se usa `src/motor`. */
fun crearMotor(context: Context): EngineRunner = MotorPendiente
