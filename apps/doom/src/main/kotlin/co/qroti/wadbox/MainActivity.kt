package co.qroti.wadbox

import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import co.qroti.wadbox.data.FreedoomInstaller
import co.qroti.wadbox.data.WadImporter
import co.qroti.wadbox.engine.AjustesJuegoStore
import co.qroti.wadbox.engine.ProfileStore
import co.qroti.wadbox.engine.TouchLayoutStore
import co.qroti.wadbox.engine.crearMotor
import co.qroti.wadbox.ui.Ajustes
import co.qroti.wadbox.ui.EditorControles
import co.qroti.wadbox.ui.TemaDoom
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // La app es siempre oscura: iconos claros en las barras del sistema
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val controles = TouchLayoutStore(File(filesDir, TouchLayoutStore.FILE_NAME))
        val ajustes = AjustesJuegoStore(File(filesDir, AjustesJuegoStore.FILE_NAME))
        val app = applicationContext
        val carpetaIwads = File(filesDir, "iwads")
        val carpetaMods = File(filesDir, "mods")
        val store = ProfileStore(File(filesDir, "perfiles.json"))
        val fabrica = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = LauncherViewModel(
                importer = WadImporter(app),
                freedoom = FreedoomInstaller(app, carpetaIwads),
                carpetaIwads = carpetaIwads,
                carpetaMods = carpetaMods,
                store = store,
                runner = crearMotor(app),
            ) as T
        }
        setContent {
            TemaDoom {
                val viewModel: LauncherViewModel = viewModel(factory = fabrica)
                var editando by rememberSaveable { mutableStateOf(false) }
                var enAjustes by rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(editando) { pantallaDeEdicion(editando) }
                Surface(modifier = Modifier.fillMaxSize()) {
                    when {
                        editando -> EditorControles(
                            inicial = remember { controles.load() },
                            alGuardar = {
                                controles.save(it)
                                editando = false
                            },
                            alCancelar = { editando = false },
                        )
                        enAjustes -> Ajustes(
                            inicial = remember { ajustes.load() },
                            alVolver = {
                                ajustes.save(it)
                                enAjustes = false
                            },
                            alEditarControles = {
                                ajustes.save(it)
                                editando = true
                            },
                        )
                        else -> LauncherScreen(
                            viewModel,
                            alAbrirAjustes = { enAjustes = true },
                        )
                    }
                }
            }
        }
    }

    /** El editor ocupa lo mismo que el juego: apaisado y sin barras del sistema. */
    private fun pantallaDeEdicion(activa: Boolean) {
        requestedOrientation = if (activa) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        val barras = WindowCompat.getInsetsController(window, window.decorView)
        if (activa) {
            barras.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            barras.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            barras.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}

