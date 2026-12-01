package app.coon.feature.apps.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AppsRulesTest {
    @Test fun classifiesUserUpdatedAndSystemAppsFromFlags() {
        assertEquals(AppKind.USER, AppRules.kind(0))
        assertEquals(AppKind.SYSTEM, AppRules.kind(AppRules.FLAG_SYSTEM))
        assertEquals(
            AppKind.UPDATED_SYSTEM,
            AppRules.kind(AppRules.FLAG_SYSTEM or AppRules.FLAG_UPDATED_SYSTEM_APP),
        )
        assertEquals(AppKind.USER, AppRules.kind(AppRules.FLAG_UPDATED_SYSTEM_APP))
    }

    @Test fun groupsUserFirstThenUpdatedSystemThenSystemByLabel() {
        val user = InstalledApp("b.user", "Zalo", "1.0", 1, AppKind.USER, true)
        val user2 = InstalledApp("a.user", "abc", "1.0", 1, AppKind.USER, true)
        val updated = InstalledApp("s.updated", "Stagelight", "1.2", 105, AppKind.UPDATED_SYSTEM, true)
        val system = InstalledApp("s.sys", "SystemUI", "9", 9, AppKind.SYSTEM, true)
        val sorted = AppRules.sorted(listOf(system, user, updated, user2))
        assertEquals(listOf(user2, user, updated, system), sorted)
    }

    @Test fun sortingFallsBackToPackageNameWhenLabelsEqualCaseInsensitive() {
        val first = InstalledApp("com.a", "Coon", "1.0", 1, AppKind.USER, true)
        val second = InstalledApp("com.b", "coon", "2.0", 2, AppKind.USER, true)
        assertEquals(listOf(first, second), AppRules.sorted(listOf(second, first)))
    }
}
