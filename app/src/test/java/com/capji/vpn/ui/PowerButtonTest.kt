package com.capji.vpn.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.capji.vpn.R
import com.capji.vpn.ui.components.PowerButton
import com.capji.vpn.ui.theme.CapjiTheme
import com.capji.vpn.vpn.Phase
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "en-w411dp-h1400dp-xxhdpi")
class PowerButtonTest {

    @get:Rule
    val rule = createComposeRule()

    @Before
    fun freezeClock() {
        rule.mainClock.autoAdvance = false
    }

    private fun assertStatus(expected: String) {
        rule.onNodeWithTag("power_button")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, expected))
    }

    @Test
    fun eachPhaseExposesItsStatusAndIsClickable() {
        var phase by mutableStateOf(Phase.DISCONNECTED)
        rule.setContent { CapjiTheme { PowerButton(phase = phase, reconnecting = false, onClick = {}) } }
        rule.advance()
        val cases = listOf(
            Phase.DISCONNECTED to R.string.status_disconnected,
            Phase.CONNECTING to R.string.status_connecting,
            Phase.CONNECTED to R.string.status_connected,
        )
        for ((target, label) in cases) {
            rule.runOnUiThread { phase = target }
            // let the idle breathing / connecting ripple / connected glow animate for a few seconds
            rule.advance(3_000)
            assertStatus(str(label))
            rule.onNodeWithTag("power_button").assertHasClickAction()
            rule.onNodeWithTag("power_button").assertContentDescriptionEquals(str(R.string.power_button))
        }
    }

    @Test
    fun animatesThroughDisconnectedConnectingConnectedAndBack() {
        var phase by mutableStateOf(Phase.DISCONNECTED)
        rule.setContent { CapjiTheme { PowerButton(phase = phase, reconnecting = false, onClick = {}) } }
        rule.advance()
        assertStatus(str(R.string.status_disconnected))

        rule.runOnUiThread { phase = Phase.CONNECTING }
        rule.advance(700)
        assertStatus(str(R.string.status_connecting))

        rule.runOnUiThread { phase = Phase.CONNECTED }
        rule.advance(700)
        assertStatus(str(R.string.status_connected))

        rule.runOnUiThread { phase = Phase.DISCONNECTED }
        rule.advance(700)
        assertStatus(str(R.string.status_disconnected))
    }

    @Test
    fun reconnectingIsAnnounced() {
        rule.setContent { CapjiTheme { PowerButton(phase = Phase.CONNECTING, reconnecting = true, onClick = {}) } }
        rule.advance()
        assertStatus(str(R.string.status_reconnecting))
    }

    @Test
    fun tapInvokesCallback() {
        var taps = 0
        rule.setContent { CapjiTheme { PowerButton(phase = Phase.DISCONNECTED, reconnecting = false, onClick = { taps++ }) } }
        rule.advance()
        rule.onNodeWithTag("power_button").performClick()
        assertEquals(1, taps)
    }
}
