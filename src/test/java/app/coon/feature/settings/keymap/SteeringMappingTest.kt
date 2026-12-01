package app.coon.feature.settings.keymap

import app.coon.feature.settings.domain.SteeringAction
import app.coon.feature.settings.domain.SteeringGesture
import app.coon.feature.settings.domain.SteeringGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SteeringMappingTest {
    @Test
    fun `missing entries fall back to slot defaults`() {
        val mapping = SteeringMapping { _, _ -> null }
        assertEquals(SteeringAction.GO_HOME, mapping.action(SteeringGroup.GELLY, SteeringGesture.SINGLE))
        assertEquals(SteeringAction.MEDIA_SOURCE, mapping.action(SteeringGroup.MODE, SteeringGesture.SINGLE))
        assertEquals(SteeringAction.NONE, mapping.action(SteeringGroup.MODE, SteeringGesture.LONG))
    }

    @Test
    fun `corrupt value falls back to default not NONE`() {
        val mapping = SteeringMapping { group, gesture -> if (group == "GELLY") "@@broken@@" else null }
        assertEquals(SteeringAction.GO_HOME, mapping.action(SteeringGroup.GELLY, SteeringGesture.SINGLE))
    }

    @Test
    fun `claim only when a native action exists on the key`() {
        val native = SteeringMapping { _, _ -> SteeringAction.CAMERA_360.name }
        val factoryOnly = SteeringMapping { _, _ -> SteeringAction.MEDIA_SOURCE.name }
        val empty = SteeringMapping { _, _ -> null }
        assertTrue(native.shouldClaim(SteeringGroup.GELLY))
        assertFalse(factoryOnly.shouldClaim(SteeringGroup.MODE))
        assertFalse(empty.shouldClaim(SteeringGroup.MODE))
    }

    @Test
    fun `media source stays factory even beside native slot`() {
        val mixed =
            SteeringMapping { group, gesture ->
                if (group == SteeringGroup.MODE.name && gesture == SteeringGesture.SINGLE.name) {
                    SteeringAction.MEDIA_SOURCE.name
                } else {
                    SteeringAction.CAMERA_360.name
                }
            }
        assertTrue(mixed.shouldClaim(SteeringGroup.MODE))
        assertFalse(mixed.action(SteeringGroup.MODE, SteeringGesture.SINGLE).isNative())
    }

    @Test
    fun `stored mapping wins over defaults`() {
        val mapping = SteeringMapping { _, _ -> SteeringAction.OPEN_COON.name }
        assertEquals(SteeringAction.OPEN_COON, mapping.action(SteeringGroup.GELLY, SteeringGesture.SINGLE))
    }
}
