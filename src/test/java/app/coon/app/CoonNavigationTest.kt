package app.coon.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoonNavigationTest {
    @Test
    fun `pattern matching accepts case query and fragment but no path suffix`() {
        for (destination in Destination.entries) {
            val variants =
                listOf(
                    destination.uri.uppercase(),
                    destination.uri + "?q=1",
                    destination.uri + "#fragment",
                    destination.uri + "?q=1#fragment",
                )
            for (uri in variants) {
                val navigation = CoonNavigation()
                assertTrue(navigation.openLink(uri))
                assertEquals(destination, navigation.selected)
            }
        }
    }

    @Test
    fun `rail without Home keeps actual external root and restores complete history`() {
        val navigation = CoonNavigation()
        navigation.openLink("coon://apps")
        navigation.navigate(Destination.HUB)
        navigation.navigate(Destination.SETTINGS)
        val restored = CoonNavigation(navigation.snapshot())
        assertTrue(restored.back())
        assertEquals(Destination.HUB, restored.selected)
        assertTrue(restored.back())
        assertEquals(Destination.APPS, restored.selected)
        assertFalse(restored.back())
    }

    @Test
    fun `Home selection establishes pop target without deleting external history below it`() {
        val navigation = CoonNavigation()
        navigation.openLink("coon://apps")
        navigation.navigate(Destination.HUB)
        navigation.navigate(Destination.HOME)
        navigation.navigate(Destination.SETTINGS)
        navigation.navigate(Destination.VEHICLE_INFO)
        assertTrue(navigation.back())
        assertEquals(Destination.HOME, navigation.selected)
        assertTrue(navigation.back())
        assertEquals(Destination.HUB, navigation.selected)
        assertTrue(navigation.back())
        assertEquals(Destination.APPS, navigation.selected)
        assertFalse(navigation.back())
    }

    @Test
    fun `external link without new task exits directly including after restoration`() {
        for (destination in Destination.entries) {
            val navigation = CoonNavigation()
            assertTrue(navigation.openLink(destination.uri))
            assertEquals(destination, navigation.selected)
            assertFalse(navigation.back())
            val saved = navigation.snapshot()
            assertFalse(saved.homeParent)
            assertFalse(CoonNavigation(saved).back())
        }
    }

    @Test
    fun `reselect keeps external exit semantics and new task link rebuilds Home parent`() {
        val navigation = CoonNavigation()
        navigation.openLink("coon://apps", newTask = false)
        navigation.navigate(Destination.APPS)
        assertFalse(navigation.back())
        assertFalse(navigation.openLink("coon://unknown", newTask = true))
        assertFalse(navigation.back())
        navigation.openLink("coon://apps", newTask = true)
        assertTrue(navigation.snapshot().homeParent)
        assertTrue(CoonNavigation(navigation.snapshot()).back())
        assertTrue(navigation.back())
        assertEquals(Destination.HOME, navigation.selected)
        assertFalse(navigation.back())
    }

    @Test
    fun `rail replaces previous tab and reselect does not add Back entries`() {
        val navigation = CoonNavigation()
        navigation.paintIndex = 4
        for (destination in Destination.entries) {
            navigation.navigate(destination)
            navigation.navigate(destination)
            assertEquals(destination, navigation.selected)
        }
        org.junit.Assert.assertTrue(navigation.back())
        assertEquals(Destination.HOME, navigation.selected)
        assertEquals(4, navigation.paintIndex)
        assertFalse(navigation.back())
        navigation.navigate(Destination.APPS)
        navigation.navigate(Destination.HOME)
        assertFalse(navigation.back())
    }

    @Test
    fun `exact external links select their destination with Home as Back parent`() {
        val routes =
            listOf(
                "coon://home" to Destination.HOME,
                "coon://apps" to Destination.APPS,
                "coon://hub" to Destination.HUB,
                "coon://settings" to Destination.SETTINGS,
                "coon://vehicle-info" to Destination.VEHICLE_INFO,
            )
        assertEquals(routes.map { it.second }, Destination.entries)
        for ((uri, destination) in routes) {
            assertEquals(uri, destination.uri)
            val cold = CoonNavigation()
            assertTrue(cold.openLink(uri, newTask = true))
            assertEquals(destination, cold.selected)
            assertEquals(destination != Destination.HOME, cold.back())
            assertEquals(Destination.HOME, cold.selected)
            assertFalse(cold.back())

            val live = CoonNavigation()
            live.paintIndex = 3
            live.navigate(Destination.SETTINGS)
            assertTrue(live.openLink(uri, newTask = true))
            assertEquals(destination, live.selected)
            assertEquals(3, live.paintIndex)
            assertEquals(destination != Destination.HOME, live.back())
            assertFalse(live.back())
        }
    }

    @Test
    fun `unknown and malformed links leave current state untouched`() {
        val navigation = CoonNavigation()
        val links =
            listOf(
                null,
                "",
                "not a uri",
                "coon://unknown",
                "https://home",
                "coon:home",
                "coon://home/",
                "coon://home/child",
                "coon://user@home",
                "coon://home:80",
                "coon://%",
                " coon://home",
            )
        for (link in links) {
            assertFalse(navigation.openLink(link))
            assertEquals(Destination.HOME, navigation.selected)
        }
        navigation.navigate(Destination.HUB)
        navigation.paintIndex = 2
        for (link in links) {
            assertFalse(navigation.openLink(link))
            assertEquals(Destination.HUB, navigation.selected)
            assertEquals(2, navigation.paintIndex)
        }
    }

    @Test
    fun `snapshot restores tab and every paint without becoming a fresh launch preference`() {
        for (paint in 0..4) {
            for (destination in Destination.entries) {
                val original = CoonNavigation()
                original.paintIndex = paint
                original.navigate(destination)
                val saved = original.snapshot()
                assertEquals(destination.ordinal, saved.selectedIndex)
                assertEquals(paint, saved.paintIndex)
                val restored = CoonNavigation(CoonNavigation.Snapshot(saved.selectedIndex, saved.paintIndex))
                assertEquals(destination, restored.selected)
                assertEquals(paint, restored.paintIndex)
                original.navigate(Destination.HOME)
                original.paintIndex = 0
                assertEquals(destination, restored.selected)
                assertEquals(paint, restored.paintIndex)
                assertEquals(destination != Destination.HOME, restored.back())
                assertFalse(restored.back())
                assertEquals(0, CoonNavigation().paintIndex)
            }
        }
    }

    @Test
    fun `invalid restored primitives fall back to defaults`() {
        for (invalid in listOf(-1, 5, Int.MAX_VALUE, Int.MIN_VALUE)) {
            val restored = CoonNavigation(CoonNavigation.Snapshot(invalid, invalid))
            assertEquals(Destination.HOME, restored.selected)
            assertEquals(0, restored.paintIndex)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `paint below range is rejected`() {
        CoonNavigation().paintIndex = -1
    }

    @Test(expected = IllegalArgumentException::class)
    fun `paint above range is rejected`() {
        CoonNavigation().paintIndex = 5
    }

    @Test
    fun `fresh launch selects Home with white paint and Back exits`() {
        val navigation = CoonNavigation()

        assertEquals(Destination.HOME, navigation.selected)
        assertEquals(0, navigation.paintIndex)
        assertFalse(navigation.back())
    }
}
