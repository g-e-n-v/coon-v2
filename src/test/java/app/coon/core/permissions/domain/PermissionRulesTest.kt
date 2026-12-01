package app.coon.core.permissions.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionRulesTest {
    private fun permission(
        name: String = "android.permission.CAMERA",
        runtime: Boolean = true,
        granted: Boolean = false,
        appOp: String? = null,
        appOpAllowed: Boolean? = null,
    ): AppPermission = AppPermission(name, runtime, granted, appOp, appOpAllowed)

    @Test fun accessClassifiesGrantedAppopAndDenied() {
        assertEquals(PermissionAccess.GRANTED, PermissionRules.access(permission(granted = true)))
        assertEquals(PermissionAccess.APPOP, PermissionRules.access(permission(appOp = "CAMERA", appOpAllowed = true)))
        assertEquals(PermissionAccess.DENIED, PermissionRules.access(permission(appOp = "CAMERA", appOpAllowed = false)))
        assertEquals(PermissionAccess.DENIED, PermissionRules.access(permission()))
        assertEquals(
            PermissionAccess.DENIED,
            PermissionRules.access(permission(appOp = "CAMERA", appOpAllowed = null)),
        )
    }

    @Test fun visibleKeepsRuntimeAndAppopAttachedPermissionsOnly() {
        val items =
            listOf(
                permission("android.permission.CAMERA", runtime = true, appOp = null),
                permission("android.permission.ACCESS_FINE_LOCATION", runtime = true, appOp = "FINE_LOCATION"),
                permission("android.permission.BODY_SENSORS", runtime = false, appOp = null),
                permission("android.permission.PACKAGE_USAGE_STATS", runtime = false, appOp = "PACKAGE_USAGE_STATS"),
            )
        val visible = PermissionRules.visible(items)
        assertEquals(
            listOf("android.permission.CAMERA", "android.permission.ACCESS_FINE_LOCATION", "android.permission.PACKAGE_USAGE_STATS"),
            visible.map { it.name },
        )
    }

    @Test fun missingCountsOnlyDeniedAndSufficientChecksCompleteness() {
        val items =
            listOf(
                permission("a.permission.One", granted = true),
                permission("a.permission.Two", appOp = "OP_TWO", appOpAllowed = true),
                permission("a.permission.Three"),
                permission("a.permission.Four", appOp = "OP_FOUR", appOpAllowed = false),
            )
        assertEquals(listOf("a.permission.Three", "a.permission.Four"), PermissionRules.missing(items).map { it.name })
        assertFalse(PermissionRules.sufficient(items))
        assertTrue(PermissionRules.sufficient(listOf(permission(granted = true))))
        assertTrue(PermissionRules.sufficient(emptyList()))
    }

    @Test fun shortNameKeepsLastSegment() {
        assertEquals("CAMERA", PermissionRules.shortName("android.permission.CAMERA"))
        assertEquals("SINGLE", PermissionRules.shortName("SINGLE"))
    }
}
