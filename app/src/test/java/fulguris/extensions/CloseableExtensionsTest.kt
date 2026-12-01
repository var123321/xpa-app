package apex.browser.extensions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.Closeable

/**
 * Unit tests for [safeUse] — the helper the favicon and suggestion caches use so a broken stream
 * cannot take the app down.
 *
 * Deliberately a plain JUnit test, not a Robolectric one: the previous version of this file had
 * every test commented out, so the class failed as "No runnable methods", and Robolectric is
 * pinned to 4.4 here, which cannot read this module's Java 17 bytecode.
 *
 * The failure path (block throws -> result is null) is not covered here: it logs through
 * `android.util.Log`, which has no implementation on the JVM. It is only reachable with an
 * Android runtime, so it stays on the on-device checklist.
 */
class CloseableExtensionsTest {

    private class FakeCloseable : Closeable {
        var closes = 0
            private set

        override fun close() {
            closes++
        }
    }

    @Test
    fun returnsTheBlockResultAndClosesOnce() {
        val closeable = FakeCloseable()

        val result = closeable.safeUse { 42 }

        assertEquals(42, result)
        assertEquals(1, closeable.closes)
    }

    @Test
    fun closesEvenWhenTheBlockReturnsNull() {
        val closeable = FakeCloseable()

        val result = closeable.safeUse { null }

        assertNull(result)
        assertEquals(1, closeable.closes)
    }

    @Test
    fun passesTheReceiverToTheBlock() {
        val closeable = FakeCloseable()
        var seen: Closeable? = null

        closeable.safeUse { seen = it }

        assertEquals(closeable, seen)
    }
}