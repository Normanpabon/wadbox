package co.qroti.wadbox.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import co.qroti.wadbox.MainActivity
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Arranca la actividad real en la JVM. Con -Pcapturas guarda los PNG en build/capturas. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "es-w411dp-h891dp-port-xxhdpi")
class LauncherScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun esperarFreedoom() =
        compose.waitUntil(30_000) {
            runCatching { compose.onNodeWithText("freedoom2.wad").assertExists() }.isSuccess
        }

    private fun guardar(nombre: String) {
        if (System.getProperty("capturas") != "true") return
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        File("build/capturas").apply { mkdirs() }
        File("build/capturas/$nombre.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun `la app abre con Freedoom listo`() {
        esperarFreedoom()
        guardar("01-inicio")
    }

    @Config(qualifiers = "es-w891dp-h411dp-land-xxhdpi")
    @Test fun `apaisado mantiene jugar a la vista`() {
        compose.waitUntil(30_000) {
            runCatching { compose.onNodeWithText("freedoom1.wad").assertExists() }.isSuccess
        }
        compose.onNodeWithText("JUGAR").assertIsDisplayed()
        guardar("02-apaisado")
    }

    @Config(qualifiers = "es-w891dp-h411dp-land-xxhdpi")
    @Test fun `el editor se abre desde los ajustes`() {
        compose.onNodeWithText("AJUSTES").performClick()
        compose.onNodeWithText("EDITAR CONTROLES TÁCTILES").performClick()
        compose.onNodeWithTag("control-FIRE").assertExists()
        guardar("03-editor")
    }

    @Test fun `acerca de ofrece el fuente y muestra las licencias`() {
        compose.onNodeWithText("ACERCA DE").performClick()
        compose.onNodeWithText("arthyom@qroti.org", substring = true).assertExists()
        guardar("04-acerca")
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Freedoom"))
        compose.onNodeWithText("Freedoom").performClick()
        compose.onNodeWithText("Redistribution and use", substring = true).assertExists()
        compose.onNodeWithText("VOLVER").performClick()
        compose.onNodeWithText("VOLVER").performClick()
        compose.onNodeWithText("JUGAR").assertExists()
    }
}
