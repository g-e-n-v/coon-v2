package app.coon.feature.settings.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotSame
import org.junit.Test

class WifiBootJobIdentityTest {
    @Test
    fun differentInstancesWithSameFieldsMatch() {
        val active = WifiBootJobIdentity(1129271118, 76, 147_551_000L)
        val stopped = WifiBootJobIdentity(1129271118, 76, 147_551_000L)
        assertNotSame(active, stopped)
        assertEquals(active, stopped)
        assertEquals(active.hashCode(), stopped.hashCode())
    }

    @Test
    fun replacedSessionStartDoesNotMatch() {
        val active = WifiBootJobIdentity(1129271118, 76, 147_551_000L)
        assertNotEquals(active, active.copy(startElapsedMs = 147_552_000L))
    }

    @Test
    fun differentBootCountDoesNotMatch() {
        val active = WifiBootJobIdentity(1129271118, 76, 147_551_000L)
        assertNotEquals(active, active.copy(bootCount = 77))
    }

    @Test
    fun differentJobIdDoesNotMatch() {
        val active = WifiBootJobIdentity(1129271118, 76, 147_551_000L)
        assertNotEquals(active, active.copy(jobId = 1129271119))
    }
}
