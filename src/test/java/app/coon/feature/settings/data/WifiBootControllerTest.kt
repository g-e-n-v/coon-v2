package app.coon.feature.settings.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.Executor

class WifiBootControllerTest {
    @Test
    fun disablingUpdatesRunBeforeQueuedPreferenceWrite() {
        val queued = mutableListOf<Runnable>()
        val effects = mutableListOf<String>()
        val controller =
            WifiBootController(
                persistEnabled = { effects += "persist:$it" },
                executor = Executor { queued += it },
                scheduleBoot = { effects += "schedule" },
                updateBootEnabled = { effects += "gate:$it" },
            )
        assertEquals(false, controller.setEnabled(false))
        assertEquals(listOf("gate:false"), effects)
        queued.single().run()
        assertEquals(listOf("gate:false", "persist:false"), effects)
    }

    @Test
    fun bootHandsOffWithoutWaitingForPreferenceExecutor() {
        val queued = mutableListOf<Runnable>()
        var scheduled = 0
        val controller =
            WifiBootController(
                persistEnabled = {},
                executor = Executor { queued += it },
                scheduleBoot = { scheduled++ },
                updateBootEnabled = {},
            )
        controller.startBootEnable()
        assertEquals(1, scheduled)
        assertEquals(0, queued.size)
    }
}
