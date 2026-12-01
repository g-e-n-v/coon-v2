package app.coon.core.vehicle

import app.coon.core.data.datasource.system.SessionRuntime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleSessionOwnerTest {
    private class Harness {
        val workers = ArrayDeque<() -> Unit>()
        val main = ArrayDeque<() -> Unit>()
        val links = mutableListOf<FakeLink>()
        var shutdowns = 0
        val owner =
            VehicleSessionOwner {
                val runtime =
                    SessionRuntime(
                        workers::addLast,
                        main::addLast,
                        main::clear,
                        { _, _ -> {} },
                        { shutdowns++ },
                    )
                val link = FakeLink()
                links += link
                VehicleSessionResources(runtime, link)
            }

        fun drain() {
            while (workers.isNotEmpty() || main.isNotEmpty()) {
                while (workers.isNotEmpty()) workers.removeFirst()()
                while (main.isNotEmpty()) main.removeFirst()()
            }
        }
    }

    @Test
    fun foregroundRestartCreatesFreshResourcesAfterCleanup() {
        val harness = Harness()
        val sessions = mutableListOf<VehicleSessionResources?>()
        harness.owner.observe(sessions::add)
        assertTrue(harness.links.isEmpty())
        harness.owner.start()
        assertEquals(1, harness.links.size)
        val first = sessions.last()!!
        harness.owner.stop()
        assertNull(sessions.last())
        assertEquals(0, harness.links.single().releases)
        harness.owner.start()
        assertEquals(1, harness.links.size)
        harness.drain()
        assertEquals(2, harness.links.size)
        assertEquals(1, harness.links.first().releases)
        assertTrue(first !== sessions.last())
        assertEquals(1, harness.shutdowns)
        harness.owner.stop()
        harness.drain()
        assertEquals(2, harness.shutdowns)
    }

    @Test
    fun unusedOwnerNeverCreatesResourcesEvenDuringCleanup() {
        val harness = Harness()
        harness.owner.stop()
        harness.owner.start()
        harness.owner.stop()
        harness.drain()
        assertTrue(harness.links.isEmpty())
    }

    @Test
    fun railDetachDoesNotCloseButBackgroundDoesNotRestartUnusedSources() {
        val harness = Harness()
        harness.owner.start()
        val sessions = mutableListOf<VehicleSessionResources?>()
        val listener: (VehicleSessionResources?) -> Unit = sessions::add
        val detach = harness.owner.observe(listener)
        val first = sessions.last()
        detach()
        assertEquals(0, harness.links.single().releases)
        val detachAgain = harness.owner.observe(listener)
        assertTrue(first === sessions.last())
        assertEquals(1, harness.links.size)
        detachAgain()
        harness.owner.stop()
        assertNull(sessions.last())
        harness.drain()
        harness.owner.start()
        assertEquals(1, harness.links.size)
    }

    @Test
    fun stopWhileClosingCancelsPendingRestartAndLateAttachWaitsForForeground() {
        val harness = Harness()
        harness.owner.start()
        harness.owner.observe {}
        harness.owner.stop()
        harness.owner.start()
        harness.owner.stop()
        harness.drain()
        assertEquals(1, harness.links.size)
        harness.owner.observe {}
        assertEquals(1, harness.links.size)
        harness.owner.start()
        assertEquals(2, harness.links.size)
    }

    @Test
    fun cleanupFailurePreventsRestartButStillShutsDownWorker() {
        val harness = Harness()
        harness.owner.start()
        harness.owner.observe { resources ->
            resources?.runtime?.dispatchCleanup { error("disconnect failed") }
        }
        harness.owner.stop()
        harness.owner.start()
        val failures = mutableListOf<Throwable>()
        while (harness.workers.isNotEmpty()) {
            runCatching { harness.workers.removeFirst()() }.onFailure(failures::add)
        }
        while (harness.main.isNotEmpty()) {
            runCatching { harness.main.removeFirst()() }.onFailure(failures::add)
        }
        assertEquals(1, harness.shutdowns)
        assertEquals(1, harness.links.size)
        assertTrue(failures.isNotEmpty())
        assertTrue(runCatching { harness.owner.start() }.isFailure)
    }

    @Test
    fun releaseWaitsForAcceptedPolicyCleanupBeforeWorkerShutdown() {
        val harness = Harness()
        val steps = mutableListOf<String>()
        var current: VehicleSessionResources? = null
        harness.owner.observe { next ->
            if (next == null) {
                current?.runtime?.dispatchCleanup {
                    assertEquals(0, harness.links.single().releases)
                    assertEquals(0, harness.shutdowns)
                    steps += "policy cleanup"
                }
            } else {
                current = next
            }
        }
        harness.owner.start()
        harness.owner.stop()
        assertTrue(steps.isEmpty())
        assertEquals(0, harness.links.single().releases)
        harness.drain()
        assertEquals(listOf("policy cleanup"), steps)
        assertEquals(1, harness.links.single().releases)
        assertEquals(1, harness.shutdowns)
    }

    private class FakeLink : VehicleLink {
        var releases = 0

        override fun observe(
            specs: List<VehiclePropertySpec>,
            onReading: (VehicleReading) -> Unit,
            onPropertyError: (Int, Int) -> Unit,
            onConnected: () -> Unit,
            onDisconnected: () -> Unit,
            onSetupFailed: (Throwable) -> Unit,
        ): () -> Unit = {}

        override fun readInt(
            id: Int,
            area: Int,
        ): Int? = null

        override fun writeInt(
            id: Int,
            area: Int,
            value: Int,
        ) = Unit

        override fun release() {
            releases++
        }
    }
}
