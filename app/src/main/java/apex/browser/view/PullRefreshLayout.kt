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

package apex.browser.view

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

import android.view.ViewConfiguration

import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import java.lang.reflect.Field
import java.lang.reflect.Method
import kotlin.math.abs

/**
 * This is working around the following issue: https://github.com/Slion/Fulguris/issues/60
 * See: https://stackoverflow.com/a/23989911/3969362
 *
 * It improves to odds of not running into the issue while not fixing it.
 * If you still force pull-to-refresh while scrolling you can trigger the bug preventing you to open new page until you restart the app.
 */
class PullRefreshLayout(context: Context, attrs: AttributeSet?) : SwipeRefreshLayout(context, attrs) {
    private val mTouchSlop: Int = ViewConfiguration.get(context).scaledTouchSlop
    private var mTouchDownX = 0f
    //private var mTouchDownY = 0f
    private var mIntercept = true

    private val LOG_TAG = PullRefreshLayout::class.java.simpleName

    /**
     * [SwipeRefreshLayout.ensureTarget] and its `mTarget` field are private, so they are reached
     * through reflection for the crash workaround below (issues #60 and #285).
     *
     * Both used to be resolved in *field initializers*, which run from the constructor: a support
     * library version that renames either one would throw NoSuchMethodException /
     * NoSuchFieldException while the activity layout is being inflated — i.e. the browser would
     * die on launch instead of merely losing this workaround. Resolving lazily, and tolerating a
     * miss, degrades to the stock SwipeRefreshLayout behaviour instead.
     */
    private val iMethodEnsureTarget: Method? by lazy {
        runCatching {
            SwipeRefreshLayout::class.java.getDeclaredMethod("ensureTarget").apply { isAccessible = true }
        }.getOrNull()
    }

    private val iFieldTarget: Field? by lazy {
        runCatching {
            SwipeRefreshLayout::class.java.getDeclaredField("mTarget").apply { isAccessible = true }
        }.getOrNull()
    }

    /**
     * Calls private method [SwipeRefreshLayout.ensureTarget], when it is still there.
     */
    private fun callEnsureTarget() {
        val method = iMethodEnsureTarget ?: return
        runCatching { method.invoke(this) }
    }

    /**
     * Get value of private field [SwipeRefreshLayout.mTarget].
     */
    private fun getTarget() : View? {
        val field = iFieldTarget ?: return null
        return runCatching { field.get(this) as View? }.getOrNull()
    }

    /**
     * Prevents pull-to-refresh from triggering when the user is scrolling inside
     * a nested CSS scrollable element (e.g. overflow:auto sidebar) within the web page.
     * When JavaScript detects the touch is on such an element, [WebViewEx.isTouchOnNestedScrollable]
     * is set to true, and we report the child as scrollable to block interception.
     */
    override fun canChildScrollUp(): Boolean {
        callEnsureTarget()
        val target = getTarget()
        if (target is WebViewEx && target.isTouchOnNestedScrollable) {
            return true
        }
        return super.canChildScrollUp()
    }

    /**
     *
     */
    override fun onTouchEvent(ev: MotionEvent?): Boolean {
        // Prevent crash when SwipeRefreshLayout does not have a target
        // See: https://github.com/Slion/Fulguris/issues/285
        callEnsureTarget()
        // Only bail out when we can actually see the target: if reflection stopped working we
        // must not permanently disable touch handling, we just lose the workaround.
        if (iFieldTarget != null && getTarget() == null) {
            //Log.d(LOG_TAG,"================FIXED-IT================::onTouchEvent")
            return false;
        }

        return super.onTouchEvent(ev)
    }

    /**
     *
     */
    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {

        // Prevent crash when SwipeRefreshLayout does not have a target
        // See: https://github.com/Slion/Fulguris/issues/285
        callEnsureTarget()
        if (iFieldTarget != null && getTarget() == null) {
            //Log.d(LOG_TAG,"================FIXED-IT================")
            return false;
        }

        when (event.action) {
            // Mark X position of our touchdown
            MotionEvent.ACTION_DOWN -> {
                mTouchDownX = event.x
                //mTouchDownY = event.y
                mIntercept = true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!mIntercept) {
                    return false;
                }
                // Check if we think user is scrolling vertically
                val eventX = event.x
                val xDiff = abs(eventX - mTouchDownX)
                if (xDiff > mTouchSlop) {
                    // User is scrolling horizontally do not intercept inputs
                    // Thus preventing pull-to-refresh to trigger while we scroll horizontally
                    mIntercept = false
                }
            }
        }

        if (mIntercept) {
            return super.onInterceptTouchEvent(event)
        }

        return false;
    }

}