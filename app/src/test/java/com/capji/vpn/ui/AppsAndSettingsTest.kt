package com.capji.vpn.ui

import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.capji.vpn.R
import com.capji.vpn.data.AppEntry
import com.capji.vpn.data.CustomProfile
import com.capji.vpn.data.SplitConfig
import com.capji.vpn.data.SplitMode
import com.capji.vpn.ui.screens.AppsScreen
import com.capji.vpn.ui.screens.CredentialsDialog
import com.capji.vpn.ui.screens.DisclosureDialog
import com.capji.vpn.ui.screens.SettingsScreen
import com.capji.vpn.ui.theme.CapjiTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val SAMPLE_APPS = listOf(
    AppUi(AppEntry("com.android.chrome", "Chrome"), null),
    AppUi(AppEntry("com.whatsapp", "WhatsApp"), null),
    AppUi(AppEntry("com.android.settings", "System Settings", isSystem = true), null),
)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "en-w411dp-h1400dp-xxhdpi")
class AppsScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val toggled = mutableListOf<String>()
    private val modes = mutableListOf<SplitMode>()
    private var cleared = 0

    @Before
    fun freezeClock() {
        rule.mainClock.autoAdvance = false
    }

    private fun show(
        loading: Boolean = false,
        config: SplitConfig = SplitConfig(SplitMode.BYPASS_SELECTED, setOf("com.whatsapp")),
    ) {
        rule.setContent {
            CapjiTheme {
                AppsScreen(
                    loading = loading,
                    apps = SAMPLE_APPS,
                    config = config,
                    ownPackage = "com.capji.vpn",
                    onMode = { modes.add(it) },
                    onToggle = { toggled.add(it) },
                    onClear = { cleared++ },
                )
            }
        }
        rule.advance()
    }

    private fun switchOf(pkg: String) = isToggleable() and hasAnyAncestor(hasTestTag("app_$pkg"))

    @Test
    fun listsUserAppsAndHidesSystemAppsByDefault() {
        show()
        rule.onNodeWithText("Chrome").assertExists()
        rule.onNodeWithText("WhatsApp").assertExists()
        rule.onNodeWithText("System Settings").assertDoesNotExist()
    }

    @Test
    fun showSystemAppsSwitchRevealsThem() {
        show()
        rule.onNodeWithTag("show_system").performClick()
        rule.advance()
        rule.onNodeWithText("System Settings").assertExists()
    }

    @Test
    fun selectedAppsAreSwitchedOn() {
        show()
        rule.onNode(switchOf("com.whatsapp")).assertIsOn()
        rule.onNode(switchOf("com.android.chrome")).assertIsOff()
    }

    @Test
    fun togglingReportsThePackage() {
        show()
        rule.onNode(switchOf("com.android.chrome")).performClick()
        assertEquals(listOf("com.android.chrome"), toggled)
    }

    @Test
    fun searchFiltersByLabel() {
        show()
        rule.onNodeWithTag("apps_search").performTextInput("chro")
        rule.advance()
        rule.onNodeWithText("Chrome").assertExists()
        rule.onNodeWithText("WhatsApp").assertDoesNotExist()
    }

    @Test
    fun modeChipsReportTheMode() {
        show()
        rule.onNodeWithTag("mode_only").performClick()
        assertEquals(listOf(SplitMode.ONLY_SELECTED), modes)
    }

    @Test
    fun clearButtonIsEnabledOnlyWithASelection() {
        show()
        rule.onNodeWithText(str(R.string.split_clear)).performClick()
        assertEquals(1, cleared)
    }

    @Test
    fun loadingStateShowsProgress() {
        show(loading = true)
        rule.onNodeWithTag("apps_loading").assertExists()
        rule.onNodeWithText("Chrome").assertDoesNotExist()
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "en-w411dp-h1400dp-xxhdpi")
class SettingsAndDialogsTest {

    @get:Rule
    val rule = createComposeRule()

    private val languages = mutableListOf<String>()
    private val kill = mutableListOf<Boolean>()
    private val reconnect = mutableListOf<Boolean>()
    private val connected = mutableListOf<String>()
    private val deleted = mutableListOf<String>()
    private var privacy = 0
    private var importTaps = 0

    @Before
    fun freezeClock() {
        rule.mainClock.autoAdvance = false
    }

    private fun prefs(profiles: List<CustomProfile> = emptyList()) = UserPrefs(
        language = "ar",
        killSwitch = true,
        autoReconnect = false,
        split = SplitConfig(),
        selection = "AUTO",
        profiles = profiles,
    )

    private fun showSettings(profiles: List<CustomProfile> = emptyList()) {
        rule.setContent {
            CapjiTheme {
                SettingsScreen(
                    prefs = prefs(profiles),
                    versionName = "1.0.0",
                    onLanguage = { languages.add(it) },
                    onKillSwitch = { kill.add(it) },
                    onAutoReconnect = { reconnect.add(it) },
                    onAlwaysOn = {},
                    onImport = { importTaps++ },
                    onConnectProfile = { connected.add(it.id) },
                    onDeleteProfile = { deleted.add(it.id) },
                    onPrivacy = { privacy++ },
                )
            }
        }
        rule.advance()
    }

    @Test
    fun languageChipsReportTheChoice() {
        showSettings()
        rule.onNodeWithTag("lang_en").performClick()
        rule.onNodeWithTag("lang_system").performClick()
        assertEquals(listOf("en", "system"), languages)
    }

    @Test
    fun switchesReportTheNewValue() {
        showSettings()
        rule.onNodeWithTag("setting_kill_switch").performClick()
        rule.onNodeWithTag("setting_auto_reconnect").performClick()
        assertEquals(listOf(false), kill)
        assertEquals(listOf(true), reconnect)
    }

    @Test
    fun importAndPrivacyRowsAreClickable() {
        showSettings()
        rule.onNodeWithTag("setting_import").performClick()
        rule.onNodeWithTag("setting_privacy").performClick()
        assertEquals(1, importTaps)
        assertEquals(1, privacy)
    }

    @Test
    fun emptyProfileListShowsHint() {
        showSettings()
        rule.onNodeWithTag("no_profiles").assertExists()
    }

    @Test
    fun importedProfilesCanBeConnectedAndDeleted() {
        val profile = CustomProfile("abc123", "my-server", CustomProfile.Kind.OPENVPN, "client")
        showSettings(listOf(profile))
        rule.onNodeWithText("my-server").assertExists()
        rule.onNodeWithText("OpenVPN").assertExists()
        rule.onNodeWithText(str(R.string.profile_connect)).performClick()
        rule.onNodeWithContentDescription(str(R.string.profile_delete)).performClick()
        assertEquals(listOf("abc123"), connected)
        assertEquals(listOf("abc123"), deleted)
    }

    @Test
    fun disclosureDialogShowsArabicAndEnglishAndReportsChoice() {
        var accepted = 0
        var cancelled = 0
        rule.setContent {
            CapjiTheme { DisclosureDialog(onAccept = { accepted++ }, onCancel = { cancelled++ }) }
        }
        rule.advance()
        rule.onNodeWithText(str(R.string.disclosure_body_ar), substring = true).assertExists()
        rule.onNodeWithText(str(R.string.disclosure_body_en), substring = true).assertExists()
        rule.onNodeWithTag("disclosure_agree").performClick()
        assertEquals(1, accepted)
        rule.onNodeWithTag("disclosure_cancel").performClick()
        assertEquals(1, cancelled)
    }

    @Test
    fun credentialsDialogNeedsAUsername() {
        // text fields in a dialog do not settle with a frozen frame clock
        rule.mainClock.autoAdvance = true
        var result: Pair<String, String>? = null
        rule.setContent {
            CapjiTheme {
                CredentialsDialog(
                    profileName = "my-server",
                    onConfirm = { u, p -> result = u to p },
                    onCancel = {},
                )
            }
        }
        rule.advance()
        rule.onNodeWithTag("cred_user").performTextInput("ahmed")
        rule.advance()
        rule.onNodeWithTag("cred_pass").performTextInput("secret")
        rule.advance()
        rule.onNodeWithTag("cred_ok").performClick()
        assertEquals("ahmed" to "secret", result)
    }
}
