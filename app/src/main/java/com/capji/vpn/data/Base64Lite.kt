package com.capji.vpn.data

/**
 * Small, dependency-free Base64 decoder (RFC 4648, standard and URL-safe alphabets).
 * Whitespace and line breaks are ignored, missing padding is tolerated.
 * It exists so the parsing logic runs on plain JVM unit tests and on every Android API level.
 */
object Base64Lite {
    private val table = IntArray(128) { -1 }.also { t ->
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        alphabet.forEachIndexed { i, c -> t[c.code] = i }
        t['-'.code] = 62
        t['_'.code] = 63
    }

    /** Returns the decoded bytes, or null when [input] is not valid Base64. */
    fun decode(input: String): ByteArray? {
        val out = java.io.ByteArrayOutputStream(input.length * 3 / 4 + 3)
        var buffer = 0
        var bits = 0
        var seen = 0
        for (ch in input) {
            if (ch == '=' || ch.isWhitespace()) continue
            if (ch.code >= 128) return null
            val v = table[ch.code]
            if (v < 0) return null
            buffer = (buffer shl 6) or v
            bits += 6
            seen++
            if (bits >= 8) {
                bits -= 8
                out.write((buffer shr bits) and 0xFF)
                buffer = buffer and ((1 shl bits) - 1)
            }
        }
        // A single dangling sextet cannot encode a byte: the input is truncated/corrupt.
        if (seen % 4 == 1) return null
        return out.toByteArray()
    }

    fun decodeToString(input: String): String? = decode(input)?.toString(Charsets.UTF_8)

    fun encode(bytes: ByteArray): String {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        val sb = StringBuilder((bytes.size + 2) / 3 * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else -1
            val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else -1
            sb.append(alphabet[b0 shr 2])
            sb.append(alphabet[((b0 and 3) shl 4) or (if (b1 >= 0) b1 shr 4 else 0)])
            sb.append(if (b1 >= 0) alphabet[((b1 and 15) shl 2) or (if (b2 >= 0) b2 shr 6 else 0)] else '=')
            sb.append(if (b2 >= 0) alphabet[b2 and 63] else '=')
            i += 3
        }
        return sb.toString()
    }
}
