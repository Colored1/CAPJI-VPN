package com.capji.vpn.data

import java.util.Base64

/** Shared fixtures: a small, realistic VPNGate CSV answer. */
object TestData {
    val sampleOvpn = """
        client
        dev tun
        proto tcp
        remote 219.100.37.1 443
        cipher AES-128-CBC
        auth SHA1
        resolv-retry infinite
        nobind
        <ca>
        -----BEGIN CERTIFICATE-----
        MIIDtest
        -----END CERTIFICATE-----
        </ca>
    """.trimIndent()

    fun b64(text: String): String = Base64.getEncoder().encodeToString(text.toByteArray())

    fun row(
        host: String, ip: String, score: Long, ping: String, speed: Long,
        countryLong: String, code: String, sessions: Int = 5,
        config: String = b64(sampleOvpn),
    ) = "$host,$ip,$score,$ping,$speed,$countryLong,$code,$sessions,1000,500,99999,2weeks,Operator,${b64("hi")},$config"

    val csv: String = listOf(
        "*vpn_servers",
        "#HostName,IP,Score,Ping,Speed,CountryLong,CountryShort,NumVpnSessions,Uptime,TotalUsers,TotalTraffic,LogType,Operator,Message,OpenVPN_ConfigData_Base64",
        row("jp1", "1.1.1.1", 5000, "20", 90_000_000, "Japan", "JP"),
        row("jp2", "1.1.1.2", 3000, "35", 50_000_000, "Japan", "JP"),
        row("jp3", "1.1.1.3", 4000, "-", 70_000_000, "Japan", "JP"),
        row("gb1", "2.2.2.1", 4500, "80", 40_000_000, "United Kingdom", "GB"),
        row("gb2", "2.2.2.2", 2500, "90", 30_000_000, "United Kingdom", "GB"),
        row("us1", "3.3.3.1", 6000, "150", 100_000_000, "United States", "US"),
        row("kr1", "4.4.4.1", 3500, "45", 60_000_000, "Korea Republic of", "KR"),
        row("de1", "5.5.5.1", 3600, "30", 55_000_000, "Germany", "DE"),
        "broken,row,only",
        row("bad1", "6.6.6.1", 1, "10", 1, "Nowhere", "XYZ"),
        row("bad2", "6.6.6.2", 1, "10", 1, "Nowhere", "ZZ", config = "%%%not-base64%%%"),
        "*",
    ).joinToString("\r\n")
}
