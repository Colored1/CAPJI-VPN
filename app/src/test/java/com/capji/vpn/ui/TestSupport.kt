package com.capji.vpn.ui

import android.content.Context
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.test.core.app.ApplicationProvider
import com.capji.vpn.data.CountryDirectory
import com.capji.vpn.data.CountryGroup
import com.capji.vpn.data.TestData
import com.capji.vpn.data.VpnGateParser

/** String from the app resources in the locale configured by the test's @Config qualifiers. */
internal fun str(id: Int, vararg args: Any): String =
    ApplicationProvider.getApplicationContext<Context>().getString(id, *args)

/**
 * The screens contain infinite animations, so tests freeze the frame clock and advance it by hand.
 * One advance is enough to apply pending recompositions.
 */
internal fun ComposeContentTestRule.advance(ms: Long = 250) {
    mainClock.advanceTimeBy(ms)
}

internal fun sampleGroups(): List<CountryGroup> =
    CountryDirectory.groupByCountry(VpnGateParser.parse(TestData.csv).servers)
