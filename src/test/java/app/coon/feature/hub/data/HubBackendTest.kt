package app.coon.feature.hub.data

import app.coon.core.data.ForegroundWork
import app.coon.feature.hub.domain.HubInstalled
import app.coon.feature.hub.domain.HubRules
import app.coon.feature.hub.domain.HubStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.security.Provider
import java.security.Security
import java.util.concurrent.CancellationException

class HubBackendTest {
    private val parser = HubCatalogParser()
    private val base = "https://example.com/hub.json"

    private fun artifact(version: Long = 3) =
        mapOf(
            "versionCode" to version,
            "sha256" to "a".repeat(64),
            "apk" to "https://example.com/app.apk",
            "size" to 10L,
        )

    private fun release(
        version: Long = 3,
        status: String = "stable",
        date: String = "2026-11-12",
    ) = artifact(version) + mapOf("status" to status, "releaseAt" to date)

    private fun app(extra: Map<String, Any> = emptyMap()) =
        mapOf(
            "package" to "com.example.app",
            "name" to "Example",
            "summary" to "",
            "tags" to listOf("Tag"),
            "releases" to listOf(release()),
        ) + extra

    private fun parse(app: Map<String, Any> = app()) = parser.parseObject(mapOf("schemaVersion" to 2, "apps" to listOf(app)), base).single()

    private fun rejects(block: () -> Unit) {
        assertTrue(runCatching(block).isFailure)
    }

    @Test fun selectsHighestVersionIncludingBetaAndResolvesIcons() {
        val app = parse(app(mapOf("icon" to "icons/example.webp", "releases" to listOf(release(), release(9, "beta", "2026-11-11")))))
        assertEquals(9L, app.latest!!.artifact.versionCode)
        assertEquals("beta", app.latest!!.status)
        assertEquals("https://example.com/icons/example.webp", app.icon)
    }

    @Test fun rejectsUnknownStatusSchemaCategoryAndInsecureArtifacts() {
        rejects { parse(app(mapOf("releases" to listOf(release(status = "preview"))))) }
        rejects { parser.parseObject(mapOf("schemaVersion" to 1, "apps" to emptyList<Any>()), base) }
        rejects { parse(app(mapOf("category" to "old"))) }
        rejects { parse(app(mapOf("releases" to listOf(release() + ("apk" to "http://example.com/a.apk"))))) }
        rejects { parse(app(mapOf("icon" to "icons/../secret.png"))) }
        rejects { parse(app(mapOf("releases" to listOf(release(), release())))) }
        rejects { parse(app(mapOf("releases" to emptyList<Any>()))) }
        rejects { parse(app(mapOf("postInstall" to listOf("start-service:com.other/.Service")))) }
        rejects { parse(app(mapOf("factories" to listOf(mapOf("versionCode" to 1), mapOf("versionCode" to 1))))) }
        rejects { parse(app(mapOf("factories" to listOf(mapOf("versionCode" to 1, "apk" to "http://example.com/a.apk"))))) }
        rejects { parse(app(mapOf("factories" to listOf(mapOf("versionCode" to 1, "sha256" to "z".repeat(64)))))) }
        rejects { parse(app(mapOf("factories" to listOf(mapOf("versionCode" to 1, "size" to 0L))))) }
        rejects { parse(app(mapOf("factories" to listOf(mapOf("versionCode" to 1, "extra" to "x"))))) }
    }

    @Test fun missingDependenciesWarnButNeverBlockAndNoDowngrade() {
        val app = parse(app(mapOf("requires" to listOf("com.example.dependency"))))
        val absent = HubRules.entry(app, null, emptySet())
        assertTrue(absent.canInstall)
        assertEquals(listOf("com.example.dependency"), absent.missingDependencies)
        assertEquals(HubStatus.INSTALLED, HubRules.entry(app, HubInstalled(3, false, false), emptySet()).status)
        assertEquals(HubStatus.NEWER, HubRules.entry(app, HubInstalled(4, false, false), emptySet()).status)
        assertFalse(HubRules.entry(app, HubInstalled(4, false, false), emptySet()).canInstall)
    }

    @Test fun factoriesAreLooseMetadataThatNeverGateInstallation() {
        val app =
            parse(
                app(
                    mapOf(
                        "factories" to
                            listOf(
                                mapOf("versionCode" to 1),
                                artifact(260107718) + mapOf("sha256" to null, "size" to null),
                            ),
                    ),
                ),
            )
        assertEquals(listOf(1L, 260107718L), app.factories.map { it.versionCode })
        assertTrue(app.factories[1].apk!!.endsWith("app.apk"))
        assertTrue(HubRules.entry(app, null, emptySet()).canInstall)
        assertTrue(HubRules.entry(app, HubInstalled(2, true, true), emptySet()).canInstall)
    }

    @Test fun systemPatchRequiresActualFactoryHashButRollbackDoesNot() {
        val app = parse(app())
        assertTrue(HubRules.entry(app, null, emptySet()).canInstall)
        assertFalse(HubRules.entry(app, HubInstalled(1, true, false), emptySet()).canUninstall)
        assertTrue(HubRules.entry(app, HubInstalled(1, true, true), emptySet()).canUninstall)
        val newer = HubRules.entry(app, HubInstalled(4, true, true), emptySet())
        assertFalse(newer.canInstall)
        assertTrue(newer.canUninstall)
    }

    @Test fun coonIsNeverMutable() {
        val app = parse(app(mapOf("package" to "app.coon")))
        val entry = HubRules.entry(app, HubInstalled(1, false, false), emptySet())
        assertFalse(entry.canInstall)
        assertFalse(entry.canUninstall)
    }

    @Test fun streamingBoundsHashAndCancellation() {
        val output = ByteArrayOutputStream()
        val result = HubFiles.copyAndDigest(ByteArrayInputStream("abc".toByteArray()), output, 3, ForegroundWork())
        assertEquals(3L, result.first)
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", result.second)
        assertEquals("abc", output.toString())
        rejects { HubFiles.copy(ByteArrayInputStream(ByteArray(4)), output, 3, ForegroundWork()) }
        val cancelled = ForegroundWork().also { it.cancel() }
        assertTrue(
            runCatching {
                HubFiles.copy(ByteArrayInputStream(ByteArray(4)), output, 4, cancelled)
            }.exceptionOrNull() is CancellationException,
        )
    }

    @Test fun copyingDoesNotCreateSha256Digest() {
        val digest = MessageDigest.getInstance("SHA-256")
        var created = 0
        val provider =
            object : Provider("HubCopyTest", 1.0, "Hub copy digest probe") {
                init {
                    putService(
                        object : Service(this, "MessageDigest", "SHA-256", digest.javaClass.name, null, null) {
                            override fun newInstance(constructorParameter: Any?): Any {
                                created++
                                return digest
                            }
                        },
                    )
                }
            }
        Security.insertProviderAt(provider, 1)
        try {
            val output = ByteArrayOutputStream()
            HubFiles.copy(ByteArrayInputStream("abc".toByteArray()), output, 3, ForegroundWork())
            assertEquals("abc", output.toString())
            assertEquals(0, created)
            val verified = HubFiles.copyAndDigest(ByteArrayInputStream("abc".toByteArray()), null, 3, ForegroundWork())
            assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", verified.second)
            assertEquals(1, created)
        } finally {
            Security.removeProvider(provider.name)
        }
    }

    @Test fun bothCopyModesPreserveChunkedBytesProgressAndLimits() {
        val bytes = ByteArray(131_073) { it.toByte() }
        listOf(false, true).forEach { hash ->
            val output = ByteArrayOutputStream()
            val progress = mutableListOf<Long>()
            val input = ByteArrayInputStream(bytes)
            val count =
                if (hash) {
                    HubFiles.copyAndDigest(input, output, bytes.size.toLong(), ForegroundWork(), progress::add).first
                } else {
                    HubFiles.copy(input, output, bytes.size.toLong(), ForegroundWork(), progress::add)
                }
            assertEquals(bytes.size.toLong(), count)
            assertTrue(bytes.contentEquals(output.toByteArray()))
            assertEquals(listOf(65_536L, 131_072L, 131_073L), progress)
            val limited = ByteArrayOutputStream()
            val failure =
                runCatching {
                    if (hash) {
                        HubFiles.copyAndDigest(ByteArrayInputStream(bytes), limited, 65_536, ForegroundWork())
                    } else {
                        HubFiles.copy(ByteArrayInputStream(bytes), limited, 65_536, ForegroundWork())
                    }
                }.exceptionOrNull()
            assertTrue(failure is IllegalArgumentException)
            assertEquals(65_536, limited.size())
        }
    }

    @Test fun bothCopyModesCancelDuringStreamingBeforeCommit() {
        listOf(false, true).forEach { hash ->
            listOf(3, 131_073).forEach { size ->
                val work = ForegroundWork()
                val output = ByteArrayOutputStream()
                var committed = false
                val failure =
                    runCatching {
                        val input = ByteArrayInputStream(ByteArray(size))
                        if (hash) {
                            HubFiles.copyAndDigest(input, output, size.toLong(), work) { work.cancel() }
                        } else {
                            HubFiles.copy(input, output, size.toLong(), work) { work.cancel() }
                        }
                        work.commit { committed = true }
                    }.exceptionOrNull()
                assertTrue(failure is CancellationException)
                assertEquals(minOf(size, 65_536), output.size())
                assertFalse(committed)
                assertFalse(work.committed)
            }
        }
    }

    @Test fun fileDigestStillVerifiesSha256() {
        val file = java.io.File.createTempFile("hub-digest", ".apk")
        try {
            file.writeText("abc")
            assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", HubFiles.digest(file, ForegroundWork()))
            val work = ForegroundWork().also { it.cancel() }
            assertTrue(runCatching { HubFiles.digest(file, work) }.exceptionOrNull() is CancellationException)
        } finally {
            file.delete()
        }
    }

    @Test fun orphanDownloadsAreDeletedWithoutResuming() {
        val root =
            java.nio.file.Files
                .createTempDirectory("hub-test")
                .toFile()
        try {
            java.io.File(root, "abandoned.apk").writeText("partial")
            val nested = java.io.File(root, "old").also { it.mkdir() }
            java.io.File(nested, "partial").writeText("partial")
            HubFiles.cleanOrphans(root)
            assertTrue(root.isDirectory)
            assertEquals(0, root.listFiles()!!.size)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun cancellationCannotUndoCommitAndCancelledWorkCannotCommit() {
        val work = ForegroundWork()
        work.commit { }
        work.cancel()
        assertFalse(work.cancelled)
        assertTrue(work.committed)
        val cancelled = ForegroundWork().also { it.cancel() }
        var invoked = false
        rejects { cancelled.commit { invoked = true } }
        assertFalse(invoked)
    }
}
