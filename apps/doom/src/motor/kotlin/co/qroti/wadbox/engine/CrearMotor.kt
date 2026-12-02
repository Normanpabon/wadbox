package co.qroti.wadbox.engine

import android.content.Context
import android.content.Intent
import co.qroti.wadbox.motor.MotorActivity

fun crearMotor(context: Context): EngineRunner = object : EngineRunner {
    override fun launch(config: LaunchConfig): LaunchResult {
        context.startActivity(
            Intent(context, MotorActivity::class.java)
                .putExtra(MotorActivity.EXTRA_ARGUMENTOS, config.toArgs().toTypedArray())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        return LaunchResult.Started
    }
}
