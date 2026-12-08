package com.capji.vpn.data

/** Recognises and validates user-supplied profile files (.ovpn or WireGuard .conf). */
object ProfileImporter {

    sealed interface Result {
        data class Ok(val profile: CustomProfile, val needsCredentials: Boolean) : Result
        data class Invalid(val reason: Reason) : Result
    }

    enum class Reason { EMPTY, UNSUPPORTED_FORMAT, TOO_LARGE, WIREGUARD_INCOMPLETE }

    const val MAX_BYTES = 256 * 1024

    fun detectKind(text: String): CustomProfile.Kind? {
        val lower = text.lowercase()
        val isWireGuard = lower.contains("[interface]") && lower.contains("[peer]")
        if (isWireGuard) return CustomProfile.Kind.WIREGUARD
        val lines = text.lineSequence().map { it.trim() }.toList()
        val hasRemote = lines.any { it.startsWith("remote ") || it.startsWith("remote\t") }
        val hasOpenVpnMarker = lines.any {
            it == "client" || it == "tls-client" || it.startsWith("dev ") || it.startsWith("proto ")
        }
        return if (hasRemote && hasOpenVpnMarker) CustomProfile.Kind.OPENVPN else null
    }

    fun parse(fileName: String, text: String, id: String): Result {
        if (text.isBlank()) return Result.Invalid(Reason.EMPTY)
        if (text.length > MAX_BYTES) return Result.Invalid(Reason.TOO_LARGE)
        val normalized = text.replace("\r\n", "\n").replace('\r', '\n')
        return when (detectKind(normalized)) {
            CustomProfile.Kind.WIREGUARD -> {
                val ok = hasWireGuardEssentials(normalized)
                if (!ok) Result.Invalid(Reason.WIREGUARD_INCOMPLETE)
                else Result.Ok(CustomProfile(id, displayName(fileName), CustomProfile.Kind.WIREGUARD, normalized), false)
            }
            CustomProfile.Kind.OPENVPN ->
                Result.Ok(
                    CustomProfile(id, displayName(fileName), CustomProfile.Kind.OPENVPN, normalized),
                    needsCredentials = requiresCredentials(normalized),
                )
            null -> Result.Invalid(Reason.UNSUPPORTED_FORMAT)
        }
    }

    /** `auth-user-pass` without a file argument means the user must type a username/password. */
    fun requiresCredentials(ovpn: String): Boolean =
        ovpn.lineSequence().map { it.trim() }.any { it == "auth-user-pass" }

    private fun hasWireGuardEssentials(text: String): Boolean {
        val keys = text.lineSequence().map { it.substringBefore('=').trim().lowercase() }.toSet()
        return "privatekey" in keys && "publickey" in keys && "endpoint" in keys
    }

    /** "my server.ovpn" -> "my server" */
    fun displayName(fileName: String): String {
        val base = fileName.substringAfterLast('/').substringBeforeLast('.', fileName.substringAfterLast('/'))
        return base.ifBlank { "Custom profile" }
    }

    /**
     * Adds the split-tunneling lists to a WireGuard config (wg-quick-android keys),
     * replacing any existing ones in the [Interface] section.
     */
    fun applyWireGuardSplit(conf: String, plan: SplitPlan): String {
        if (plan.packages.isEmpty()) return conf
        val key = if (plan.areDisallowed) "ExcludedApplications" else "IncludedApplications"
        val out = ArrayList<String>()
        var inInterface = false
        var inserted = false
        for (line in conf.lines()) {
            val t = line.trim()
            val lower = t.lowercase()
            if (lower == "[interface]") {
                inInterface = true
                out.add(line)
                continue
            }
            if (t.startsWith("[") && lower != "[interface]") inInterface = false
            if (inInterface && (lower.startsWith("excludedapplications") || lower.startsWith("includedapplications"))) continue
            out.add(line)
            if (inInterface && !inserted && lower.startsWith("privatekey")) {
                out.add("$key = ${plan.packages.sorted().joinToString(", ")}")
                inserted = true
            }
        }
        if (!inserted) {
            val idx = out.indexOfFirst { it.trim().lowercase() == "[interface]" }
            if (idx >= 0) out.add(idx + 1, "$key = ${plan.packages.sorted().joinToString(", ")}")
        }
        return out.joinToString("\n")
    }
}
