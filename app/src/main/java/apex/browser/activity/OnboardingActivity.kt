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
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import apex.browser.AppTheme
import dagger.hilt.android.AndroidEntryPoint
import timber.log.Timber

/**
 * First-run onboarding shown in its OWN dedicated screens: a fullscreen WebView with no
 * browser toolbar, no tabs, no homepage behind it. Launched from [SplashActivity] before
 * [MainActivity] whenever onboarding has not been completed yet.
 *
 * The screens themselves live in assets/onboarding.html and follow the Hatch design:
 * Welcome -> Interests -> Shield & Privacy -> Theme. The page hands the user's choices
 * back through the [Bridge] (and also persists them to localStorage, which the homepage
 * shares since both are file:// origins), then we hand over to the main browser activity.
 */
@AndroidEntryPoint
class OnboardingActivity : LocaleAwareActivity() {

    private lateinit var webView: WebView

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

        webView.addJavascriptInterface(Bridge(), "Android")
        webView.webViewClient = WebViewClient()
        webView.webChromeClient = WebChromeClient()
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
        fun onboardingComplete(interestsJson: String, shield: String, proxy: Boolean, theme: String, dismissed: Boolean) {
            Timber.d("Onboarding complete: interests=$interestsJson shield=$shield proxy=$proxy theme=$theme dismissed=$dismissed")
            userPreferences.onboardingComplete = true
            // Seed the native chrome (toolbar pill tint + app-wide theme) with the
            // theme the user picked; the homepage re-reports it on load anyway.
            if (theme.isNotBlank()) {
                userPreferences.homepageZineTheme = theme
                userPreferences.useTheme = AppTheme.fromZineTheme(theme)
            }
            runOnUiThread { launchMain() }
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
