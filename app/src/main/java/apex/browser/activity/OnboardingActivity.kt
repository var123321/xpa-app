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
 * The Original Code is Fulguris.
 *
 * The Original Developer is the Initial Developer.
 * The Initial Developer of the Original Code is Stéphane Lenclud.
 *
 * All portions of the code written by Stéphane Lenclud are Copyright © 2020 Stéphane Lenclud.
 * All Rights Reserved.
 */

package apex.browser.activity

import android.annotation.SuppressLint
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import apex.browser.AppTheme
import apex.browser.R
import apex.browser.ui.ios.home.SpeedDialPersistence
import apex.browser.ui.ios.search.DEFAULT_SEARCH_ENGINES
import dagger.hilt.android.AndroidEntryPoint
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import java.util.Locale
import kotlin.math.roundToInt

/**
 * First-run onboarding shown in its OWN dedicated screens: a fullscreen WebView with no
 * browser toolbar, no tabs, no homepage behind it. Launched from [SplashActivity] before
 * [MainActivity] whenever onboarding has not been completed yet.
 *
 * The screens themselves live in assets/onboarding.html: Welcome -> Start page (the
 * group picker) -> Protection (ad blocker, proxy, search engine) -> Default browser.
 * The page hands the user's choices back through the [Bridge] (and also persists them
 * to localStorage, which the homepage shares since both are file:// origins), then we
 * hand over to the main browser activity.
 */
@AndroidEntryPoint
class OnboardingActivity : LocaleAwareActivity() {

    private lateinit var webView: WebView

    /**
     * Tells the page when we come back from the OS default-browser screen. The WebView
     * does NOT fire visibilitychange when another activity covers us (verified on
     * HyperOS/Android 14), so the page cannot detect the return on its own — the resume
     * ping is the only reliable signal.
     */
    override fun onResume() {
        super.onResume()
        if (this::webView.isInitialized) {
            webView.postDelayed({
                webView.loadUrl("javascript:window.__onReturn && window.__onReturn()")
            }, 250)
        }
    }

    /** Injects a one-line call into the page (must be on the UI thread). */
    private fun ping(js: String) {
        if (this::webView.isInitialized) {
            webView.post { webView.loadUrl("javascript:$js") }
        }
    }

    /** Status bar height in CSS px, published to the page as the --sat custom property. */
    private var statusBarCssPx = 0

    /** Set once the page exists: before that evaluateJavascript has nothing to talk to. */
    private var pageLoaded = false

    /**
     * Hands the real status-bar height to the page. The page's own env(safe-area-inset-top)
     * only covers the display cutout, so on a notchless phone the header would overlap the
     * clock; onboarding.html takes the larger of the two.
     */
    private fun publishStatusBarInset() {
        if (!this::webView.isInitialized || !pageLoaded || statusBarCssPx <= 0) return
        webView.evaluateJavascript(
            "document.documentElement.style.setProperty('--sat','${statusBarCssPx}px')",
            null
        )
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        webView = WebView(this)
        webView.layoutParams = android.view.ViewGroup.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            android.view.ViewGroup.LayoutParams.MATCH_PARENT
        )
        setContentView(webView)

        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.allowFileAccess = true
        webView.setBackgroundColor(android.graphics.Color.TRANSPARENT)

        // No browser chrome to show here: draw edge to edge, behind system bars
        webView.systemUiVisibility = (View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)

        // The zine is cream from edge to edge, including the strip behind the system bars,
        // so the bars need dark icons: every other screen runs on a dark theme whose white
        // clock and battery would vanish against the paper. Applied after the legacy
        // systemUiVisibility above, which would otherwise overwrite the light flag.
        WindowInsetsControllerCompat(window, webView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }

        webView.addJavascriptInterface(Bridge(), "Android")
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String?) {
                super.onPageFinished(view, url)
                pageLoaded = true
                publishStatusBarInset()
            }
        }
        webView.webChromeClient = WebChromeClient()

        // The page draws edge to edge and pads itself by env(safe-area-inset-top), which a
        // WebView derives from the display cutout only: on a phone without a notch that
        // reads 0 and the header would sit under the clock. Publish the real inset.
        ViewCompat.setOnApplyWindowInsetsListener(webView) { _, insets ->
            statusBarCssPx = (insets.getInsets(WindowInsetsCompat.Type.statusBars()).top /
                    resources.displayMetrics.density).roundToInt()
            publishStatusBarInset()
            insets
        }

        webView.loadUrl("file:///android_asset/onboarding.html")
    }

    /**
     * Bridge called by onboarding.html when the user finishes or dismisses the setup.
     * Choices were already persisted by the page itself; we just hand over to the browser.
     */
    private inner class Bridge {
        /**
         * Diagnostics channel for device tests: the page reports its live CSS width and
         * responsive grid columns each time a step is shown (Timber -> logcat).
         */
        @JavascriptInterface
        fun debug(message: String) {
            android.util.Log.d("OnboardingGrid", message)
            Timber.d("OnboardingGrid: %s", message)
        }

        @JavascriptInterface
        fun onboardingComplete(
            interestsJson: String,
            shield: String,
            proxy: Boolean,
            theme: String,
            dismissed: Boolean,
            ads: Boolean,
            engineId: String
        ) {
            Timber.d("Onboarding complete: interests=$interestsJson shield=$shield proxy=$proxy theme=$theme dismissed=$dismissed ads=$ads engine=$engineId")
            userPreferences.onboardingComplete = true
            // A fresh setup earns the in-app tour: the coach marks point at the real bar,
            // which is worth more than another page read before the browser was ever seen.
            userPreferences.quickTourShown = false
            // The two switches are real settings, not a mood: the ad blocker and the
            // homepage's Secure proxy both persist from here, so what the preview
            // promised is what the browser does on its first page.
            userPreferences.adBlockEnabled = ads
            userPreferences.homepageSecureProxy = proxy
            // Seed the native chrome (toolbar pill tint + app-wide theme) with the
            // theme the user picked; the homepage re-reports it on load anyway.
            if (theme.isNotBlank()) {
                userPreferences.homepageZineTheme = theme
                userPreferences.useTheme = AppTheme.fromZineTheme(theme)
            }
            // Search engine: the picker hands back a SearchEngineItem id.
            DEFAULT_SEARCH_ENGINES.firstOrNull { it.id == engineId }?.let { engine ->
                userPreferences.searchChoice = engine.prefChoice
                userPreferences.searchUrl = engine.queryUrl
            }
            // Home page groups: recorded now, consumed when the speed-dial library is
            // first created so the home screen opens on the user's own pick.
            groupIdsFrom(interestsJson)?.let { SpeedDialPersistence.savePendingGroups(this@OnboardingActivity, it) }
            runOnUiThread { launchMain() }
        }

        /**
         * The page's localisation dictionary, pulled once from its <head> so nothing is ever
         * painted in English first. See [onboardingStringsJson].
         */
        @JavascriptInterface
        fun onboardingStrings(): String = onboardingStringsJson()

        /** "true" when Apex already handles http(s) links; the page checks it on return. */
        @JavascriptInterface
        fun isDefaultBrowser(): String = if (isDefaultBrowserNow()) "true" else "false"

        /** Sends the user to the OS screen that makes Apex the default browser. */
        @JavascriptInterface
        fun openDefaultBrowserSettings() {
            runOnUiThread {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val roles = getSystemService(RoleManager::class.java)
                        if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_BROWSER)
                            && !roles.isRoleHeld(RoleManager.ROLE_BROWSER)
                        ) {
                            startActivity(roles.createRequestRoleIntent(RoleManager.ROLE_BROWSER))
                            ping("window.__roleSent && window.__roleSent()")
                            return@runOnUiThread
                        }
                    }
                } catch (_: Exception) {
                    // fall through to the settings screens below
                }
                try {
                    startActivity(
                        Intent(
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N)
                                Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS
                            else Settings.ACTION_SETTINGS
                        )
                    )
                    ping("window.__roleSent && window.__roleSent()")
                    return@runOnUiThread
                } catch (_: Exception) {
                    // fall through to the last resort below
                }
                try {
                    startActivity(Intent(Settings.ACTION_SETTINGS))
                    ping("window.__roleSent && window.__roleSent()")
                } catch (_: Exception) {
                    // Nothing left to try: the page re-arms its button instead of stranding the user.
                    ping("window.__roleFailed && window.__roleFailed()")
                }
            }
        }
    }

    /**
     * Localisation dictionary for onboarding.html, built from the app's own string
     * resources. The page pulls it synchronously from its <head> through [Bridge], so the
     * first-run screens follow the app language instead of being an English-only page:
     * the keys are that page's data-i18n names, and [locale]/[dir] set `lang`/`dir` on
     * its root element. English copy is baked into the file as the fallback.
     */
    private fun onboardingStringsJson(): String {
        val locale = resources.configuration.locales[0] ?: Locale.getDefault()
        val rtl = TextUtils.getLayoutDirectionFromLocale(locale) == View.LAYOUT_DIRECTION_RTL
        val copy = linkedMapOf(
            "locale" to locale.language,
            "dir" to if (rtl) "rtl" else "ltr",
            "skip" to getString(R.string.onboarding_skip),
            "step1" to getString(R.string.onboarding_step1),
            "step2" to getString(R.string.onboarding_step2),
            "step3" to getString(R.string.onboarding_step3),
            "step4" to getString(R.string.onboarding_step4),
            "hero1_a" to getString(R.string.onboarding_hero1_a),
            "hero1_b" to getString(R.string.onboarding_hero1_b),
            "hero1_sub" to getString(R.string.onboarding_hero1_sub),
            "cta_start" to getString(R.string.onboarding_cta_start),
            "hero2_a" to getString(R.string.onboarding_hero2_a),
            "hero2_b" to getString(R.string.onboarding_hero2_b),
            "hero2_sub" to getString(R.string.onboarding_hero2_sub),
            "spv_tail" to getString(R.string.onboarding_spv_tail),
            "cta_continue" to getString(R.string.onboarding_cta_continue),
            "hero3_a" to getString(R.string.onboarding_hero3_a),
            "hero3_b" to getString(R.string.onboarding_hero3_b),
            "row_ads" to getString(R.string.onboarding_row_ads),
            "row_ads_desc" to getString(R.string.onboarding_row_ads_desc),
            "row_proxy" to getString(R.string.onboarding_row_proxy),
            "row_proxy_desc" to getString(R.string.onboarding_row_proxy_desc),
            "note_both" to getString(R.string.onboarding_note_both),
            "note_ads" to getString(R.string.onboarding_note_ads),
            "note_proxy" to getString(R.string.onboarding_note_proxy),
            "note_none" to getString(R.string.onboarding_note_none),
            "mini_search" to getString(R.string.onboarding_mini_search),
            "hero4_a" to getString(R.string.onboarding_hero4_a),
            "hero4_b" to getString(R.string.onboarding_hero4_b),
            "hero4_a_done" to getString(R.string.onboarding_hero4_a_done),
            "def_sub" to getString(R.string.onboarding_def_sub),
            "def_sub_done" to getString(R.string.onboarding_def_sub_done),
            "cta_setdefault" to getString(R.string.onboarding_cta_setdefault),
            "cta_browse" to getString(R.string.onboarding_cta_browse),
            "cta_opening" to getString(R.string.onboarding_cta_opening),
            "not_now" to getString(R.string.onboarding_not_now),
            "done_title" to getString(R.string.onboarding_done_title),
            "done_line" to getString(R.string.onboarding_done_line),
            "start_over" to getString(R.string.onboarding_start_over),
            "skip_done" to getString(R.string.onboarding_skip_done),
            "unit_section_one" to getString(R.string.onboarding_unit_section_one),
            "unit_section_two" to getString(R.string.onboarding_unit_section_two),
            "unit_section_many" to getString(R.string.onboarding_unit_section_many),
            "unit_site_one" to getString(R.string.onboarding_unit_site_one),
            "unit_site_two" to getString(R.string.onboarding_unit_site_two),
            "unit_site_many" to getString(R.string.onboarding_unit_site_many),
            "aria_back" to getString(R.string.onboarding_aria_back),
            "aria_step1" to getString(R.string.onboarding_aria_step1),
            "aria_step2" to getString(R.string.onboarding_aria_step2),
            "aria_step3" to getString(R.string.onboarding_aria_step3),
            "aria_step4" to getString(R.string.onboarding_aria_step4),
            "aria_search_engine" to getString(R.string.onboarding_aria_search_engine),
            "aria_done" to getString(R.string.onboarding_aria_done),
        )
        return JSONObject(copy).toString()
    }
    /** Parses the interests JSON, tolerating anything the page might send. */
    private fun groupIdsFrom(json: String): List<String>? = try {
        val arr = JSONArray(json)
        (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
            .ifEmpty { null }
    } catch (_: Exception) {
        null
    }

    /**
     * Is Apex the app that opens http(s) links? Uses the browser role where the platform
     * has one (Android 10+) and falls back to resolving a web intent against the default.
     */
    private fun isDefaultBrowserNow(): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roles = getSystemService(RoleManager::class.java)
                if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_BROWSER)
                    && roles.isRoleHeld(RoleManager.ROLE_BROWSER)
                ) {
                    return true
                }
            }
            val probe = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))
            val resolved = packageManager.resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY)
            resolved?.activityInfo?.packageName == packageName
        } catch (_: Exception) {
            false
        }
    }

    private fun launchMain() {
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // Treat system back as "maybe later" — onboarding must not trap the user
        userPreferences.onboardingComplete = true
        launchMain()
    }

    override fun onDestroy() {
        if (this::webView.isInitialized) {
            webView.destroy()
        }
        super.onDestroy()
    }

    override fun onLocaleChanged() {
        // Our onboarding screens are not localized yet
    }
}
