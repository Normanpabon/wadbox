package co.qroti.wadbox.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import co.qroti.wadbox.engine.TouchAction
import co.qroti.wadbox.engine.TouchLayout
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-w891dp-h411dp-land-xxhdpi")
class EditorControlesTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `arrastrar ocultar y guardar devuelve la disposicion nueva`() {
        var guardada: TouchLayout? = null
        compose.setContent { TemaDoom { EditorControles(TouchLayout(), { guardada = it }, {}) } }

        compose.onNodeWithTag("control-FIRE").performTouchInput {
            down(center)
            moveBy(Offset(-300f, -200f))
            up()
        }
        compose.onNodeWithText("OCULTAR").performScrollTo().performClick()
        compose.onNodeWithTag("opacidad").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { it(0.2f) }
        compose.onNodeWithText("GUARDAR").performScrollTo().performClick()

        val disparo = guardada!!.control(TouchAction.FIRE)
        assertThat(disparo.x).isLessThan(TouchLayout().control(TouchAction.FIRE).x)
        assertThat(disparo.y).isLessThan(TouchLayout().control(TouchAction.FIRE).y)
        assertThat(disparo.visible).isFalse()
        assertThat(disparo.opacity).isWithin(0.01f).of(0.2f)
        assertThat(guardada!!.control(TouchAction.USE).opacity).isEqualTo(TouchLayout.DEFAULT_OPACITY)
    }
}
