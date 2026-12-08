package com.capji.vpn.data

/**
 * Parser for the VPNGate "iphone" API (https://www.vpngate.net/api/iphone/).
 *
 * Format (CSV):
 * ```
 * *vpn_servers
 * #HostName,IP,Score,Ping,Speed,CountryLong,CountryShort,NumVpnSessions,Uptime,TotalUsers,TotalTraffic,LogType,Operator,Message,OpenVPN_ConfigData_Base64
 * host,1.2.3.4,1234,12,98765432,Japan,JP,10,...,<base64 .ovpn>
 * *
 * ```
 */
object VpnGateParser {

    data class Result(val servers: List<VpnServer>, val skippedRows: Int)

    private const val MIN_COLUMNS = 15

    fun parse(csv: String): Result {
        val servers = ArrayList<VpnServer>()
        var skipped = 0
        for (rawLine in csv.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("*") || line.startsWith("#")) continue
            val server = parseRow(line)
            if (server == null) skipped++ else servers.add(server)
        }
        return Result(servers, skipped)
    }

    /** Parses one data row; returns null for malformed rows. */
    fun parseRow(line: String): VpnServer? {
        val cols = line.split(',')
        if (cols.size < MIN_COLUMNS) return null

        val countryCode = cols[6].trim().uppercase()
        if (countryCode.length != 2 || !countryCode.all { it in 'A'..'Z' }) return null

        val config = decodeConfig(cols.last()) ?: return null

        val ip = cols[1].trim()
        if (ip.isEmpty()) return null

        return VpnServer(
            hostName = cols[0].trim(),
            ip = ip,
            score = cols[2].trim().toLongOrNull() ?: 0L,
            pingMs = cols[3].trim().toIntOrNull() ?: VpnServer.UNKNOWN_PING,
            speedBps = cols[4].trim().toLongOrNull() ?: 0L,
            countryLong = cols[5].trim(),
            countryCode = countryCode,
            sessions = cols[7].trim().toIntOrNull() ?: 0,
            ovpnConfig = config,
        )
    }

    /** Decodes the Base64 OpenVPN configuration and checks it really looks like an .ovpn file. */
    fun decodeConfig(base64: String): String? {
        val text = Base64Lite.decodeToString(base64.trim()) ?: return null
        return if (looksLikeOpenVpn(text)) text.replace("\r\n", "\n") else null
    }

    fun looksLikeOpenVpn(text: String): Boolean {
        if (text.isBlank()) return false
        val lines = text.lineSequence().map { it.trim() }
        return lines.any { it.startsWith("remote ") || it.startsWith("remote\t") } &&
            text.contains("client")
    }
}
