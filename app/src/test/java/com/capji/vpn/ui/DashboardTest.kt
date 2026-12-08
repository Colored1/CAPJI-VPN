package com.capji.vpn.ui

import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import com.capji.vpn.R
import com.capji.vpn.data.Countries
import com.capji.vpn.data.IpInfo
import com.capji.vpn.ui.screens.HomeScreen
import com.capji.vpn.ui.theme.CapjiTheme
import com.capji.vpn.vpn.ErrorKind
import com.capji.vpn.vpn.IpState
import com.capji.vpn.vpn.Phase
import com.capji.vpn.vpn.Traffic
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private class Calls {
    var power = 0
    var countries = 0
    var apps = 0
    var refreshIp = 0
    val kill = mutableListOf<Boolean>()
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "en-w411dp-h1400dp-xxhdpi")
class DashboardEnglishTest {

    @get:Rule
    val rule = createComposeRule()

    private val calls = Calls()

    @Before
    fun freezeClock() {
        rule.mainClock.autoAdvance = false
    }

    private fun show(state: HomeUiState, elapsed: Long = 0L) {
        rule.setContent {
            CapjiTheme {
                HomeScreen(
                    state = state,
                    elapsedSeconds = elapsed,
                    onPower = { calls.power++ },
                    onOpenCountries = { calls.countries++ },
                    onOpenApps = { calls.apps++ },
                    onToggleKillSwitch = { calls.kill.add(it) },
                    onRefreshIp = { calls.refreshIp++ },
                )
            }
        }
        rule.advance()
    }

    @Test
    fun disconnectedDashboard() {
        show(HomeUiState())
        rule.onNodeWithTag("status_label").assertTextEquals("Disconnected")
        rule.onNodeWithText(str(R.string.hint_tap_connect)).assertExists()
        rule.onNodeWithTag("power_button").assertExists()
        rule.onNodeWithText("00:00:00").assertExists()
        rule.onNodeWithText(str(R.string.location_auto)).assertExists()
        rule.onNodeWithText(str(R.string.ip_unknown_hint)).assertExists()
    }

    @Test
    fun connectingShowsAttemptProgressWithCountry() {
        show(HomeUiState(phase = Phase.CONNECTING, attempt = 2, maxAttempts = 6, relayCode = "JP"))
        rule.onNodeWithTag("status_label").assertTextEquals("Connecting…")
        val expected = str(
            R.string.attempt_progress, 2, 6,
            Countries.flag("JP") + " " + Countries.displayName("JP", false),
        )
        rule.onNodeWithText(expected).assertExists()
    }

    @Test
    fun reconnectingLabel() {
        show(HomeUiState(phase = Phase.CONNECTING, reconnecting = true))
        rule.onNodeWithTag("status_label").assertTextEquals("Reconnecting…")
    }

    @Test
    fun connectedDashboardShowsLiveTelemetryAndIp() {
        show(
            HomeUiState(
                phase = Phase.CONNECTED,
                relayCode = "JP",
                traffic = Traffic(
                    downBps = 1_572_864,
                    upBps = 2_048,
                    totalIn = 10L * 1024 * 1024,
                    totalOut = 2L * 1024 * 1024,
                ),
                ip = IpState.Loaded(IpInfo("203.0.113.7", "Japan", "JP"), changed = true),
            ),
            elapsed = 3725,
        )
        rule.onNodeWithTag("status_label").assertTextEquals("Connected & Protected")
        rule.onNodeWithText("1.5 MB/s").assertExists()
        rule.onNodeWithText("2 KB/s").assertExists()
        rule.onNodeWithText("12.0 MB").assertExists()
        rule.onNodeWithText("01:02:05").assertExists()
        rule.onNodeWithTag("ip_value").assertTextEquals("203.0.113.7")
        rule.onNodeWithTag("ip_changed").assertExists()
    }

    @Test
    fun unchangedIpIsFlagged() {
        show(
            HomeUiState(
                phase = Phase.CONNECTED,
                ip = IpState.Loaded(IpInfo("198.51.100.4", "Germany", "DE"), changed = false),
            ),
        )
        rule.onNodeWithTag("ip_same").assertExists()
    }

    @Test
    fun ipLoadingAndFailureStates() {
        show(HomeUiState(ip = IpState.Loading))
        rule.onNodeWithText(str(R.string.ip_checking)).assertExists()
    }

    @Test
    fun ipFailureState() {
        show(HomeUiState(ip = IpState.Failed))
        rule.onNodeWithText("Unavailable right now").assertExists()
        rule.onNodeWithTag("ip_retry").performClick()
        assertEquals(1, calls.refreshIp)
    }

    @Test
    fun errorBannerAppearsWhenDisconnectedWithAnError() {
        show(HomeUiState(error = ErrorKind.ALL_FAILED))
        rule.onNodeWithTag("error_banner").assertExists()
        rule.onNodeWithText(str(R.string.err_all_failed)).assertExists()
    }

    @Test
    fun noErrorBannerWhileConnected() {
        show(HomeUiState(phase = Phase.CONNECTED, error = ErrorKind.ALL_FAILED))
        rule.onNodeWithTag("error_banner").assertDoesNotExist()
    }

    @Test
    fun tilesAndButtonsInvokeCallbacks() {
        show(HomeUiState(killSwitch = true, splitCount = 3))
        rule.onNodeWithTag("power_button").performClick()
        rule.onNodeWithTag("location_chip").performClick()
        rule.onNodeWithTag("split_tile").performClick()
        rule.onNodeWithTag("kill_switch").performClick()
        assertEquals(1, calls.power)
        assertEquals(1, calls.countries)
        assertEquals(1, calls.apps)
        assertEquals(listOf(false), calls.kill)
        rule.onNodeWithText(str(R.string.split_tile_bypass, 3)).assertExists()
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ar-w411dp-h1400dp-xxhdpi")
class DashboardArabicTest {

    @get:Rule
    val rule = createComposeRule()

    @Before
    fun freezeClock() {
        rule.mainClock.autoAdvance = false
    }

    private fun show(state: HomeUiState) {
        rule.setContent {
            CapjiTheme {
                HomeScreen(
                    state = state,
                    elapsedSeconds = 0,
                    onPower = {},
                    onOpenCountries = {},
                    onOpenApps = {},
                    onToggleKillSwitch = {},
                    onRefreshIp = {},
                )
            }
        }
        rule.advance()
    }

    @Test
    fun statusLabelsAreArabic() {
        show(HomeUiState(phase = Phase.DISCONNECTED))
        rule.onNodeWithTag("status_label").assertTextEquals("غير متصل")
    }

    @Test
    fun connectingLabelIsArabic() {
        show(HomeUiState(phase = Phase.CONNECTING))
        rule.onNodeWithTag("status_label").assertTextEquals("جاري الاتصال...")
    }

    @Test
    fun connectedLabelIsArabic() {
        show(HomeUiState(phase = Phase.CONNECTED))
        rule.onNodeWithTag("status_label").assertTextEquals("متصل ومحمـي")
    }

    @Test
    fun countryNamesAreShownInArabic() {
        show(HomeUiState(phase = Phase.CONNECTED, relayCode = "GB"))
        rule.onNodeWithText(Countries.nameAr("GB")).assertExists()
    }

    @Test
    fun layoutIsRightToLeft() {
        var direction = LayoutDirection.Ltr
        rule.setContent {
            CapjiTheme {
                direction = LocalLayoutDirection.current
            }
        }
        rule.advance()
        assertEquals(LayoutDirection.Rtl, direction)
    }
}
