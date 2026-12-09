package com.capji.vpn.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.capji.vpn.R
import com.capji.vpn.data.Countries
import com.capji.vpn.data.CountryGroup
import com.capji.vpn.data.ServerRepository
import com.capji.vpn.ui.screens.CountryScreen
import com.capji.vpn.ui.theme.CapjiTheme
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
class CountryScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val picked = mutableListOf<String>()
    private var autoPicks = 0
    private var refreshes = 0

    @Before
    fun freezeClock() {
        rule.mainClock.autoAdvance = false
    }

    private fun show(
        groups: List<CountryGroup> = sampleGroups(),
        status: ServerRepository.Status = ServerRepository.Status.Ready(ServerRepository.Origin.LIVE),
        selection: String = "AUTO",
    ) {
        rule.setContent {
            CapjiTheme {
                CountryScreen(
                    groups = groups,
                    status = status,
                    selection = selection,
                    onSelectAuto = { autoPicks++ },
                    onSelectCountry = { picked.add(it.code) },
                    onRefresh = { refreshes++ },
                )
            }
        }
        rule.advance()
    }

    private fun search(text: String) {
        rule.onNodeWithTag("country_search").performTextInput(text)
        rule.advance()
    }

    @Test
    fun listsEveryCountryWithItsServerCountAndAPinnedAutoCard() {
        show()
        rule.onNodeWithTag("auto_country").assertExists()
        for (code in listOf("JP", "GB", "US", "KR", "DE")) {
            rule.onNodeWithTag("country_$code").assertExists()
        }
        rule.onNodeWithTag("count_JP", useUnmergedTree = true).assertTextEquals(str(R.string.servers_count, 3))
        rule.onNodeWithTag("count_GB", useUnmergedTree = true).assertTextEquals(str(R.string.servers_count, 2))
        rule.onNodeWithText(str(R.string.smart_auto_title)).assertExists()
    }

    @Test
    fun cardShowsBothLanguagesAndPing() {
        show()
        rule.onNodeWithText(Countries.nameEn("JP")).assertExists()
        rule.onNodeWithText(Countries.nameAr("JP")).assertExists()
        // JP's best server pings at 20 ms -> excellent signal
        rule.onNodeWithText("20 ms").assertExists()
        // JP 20 ms, DE 30 ms, KR 45 ms -> excellent; GB 80 ms -> good; US 150 ms -> fair
        rule.onAllNodesWithTag("signal_EXCELLENT", useUnmergedTree = true).assertCountEquals(3)
        rule.onAllNodesWithTag("signal_GOOD", useUnmergedTree = true).assertCountEquals(1)
        rule.onAllNodesWithTag("signal_FAIR", useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun englishSearchFindsUnitedKingdom() {
        show()
        search("United Kingdom")
        rule.onNodeWithTag("country_GB").assertExists()
        rule.onNodeWithTag("country_JP").assertDoesNotExist()
        rule.onNodeWithTag("auto_country").assertDoesNotExist()
    }

    @Test
    fun arabicSearchFindsUnitedKingdom() {
        show()
        search("بريطانيا")
        rule.onNodeWithTag("country_GB").assertExists()
        rule.onNodeWithTag("country_JP").assertDoesNotExist()
        rule.onNodeWithTag("country_US").assertDoesNotExist()
    }

    @Test
    fun arabicSearchIgnoresAlefForms() {
        show()
        search("امريكا")
        rule.onNodeWithTag("country_US").assertExists()
        rule.onNodeWithTag("country_JP").assertDoesNotExist()
    }

    @Test
    fun searchWithoutMatchesShowsMessage() {
        show()
        search("zzzz")
        rule.onNodeWithTag("no_results").assertExists()
        rule.onNodeWithTag("country_JP").assertDoesNotExist()
    }

    @Test
    fun tappingACountryReportsIt() {
        show()
        rule.onNodeWithTag("country_JP").performClick()
        assertEquals(listOf("JP"), picked)
    }

    @Test
    fun tappingAutoReportsIt() {
        show()
        rule.onNodeWithTag("auto_country").performClick()
        assertEquals(1, autoPicks)
    }

    @Test
    fun loadingStateWhileNoServersYet() {
        show(groups = emptyList(), status = ServerRepository.Status.Loading)
        rule.onNodeWithText(str(R.string.loading_servers)).assertExists()
    }

    @Test
    fun networkErrorOffersRetry() {
        show(groups = emptyList(), status = ServerRepository.Status.Error(ServerRepository.Reason.NETWORK))
        rule.onNodeWithTag("servers_error").assertExists()
        rule.onNodeWithText(str(R.string.servers_network_error)).assertExists()
        rule.onNodeWithText(str(R.string.retry)).performClick()
        assertEquals(1, refreshes)
    }

    @Test
    fun emptyListErrorHasItsOwnMessage() {
        show(groups = emptyList(), status = ServerRepository.Status.Error(ServerRepository.Reason.EMPTY_LIST))
        rule.onNodeWithText(str(R.string.servers_empty_error)).assertExists()
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ar-w411dp-h1400dp-xxhdpi")
class CountryScreenArabicTest {

    @get:Rule
    val rule = createComposeRule()

    @Before
    fun freezeClock() {
        rule.mainClock.autoAdvance = false
    }

    @Test
    fun arabicUiShowsAutoCardAndServerCountInArabic() {
        rule.setContent {
            CapjiTheme {
                CountryScreen(
                    groups = sampleGroups(),
                    status = ServerRepository.Status.Ready(ServerRepository.Origin.LIVE),
                    selection = "AUTO",
                    onSelectAuto = {},
                    onSelectCountry = {},
                    onRefresh = {},
                )
            }
        }
        rule.advance()
        rule.onNodeWithText("أسرع دولة تلقائياً").assertExists()
        rule.onNodeWithTag("count_JP", useUnmergedTree = true).assertTextEquals(str(R.string.servers_count, 3))
        rule.onNodeWithText(Countries.nameAr("JP")).assertExists()
    }
}
