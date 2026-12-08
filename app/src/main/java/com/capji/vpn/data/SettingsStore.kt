package com.capji.vpn.data

import android.content.Context
import android.content.SharedPreferences

/** Persistent user settings (plain SharedPreferences, private to the app). No account, no analytics. */
class SettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** "ar", "en" or "system". Arabic is the default. */
    var language: String
        get() = prefs.getString(K_LANG, LANG_AR) ?: LANG_AR
        set(v) = prefs.edit().putString(K_LANG, v).apply()

    var killSwitch: Boolean
        get() = prefs.getBoolean(K_KILL, true)
        set(v) = prefs.edit().putBoolean(K_KILL, v).apply()

    var autoReconnect: Boolean
        get() = prefs.getBoolean(K_RECONNECT, true)
        set(v) = prefs.edit().putBoolean(K_RECONNECT, v).apply()

    var splitConfig: SplitConfig
        get() = SplitConfig(
            mode = runCatching { SplitMode.valueOf(prefs.getString(K_SPLIT_MODE, "") ?: "") }
                .getOrDefault(SplitMode.BYPASS_SELECTED),
            packages = prefs.getStringSet(K_SPLIT_PKGS, emptySet())?.toSet() ?: emptySet(),
        )
        set(v) = prefs.edit()
            .putString(K_SPLIT_MODE, v.mode.name)
            .putStringSet(K_SPLIT_PKGS, v.packages.toSet())
            .apply()

    /** The bilingual prominent disclosure was shown and accepted. */
    var disclosureAccepted: Boolean
        get() = prefs.getBoolean(K_DISCLOSURE, false)
        set(v) = prefs.edit().putBoolean(K_DISCLOSURE, v).apply()

    /** [SEL_AUTO], an ISO country code, or "custom:<profile id>". */
    var selection: String
        get() = prefs.getString(K_SELECTION, SEL_AUTO) ?: SEL_AUTO
        set(v) = prefs.edit().putString(K_SELECTION, v).apply()

    /** Last successful connection, used to restore the dashboard after the app process restarts. */
    var lastCountry: String
        get() = prefs.getString(K_LAST_COUNTRY, "") ?: ""
        set(v) = prefs.edit().putString(K_LAST_COUNTRY, v).apply()

    var lastServerIp: String
        get() = prefs.getString(K_LAST_IP, "") ?: ""
        set(v) = prefs.edit().putString(K_LAST_IP, v).apply()

    /** Optional https URL of the user's own server feed (VPNGate CSV format), tried before the defaults. */
    var customFeedUrl: String
        get() = prefs.getString(K_FEED, "") ?: ""
        set(v) = prefs.edit().putString(K_FEED, v).apply()

    // ---- custom profiles -------------------------------------------------------------------

    fun customProfiles(): List<CustomProfile> {
        val ids = prefs.getStringSet(K_PROFILE_IDS, emptySet()) ?: emptySet()
        return ids.sorted().mapNotNull { id ->
            val content = prefs.getString("p_${id}_content", null) ?: return@mapNotNull null
            val kind = runCatching { CustomProfile.Kind.valueOf(prefs.getString("p_${id}_kind", "") ?: "") }
                .getOrNull() ?: return@mapNotNull null
            CustomProfile(
                id = id,
                name = prefs.getString("p_${id}_name", id) ?: id,
                kind = kind,
                content = content,
                username = prefs.getString("p_${id}_user", "") ?: "",
                password = prefs.getString("p_${id}_pass", "") ?: "",
            )
        }
    }

    fun customProfile(id: String): CustomProfile? = customProfiles().firstOrNull { it.id == id }

    fun saveCustomProfile(p: CustomProfile) {
        val ids = (prefs.getStringSet(K_PROFILE_IDS, emptySet()) ?: emptySet()).toMutableSet()
        ids.add(p.id)
        prefs.edit()
            .putStringSet(K_PROFILE_IDS, ids)
            .putString("p_${p.id}_name", p.name)
            .putString("p_${p.id}_kind", p.kind.name)
            .putString("p_${p.id}_content", p.content)
            .putString("p_${p.id}_user", p.username)
            .putString("p_${p.id}_pass", p.password)
            .apply()
    }

    fun deleteCustomProfile(id: String) {
        val ids = (prefs.getStringSet(K_PROFILE_IDS, emptySet()) ?: emptySet()).toMutableSet()
        ids.remove(id)
        prefs.edit()
            .putStringSet(K_PROFILE_IDS, ids)
            .remove("p_${id}_name").remove("p_${id}_kind").remove("p_${id}_content")
            .remove("p_${id}_user").remove("p_${id}_pass")
            .apply()
        if (selection == customSelection(id)) selection = SEL_AUTO
    }

    companion object {
        const val FILE = "capji_settings"
        const val LANG_AR = "ar"
        const val LANG_EN = "en"
        const val LANG_SYSTEM = "system"
        const val SEL_AUTO = "AUTO"
        const val CUSTOM_PREFIX = "custom:"

        private const val K_LANG = "lang"
        private const val K_KILL = "kill_switch"
        private const val K_RECONNECT = "auto_reconnect"
        private const val K_SPLIT_MODE = "split_mode"
        private const val K_SPLIT_PKGS = "split_pkgs"
        private const val K_SELECTION = "selection"
        private const val K_LAST_COUNTRY = "last_country"
        private const val K_LAST_IP = "last_server_ip"
        private const val K_FEED = "custom_feed_url"
        private const val K_PROFILE_IDS = "profile_ids"
        private const val K_DISCLOSURE = "disclosure_accepted"

        fun customSelection(id: String) = CUSTOM_PREFIX + id
    }
}
