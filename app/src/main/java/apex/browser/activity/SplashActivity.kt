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

import apex.browser.AppTheme
import apex.browser.R
import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.animation.doOnEnd
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import dagger.hilt.android.AndroidEntryPoint
import timber.log.Timber
import javax.inject.Inject

/**
 * Modern launch splash screen adhering to the Android 12+ SplashScreen API specification
 * and capacitor-splash-screen guidelines:
 * - Adaptive light/dark window background matching the app's surface palette
 * - Perfectly centered squircle brand emblem with inset padding
 * - Smooth fade exit transition without white/black flashes
 */
@SuppressLint("CustomSplashScreen")
@AndroidEntryPoint
class SplashActivity : LocaleAwareActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // Match the splash backdrop to the app's own theme choice, not the system's.
        // ThemedActivity resolves this before super.onCreate for every themed screen;
        // the splash is the one window drawn before any of them, so it has to resolve it
        // itself or a user on Black gets a light splash halo behind the brand mark for
        // the 240 ms fade below. The system's *starting* window (manifest
        // Theme.App.SplashScreen) is painted before any of our code runs and therefore
        // still follows the system day/night setting; this covers everything after it.
        val wantedNightMode = when (userPreferences.useTheme) {
            AppTheme.LIGHT, AppTheme.WHITE -> AppCompatDelegate.MODE_NIGHT_NO
            AppTheme.DARK, AppTheme.BLACK -> AppCompatDelegate.MODE_NIGHT_YES
            AppTheme.DEFAULT ->
                if (AppTheme.fromZineTheme(userPreferences.homepageZineTheme) == AppTheme.DARK) {
                    AppCompatDelegate.MODE_NIGHT_YES
                } else {
                    AppCompatDelegate.MODE_NIGHT_NO
                }
        }
        if (AppCompatDelegate.getDefaultNightMode() != wantedNightMode) {
            AppCompatDelegate.setDefaultNightMode(wantedNightMode)
        }

        // Install modern SplashScreen API before super.onCreate
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        // Smooth exit animation: subtle fade-out transition
        splashScreen.setOnExitAnimationListener { splashScreenViewProvider ->
            val splashView = splashScreenViewProvider.view
            val fadeOut = ObjectAnimator.ofFloat(splashView, View.ALPHA, 1f, 0f).apply {
                duration = 240L
                interpolator = AccelerateDecelerateInterpolator()
                doOnEnd {
                    splashScreenViewProvider.remove()
                }
            }
            fadeOut.start()
        }

        // Seamless transition to Onboarding or Main browser activity
        findViewById<View>(android.R.id.content).post {
            val targetIntent = if (!userPreferences.onboardingComplete) {
                Intent(this, OnboardingActivity::class.java)
            } else {
                Intent(this, MainActivity::class.java)
            }

            // Forward launch intent details (URLs, actions, extras)
            intent?.action?.let { targetIntent.action = it }
            intent?.data?.let { targetIntent.data = it }
            intent?.extras?.let { targetIntent.putExtras(it) }

            startActivity(targetIntent)

            // Smooth crossfade transition into the app
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, android.R.anim.fade_in, android.R.anim.fade_out)
            } else {
                @Suppress("DEPRECATION")
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
            }
            finish()
        }
    }

    override fun onLocaleChanged() {
    }
}
