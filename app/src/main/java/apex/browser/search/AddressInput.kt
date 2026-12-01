/*
 * The contents of this file are subject to the Common Public Attribution License Version 1.0.
 * (the "License"); you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at:
 * https://github.com/Slion/Apex/blob/main/LICENSE.CPAL-1.0
 *
 * The Original Code is Apex.
 * All Rights Reserved.
 */

package apex.browser.search

import android.net.Uri
import java.io.ByteArrayOutputStream
import java.net.URLDecoder

/**
 * Pure helpers for the address bar input model.
 *
 * Everything the search overlay and the toolbar field need to classify, decode and
 * display what the user typed lives here, so both surfaces agree on what is a URL
 * and what is a search.
 */
object AddressInput {

    /** Schemes that are always addresses, never searches (spec §4). */
    private val SCHEMES = listOf("http://", "https://", "about:", "file:", "chrome:")

    /** `domain.tld` with optional port, path, query or hash — no spaces allowed. */
    private val DOMAIN = Regex(
        "^(?:[a-z0-9-]+\\.)+[a-z]{2,}(?::\\d+)?(?:/[^\\s]*)?(?:\\?[^\\s]*)?(?:#[^\\s]*)?$",
        RegexOption.IGNORE_CASE
    )

    private val LOCALHOST = Regex(
        "^localhost(?::\\d+)?(?:/[^\\s]*)?(?:\\?[^\\s]*)?(?:#[^\\s]*)?$",
        RegexOption.IGNORE_CASE
    )

    private val IPV4 = Regex(
        "^(?:\\d{1,3}\\.){3}\\d{1,3}(?::\\d+)?(?:/[^\\s]*)?(?:\\?[^\\s]*)?(?:#[^\\s]*)?$"
    )

    /**
     * True when [input] is an address, not a search: a scheme we know, a bare
     * domain, localhost or an IPv4 literal. Anything with a space is a search.
     */
    fun looksLikeUrl(input: String): Boolean {
        val value = input.trim()
        if (value.isEmpty() || value.contains(' ')) return false
        val lowered = value.lowercase()
        if (SCHEMES.any(lowered::startsWith)) return true
        // A scheme we do not handle (mailto:, intent:, …) is still not a search.
        // RFC schemes start with a letter, so "12:30" is not one.
        val colon = value.indexOf(':')
        val firstSlash = value.indexOf('/').let { if (it < 0) value.length else it }
        if (colon in 1 until firstSlash && value[0].isLetter()) {
            val scheme = value.substring(0, colon).lowercase()
            if (scheme.none { it !in 'a'..'z' && it !in '0'..'9' && it != '+' && it != '-' && it != '.' }) {
                return true
            }
        }
        return DOMAIN.matches(value) || LOCALHOST.matches(value) || IPV4.matches(value)
    }

    /**
     * Decode percent-escapes for DISPLAY. Never throws: input that does not decode
     * cleanly comes back unchanged, so `%E2%80%9D`-style text never reaches the user.
     * Unlike [URLDecoder.decode] a literal `+` is preserved (it is meaningful in paths).
     */
    fun decodeForDisplay(raw: String): String {
        if ('%' !in raw) return raw
        return try {
            val out = ByteArrayOutputStream()
            var i = 0
            while (i < raw.length) {
                val c = raw[i]
                if (c == '%' && i + 2 < raw.length && hexAt(raw, i + 1)) {
                    out.write(raw.substring(i + 1, i + 3).toInt(16))
                    i += 3
                } else {
                    out.write(c.toString().toByteArray(Charsets.UTF_8))
                    i++
                }
            }
            out.toString(Charsets.UTF_8.name())
        } catch (_: Exception) {
            raw
        }
    }

    private fun hexAt(s: String, index: Int): Boolean =
        index + 1 < s.length && s[index].isDigitOrHex() && s[index + 1].isDigitOrHex()

    private fun Char.isDigitOrHex(): Boolean =
        isDigit() || lowercaseChar() in 'a'..'f'

    /**
     * The search query a search-results page URL represents, or null when [url] is
     * not one. Only well-known search hosts are recognised — a random page with a
     * `?q=` parameter is NOT a search page.
     */
    fun queryForSearchPage(url: String): String? {
        val uri = Uri.parse(url)
        val host = uri.host?.lowercase() ?: return null

        val param = when {
            host == "youtube.com" || host.endsWith(".youtube.com") ->
                if (uri.path?.startsWith("/results") == true) "search_query" else return null
            host == "google.com" || host.endsWith(".google.com") -> "q"
            host == "duckduckgo.com" || host.endsWith(".duckduckgo.com") -> "q"
            host == "bing.com" || host.endsWith(".bing.com") -> "q"
            host == "brave.com" || host.endsWith(".brave.com") ->
                if (uri.path?.startsWith("/search") == true) "q" else return null
            host == "ecosia.org" || host.endsWith(".ecosia.org") -> "q"
            host == "startpage.com" || host.endsWith(".startpage.com") -> "query"
            host == "qwant.com" || host.endsWith(".qwant.com") -> "q"
            else -> return null
        }

        val value = uri.getQueryParameter(param) ?: return null
        if (value.isBlank()) return null
        // The parameter is form-encoded, so `+` means space here.
        return try {
            URLDecoder.decode(value, Charsets.UTF_8.name())
        } catch (_: Exception) {
            value
        }
    }

    /**
     * What the field shows for [raw]: the search query when the URL is a search
     * results page, otherwise the percent-decoded URL. This is the only place the
     * address bar's displayed text comes from, so encoded text never leaks through.
     */
    fun displayFor(raw: String): String =
        queryForSearchPage(raw) ?: decodeForDisplay(raw)

    /**
     * The normalized identity of a URL for history de-duplication: scheme, `www.`,
     * trailing slash and fragment are ignored, so `example.com` and
     * `https://www.example.com/` are the same page (spec §8).
     */
    fun historyKey(url: String): String {
        var key = url.trim().lowercase()
        key = key.removePrefix("https://").removePrefix("http://")
        if (key.startsWith("www.")) key = key.removePrefix("www.")
        val hash = key.indexOf('#')
        if (hash >= 0) key = key.substring(0, hash)
        while (key.endsWith("/")) key = key.dropLast(1)
        return key
    }
}
