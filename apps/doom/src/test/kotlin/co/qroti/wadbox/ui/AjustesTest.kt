package co.qroti.wadbox.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import co.qroti.wadbox.engine.AjustesJuego
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w891dp-h411dp-land-xxhdpi")
class AjustesTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `cambiar fuerza y asistencia y volver guarda los ajustes nuevos`() {
        var guardada: AjustesJuego? = null
        compose.setContent { TemaDoom { Ajustes(AjustesJuego(), { guardada = it }) } }

        repeat(2) { compose.onNodeWithTag("fuerza_mas").performScrollTo().performClick() }
        compose.onNodeWithText("MEDIA").performScrollTo().performClick()
        compose.onNodeWithText("VOLVER").performScrollTo().performClick()

        assertThat(guardada!!.fuerzaVibracion).isEqualTo(9)
        assertThat(guardada!!.asistencia).isEqualTo(2)
        assertThat(guardada!!.vibracion).isTrue()
    }

    @Test fun `apagar la vibracion guarda todo apagado`() {
        var guardada: AjustesJuego? = null
        compose.setContent { TemaDoom { Ajustes(AjustesJuego(), { guardada = it }) } }

        compose.onNodeWithText("Vibración del mando").performClick()
        compose.onNodeWithText("VOLVER").performClick()

        assertThat(guardada!!.vibracion).isFalse()
        assertThat(guardada!!.aArgumentos()).containsExactly(
            "+set haptics_strength 0",
            "+set haptics_do_action 0",
            "+set haptics_do_damage 0",
            "+set haptics_do_world 0",
            "+set haptics_do_menus 0",
            "+set haptics_compat 3",
            "+set wadbox_haptics_fire 0",
            "+set wadbox_haptics_impact 0",
            "+set wadbox_aimassist 0",
        ).inOrder()
    }

    @Test fun `la nota de asistencia desactivada por defecto es visible`() {
        compose.setContent { TemaDoom { Ajustes(AjustesJuego(), {}) } }
        compose.onNodeWithText("Por defecto está desactivada.", substring = true).performScrollTo().assertExists()
    }
}
