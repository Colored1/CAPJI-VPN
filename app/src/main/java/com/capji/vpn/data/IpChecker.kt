package com.capji.vpn.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull

/** One public-IP service and how to read its answer. */
class IpEndpoint(val name: String, val url: String, val parse: (String) -> IpInfo?)

object IpEndpoints {
    /** Services with a country first, then plain-text services that only return the address. */
    val DEFAULT = listOf(
        IpEndpoint("ipwho.is", IpInfoParser.PRIMARY_URL, IpInfoParser::parseIpWho),
        IpEndpoint("ipapi.co", IpInfoParser.FALLBACK_URL, IpInfoParser::parseIpApi),
        IpEndpoint("ipify", "https://api.ipify.org/", IpInfoParser::parsePlainIp),
        IpEndpoint("icanhazip", "https://icanhazip.com/", IpInfoParser::parsePlainIp),
    )
}

/**
 * Finds the current public IP with several services at once (hedged), each limited to
 * [perEndpointTimeoutMs], and never takes longer than [overallTimeoutMs] in total,
 * so the UI spinner can always stop.
 */
class IpChecker(
    private val fetch: (url: String, timeoutMs: Int) -> String,
    private val endpoints: List<IpEndpoint> = IpEndpoints.DEFAULT,
    private val perEndpointTimeoutMs: Int = 5_000,
    private val staggerMs: Long = 1_200,
    private val overallTimeoutMs: Long = 9_000,
) {
    suspend fun check(): IpInfo? =
        withTimeoutOrNull(overallTimeoutMs) {
            raceFirst(endpoints, staggerMs) { endpoint ->
                runInterruptible(Dispatchers.IO) {
                    endpoint.parse(fetch(endpoint.url, perEndpointTimeoutMs))
                }
            }?.second
        }
}
