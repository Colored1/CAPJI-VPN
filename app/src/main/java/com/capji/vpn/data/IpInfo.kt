package com.capji.vpn.data

/** Public IP address as seen from the internet, with its country. */
data class IpInfo(val ip: String, val countryName: String, val countryCode: String) {
    val flag: String get() = Countries.flag(countryCode)

    /** Plain-text services (api.ipify.org, icanhazip.com) only know the address. */
    val hasCountry: Boolean get() = countryCode.length == 2
}

/** Parsers for the two supported geolocation endpoints (ipwho.is, then ipapi.co as fallback). */
object IpInfoParser {

    const val PRIMARY_URL = "https://ipwho.is/"
    const val FALLBACK_URL = "https://ipapi.co/json/"

    /** `{"ip":"1.2.3.4","success":true,"country":"Japan","country_code":"JP", ...}` */
    fun parseIpWho(json: String): IpInfo? {
        if (JsonLite.bool(json, "success") == false) return null
        val ip = JsonLite.string(json, "ip") ?: return null
        val code = JsonLite.string(json, "country_code") ?: return null
        val name = JsonLite.string(json, "country") ?: code
        return IpInfo(ip, name, code.uppercase())
    }

    /** A bare address as returned by api.ipify.org or icanhazip.com; the country is unknown. */
    fun parsePlainIp(text: String): IpInfo? {
        val ip = text.trim()
        if (ip.isEmpty() || ip.length > 45) return null
        val v4 = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""").matchEntire(ip)
        if (v4 != null) {
            return if (v4.groupValues.drop(1).all { it.toInt() in 0..255 }) IpInfo(ip, "", "") else null
        }
        val v6 = ip.contains(':') && ip.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' || it == ':' || it == '.' }
        return if (v6) IpInfo(ip, "", "") else null
    }

    /** `{"ip":"1.2.3.4","country_name":"Japan","country_code":"JP", ...}` or `{"error":true,...}` */
    fun parseIpApi(json: String): IpInfo? {
        if (JsonLite.bool(json, "error") == true) return null
        val ip = JsonLite.string(json, "ip") ?: return null
        val code = JsonLite.string(json, "country_code") ?: JsonLite.string(json, "country") ?: return null
        val name = JsonLite.string(json, "country_name") ?: code
        return IpInfo(ip, name, code.uppercase())
    }
}

/** Minimal extraction of top-level scalar values from flat JSON (enough for the two IP APIs). */
object JsonLite {

    fun string(json: String, key: String): String? {
        val match = Regex("\"" + Regex.escape(key) + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(json)
            ?: return null
        return unescape(match.groupValues[1])
    }

    fun bool(json: String, key: String): Boolean? {
        val match = Regex("\"" + Regex.escape(key) + "\"\\s*:\\s*(true|false)").find(json) ?: return null
        return match.groupValues[1] == "true"
    }

    private fun unescape(s: String): String {
        if (!s.contains('\\')) return s
        val sb = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c != '\\' || i + 1 >= s.length) {
                sb.append(c)
                i++
                continue
            }
            when (val n = s[i + 1]) {
                'n' -> sb.append('\n')
                't' -> sb.append('\t')
                'r' -> sb.append('\r')
                'b' -> sb.append('\b')
                'f' -> sb.append('\u000C')
                'u' -> {
                    val hex = if (i + 6 <= s.length) s.substring(i + 2, i + 6) else ""
                    val code = hex.toIntOrNull(16)
                    if (code != null) {
                        sb.append(code.toChar())
                        i += 6
                        continue
                    }
                    sb.append('u')
                }
                else -> sb.append(n) // \" \\ \/
            }
            i += 2
        }
        return sb.toString()
    }
}
