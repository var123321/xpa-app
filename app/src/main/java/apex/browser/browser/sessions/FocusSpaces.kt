/*
 * The contents of this file are subject to the Common Public Attribution License Version 1.0.
 * (the "License"); you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at:
 * https://github.com/Slion/Fulguris/blob/main/LICENSE.CPAL-1.0.
 * The License is based on the Mozilla Public License Version 1.1, but Sections 14 and 15 have been
 * added to cover use of software over a computer network and provide for limited attribution for
 * the Original Developer. In addition, Exhibit A has been modified to be consistent with Exhibit B.
 *
 * Software distributed under the License is distributed on an "AS IS" basis, WITHOUT WARRANTY OF
 * ANY KIND, either express or implied. See the License for the specific language governing rights
 * and limitations under the License.
 *
 * The Original Code is Apex.
 *
 * The Original Developer is the Initial Developer.
 *
 * All portions of the code written by Stéphane Lenclud are Copyright © 2020 Stéphane Lenclud.
 * All Rights Reserved.
 */

package apex.browser.browser.sessions

import acr.browser.lightning.browser.sessions.Session
import android.app.Application
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import apex.browser.browser.SessionsManager
import apex.browser.browser.TabModel
import apex.browser.extensions.createDefaultFavicon
import apex.browser.utils.FileUtils
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * Shareable "Focus Spaces".
 *
 * A *space* is a named session — a set of tabs — turned into a single link so it can be
 * sent to another Apex user (chat, email, QR code, a blog post…). This is the growth
 * loop for the app: the browser's most distinctive feature is that you can keep several
 * isolated sets of tabs, and until now that was invisible outside your own device.
 *
 * ## Link format
 *
 * ```
 * apex://space/v1/<base64url(deflate(json))>
 * ```
 *
 * The JSON payload is deliberately small and versioned by the path segment:
 *
 * ```json
 * {"n":"Research","t":[{"u":"https://example.com","t":"Example"}]}
 * ```
 *
 * ## Why a custom scheme, and what it costs
 *
 * `apex://` is already registered in `AndroidManifest.xml` and opens Apex directly, which
 * works today with no server and no domain. The trade-off is real and should not be
 * hidden: **the link only works on a device where Apex is installed**. A link that
 * unfurls in a chat app and works for everybody would need an owned https domain
 * serving a landing page (and, for deep linking, `assetlinks.json`). That is a hosting
 * dependency this app does not have, so the custom scheme is the honest version of the
 * feature. If an `https://` domain is ever bought, the same payload can be moved behind
 * `/space/<payload>` and the encoder below does not change.
 *
 * ## Safety
 *
 * The payload is user-controlled data arriving from another app, so it is treated as
 * hostile:
 *
 *  * Only `http` / `https` tabs are kept — `javascript:`, `data:`, `intent:`, `file:`
 *    and friends are dropped. A shared space can never inject script or open a local
 *    file.
 *  * The inflated JSON is capped at [MAX_JSON_BYTES] so a decompression bomb cannot
 *    exhaust memory.
 *  * At most [MAX_TABS] tabs are imported, so one link cannot create hundreds of tabs.
 *  * The name is sanitised (it becomes a file name: `SESSION_<name>`) and made unique.
 */
object FocusSpaces {

    /** Scheme + version prefix of a shared space link. */
    const val PREFIX = "apex://space/v1/"

    /** Fallback name when the payload has none or only invalid characters. */
    private const val DEFAULT_NAME = "Shared space"

    /** Never import more tabs than this from a single link. */
    const val MAX_TABS = 50

    /** Cap on the inflated JSON, i.e. protection against a decompression bomb. */
    private const val MAX_JSON_BYTES = 256 * 1024

    /** Longest name we keep, so the link and the session file stay sane. */
    private const val MAX_NAME_LENGTH = 40

    /**
     * Tab bundle key prefix used by [TabsManager.saveCurrentSession]. Mirrored here
     * because the manager keeps it private; both must stay `"TAB_"` + 5-digit index.
     */
    private const val TAB_KEY_PREFIX = "TAB_"

    /** Characters that cannot appear in a session name, from `FileNameInputFilter`. */
    private const val RESERVED_NAME_CHARS = "?:\"*|/\\<>\u0000"

    /** One tab of a space. Only the URL and title travel; WebView state does not. */
    data class Tab(val url: String, val title: String)

    /** A named set of tabs. */
    data class Space(val name: String, val tabs: List<Tab>)

    /**
     * True when [link] looks like a shared space rather than a normal URL. Cheap check
     * used by the intent handler before doing any decoding.
     */
    fun isSpaceLink(link: String?): Boolean = link != null && link.startsWith(PREFIX, ignoreCase = true)

    /**
     * Encode [space] into an `apex://space/v1/…` link.
     *
     * Tabs that are not `http`/`https` are dropped so a space is always importable.
     * @throws IllegalArgumentException never — invalid input just yields a smaller space.
     */
    fun encode(space: Space): String {
        val root = JSONObject()
        root.put("n", space.name)
        val array = JSONArray()
        space.tabs
            .asSequence()
            .filter { isAllowedUrl(it.url) }
            .take(MAX_TABS)
            .forEach { tab ->
                array.put(
                    JSONObject()
                        .put("u", tab.url)
                        .put("t", tab.title)
                )
            }
        root.put("t", array)
        val json = root.toString().toByteArray(Charsets.UTF_8)
        return PREFIX + Base64.encodeToString(
            deflate(json),
            Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
        )
    }

    /**
     * Decode a shared space link.
     *
     * @return the [Space] with only safe tabs, or `null` when the link is malformed,
     *   truncated, uses another version, or contains nothing importable. Never throws.
     */
    fun decode(link: String?): Space? {
        if (link == null) {
            return null
        }
        val trimmed = link.trim()
        if (!trimmed.startsWith(PREFIX, ignoreCase = true)) {
            return null
        }
        val payload = trimmed.substring(PREFIX.length).trim()
        if (payload.isEmpty()) {
            return null
        }
        return try {
            val compressed = Base64.decode(
                payload,
                Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
            )
            val json = inflate(compressed) ?: return null
            parse(json)
        } catch (ex: Exception) {
            Timber.w(ex, "FocusSpaces: could not decode link")
            null
        }
    }

    /**
     * Build a space from the tabs currently loaded, i.e. the current session.
     *
     * Used instead of reading the session file because the current session's file is
     * written asynchronously and may lag behind what the user sees.
     */
    fun fromTabs(name: String, tabs: List<Tab>): Space = Space(name, tabs)

    /**
     * Build a space from a saved session file.
     *
     * @return `null` when the session file is missing or contains no usable tab.
     */
    fun fromSessionFile(application: Application, fileName: String): Space? {
        val bundle = FileUtils.readBundleFromStorage(application, fileName) ?: return null
        val tabKeys = try {
            bundle.keySet().filter { it.startsWith(TAB_KEY_PREFIX) }.sorted()
        } catch (ex: Exception) {
            Timber.w(ex, "FocusSpaces: unreadable session bundle")
            return null
        }
        val tabs = ArrayList<Tab>(tabKeys.size)
        for (key in tabKeys) {
            val tabBundle = try {
                bundle.getBundle(key)
            } catch (ex: Exception) {
                // A tab saved by an incompatible WebView version: skip it, keep the rest.
                Timber.w(ex, "FocusSpaces: skipping tab $key")
                null
            } ?: continue
            val url = tabBundle.getString(TabModel.URL_KEY) ?: continue
            if (!isAllowedUrl(url)) {
                continue
            }
            val title = tabBundle.getString(TabModel.TAB_TITLE_KEY) ?: ""
            tabs.add(Tab(url, title))
            if (tabs.size >= MAX_TABS) {
                break
            }
        }
        val name = fileName.removePrefix(SessionsManager.FILENAME_SESSION_PREFIX)
        return if (tabs.isEmpty()) null else Space(name, tabs)
    }

    /**
     * Import [space] as a brand new session and make it the current one.
     *
     * The session file is written first so that a `switchToSession` immediately
     * afterwards finds real tabs to load. The caller is responsible for calling
     * `TabsManager.switchToSession` (and for having a `TabsManager` at all — this also
     * runs from the settings screen where no browser activity exists).
     *
     * @return the unique session name that was created, or `null` on failure.
     */
    fun importAsNewSession(
        application: Application,
        sessionsManager: SessionsManager,
        space: Space
    ): String? {
        val tabs = space.tabs.filter { isAllowedUrl(it.url) }.take(MAX_TABS)
        if (tabs.isEmpty()) {
            return null
        }

        val name = uniqueName(sessionsManager, sanitizeName(space.name))

        // Build a session bundle in exactly the shape TabsManager.saveCurrentSession
        // writes, so the existing loader reads it with no special case.
        val bundle = Bundle(ClassLoader.getSystemClassLoader())
        tabs.forEachIndexed { index, tab ->
            val model = TabModel(
                url = tab.url,
                title = tab.title,
                // Desktop/dark mode are per-site preferences handled by
                // DomainPreferences; a shared space should not carry them.
                desktopMode = false,
                darkMode = false,
                favicon = application.createDefaultFavicon(),
                searchQuery = "",
                searchActive = false,
                // No WebView state: the tab is loaded fresh from the URL. Persisting
                // another device's WebView bundle would be rejected as incompatible.
                webView = null
            )
            bundle.putBundle(TAB_KEY_PREFIX + String.format("%05d", index), model.toBundle())
        }

        return try {
            val fileName = sessionsManager.fileNameFromSessionName(name)
            FileUtils.writeBundleToStorage(application, bundle, fileName)
            sessionsManager.sessions().add(Session(name, tabs.size))
            // Persist the new entry but deliberately do NOT make it current: the caller
            // switches with TabsManager.switchToSession(), which saves the previous
            // session first (under its own name) and then loads this file. Calling
            // setCurrentSession() here would make switchToSession() early-return on
            // "already current" and the tabs would never load.
            sessionsManager.saveSessions()
            name
        } catch (ex: Exception) {
            Timber.w(ex, "FocusSpaces: could not import space")
            // Best effort: drop the half-created entry so the list stays consistent.
            sessionsManager.sessions().removeAll { it.name == name }
            sessionsManager.saveSessions()
            null
        }
    }

    /**
     * Only `http`/`https` URLs with a host are importable.
     *
     * This is the single gate that keeps `javascript:`, `data:`, `intent://`, `file://`
     * and `content://` out of a shared space, on both encode and decode.
     */
    fun isAllowedUrl(url: String): Boolean {
        if (url.isBlank()) {
            return false
        }
        return try {
            val uri = Uri.parse(url.trim())
            val scheme = uri.scheme?.lowercase()
            (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
        } catch (ex: Exception) {
            false
        }
    }

    // ── Internals ─────────────────────────────────────────────────────────────

    private fun parse(json: String): Space? {
        val root = JSONObject(json)
        val name = sanitizeName(root.optString("n"))
        val array = root.optJSONArray("t") ?: return null
        val tabs = ArrayList<Tab>(minOf(array.length(), MAX_TABS))
        for (index in 0 until minOf(array.length(), MAX_TABS)) {
            val item = array.optJSONObject(index) ?: continue
            val url = item.optString("u")
            if (!isAllowedUrl(url)) {
                continue
            }
            tabs.add(Tab(url, item.optString("t")))
        }
        return if (tabs.isEmpty()) null else Space(name, tabs)
    }

    /**
     * The name is used as a file name suffix and shown in the session list, so strip
     * the characters the session-name input filter forbids and clamp the length.
     */
    private fun sanitizeName(raw: String?): String {
        val cleaned = (raw ?: "")
            .filter { RESERVED_NAME_CHARS.indexOf(it) == -1 }
            .trim()
            .take(MAX_NAME_LENGTH)
            .trim()
        return cleaned.ifEmpty { DEFAULT_NAME }
    }

    /** Sessions are addressed by name and stored one file per name, so it must be unique. */
    private fun uniqueName(sessionsManager: SessionsManager, base: String): String {
        if (sessionsManager.isValidSessionName(base)) {
            return base
        }
        var suffix = 2
        while (suffix < 1000) {
            val candidate = "$base $suffix"
            if (sessionsManager.isValidSessionName(candidate)) {
                return candidate
            }
            suffix++
        }
        return "$base ${System.currentTimeMillis()}"
    }

    private fun deflate(input: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.BEST_COMPRESSION, /* nowrap = */ true)
        try {
            deflater.setInput(input)
            deflater.finish()
            val out = ByteArrayOutputStream(input.size / 2 + 32)
            val buffer = ByteArray(4096)
            while (!deflater.finished()) {
                val count = deflater.deflate(buffer)
                out.write(buffer, 0, count)
            }
            return out.toByteArray()
        } finally {
            deflater.end()
        }
    }

    /**
     * Inflate [input] but never beyond [MAX_JSON_BYTES].
     *
     * @return the JSON text, or `null` when the stream is truncated, uses a dictionary,
     *   or inflates past the cap (a decompression bomb).
     */
    private fun inflate(input: ByteArray): String? {
        val inflater = Inflater(/* nowrap = */ true)
        try {
            inflater.setInput(input)
            val out = ByteArrayOutputStream(input.size * 4 + 64)
            val buffer = ByteArray(4096)
            var total = 0
            while (!inflater.finished()) {
                val count = inflater.inflate(buffer)
                if (count == 0) {
                    // No progress: either we need more input (truncated link) or a
                    // preset dictionary (not something we ever produce).
                    if (inflater.needsInput() || inflater.needsDictionary()) {
                        return null
                    }
                    continue
                }
                total += count
                if (total > MAX_JSON_BYTES) {
                    Timber.w("FocusSpaces: payload exceeds $MAX_JSON_BYTES bytes, refusing")
                    return null
                }
                out.write(buffer, 0, count)
            }
            return out.toString(Charsets.UTF_8.name())
        } finally {
            inflater.end()
        }
    }
}
