package app.coon.feature.settings.keymap

import app.coon.feature.settings.domain.SteeringAction
import app.coon.feature.settings.domain.SteeringGesture
import app.coon.feature.settings.domain.SteeringGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.util.PriorityQueue

/**
 * Thời gian ảo: scheduler giả ghi lại thứ tự fire đúng như main looper sẽ chạy.
 * Kịch bản event đối chiếu anatomy thật trên xe (doc của [SteeringGestureDetector]).
 */
class SteeringGestureDetectorTest {
    private class FakeScheduler : SteeringGestureDetector.Scheduler {
        var now = 0L
        private var seq = 0
        private val queue = PriorityQueue<Triple<Long, Int, Runnable>>(compareBy({ it.first }, { it.second }))

        override fun now(): Long = now

        override fun post(
            runnable: Runnable,
            delayMs: Long,
        ) {
            queue.add(Triple(now + delayMs, seq++, runnable))
        }

        override fun cancel(runnable: Runnable) {
            queue.removeIf { it.third === runnable }
        }

        fun advance(ms: Long) {
            val until = now + ms
            while (queue.isNotEmpty() && queue.peek().first <= until) {
                val (time, _, runnable) = queue.poll()
                now = time
                runnable.run()
            }
            now = until
        }
    }

    private class Fixture(
        mapping: Map<Pair<SteeringGroup, SteeringGesture>, Boolean> = emptyMap(),
    ) {
        val scheduler = FakeScheduler()
        val fired = mutableListOf<Pair<SteeringGroup, SteeringGesture>>()
        val detector =
            SteeringGestureDetector(
                slotMapped = { group, gesture -> mapping[group to gesture] ?: true },
                onGesture = { group, gesture -> fired += group to gesture },
                scheduler = scheduler,
            )

        fun press(group: SteeringGroup = SteeringGroup.GELLY) = detector.onState(group, HardKeyState.PRESS)

        fun click(
            group: SteeringGroup = SteeringGroup.GELLY,
            delay: Long = 100,
        ) {
            scheduler.advance(delay)
            detector.onState(group, HardKeyState.CLICK)
        }

        fun release(group: SteeringGroup = SteeringGroup.GELLY) = detector.onState(group, HardKeyState.RELEASE)
    }

    @Test
    fun `single fires immediately when double slot unmapped`() {
        val f = Fixture(mapOf((SteeringGroup.GELLY to SteeringGesture.DOUBLE) to false))
        f.press()
        f.click()
        assertEquals(listOf(SteeringGroup.GELLY to SteeringGesture.SINGLE), f.fired)
        f.scheduler.advance(1000)
        assertEquals(1, f.fired.size)
    }

    @Test
    fun `single waits double window when double mapped`() {
        val f = Fixture()
        f.press()
        f.click()
        assertEquals(emptyList<Pair<SteeringGroup, SteeringGesture>>(), f.fired)
        f.scheduler.advance(SteeringKeyTiming.DOUBLE_WINDOW_MS - 1)
        assertEquals(emptyList<Pair<SteeringGroup, SteeringGesture>>(), f.fired)
        f.scheduler.advance(1)
        assertEquals(listOf(SteeringGroup.GELLY to SteeringGesture.SINGLE), f.fired)
    }

    @Test
    fun `double fires at second press while single pending`() {
        val f = Fixture()
        f.press()
        f.click()
        f.scheduler.advance(150)
        f.press()
        assertEquals(listOf(SteeringGroup.GELLY to SteeringGesture.DOUBLE), f.fired)
        f.scheduler.advance(2000)
        assertEquals(1, f.fired.size)
    }

    @Test
    fun `second press of a double cannot become long`() {
        val f = Fixture()
        f.press()
        f.click()
        f.scheduler.advance(150)
        f.press()
        f.scheduler.advance(SteeringKeyTiming.LONG_PRESS_MS)
        assertEquals(listOf(SteeringGroup.GELLY to SteeringGesture.DOUBLE), f.fired)
    }

    @Test
    fun `long fires while held without click`() {
        val f = Fixture()
        f.press()
        f.scheduler.advance(SteeringKeyTiming.LONG_PRESS_MS)
        assertEquals(listOf(SteeringGroup.GELLY to SteeringGesture.LONG), f.fired)
    }

    @Test
    fun `release before long threshold cancels and is a no-op`() {
        val f = Fixture()
        f.press()
        f.scheduler.advance(600)
        f.release()
        f.scheduler.advance(1500)
        assertEquals(emptyList<Pair<SteeringGroup, SteeringGesture>>(), f.fired)
    }

    @Test
    fun `trailing click after long is swallowed once`() {
        val f = Fixture()
        f.press()
        f.scheduler.advance(SteeringKeyTiming.LONG_PRESS_MS)
        f.release()
        f.scheduler.advance(500)
        f.click(delay = 0)
        assertEquals(listOf(SteeringGroup.GELLY to SteeringGesture.LONG), f.fired)
    }

    @Test
    fun `quick single right after long adopts trailing click`() {
        val f = Fixture()
        f.press()
        f.scheduler.advance(SteeringKeyTiming.LONG_PRESS_MS)
        f.release()
        f.scheduler.advance(500)
        f.click(delay = 0)
        f.press()
        f.click(delay = 80)
        f.scheduler.advance(SteeringKeyTiming.DOUBLE_WINDOW_MS)
        assertEquals(
            listOf(
                SteeringGroup.GELLY to SteeringGesture.LONG,
                SteeringGroup.GELLY to SteeringGesture.SINGLE,
            ),
            f.fired,
        )
    }

    @Test
    fun `swallowed trailing click does not cancel fresh long timer`() {
        val f = Fixture()
        f.press()
        f.scheduler.advance(SteeringKeyTiming.LONG_PRESS_MS)
        f.release()
        f.scheduler.advance(200)
        f.press()
        f.click(delay = 60)
        f.scheduler.advance(SteeringKeyTiming.LONG_PRESS_MS)
        assertEquals(2, f.fired.count { it.second == SteeringGesture.LONG })
    }

    @Test
    fun `keys track independently`() {
        val f = Fixture()
        f.press()
        f.press(SteeringGroup.MODE)
        f.click()
        f.click(SteeringGroup.MODE)
        f.scheduler.advance(SteeringKeyTiming.DOUBLE_WINDOW_MS)
        assertEquals(
            listOf(
                SteeringGroup.GELLY to SteeringGesture.SINGLE,
                SteeringGroup.MODE to SteeringGesture.SINGLE,
            ),
            f.fired,
        )
    }

    @Test
    fun `unmapped slot never fires`() {
        val f =
            Fixture(
                SteeringGesture.entries.associate { (SteeringGroup.GELLY to it) to false } +
                    SteeringGesture.entries.associate { (SteeringGroup.MODE to it) to false },
            )
        f.press()
        f.click()
        f.press()
        f.click()
        f.scheduler.advance(2000)
        assertFalse(f.fired.isNotEmpty())
        assertEquals(SteeringAction.GO_HOME, SteeringMapping { _, _ -> null }.action(SteeringGroup.GELLY, SteeringGesture.SINGLE))
    }
}
