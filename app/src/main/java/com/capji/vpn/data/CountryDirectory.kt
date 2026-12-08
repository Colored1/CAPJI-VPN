package com.capji.vpn.data

/** All relays of one country, best first. */
data class CountryGroup(
    val code: String,
    val nameEn: String,
    val nameAr: String,
    val servers: List<VpnServer>,
) {
    val flag: String get() = Countries.flag(code)
    val serverCount: Int get() = servers.size

    /** Lowest known ping among the servers, or [VpnServer.UNKNOWN_PING]. */
    val bestPingMs: Int
        get() = servers.filter { it.hasPing }.minOfOrNull { it.pingMs } ?: VpnServer.UNKNOWN_PING

    val topSpeedMbps: Double get() = servers.maxOfOrNull { it.speedMbps } ?: 0.0

    fun displayName(arabic: Boolean): String = if (arabic) nameAr else nameEn
}

object CountryDirectory {

    /** Best server first: VPNGate score, then lower ping, then faster line. */
    val serverComparator: Comparator<VpnServer> =
        compareByDescending<VpnServer> { it.score }
            .thenBy { if (it.hasPing) it.pingMs else Int.MAX_VALUE }
            .thenByDescending { it.speedBps }

    /** Groups relays by ISO country code; groups are ordered by server count, then by best ping. */
    fun groupByCountry(servers: List<VpnServer>): List<CountryGroup> =
        servers.groupBy { it.countryCode.uppercase() }
            .map { (code, list) ->
                val sorted = list.sortedWith(serverComparator)
                CountryGroup(
                    code = code,
                    nameEn = Countries.nameEn(code, sorted.first().countryLong),
                    nameAr = Countries.nameAr(code, sorted.first().countryLong),
                    servers = sorted,
                )
            }
            .sortedWith(
                compareByDescending<CountryGroup> { it.serverCount }
                    .thenBy { if (it.bestPingMs >= 0) it.bestPingMs else Int.MAX_VALUE }
                    .thenBy { it.nameEn },
            )

    /** Quality metric for "fastest": throughput discounted by latency. */
    fun quality(server: VpnServer): Double {
        val ping = if (server.hasPing) server.pingMs else 300
        return server.speedMbps / (1.0 + ping / 100.0)
    }

    /**
     * Smart "fastest country" queue: the best relay of every country ranked by [quality],
     * interleaved so that consecutive attempts hit different countries/hosts.
     */
    fun fastestQueue(groups: List<CountryGroup>, size: Int = 8): List<VpnServer> {
        val perCountry = groups
            .map { g -> g.servers.sortedByDescending { quality(it) }.take(2) }
            .filter { it.isNotEmpty() }
            .sortedByDescending { quality(it.first()) }
        val result = ArrayList<VpnServer>()
        var round = 0
        while (result.size < size && perCountry.any { it.size > round }) {
            for (list in perCountry) {
                if (list.size > round && result.size < size) result.add(list[round])
            }
            round++
        }
        return result
    }

    /**
     * Case-, diacritics- and alef-form-insensitive Arabic/English country search.
     * Exact matches (e.g. the alias "uk") rank before prefix matches, then substring matches.
     */
    fun filter(groups: List<CountryGroup>, query: String): List<CountryGroup> {
        val tokens = normalize(query).split(' ').filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return groups
        return groups
            .mapNotNull { g ->
                val haystack = searchableFields(g)
                if (tokens.all { token -> haystack.any { it.contains(token) } }) {
                    g to matchRank(haystack, tokens.first())
                } else {
                    null
                }
            }
            .sortedBy { it.second } // stable: keeps the original order inside one rank
            .map { it.first }
    }

    private fun matchRank(fields: List<String>, token: String): Int = when {
        fields.any { it == token } -> 0
        fields.any { it.startsWith(token) } -> 1
        else -> 2
    }

    private fun searchableFields(g: CountryGroup): List<String> {
        val fields = ArrayList<String>()
        fields.add(normalize(g.nameEn))
        fields.add(normalize(g.nameAr))
        fields.add(normalize(g.code))
        g.servers.firstOrNull()?.countryLong?.let { fields.add(normalize(it)) }
        Countries.aliases(g.code).forEach { fields.add(normalize(it)) }
        return fields
    }

    /**
     * Lower-cases, strips Arabic diacritics/tatweel and unifies letter variants
     * (alef forms, ya/alef maqsura, ta marbuta, hamza carriers) so "امريكا" finds "أمريكا".
     */
    fun normalize(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input.trim().lowercase()) {
            when (ch) {
                in 'ً'..'ٟ', 'ٰ', 'ـ' -> Unit // tashkeel, superscript alef, tatweel
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا') // أ إ آ ٱ -> ا
                'ى' -> sb.append('ي') // ى -> ي
                'ة' -> sb.append('ه') // ة -> ه
                'ؤ' -> sb.append('و') // ؤ -> و
                'ئ' -> sb.append('ي') // ئ -> ي
                else -> sb.append(ch)
            }
        }
        return sb.toString().replace(Regex("\\s+"), " ")
    }
}
