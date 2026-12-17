package dev.scoutcode.android.api

/** Server-sent events, as far as chat streams use them. */
object Sse {
    /** The JSON of a `data:` line, or null for anything else: blank lines, comments and the closing `[DONE]`. */
    fun data(line: String): String? {
        val t = line.trim()
        if (!t.startsWith("data:")) return null
        return t.substring(5).trim().takeIf { it.isNotEmpty() && it != "[DONE]" }
    }
}
