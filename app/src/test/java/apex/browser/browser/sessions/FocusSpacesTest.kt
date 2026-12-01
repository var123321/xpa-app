package apex.browser.browser.sessions

import apex.browser.SDK_VERSION
import apex.browser.TestApplication
import org.assertj.core.api.Assertions.assertThat
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater

/**
 * Unit tests for [FocusSpaces] — the encode/decode half of shareable Focus Spaces.
 *
 * A shared space arrives from another app, so decoding is an untrusted-input path:
 * these tests pin down the URL whitelist, the size/tab caps and the name sanitising.
 * The session-file import path needs a real `Application` plus a `SessionsManager`,
 * so it is exercised on device instead.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = TestApplication::class, sdk = [SDK_VERSION])
class FocusSpacesTest {

    private fun tab(url: String, title: String = "t") = FocusSpaces.Tab(url, title)

    /** Encode arbitrary JSON the way [FocusSpaces.encode] encodes a space. */
    private fun linkOf(json: String): String =
        FocusSpaces.PREFIX + Base64.encodeToString(
            deflate(json.toByteArray(Charsets.UTF_8)),
            Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
        )

    private fun deflate(input: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.BEST_COMPRESSION, true)
        try {
            deflater.setInput(input)
            deflater.finish()
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            while (!deflater.finished()) {
                out.write(buffer, 0, deflater.deflate(buffer))
            }
            return out.toByteArray()
        } finally {
            deflater.end()
        }
    }

    @Test
    fun `round trips a space`() {
        val space = FocusSpaces.Space(
            "Research",
            listOf(
                tab("https://example.com", "Example"),
                tab("http://news.ycombinator.com", "HN")
            )
        )

        val decoded = FocusSpaces.decode(FocusSpaces.encode(space))

        assertThat(decoded).isNotNull
        assertThat(decoded!!.name).isEqualTo("Research")
        assertThat(decoded.tabs).containsExactlyElementsOf(space.tabs)
    }

    @Test
    fun `link starts with the versioned prefix`() {
        val link = FocusSpaces.encode(FocusSpaces.Space("x", listOf(tab("https://example.com"))))
        assertThat(link).startsWith(FocusSpaces.PREFIX)
        assertThat(FocusSpaces.isSpaceLink(link)).isTrue()
    }

    @Test
    fun `isSpaceLink is case insensitive and rejects other links`() {
        assertThat(FocusSpaces.isSpaceLink("APEX://SPACE/V1/abc")).isTrue()
        assertThat(FocusSpaces.isSpaceLink("https://example.com")).isFalse()
        assertThat(FocusSpaces.isSpaceLink(null)).isFalse()
    }

    @Test
    fun `drops non http urls on encode`() {
        val space = FocusSpaces.Space(
            "Mixed",
            listOf(
                tab("javascript:alert(1)", "script"),
                tab("file:///data/data/apex/files/x", "local"),
                tab("intent://scan/#Intent;scheme=zxing;end", "intent"),
                tab("data:text/html,<script>alert(1)</script>", "data"),
                tab("content://exporter/secret", "content"),
                tab("ftp://example.com/f", "ftp"),
                tab("https://example.com/kept", "kept")
            )
        )

        val decoded = FocusSpaces.decode(FocusSpaces.encode(space))

        assertThat(decoded!!.tabs).containsExactly(tab("https://example.com/kept", "kept"))
    }

    @Test
    fun `drops non http urls on decode`() {
        // Hand-built payload: a link from another app is not necessarily produced by encode().
        val json = JSONObject()
            .put("n", "Evil")
            .put(
                "t",
                JSONArray()
                    .put(JSONObject().put("u", "javascript:alert(1)").put("t", "script"))
                    .put(JSONObject().put("u", "file:///etc/hosts").put("t", "local"))
                    .put(JSONObject().put("u", "https://example.com/ok").put("t", "ok"))
            )
            .toString()

        val decoded = FocusSpaces.decode(linkOf(json))

        assertThat(decoded!!.tabs).containsExactly(tab("https://example.com/ok", "ok"))
    }

    @Test
    fun `returns null when nothing survives`() {
        val json = """{"n":"None","t":[{"u":"javascript:alert(1)","t":"x"}]}"""
        assertThat(FocusSpaces.decode(linkOf(json))).isNull()
    }

    @Test
    fun `rejects a malformed payload`() {
        assertThat(FocusSpaces.decode("apex://space/v1/!!!not-base64!!!")).isNull()
        assertThat(FocusSpaces.decode("apex://space/v1/")).isNull()
        // Valid base64 that is not a deflate stream.
        assertThat(FocusSpaces.decode("apex://space/v1/aGVsbG8gd29ybGQ")).isNull()
        assertThat(FocusSpaces.decode(null)).isNull()
        assertThat(FocusSpaces.decode("https://example.com")).isNull()
    }

    @Test
    fun `rejects an unknown version`() {
        val payload = FocusSpaces.encode(FocusSpaces.Space("x", listOf(tab("https://example.com"))))
            .removePrefix(FocusSpaces.PREFIX)
        assertThat(FocusSpaces.decode("apex://space/v2/$payload")).isNull()
    }

    @Test
    fun `rejects a truncated payload`() {
        val link = FocusSpaces.encode(
            FocusSpaces.Space("Long", (1..20).map { tab("https://example.com/$it", "t$it") })
        )
        assertThat(FocusSpaces.decode(link.dropLast(link.length / 3))).isNull()
    }

    @Test
    fun `caps the number of tabs`() {
        val many = (1..FocusSpaces.MAX_TABS + 30).map { tab("https://example.com/$it", "t$it") }
        assertThat(FocusSpaces.decode(FocusSpaces.encode(FocusSpaces.Space("Many", many)))!!.tabs)
            .hasSize(FocusSpaces.MAX_TABS)
    }

    @Test
    fun `refuses a decompression bomb`() {
        // 512 KB of JSON that compresses to a few hundred bytes: inflating it must stop
        // at the cap instead of allocating the lot.
        val filler = "a".repeat(512 * 1024)
        val json = """{"n":"Bomb","t":[{"u":"https://example.com","t":"$filler"}]}"""
        assertThat(FocusSpaces.decode(linkOf(json))).isNull()
    }

    @Test
    fun `sanitises the space name`() {
        val json = JSONObject()
            .put("n", "Re/search?*<>|name")
            .put("t", JSONArray().put(JSONObject().put("u", "https://example.com").put("t", "x")))
            .toString()

        assertThat(FocusSpaces.decode(linkOf(json))!!.name).isEqualTo("Researchname")
    }

    @Test
    fun `falls back to a default name when the payload has none`() {
        val json = """{"t":[{"u":"https://example.com","t":"x"}]}"""
        assertThat(FocusSpaces.decode(linkOf(json))!!.name).isEqualTo("Shared space")
    }

    @Test
    fun `isAllowedUrl accepts http and https with a host only`() {
        assertThat(FocusSpaces.isAllowedUrl("https://example.com")).isTrue()
        assertThat(FocusSpaces.isAllowedUrl("http://example.com/a?b=c#d")).isTrue()
        assertThat(FocusSpaces.isAllowedUrl("HTTPS://EXAMPLE.COM")).isTrue()
        assertThat(FocusSpaces.isAllowedUrl("https://")).isFalse()
        assertThat(FocusSpaces.isAllowedUrl("")).isFalse()
        assertThat(FocusSpaces.isAllowedUrl("javascript:void(0)")).isFalse()
        assertThat(FocusSpaces.isAllowedUrl("about:blank")).isFalse()
        assertThat(FocusSpaces.isAllowedUrl("file:///etc/hosts")).isFalse()
    }
}
