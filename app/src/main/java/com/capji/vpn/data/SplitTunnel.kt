package com.capji.vpn.data

/** An installed, launchable app shown in the split-tunneling list. */
data class AppEntry(
    val packageName: String,
    val label: String,
    val isSystem: Boolean = false,
)

/**
 * BYPASS_SELECTED: every app uses the VPN except the selected ones (addDisallowedApplication).
 * ONLY_SELECTED: only the selected apps use the VPN (addAllowedApplication).
 */
enum class SplitMode { BYPASS_SELECTED, ONLY_SELECTED }

data class SplitConfig(
    val mode: SplitMode = SplitMode.BYPASS_SELECTED,
    val packages: Set<String> = emptySet(),
)

/** What to hand to the VPN engine. */
data class SplitPlan(val packages: Set<String>, val areDisallowed: Boolean)

object SplitTunnel {

    /**
     * Resolves the configuration into an engine plan.
     * - The app itself is never bypassed, and is always allowed in ONLY_SELECTED mode, otherwise the
     *   public-IP verification would not go through the tunnel.
     * - ONLY_SELECTED with nothing selected falls back to "all apps" (an empty allow list would
     *   otherwise route nothing but this app).
     */
    fun plan(config: SplitConfig, ownPackage: String): SplitPlan {
        val selected = config.packages.filter { it.isNotBlank() }.toSet()
        return when (config.mode) {
            SplitMode.BYPASS_SELECTED ->
                SplitPlan(selected - ownPackage, areDisallowed = true)
            SplitMode.ONLY_SELECTED ->
                if (selected.isEmpty()) SplitPlan(emptySet(), areDisallowed = true)
                else SplitPlan(selected + ownPackage, areDisallowed = false)
        }
    }

    /** Human summary for the dashboard tile. */
    fun summaryCount(config: SplitConfig, ownPackage: String): Int =
        config.packages.count { it != ownPackage && it.isNotBlank() }

    /**
     * Filters the app list: own app is hidden, system apps only when requested,
     * and the query matches label or package name (case-insensitive, Arabic-normalised).
     */
    fun filterApps(
        apps: List<AppEntry>,
        query: String,
        ownPackage: String,
        includeSystem: Boolean = false,
    ): List<AppEntry> {
        val q = CountryDirectory.normalize(query)
        return apps.asSequence()
            .filter { it.packageName != ownPackage }
            .filter { includeSystem || !it.isSystem }
            .filter {
                q.isEmpty() ||
                    CountryDirectory.normalize(it.label).contains(q) ||
                    it.packageName.lowercase().contains(q)
            }
            .sortedBy { CountryDirectory.normalize(it.label) }
            .toList()
    }

    fun toggle(config: SplitConfig, packageName: String): SplitConfig {
        val next = if (packageName in config.packages) config.packages - packageName
        else config.packages + packageName
        return config.copy(packages = next)
    }
}
