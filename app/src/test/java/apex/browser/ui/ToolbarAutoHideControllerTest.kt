package apex.browser.ui

import android.os.Handler
import com.nhaarman.mockito_kotlin.any
import com.nhaarman.mockito_kotlin.mock
import com.nhaarman.mockito_kotlin.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.ArgumentMatchers.eq
import org.mockito.Mockito.never

/**
 * Unit tests for [ToolbarAutoHideController] — the "Hide tool bar after" countdown that used to
 * live inside WebBrowserActivity as a bare `Runnable?` plus three methods.
 *
 * The behaviour these pin down is the part that is easy to break when the countdown is touched:
 * a timeout of 0 or less disables the feature, re-arming replaces the previous countdown, and a
 * countdown whose guards fail is *consumed* — nothing re-arms it until the web view regains focus.
 *
 * The Handler is mocked, so the tests run the timer themselves: that makes them deterministic and
 * keeps them off Robolectric, which is pinned to 4.4 here and cannot read Java 17 bytecode.
 */
class ToolbarAutoHideControllerTest {

    private val handler: Handler = mock()

    private var timeout = 5000L
    private var toolbarVisible = true
    private var autoHideAllowed = true
    private var hidden = 0

    private val controller = ToolbarAutoHideController(
        handler,
        { timeout },
        { toolbarVisible },
        { autoHideAllowed }
    ) { hidden++ }

    /** The runnable the controller handed to the Handler, captured so the test can fire it. */
    private fun pendingRun(): Runnable {
        val captor = ArgumentCaptor.forClass(Runnable::class.java)
        verify(handler).postDelayed(captor.capture(), anyLong())
        return captor.value
    }

    private fun fire() = pendingRun().run()

    @Test
    fun hidesWhenTheBarIsVisibleAndMayHide() {
        controller.schedule()
        assertTrue(controller.isPending)
        fire()
        assertEquals(1, hidden)
    }

    @Test
    fun schedulesWithTheConfiguredTimeout() {
        timeout = 1234L
        controller.schedule()
        verify(handler).postDelayed(any<Runnable>(), eq(1234L))
    }

    @Test
    fun zeroTimeoutDisablesTheFeature() {
        timeout = 0L
        controller.schedule()
        verify(handler, never()).postDelayed(any<Runnable>(), anyLong())
        assertFalse(controller.isPending)
        assertEquals(0, hidden)
    }

    @Test
    fun negativeTimeoutDisablesTheFeature() {
        timeout = -1L
        controller.schedule()
        verify(handler, never()).postDelayed(any<Runnable>(), anyLong())
        assertFalse(controller.isPending)
    }

    @Test
    fun doesNotHideWhileTheBarIsAlreadyHidden() {
        toolbarVisible = false
        controller.schedule()
        fire()
        assertEquals(0, hidden)
    }

    @Test
    fun doesNotHideWhileTheActivityCannotAutoHide() {
        autoHideAllowed = false
        controller.schedule()
        fire()
        assertEquals(0, hidden)
    }

    @Test
    fun aConsumedCountdownDoesNotRearmItself() {
        autoHideAllowed = false
        controller.schedule()
        fire()
        assertFalse(controller.isPending)
        // Nothing else may hide the bar without a new deliberate schedule().
        assertEquals(0, hidden)
    }

    @Test
    fun reschedulingCancelsThePreviousCountdown() {
        timeout = 5000L
        controller.schedule()
        val first = pendingRun()

        timeout = 1500L
        controller.schedule()

        // The first countdown is removed from the Handler, so it can never hide the bar late,
        // and the second one is a fresh Runnable with the new delay.
        verify(handler).removeCallbacks(first)
        val captor = ArgumentCaptor.forClass(Runnable::class.java)
        verify(handler, org.mockito.Mockito.times(2)).postDelayed(captor.capture(), anyLong())
        assertEquals(first, captor.allValues[0])
        assertTrue(captor.allValues[1] !== first)

        // The surviving countdown is the one that hides the bar, exactly once.
        captor.allValues[1].run()
        assertEquals(1, hidden)
        assertFalse(controller.isPending)
    }

    @Test
    fun theNewCountdownUsesTheNewTimeout() {
        timeout = 5000L
        controller.schedule()
        pendingRun()
        timeout = 900L
        controller.schedule()
        verify(handler).postDelayed(any<Runnable>(), eq(900L))
    }

    @Test
    fun cancelDropsThePendingCountdown() {
        controller.schedule()
        val pending = pendingRun()
        controller.cancel()
        verify(handler).removeCallbacks(pending)
        assertFalse(controller.isPending)
    }

    @Test
    fun cancelWithoutAPendingCountdownIsHarmless() {
        controller.cancel()
        controller.cancel()
        verify(handler, never()).removeCallbacks(any<Runnable>())
        assertFalse(controller.isPending)
    }

    @Test
    fun theTimeoutIsReadOnEverySchedule() {
        // The user can change the setting while the browser runs; it must not be cached.
        timeout = 0L
        controller.schedule()
        assertFalse(controller.isPending)
        timeout = 700L
        controller.schedule()
        assertTrue(controller.isPending)
        verify(handler).postDelayed(any<Runnable>(), eq(700L))
    }
}