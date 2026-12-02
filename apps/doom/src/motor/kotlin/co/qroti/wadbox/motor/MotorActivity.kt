package co.qroti.wadbox.motor

import android.content.Intent
import android.os.Bundle
import android.os.Process
import android.system.Os
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.Toast
import co.qroti.wadbox.R
import co.qroti.wadbox.controles.ControlesView
import co.qroti.wadbox.engine.AjustesJuego
import co.qroti.wadbox.engine.AjustesJuegoStore
import co.qroti.wadbox.engine.SonidosVibracion
import co.qroti.wadbox.engine.TouchLayout
import co.qroti.wadbox.engine.TouchLayoutStore
import java.io.File
import org.libsdl.app.SDLActivity

/**
 * Ejecuta UZDoom sobre SDL. Vive en el proceso `:motor`: el motor guarda estado global y no
 * admite arrancar dos veces en el mismo proceso, así que al cerrar se termina el proceso.
 */
class MotorActivity : SDLActivity() {

    private lateinit var datos: File
    private lateinit var registro: File

    override fun onCreate(savedInstanceState: Bundle?) {
        datos = instalarDatos()
        val casa = File(filesDir, "motor-home").apply { mkdirs() }
        // La salida estándar se pierde en Android: el motor deja su registro en este archivo
        registro = File(casa, "motor.log")
        // Antes de super.onCreate: el motor lee estas variables al arrancar
        Os.setenv("HOME", casa.absolutePath, true)
        Os.setenv("WADBOX_PROGDIR", datos.absolutePath, true)
        disposicion = TouchLayoutStore(File(filesDir, TouchLayoutStore.FILE_NAME)).load()
        ajustes = AjustesJuegoStore(File(filesDir, AjustesJuegoStore.FILE_NAME)).load()
        pk3Vibracion = if (ajustes.vibracion) {
            try {
                val pk3 = File(filesDir, "wadbox-vibracion.pk3")
                SonidosVibracion.escribirPk3(pk3, ajustes)
                pk3
            } catch (e: Exception) {
                null // Sin pk3 se juega sin vibración por sonido
            }
        } else null
        super.onCreate(savedInstanceState)
        ponerControles()
    }

    override fun getLibraries(): Array<String> = arrayOf("c++_shared", "omp", "openal", "SDL2", "main")

    override fun getArguments(): Array<String> =
        (intent.getStringArrayExtra(EXTRA_ARGUMENTOS) ?: emptyArray()) + AJUSTES_ANDROID +
            arrayOf("-logfile", registro.absolutePath) +
            // Cada botón personalizado visible liga su tecla reservada al comando elegido
            disposicion.bindArgs() +
            // Vibración y asistencia al apuntar elegidas en los ajustes de juego
            ajustes.aArgumentos() +
            // El SNDINFO de vibración por sonido, como argumentos separados (igual que LaunchConfig.toArgs())
            (pk3Vibracion?.let { arrayOf("-file", it.absolutePath) } ?: emptyArray())

    private lateinit var controles: ControlesView
    private lateinit var disposicion: TouchLayout
    private lateinit var ajustes: AjustesJuego
    private var pk3Vibracion: File? = null

    /** Los controles táctiles van encima de la superficie de SDL. */
    private fun ponerControles() {
        controles = ControlesView(this, disposicion, SalidaSdl)
        addContentView(controles, ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    /** Con mando, teclado o ratón los botones estorban: se ocultan hasta el siguiente toque. */
    private fun ocultarControles() {
        if (controles.visibility != View.VISIBLE) return
        controles.soltarTodo()
        controles.visibility = View.INVISIBLE
    }

    /**
     * SDL pide cualquier orientación para su ventana redimensionable y, con el teléfono derecho,
     * el juego quedaba en vertical con los botones encimados: solo se permite apaisado.
     */
    override fun setOrientationBis(w: Int, h: Int, resizable: Boolean, hint: String) =
        super.setOrientationBis(w, h, resizable, "LandscapeLeft LandscapeRight")

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.isFromSource(InputDevice.SOURCE_MOUSE)) {
            ocultarControles()
        } else if (controles.visibility != View.VISIBLE) {
            // El primer toque solo devuelve los botones
            if (event.actionMasked == MotionEvent.ACTION_UP) controles.visibility = View.VISIBLE
            return true
        }
        return super.dispatchTouchEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.isFromSource(InputDevice.SOURCE_JOYSTICK) || event.isFromSource(InputDevice.SOURCE_MOUSE)) {
            ocultarControles()
        }
        return super.dispatchGenericMotionEvent(event)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val mando = event.isFromSource(InputDevice.SOURCE_GAMEPAD) || event.isFromSource(InputDevice.SOURCE_JOYSTICK)
        // El gesto o botón «atrás» del teléfono abre el menú del juego
        if (event.keyCode == KeyEvent.KEYCODE_BACK && !mando && !event.isFromSource(InputDevice.SOURCE_MOUSE)) {
            if (event.action == KeyEvent.ACTION_DOWN) onNativeKeyDown(KeyEvent.KEYCODE_ESCAPE)
            if (event.action == KeyEvent.ACTION_UP) onNativeKeyUp(KeyEvent.KEYCODE_ESCAPE)
            return true
        }
        if (mando || event.device?.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC && event.device?.isVirtual == false) {
            ocultarControles()
        }
        return super.dispatchKeyEvent(event)
    }

    /**
     * «Jugar» con una partida abierta vuelve a ella. Si se pidió otra combinación se avisa:
     * cerrarla por la fuerza perdería el progreso sin guardar.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val pedidos = intent.getStringArrayExtra(EXTRA_ARGUMENTOS)
        if (pedidos != null && !pedidos.contentEquals(this.intent.getStringArrayExtra(EXTRA_ARGUMENTOS))) {
            Toast.makeText(this, R.string.partida_en_curso, Toast.LENGTH_LONG).show()
        }
    }

    override fun onPause() {
        controles.soltarTodo()
        super.onPause()
    }

    override fun onDestroy() {
        super.onDestroy()
        Process.killProcess(Process.myPid())
    }

    /** Copia los datos del motor (assets) una vez por instalación o actualización de la app. */
    private fun instalarDatos(): File {
        val destino = File(filesDir, "motor-datos")
        val marca = File(destino, ".instalado")
        val version = packageManager.getPackageInfo(packageName, 0).lastUpdateTime.toString()
        if (marca.isFile && marca.readText() == version) return destino
        destino.deleteRecursively()
        copiar("motor", destino)
        marca.writeText(version)
        return destino
    }

    private fun copiar(asset: String, destino: File) {
        val hijos = assets.list(asset).orEmpty()
        if (hijos.isEmpty()) {
            assets.open(asset).use { entrada -> destino.outputStream().use { entrada.copyTo(it) } }
        } else {
            destino.mkdirs()
            hijos.forEach { copiar("$asset/$it", File(destino, it)) }
        }
    }

    companion object {
        const val EXTRA_ARGUMENTOS = "co.qroti.wadbox.ARGUMENTOS"

        /** Renderizador OpenGL ES, sin la ventana de elegir juego y música por OPL (no se incluye banco de sonido). */
        private val AJUSTES_ANDROID =
            arrayOf("+set", "vid_preferbackend", "2", "+set", "gl_es", "1", "+set", "queryiwad", "0", "+set", "snd_mididevice", "-3")
    }
}
