package com.capji.vpn.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "en-w411dp-h1400dp-xxhdpi")
class SwitchProbeTest {

    @get:Rule
    val rule = createComposeRule()

    private fun content() = rule.setContent {
        var on by remember { mutableStateOf(false) }
        Column {
            Switch(checked = on, onCheckedChange = { on = it }, modifier = Modifier.testTag("sw"))
            Text(if (on) "ON" else "OFF")
        }
    }

    @Test
    fun liveClockClick() {
        content()
        rule.onNodeWithTag("sw").performClick()
        rule.onNodeWithText("ON").assertExists()
    }

    @Test
    fun liveClockSemanticAction() {
        content()
        rule.onNodeWithTag("sw").performSemanticsAction(SemanticsActions.OnClick)
        rule.onNodeWithText("ON").assertExists()
    }

    @Test
    fun frozenClockClick() {
        rule.mainClock.autoAdvance = false
        content()
        rule.mainClock.advanceTimeBy(250)
        rule.onNodeWithTag("sw").performClick()
        rule.mainClock.advanceTimeBy(250)
        rule.onNodeWithText("ON").assertExists()
    }
}
