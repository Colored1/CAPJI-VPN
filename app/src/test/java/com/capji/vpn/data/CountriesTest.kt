package com.capji.vpn.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CountriesTest {

    private val groups = CountryDirectory.groupByCountry(VpnGateParser.parse(TestData.csv).servers)

    private fun codes(list: List<CountryGroup>) = list.map { it.code }

    @Test
    fun isoToFlagMapping() {
        assertEquals("🇬🇧", Countries.flag("GB"))
        assertEquals("🇯🇵", Countries.flag("jp")) // case-insensitive
        assertEquals("🇺🇸", Countries.flag("US"))
        assertEquals("🇸🇬", Countries.flag("SG"))
        assertEquals("🇩🇪", Countries.flag("DE"))
        assertEquals("🇳🇱", Countries.flag("NL"))
    }

    @Test
    fun invalidIsoGivesGlobe() {
        assertEquals("🌐", Countries.flag(""))
        assertEquals("🌐", Countries.flag("X"))
        assertEquals("🌐", Countries.flag("12"))
    }

    @Test
    fun everyKnownCountryHasBothNamesAndAFlag() {
        for (code in Countries.knownCodes) {
            assertTrue(code, Countries.nameEn(code).isNotBlank())
            assertTrue(code, Countries.nameAr(code).isNotBlank())
            assertEquals(code, 4, Countries.flag(code).length) // two surrogate pairs
        }
    }

    @Test
    fun names() {
        assertEquals("United Kingdom", Countries.nameEn("GB"))
        assertEquals("المملكة المتحدة", Countries.nameAr("GB"))
        assertEquals("اليابان", Countries.nameAr("JP"))
        assertEquals("Fallbackland", Countries.nameEn("ZZ", "Fallbackland"))
    }

    @Test
    fun groupsServersByCountryCode() {
        assertEquals(setOf("JP", "GB", "US", "KR", "DE"), codes(groups).toSet())
        assertEquals(3, groups.first { it.code == "JP" }.serverCount)
        assertEquals(2, groups.first { it.code == "GB" }.serverCount)
        assertEquals(8, groups.sumOf { it.serverCount })
    }

    @Test
    fun groupsAreOrderedByServerCount() {
        assertEquals("JP", groups[0].code)
        assertEquals("GB", groups[1].code)
    }

    @Test
    fun serversInsideACountryAreBestFirst() {
        assertEquals(listOf("jp1", "jp3", "jp2"), groups.first { it.code == "JP" }.servers.map { it.hostName })
    }

    @Test
    fun groupStats() {
        val jp = groups.first { it.code == "JP" }
        assertEquals(20, jp.bestPingMs)
        assertEquals(90.0, jp.topSpeedMbps, 0.001)
        assertEquals("اليابان", jp.displayName(arabic = true))
        assertEquals("Japan", jp.displayName(arabic = false))
    }

    @Test
    fun searchEnglishNames() {
        assertEquals(listOf("GB"), codes(CountryDirectory.filter(groups, "united king")))
        assertEquals(listOf("JP"), codes(CountryDirectory.filter(groups, "JAPAN")))
        assertEquals(listOf("KR"), codes(CountryDirectory.filter(groups, "korea")))
        assertEquals(listOf("DE"), codes(CountryDirectory.filter(groups, "germ")))
    }

    @Test
    fun searchArabicNamesAndAliases() {
        assertEquals("GB", codes(CountryDirectory.filter(groups, "بريطانيا")).first())
        assertEquals(listOf("GB"), codes(CountryDirectory.filter(groups, "المملكة المتحدة")))
        assertEquals(listOf("JP"), codes(CountryDirectory.filter(groups, "اليابان")))
        assertEquals(listOf("JP"), codes(CountryDirectory.filter(groups, "يابان")))
        assertEquals(listOf("KR"), codes(CountryDirectory.filter(groups, "كوريا")))
        assertEquals(listOf("DE"), codes(CountryDirectory.filter(groups, "المانيا"))) // without hamza
        assertEquals(listOf("DE"), codes(CountryDirectory.filter(groups, "ألمانيا")))
    }

    @Test
    fun searchAmericaSpellings() {
        assertEquals(listOf("US"), codes(CountryDirectory.filter(groups, "امريكا")))
        assertEquals(listOf("US"), codes(CountryDirectory.filter(groups, "أمريكا")))
        assertEquals(listOf("US"), codes(CountryDirectory.filter(groups, "usa")))
        assertEquals(listOf("US"), codes(CountryDirectory.filter(groups, "الولايات")))
    }

    @Test
    fun searchByIsoAndAliasRanksExactFirst() {
        assertEquals("GB", codes(CountryDirectory.filter(groups, "uk")).first())
        assertEquals(listOf("JP"), codes(CountryDirectory.filter(groups, "jp")))
    }

    @Test
    fun blankQueryReturnsEverythingAndNoMatchReturnsNothing() {
        assertEquals(groups, CountryDirectory.filter(groups, "   "))
        assertTrue(CountryDirectory.filter(groups, "atlantis").isEmpty())
    }

    @Test
    fun normalizeStripsDiacriticsAndUnifiesLetters() {
        assertEquals("امريكا", CountryDirectory.normalize("أَمْرِيكَا"))
        assertEquals("مصر", CountryDirectory.normalize("  مصر  "))
        assertEquals("ماليزيه", CountryDirectory.normalize("ماليزية"))
        assertFalse(CountryDirectory.normalize("ــ").contains('ـ'))
    }

    @Test
    fun fastestQueueInterleavesCountriesAndRespectsSize() {
        val q = CountryDirectory.fastestQueue(groups, size = 5)
        assertEquals(5, q.size)
        // First round: one relay per country before any country appears twice.
        assertEquals(5, q.take(5).map { it.countryCode }.toSet().size)
        assertEquals(q.size, q.map { it.ip }.toSet().size)
    }

    @Test
    fun qualityPrefersFastLowLatencyRelays() {
        val fast = VpnGateParser.parse(TestData.csv).servers.first { it.hostName == "jp1" }
        val slow = VpnGateParser.parse(TestData.csv).servers.first { it.hostName == "gb2" }
        assertTrue(CountryDirectory.quality(fast) > CountryDirectory.quality(slow))
    }
}
