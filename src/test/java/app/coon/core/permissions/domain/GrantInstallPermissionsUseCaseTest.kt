package app.coon.core.permissions.domain

import app.coon.core.permissions.data.datasource.system.PackagePermissionsDataSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GrantInstallPermissionsUseCaseTest {
    private class FakePermissions : PackagePermissionsDataSource {
        var permissions: List<AppPermission> = emptyList()
        val grants = mutableListOf<String>()
        val revokes = mutableListOf<String>()
        var readError: Exception? = null
        val writeErrors = mutableMapOf<String, Exception>()

        override fun permissions(packageName: String): AppPermissionPage {
            readError?.let { throw it }
            return AppPermissionPage(permissions, permissions.size)
        }

        override fun permissionsOfArchive(path: String): AppPermissionPage = AppPermissionPage(permissions, permissions.size)

        override fun setAppOpModeCompat(
            packageName: String,
            opCode: Int,
            mode: Int,
        ) {
            // không dùng trong test này
        }

        override fun appOps(packageName: String): List<AppOpEntry> = emptyList()

        override fun setAccess(
            packageName: String,
            permission: String,
            grant: Boolean,
        ) {
            writeErrors[permission]?.let { throw it }
            if (grant) grants += permission else revokes += permission
        }
    }

    @Test fun updateNeverTouchesPermissions() {
        val source = FakePermissions()
        source.permissions =
            listOf(AppPermission("android.permission.CAMERA", true, false, "CAMERA", false))
        val useCase = GrantInstallPermissionsUseCase(source)
        val result = useCase("com.example", freshInstall = false)
        assertTrue(result.skipped)
        assertFalse(result.complete)
        assertTrue(result.errors.isEmpty())
        assertTrue(source.grants.isEmpty() && source.revokes.isEmpty())
    }

    @Test fun freshInstallGrantsOnlyMissingAndReportsComplete() {
        val source = FakePermissions()
        source.permissions =
            listOf(
                AppPermission("android.permission.CAMERA", true, false, "CAMERA", false),
                AppPermission("android.permission.ACCESS_FINE_LOCATION", true, true, "FINE_LOCATION", false),
                AppPermission("a.permission.AppOpOnly", false, false, "APPOP_OP", true),
                AppPermission("a.permission.Normal", false, true, null, null),
            )
        val result = GrantInstallPermissionsUseCase(source)("com.example", freshInstall = true)
        assertFalse(result.skipped)
        assertEquals(listOf("android.permission.CAMERA"), result.granted)
        assertEquals(listOf("android.permission.CAMERA"), source.grants)
        assertTrue(result.failed.isEmpty())
        assertTrue(result.complete)
        assertTrue(result.errors.isEmpty())
    }

    @Test fun perPermissionFailureIsCollectedWithoutBreakingOthers() {
        val source = FakePermissions()
        source.permissions =
            listOf(
                AppPermission("a.permission.One", true, false, "ONE", false),
                AppPermission("a.permission.Two", true, false, "TWO", false),
            )
        source.writeErrors["a.permission.One"] = SecurityException("denied")
        val result = GrantInstallPermissionsUseCase(source)("com.example", freshInstall = true)
        assertFalse(result.complete)
        assertEquals(listOf("a.permission.Two"), result.granted)
        assertEquals(mapOf("a.permission.One" to "denied"), result.failed)
        assertEquals(listOf("a.permission.One: denied"), result.errors)
    }

    @Test fun readFailureSurfacesAsExceptionCallerCanSwallow() {
        val source = FakePermissions()
        source.readError = IllegalStateException("pm dead")
        val failure =
            runCatching { GrantInstallPermissionsUseCase(source)("com.example", freshInstall = true) }
        assertTrue(failure.exceptionOrNull() is IllegalStateException)
    }

    @Test fun appAlreadySufficientGrantsNothingAndStaysComplete() {
        val source = FakePermissions()
        source.permissions = listOf(AppPermission("android.permission.CAMERA", true, true, "CAMERA", true))
        val result = GrantInstallPermissionsUseCase(source)("com.example", freshInstall = true)
        assertTrue(result.granted.isEmpty())
        assertTrue(result.complete)
        assertTrue(source.grants.isEmpty())
    }
}
