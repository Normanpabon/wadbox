package co.qroti.wadbox.ui

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import co.qroti.wadbox.engine.AjustesJuego
import co.qroti.wadbox.engine.CategoriaVibracion
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w891dp-h411dp-land-xxhdpi")
class AjustesVibracionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `cambiar una categoria y volver guarda el nivel`() {
        var guardada: AjustesJuego? = null
        compose.setContent { TemaDoom { Ajustes(AjustesJuego(), { guardada = it }) } }

        compose.onNodeWithText("VIBRACIÓN AVANZADA").performScrollTo().performClick()
        // Pistola: Media (2) -> Fuerte (3)
        compose.onNodeWithTag("vibr_PISTOLA").performScrollTo().performClick()
        // Explosiones: Fuerte (3) -> Desactivada (0)
        compose.onNodeWithTag("vibr_EXPLOSIONES").performScrollTo().performClick()
        compose.onNodeWithText("VOLVER").performScrollTo().performClick()
        compose.onNodeWithText("VOLVER").performScrollTo().performClick()

        assertThat(guardada!!.nivel(CategoriaVibracion.PISTOLA)).isEqualTo(3)
        assertThat(guardada!!.nivel(CategoriaVibracion.EXPLOSIONES)).isEqualTo(0)
        // Las demás conservan su valor por defecto
        assertThat(guardada!!.nivel(CategoriaVibracion.IMPACTO)).isEqualTo(1)
    }

    @Test fun `el boton de vibracion avanzada solo aparece con la vibracion activada`() {
        compose.setContent { TemaDoom { Ajustes(AjustesJuego(vibracion = false), {}) } }
        compose.onNodeWithText("VIBRACIÓN AVANZADA").assertDoesNotExist()
    }

    @Test fun `la pantalla muestra el nivel actual de cada categoria`() {
        compose.setContent {
            TemaDoom { AjustesVibracion(mapOf("PISTOLA" to 0), {}) }
        }
        compose.onNodeWithTag("vibr_PISTOLA").performScrollTo()
            .assert(hasText("DESACTIVADA"))
        // Sin nivel guardado, el de fábrica
        compose.onNodeWithTag("vibr_CUERPO_A_CUERPO").performScrollTo()
            .assert(hasText("FUERTE"))
    }
}
