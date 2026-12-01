package app.coon.feature.hub.ui

import app.coon.core.data.ForegroundWork
import app.coon.feature.hub.domain.HubIconIdentity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HubIconOwnerTest {
    private val image = HubIconIdentity("package", "https://icon/1")
    private val loads = mutableListOf<Load>()
    private val shown = mutableMapOf<String, String?>()
    private val owner =
        HubIconOwner<String>(
            load = { identity, callback -> Load(identity, callback).also { loads.add(it) } },
            sizeOf = { it.length },
            maxBytes = 6,
        )

    private class Load(
        val identity: HubIconIdentity,
        val complete: (String?) -> Unit,
    ) : ForegroundWork()

    private fun bind(
        target: String,
        identity: HubIconIdentity = image,
        retry: Boolean = false,
    ) = owner.bind(target, identity, retry) { shown[target] = it }

    @Test fun sharedTargetsAndModalCloseKeepOneRequest() {
        owner.start()
        bind("card")
        bind("modal", retry = true)
        assertEquals(1, loads.size)
        owner.unbind("modal")
        assertTrue(!loads.single().cancelled)
        loads.single().complete("icon")
        assertEquals("icon", shown["card"])
        assertEquals(null, shown["modal"])
        bind("modal", retry = true)
        assertEquals("icon", shown["modal"])
        assertEquals(1, loads.size)
    }

    @Test fun filterReaddRejectsLateResultButRetainsCompletedCache() {
        owner.start()
        bind("card")
        owner.unbind("card")
        assertTrue(loads[0].cancelled)
        bind("card")
        loads[0].complete("stale")
        assertEquals(null, shown["card"])
        loads[1].complete("icon")
        owner.unbind("card")
        bind("card")
        assertEquals("icon", shown["card"])
        assertEquals(2, loads.size)
    }

    @Test fun stopStartRetriesRetainedTargetsAndRejectsOldCompletion() {
        owner.start()
        bind("card")
        owner.stop()
        loads[0].complete("old")
        owner.start()
        assertEquals(2, loads.size)
        loads[0].complete("old")
        assertEquals(null, shown["card"])
        loads[1].complete("icon")
        owner.stop()
        owner.start()
        assertEquals(2, loads.size)
        assertEquals("icon", shown["card"])
    }

    @Test fun themeReplacementPreservesPendingFailureAndNeverUpdatesOldTarget() {
        owner.start()
        bind("modal", retry = true)
        repeat(4) { index ->
            val old = if (index == 0) "modal" else "theme${index - 1}"
            owner.replace(old, "theme$index") { shown["theme$index"] = it }
        }
        assertEquals(1, loads.size)
        loads[0].complete(null)
        owner.replace("theme3", "night") { shown["night"] = it }
        bind("night", retry = true)
        assertEquals(1, loads.size)
        owner.unbind("night")
        bind("modal2", retry = true)
        assertEquals(2, loads.size)
        loads[1].complete("icon")
        assertEquals(null, shown["modal"])
        assertEquals(null, shown["night"])
        assertEquals("icon", shown["modal2"])
    }

    @Test fun failureDoesNotRetryOnRebindOrFilterButReopeningHubDoes() {
        owner.start()
        bind("card")
        loads[0].complete(null)
        repeat(3) { bind("card") }
        owner.unbind("card")
        bind("card")
        assertEquals(1, loads.size)
        owner.stop()
        owner.start()
        assertEquals(2, loads.size)
    }

    @Test fun changedUrlInvalidatesTargetAndOldResult() {
        owner.start()
        bind("card")
        val changed = image.copy(url = "https://icon/2")
        bind("card", changed)
        assertTrue(loads[0].cancelled)
        loads[0].complete("old")
        assertEquals(null, shown["card"])
        assertEquals(changed, loads[1].identity)
        loads[1].complete("new")
        assertEquals("new", shown["card"])
    }

    @Test fun cacheIsBoundedAndRecentlyUsedEntriesSurvive() {
        owner.start()
        bind("a")
        loads.last().complete("aaa")
        bind("b", image.copy(packageName = "b"))
        loads.last().complete("bbb")
        bind("again")
        bind("c", image.copy(packageName = "c"))
        loads.last().complete("ccc")
        owner.unbind("b")
        bind("b", image.copy(packageName = "b"))
        assertEquals(4, loads.size)
        owner.unbind("again")
        bind("again")
        assertEquals("aaa", shown["again"])
        assertEquals(4, loads.size)
    }
}
