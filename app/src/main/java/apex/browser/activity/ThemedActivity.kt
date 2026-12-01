package apex.browser.activity

import apex.browser.AccentTheme
import apex.browser.AppTheme
import apex.browser.R
import apex.browser.extensions.getDrawable
import apex.browser.extensions.toBitmap
import apex.browser.utils.ThemeUtils
import android.app.ActivityManager
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.annotation.StyleRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat

//@AndroidEntryPoint
abstract class ThemedActivity : LocaleAwareActivity() {

    // TODO: Do we still need those? Are they working? Do we want to fix them?
    protected var accentId: AccentTheme = userPreferences.useAccent
    protected var themeId: AppTheme = userPreferences.useTheme

    /**
     * Override this to provide an alternate theme that should be set for every instance of this
     * activity regardless of the user's preference.
     */
    protected open fun provideThemeOverride(): AppTheme? = null

    protected open fun provideAccentThemeOverride(): AccentTheme? = null

    /**
     * Called after the activity is resumed
     * and the UI becomes visible to the user.
     * Called by onWindowFocusChanged only if
     * onResume has been called.
     */
    protected open fun onWindowVisibleToUserAfterResume() = Unit

    /**
     * Implement this to provide themes resource style ids.
     */
    @StyleRes
    fun themeStyle(aTheme: AppTheme): Int {
        return when (aTheme) {
            AppTheme.LIGHT -> R.style.Theme_App_Light
            AppTheme.DARK -> R.style.Theme_App_Dark
            AppTheme.BLACK -> R.style.Theme_App_Black
            AppTheme.DEFAULT -> R.style.Theme_App_DayNight
            AppTheme.WHITE -> R.style.Theme_App_White
        }
    }

    @StyleRes
    protected open fun accentStyle(accentTheme: AccentTheme): Int? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        // Night-configuration sync: keep values-night resources and the Material
        // theme telling the same story.
        //
        //  1. On DEFAULT the homepage zine decides (Midnight/Ember -> night).
        //  2. On an EXPLICIT choice, the choice decides. This case used to be
        //     skipped, which was a bug: setDefaultNightMode is process-global and
        //     sticky, so picking LIGHT after a dark DEFAULT run left the night
        //     configuration in place. Surfaces then mixed mechanisms — a
        //     night-qualified background beside a light Material theme — and the
        //     tab drawer rendered light chrome with dark cards.
        //
        // Must precede super.onCreate so the first frame is already in the right mode.
        val effectiveTheme = provideThemeOverride() ?: themeId
        val zineNight =
            AppTheme.fromZineTheme(userPreferences.homepageZineTheme) == AppTheme.DARK
        val wanted = when (effectiveTheme) {
            AppTheme.LIGHT, AppTheme.WHITE -> AppCompatDelegate.MODE_NIGHT_NO
            AppTheme.DARK, AppTheme.BLACK -> AppCompatDelegate.MODE_NIGHT_YES
            AppTheme.DEFAULT ->
                if (zineNight) AppCompatDelegate.MODE_NIGHT_YES
                else AppCompatDelegate.MODE_NIGHT_NO
        }
        if (AppCompatDelegate.getDefaultNightMode() != wanted) {
            AppCompatDelegate.setDefaultNightMode(wanted)
        }
        // Set the theme before onCreate otherwise settings are broken
        // That's apparently not an issue specific to Apex
        applyTheme(provideThemeOverride()?:themeId)
        applyAccent()
        // NOTE: https://github.com/Slion/Fulguris/issues/308
        // Only now call on create which will do Hilt injections
        super.onCreate(savedInstanceState)
        setDefaultTaskDescriptor()
        resetPreferences()

        // Premium activity transitions for secondary screens
        overridePendingTransition(R.anim.activity_slide_in_right, R.anim.activity_slide_out_left)
    }

    /**
     *
     */
    private fun setDefaultTaskDescriptor() {
        // Make sure we reset task description when an activity is created
        //setTaskLabel(getString(R.string.app_name))
        // Looks like the new API has no effect Samsung on Tab S8 so weird
//        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
//            Timber.v("setTaskDescription")
//            setTaskDescription(ActivityManager.TaskDescription.Builder()
//                .setLabel(getString(R.string.app_name))
//                .setBackgroundColor(color)
//                .setIcon(R.drawable.ic_lightning)
//                .build())
//        }

        if (userPreferences.taskIcon) {
            //val color = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurface, Color.BLACK)
            val color = ContextCompat.getColor(this, R.color.ic_launcher_background)
            val icon = getDrawable(R.drawable.ic_lightning_flavored, android.R.attr.state_enabled).toBitmap(aBackground =  color)
            setTaskDescription(ActivityManager.TaskDescription(getString(R.string.app_name),icon, color))
        } else {
            setTaskDescription(ActivityManager.TaskDescription(getString(R.string.app_name)))
        }
    }

    /**
     *
     */
    protected fun resetPreferences() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            if (userPreferences.useBlackStatusBar) {
                window.statusBarColor = Color.BLACK
            } else {
                window.statusBarColor = ThemeUtils.getStatusBarColor(this)
            }
        }
    }

    /**
     * Private because one should use [provideThemeOverride] to set our theme.
     * Changing it during the lifetime of the activity or after super.[onCreate] call is not working properly.
     */
    private fun applyTheme(themeId: AppTheme) {
        setTheme(themeStyle(themeId))
    }

    /**
     *
     */
    private fun applyAccent() {
        //accentStyle(accentId)?.let { setTheme(it) }
    }

    /**
     * Premium exit transition: slide out to the right while the previous
     * activity slides back in from the left.
     */
    override fun finish() {
        super.finish()
        overridePendingTransition(R.anim.activity_slide_in_left, R.anim.activity_slide_out_right)
    }

    /**
     * Using this instead of recreate() because it does not work when handling resource changes I guess.
     */
    protected fun restart() {
        finish()
        startActivity(Intent(this, javaClass))
    }

    /**
     * See [LocaleAwareActivity.onLocaleChanged]
     */
    override fun onLocaleChanged() {
        restart()
    }
}
