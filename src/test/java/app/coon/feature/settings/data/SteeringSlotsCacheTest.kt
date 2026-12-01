package app.coon.feature.settings.data

import app.coon.feature.settings.domain.SteeringAction
import app.coon.feature.settings.domain.SteeringGesture
import app.coon.feature.settings.domain.SteeringGroup
import app.coon.feature.settings.domain.SteeringSlot
import org.junit.Assert.assertEquals
import org.junit.Test

class SteeringSlotsCacheTest {
    @Test
    fun queuedLoadCannotOverwriteWriteBeforeWorkerStarts() {
        val cache = SteeringSlotsCache()
        val load = cache.loadFrom { SteeringSlot.DEFAULTS }
        cache.set(SteeringGroup.GELLY, SteeringGesture.DOUBLE, SteeringAction.CAMERA_360)
        load()
        assertEquals(SteeringAction.CAMERA_360, cache.slots[1].action)
    }

    @Test
    fun workerReadCannotOverwriteSelectionBeforeCacheAssignment() {
        val cache = SteeringSlotsCache()
        cache.loadFrom {
            cache.set(SteeringGroup.GELLY, SteeringGesture.DOUBLE, SteeringAction.CAMERA_360)
            SteeringSlot.DEFAULTS
        }()
        cache.set(SteeringGroup.MODE, SteeringGesture.LONG, SteeringAction.OPEN_COON)
        assertEquals(SteeringAction.CAMERA_360, cache.slots[1].action)
        assertEquals(SteeringAction.OPEN_COON, cache.slots[5].action)
    }

    @Test
    fun workerReadCannotOverwriteResetEvenWhenCacheWasAlreadyDefault() {
        val cache = SteeringSlotsCache()
        val stored = SteeringSlot.DEFAULTS.map { it.copy(action = SteeringAction.OPEN_COON) }
        cache.loadFrom {
            cache.reset()
            stored
        }()
        assertEquals(SteeringSlot.DEFAULTS, cache.slots)
    }

    @Test
    fun unmodifiedLoadPrimesCacheAndReturnsStorageSnapshot() {
        val cache = SteeringSlotsCache()
        val stored = SteeringSlot.DEFAULTS.map { it.copy(action = SteeringAction.OPEN_COON) }
        assertEquals(stored, cache.loadFrom { stored }())
        assertEquals(stored, cache.slots)
        cache.reset()
        assertEquals(SteeringSlot.DEFAULTS, cache.slots)
    }
}
