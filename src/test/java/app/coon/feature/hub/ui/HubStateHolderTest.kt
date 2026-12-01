package app.coon.feature.hub.ui

import app.coon.core.data.ForegroundWork
import app.coon.feature.hub.data.HubRepository
import app.coon.feature.hub.domain.HubApp
import app.coon.feature.hub.domain.HubArtifact
import app.coon.feature.hub.domain.HubEntry
import app.coon.feature.hub.domain.HubInstalled
import app.coon.feature.hub.domain.HubOperation
import app.coon.feature.hub.domain.HubRelease
import app.coon.feature.hub.domain.HubSnapshot
import app.coon.feature.hub.domain.HubStage
import app.coon.feature.hub.domain.HubStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

@Suppress("LargeClass")
class HubStateHolderTest {
    private val repository = FakeRepository()
    private var now = 1000L
    private val holder = HubStateHolder(repository, { "text:$it" }, { now })

    @Test
    fun searchIgnoresVietnameseAccentsCaseAndCrossedD() {
        load(entry(name = "ĐỒNG HỒ", summary = "Dẫn đường"))
        for (query in listOf("dong ho", "Đồng", "DAN DUONG", "  duong  ", "example.app")) {
            holder.query(query)
            assertEquals(query, listOf("example.app"), packages())
        }
        holder.query("absent")
        assertTrue(holder.state.cards.isEmpty())
    }

    @Test
    fun tagsAreSearchableCountedGloballyAndCombinedWithQuery() {
        load(
            entry(tags = listOf("Âm thanh", "Xe")),
            entry(packageName = "example.other", name = "Khác", tags = listOf("Xe")),
        )
        assertEquals(listOf(HubTagModel("text:all", 2), HubTagModel("Âm thanh", 1), HubTagModel("Xe", 2)), holder.state.tags)
        holder.query("am thanh")
        assertEquals(listOf("example.app"), packages())
        holder.tag("Xe")
        assertEquals(listOf("example.app"), packages())
        holder.tag("absent")
        assertTrue(holder.state.cards.isEmpty())
        holder.reset()
        assertEquals(2, holder.state.cards.size)
        assertEquals("", holder.state.query)
        assertNull(holder.state.selectedTag)
    }

    @Test
    fun packageDeepLinkIsExactAndWorksBeforeCatalogArrives() {
        holder.openPackage("example.app")
        holder.start()
        repository.refreshes.last().succeed(HubSnapshot(listOf(entry(), entry(packageName = "example.app.extra"))))
        assertEquals(listOf("example.app"), packages())
        holder.tag("missing")
        holder.openPackage("example.app")
        assertNull(holder.state.selectedTag)
        assertEquals(listOf("example.app"), packages())
        holder.query("example")
        assertEquals(2, holder.state.cards.size)
        holder.openPackage("missing.app")
        assertTrue(holder.state.cards.isEmpty())
        holder.reset()
        assertEquals(2, holder.state.cards.size)
    }

    @Test
    fun cardMetadataAndAllActionKindsAreMapped() {
        load(
            entry(),
            entry(packageName = "example.update", status = HubStatus.UPDATE, installed = HubInstalled(1, false, false)),
            entry(packageName = "example.remove", status = HubStatus.INSTALLED, installed = HubInstalled(2, false, false)),
            entry(packageName = "example.system", status = HubStatus.INSTALLED, installed = HubInstalled(2, true, true)),
            entry(packageName = "example.blocked", status = HubStatus.NEWER, installed = HubInstalled(4, true, false)),
            entry(packageName = "app.coon", status = HubStatus.SELF, installed = HubInstalled(2, true, true)),
        )
        assertEquals(
            listOf(
                HubCardAction.INSTALL,
                HubCardAction.UPDATE,
                HubCardAction.UNINSTALL,
                HubCardAction.REMOVE_UPDATES,
                HubCardAction.BLOCKED,
                HubCardAction.BLOCKED,
            ),
            holder.state.cards.map { it.action },
        )
        val card = holder.state.cards.first()
        assertEquals("02/01/2026", card.dateText)
        assertEquals("v2 · beta", card.versionText)
        assertEquals("1,0 MB", card.sizeText)
        holder.action("app.coon")
        holder.action("unknown.app")
        assertNull(holder.state.operation)
        assertTrue(repository.installs.isEmpty())
    }

    @Test
    fun refreshIsForegroundOnlyAndStartStopAreIdempotent() {
        holder.refresh()
        assertTrue(repository.refreshes.isEmpty())
        holder.start()
        holder.start()
        assertTrue(holder.state.loading)
        assertEquals(1, repository.refreshes.size)
        holder.stop()
        holder.stop()
        assertEquals(1, repository.refreshes.first().cancellations)
        assertEquals(1, repository.foregroundCancellations)
        holder.refresh()
        assertEquals(1, repository.refreshes.size)
        holder.start()
        assertEquals(2, repository.refreshes.size)
    }

    @Test
    fun supersededRefreshCannotReplaceNewerCatalogOrReportError() {
        holder.start()
        val old = repository.refreshes.last()
        holder.refresh()
        assertEquals(1, old.cancellations)
        repository.refreshes.last().succeed(HubSnapshot(listOf(entry(packageName = "example.new"))))
        old.succeed(HubSnapshot(listOf(entry(packageName = "example.old"))))
        old.fail()
        assertEquals(listOf("example.new"), packages())
        assertNull(holder.state.error)
    }

    @Test
    fun refreshAfterStopOrDestroyCannotPublishEvenAfterRestart() {
        holder.start()
        val stopped = repository.refreshes.last()
        holder.stop()
        holder.start()
        stopped.succeed(HubSnapshot(listOf(entry())))
        assertTrue(holder.state.cards.isEmpty())
        val destroyed = repository.refreshes.last()
        holder.destroy()
        val snapshot = holder.state
        destroyed.succeed(HubSnapshot(listOf(entry())))
        destroyed.fail()
        holder.start()
        assertEquals(snapshot, holder.state)
        assertEquals(2, repository.refreshes.size)
    }

    @Test
    fun refreshFailurePreservesCardsAndRetryClearsError() {
        load(entry())
        holder.refresh()
        assertFalse(holder.state.loading)
        repository.refreshes.last().fail()
        assertEquals("text:catalog_error", holder.state.error)
        assertEquals(listOf("example.app"), packages())
        holder.refresh()
        assertNull(holder.state.error)
        repository.refreshes.last().succeed(HubSnapshot(emptyList()))
        assertFalse(holder.state.loading)
        assertTrue(holder.state.cards.isEmpty())
    }

    @Test
    fun listenerReceivesSnapshotCanDetachAndIsSilentWhileStopped() {
        val states = mutableListOf<HubViewState>()
        holder.observe(states::add)
        assertEquals(listOf(HubViewState()), states)
        holder.start()
        assertEquals(holder.state, states.last())
        holder.observe(null)
        val detachedCount = states.size
        holder.query("detached")
        assertEquals(detachedCount, states.size)
        holder.observe(states::add)
        assertEquals("detached", states.last().query)
        holder.stop()
        val stoppedCount = states.size
        holder.query("silent")
        assertEquals(stoppedCount, states.size)
        holder.destroy()
        holder.query("destroyed")
        assertEquals(stoppedCount, states.size)
    }

    @Test
    fun missingDependenciesRequireExplicitConfirmationAndNeverInstallDependencies() {
        load(entry(missing = listOf("example.dependency", "example.service")))
        holder.action("example.app")
        assertEquals(HubOperationPhase.CONFIRM, operation().phase)
        assertEquals(
            listOf("text:missing_dependency: example.dependency", "text:missing_dependency: example.service"),
            operation().warnings,
        )
        assertTrue(repository.installs.isEmpty())
        holder.confirm()
        assertEquals(listOf("example.app"), repository.installs.map { it.first })
        assertEquals(HubOperationPhase.DOWNLOAD, operation().phase)
    }

    @Test
    fun repeatedConfirmationStartsOnlyOneInstallAndKeepsItsCancellationHandle() {
        load(entry(missing = listOf("example.dependency")))
        holder.action("example.app")
        holder.confirm()
        holder.confirm()
        assertEquals(1, repository.installs.size)
        holder.cancel()
        assertEquals(
            1,
            repository.installs
                .single()
                .second.cancellations,
        )
        assertNull(holder.state.operation)
    }

    @Test
    fun automaticInstallCannotBeSubmittedAgainByConfirmation() {
        load(entry())
        holder.action("example.app")
        holder.confirm()
        holder.confirm()
        assertEquals(1, repository.installs.size)
    }

    @Test
    fun cancellingDependencyConfirmationDoesNotStartRepositoryWork() {
        load(entry(missing = listOf("example.dependency")))
        holder.action("example.app")
        holder.dismiss()
        holder.confirm()
        assertNull(holder.state.operation)
        assertTrue(repository.installs.isEmpty())
    }

    @Test
    fun installAndUpdateWithoutWarningsStartImmediatelyAndIgnoreOtherActions() {
        load(entry(status = HubStatus.UPDATE, installed = HubInstalled(1, false, false)))
        holder.action("example.app")
        assertEquals(HubCardAction.UPDATE, operation().action)
        assertEquals(1, repository.installs.size)
        holder.action("example.app")
        assertEquals(1, repository.installs.size)
        assertTrue(repository.uninstalls.isEmpty())
    }

    @Test
    fun ordinaryUninstallRequiresConfirmationAndDelegatesOnlyTargetPackage() {
        load(entry(status = HubStatus.INSTALLED, installed = HubInstalled(2, false, false), missing = listOf("example.missing")))
        holder.action("example.app")
        assertEquals(HubCardAction.UNINSTALL, operation().action)
        assertEquals(HubOperationPhase.CONFIRM, operation().phase)
        assertTrue(operation().warnings.isEmpty())
        assertTrue(repository.uninstalls.isEmpty())
        holder.confirm()
        assertEquals(listOf("example.app"), repository.uninstalls.map { it.first })
        assertEquals(HubOperationPhase.UNINSTALL, operation().phase)
        assertFalse(operation().canCancel)
        assertTrue(repository.installs.isEmpty())
    }

    @Test
    fun updatedSystemAppUsesRemoveUpdatesActionAndUninstallApi() {
        load(entry(status = HubStatus.INSTALLED, installed = HubInstalled(2, true, true)))
        holder.action("example.app")
        assertEquals(HubCardAction.REMOVE_UPDATES, operation().action)
        assertEquals(HubOperationPhase.CONFIRM, operation().phase)
        holder.confirm()
        holder.confirm()
        assertEquals(1, repository.uninstalls.size)
        assertTrue(repository.installs.isEmpty())
    }

    @Test
    fun updatableSystemAppOffersSecondaryRollbackWithIndependentConfirmation() {
        load(
            entry(
                status = HubStatus.UPDATE,
                installed = HubInstalled(1, true, true),
                missing = listOf("example.dependency"),
            ),
        )
        val card = holder.state.cards.single()
        assertEquals(HubCardAction.UPDATE, card.action)
        assertEquals(HubCardAction.REMOVE_UPDATES, card.secondaryAction)
        holder.removeUpdates("example.app")
        assertEquals(HubCardAction.REMOVE_UPDATES, operation().action)
        assertEquals(HubOperationPhase.CONFIRM, operation().phase)
        assertTrue(operation().warnings.isEmpty())
        assertTrue(repository.installs.isEmpty())
        assertTrue(repository.uninstalls.isEmpty())
        holder.confirm()
        assertEquals(listOf("example.app"), repository.uninstalls.map { it.first })
        assertEquals(HubOperationPhase.UNINSTALL, operation().phase)
        assertFalse(operation().canCancel)
        assertTrue(repository.installs.isEmpty())
    }

    @Test
    fun secondaryRollbackConfirmationCanBeCancelledWithoutUninstalling() {
        load(entry(status = HubStatus.UPDATE, installed = HubInstalled(1, true, true)))
        holder.removeUpdates("example.app")
        holder.cancel()
        holder.confirm()
        assertNull(holder.state.operation)
        assertTrue(repository.uninstalls.isEmpty())
        assertTrue(repository.installs.isEmpty())
        holder.action("example.app")
        assertEquals(HubCardAction.UPDATE, operation().action)
        assertEquals(listOf("example.app"), repository.installs.map { it.first })
    }

    @Test
    fun rollbackDoesNotReplaceAnAlreadyRunningUpdate() {
        load(entry(status = HubStatus.UPDATE, installed = HubInstalled(1, true, true)))
        holder.action("example.app")
        val current = operation()
        holder.removeUpdates("example.app")
        assertEquals(current, operation())
        assertEquals(1, repository.installs.size)
        assertTrue(repository.uninstalls.isEmpty())
    }

    @Test
    fun secondaryRollbackIsAbsentAndRejectedForIneligiblePackages() {
        load(
            entry(),
            entry(packageName = "example.user", status = HubStatus.UPDATE, installed = HubInstalled(1, false, false)),
            entry(packageName = "example.factory", status = HubStatus.UPDATE, installed = HubInstalled(1, true, false)),
            entry(packageName = "example.installed", status = HubStatus.INSTALLED, installed = HubInstalled(2, true, true)),
            entry(packageName = "app.coon", status = HubStatus.SELF, installed = HubInstalled(2, true, true)),
        )
        assertTrue(holder.state.cards.all { it.secondaryAction == null })
        for (packageName in listOf("example.app", "example.user", "example.factory", "app.coon", "unknown.app")) {
            holder.removeUpdates(packageName)
            assertNull(holder.state.operation)
        }
        assertTrue(repository.uninstalls.isEmpty())
        assertTrue(repository.installs.isEmpty())
    }

    @Test
    fun unchangedSystemAppIsBlocked() {
        load(entry(status = HubStatus.INSTALLED, installed = HubInstalled(2, true, false)))
        assertEquals(
            HubCardAction.BLOCKED,
            holder.state.cards
                .single()
                .action,
        )
        holder.action("example.app")
        assertNull(holder.state.operation)
    }

    @Test
    fun downloadAndVerifyCancellationDelegateCleanupAndIgnoreLateResults() {
        for (stage in listOf(HubStage.DOWNLOADING, HubStage.VERIFYING)) {
            load(entry())
            holder.action("example.app")
            val task = repository.installs.last().second
            task.succeed(HubOperation("example.app", stage))
            assertTrue(operation().canCancel)
            holder.cancel()
            assertEquals(1, task.cancellations)
            assertNull(holder.state.operation)
            task.succeed(HubOperation("example.app", HubStage.COMPLETE, rebootToken = "late"))
            task.fail()
            assertNull(holder.state.operation)
            assertTrue(repository.reboots.isEmpty())
        }
    }

    @Test
    fun cancelledOperationCannotOverwriteNewOperation() {
        load(entry())
        holder.action("example.app")
        val old = repository.installs.last().second
        holder.cancel()
        holder.action("example.app")
        val current = operation()
        old.succeed(HubOperation("example.app", HubStage.COMPLETE))
        old.fail()
        assertEquals(current, operation())
    }

    @Test
    fun stopCancelsCancellableOperationAndDelegatesForegroundCleanup() {
        load(entry())
        holder.action("example.app")
        val task = repository.installs.single().second
        task.succeed(HubOperation("example.app", HubStage.VERIFYING))
        holder.stop()
        assertEquals(1, task.cancellations)
        assertEquals(1, repository.foregroundCancellations)
        task.fail()
        assertNull(holder.state.operation)
    }

    @Test
    fun stopCancelsQueuedUninstallAndRestartDoesNotRestoreItsModal() {
        load(entry(status = HubStatus.INSTALLED, installed = HubInstalled(2, false, false)))
        holder.action("example.app")
        holder.confirm()
        val task = repository.uninstalls.single().second
        assertEquals(HubOperationPhase.UNINSTALL, operation().phase)
        assertFalse(operation().canCancel)
        assertTrue(task.canCancel)
        holder.stop()
        assertEquals(1, task.cancellations)
        assertNull(holder.state.operation)
        holder.start()
        assertEquals(1, repository.refreshes.size)
        assertEquals(listOf("example.app"), packages())
        task.succeed(HubOperation("example.app", HubStage.UNINSTALLING))
        task.succeed(HubOperation("example.app", HubStage.COMPLETE))
        task.fail()
        assertNull(holder.state.operation)
        assertEquals(1, repository.foregroundCancellations)
        assertTrue(repository.reboots.isEmpty())
    }

    @Test
    fun restartWithLoadedCatalogReusesCardsWithoutRedownload() {
        load(entry())
        holder.stop()
        holder.start()
        assertEquals(1, repository.refreshes.size)
        assertEquals(listOf("example.app"), packages())
        holder.refresh()
        repository.refreshes.last().succeed(HubSnapshot(listOf(entry(), entry(packageName = "example.other", name = "Khác"))))
        assertEquals(2, repository.refreshes.size)
        assertEquals(2, holder.state.cards.size)
    }

    @Test
    fun cancellationDuringVerifyCommitRaceKeepsOperationAndAcceptsCompletion() {
        load(entry())
        holder.action("example.app")
        val task = repository.installs.single().second
        task.succeed(HubOperation("example.app", HubStage.VERIFYING))
        assertTrue(operation().canCancel)
        task.canCancel = false
        holder.cancel()
        assertEquals(1, task.cancellations)
        assertEquals(HubOperationPhase.VERIFY, operation().phase)
        task.succeed(HubOperation("example.app", HubStage.INSTALLING))
        assertEquals(HubOperationPhase.INSTALL, operation().phase)
        task.succeed(HubOperation("example.app", HubStage.COMPLETE))
        assertEquals(HubOperationPhase.DONE, operation().phase)
    }

    @Test
    fun stopDuringVerifyCommitRaceKeepsOperationAcrossRestart() {
        load(entry())
        holder.action("example.app")
        val task = repository.installs.single().second
        task.succeed(HubOperation("example.app", HubStage.VERIFYING))
        task.canCancel = false
        holder.stop()
        assertEquals(1, task.cancellations)
        assertEquals(HubOperationPhase.VERIFY, operation().phase)
        holder.start()
        task.succeed(HubOperation("example.app", HubStage.INSTALLING))
        assertFalse(operation().canCancel)
        task.succeed(HubOperation("example.app", HubStage.COMPLETE))
        assertEquals(HubOperationPhase.DONE, operation().phase)
    }

    @Test
    fun committedInstallCannotBeCancelledOrDismissedAndStopDoesNotCancelItsHandle() {
        load(entry())
        holder.action("example.app")
        val task = repository.installs.single().second
        task.succeed(HubOperation("example.app", HubStage.INSTALLING))
        assertFalse(operation().canCancel)
        holder.cancel()
        holder.dismiss()
        assertEquals(HubOperationPhase.INSTALL, operation().phase)
        holder.stop()
        assertEquals(0, task.cancellations)
        assertEquals(1, repository.foregroundCancellations)
    }

    @Test
    fun committedUninstallCannotBeCancelled() {
        load(entry(status = HubStatus.INSTALLED, installed = HubInstalled(2, false, false)))
        holder.action("example.app")
        holder.confirm()
        holder.cancel()
        holder.dismiss()
        assertEquals(HubOperationPhase.UNINSTALL, operation().phase)
        assertEquals(
            0,
            repository.uninstalls
                .single()
                .second.cancellations,
        )
    }

    @Test
    fun progressMapsRealBytesTotalSpeedAndCompletionRefreshesWithoutReboot() {
        load(entry())
        holder.action("example.app")
        val task = repository.installs.single().second
        now = 2000
        task.succeed(HubOperation("example.app", HubStage.DOWNLOADING, 512, 2048))
        assertEquals(512L, operation().downloadedBytes)
        assertEquals(2048L, operation().totalBytes)
        assertEquals(512L, operation().bytesPerSecond)
        now = 3000
        task.succeed(HubOperation("example.app", HubStage.VERIFYING, 2048, 2048))
        assertEquals(HubOperationPhase.VERIFY, operation().phase)
        assertEquals(1536L, operation().bytesPerSecond)
        task.succeed(HubOperation("example.app", HubStage.INSTALLING, 2048, 2048))
        assertEquals(HubOperationPhase.INSTALL, operation().phase)
        task.succeed(HubOperation("example.app", HubStage.COMPLETE, 2048, 2048))
        assertEquals(HubOperationPhase.DONE, operation().phase)
        assertFalse(operation().canCancel)
        assertEquals(2, repository.refreshes.size)
        assertTrue(repository.reboots.isEmpty())
        holder.dismiss()
        assertNull(holder.state.operation)
    }

    @Test
    fun unknownTotalIsIndeterminateAndDecreasingBytesNeverProduceNegativeSpeed() {
        load(entry())
        holder.action("example.app")
        val task = repository.installs.single().second
        now = 2000
        task.succeed(HubOperation("example.app", HubStage.DOWNLOADING, 100, 0))
        assertNull(operation().totalBytes)
        now = 3000
        task.succeed(HubOperation("example.app", HubStage.DOWNLOADING, 50, -1))
        assertEquals(0L, operation().bytesPerSecond)
        assertNull(operation().totalBytes)
    }

    @Test
    fun rebootNeedsDoneDismissalThenExplicitConfirmationAndIsSubmittedOnlyOnce() {
        completeWithReboot()
        holder.reboot()
        assertTrue(repository.reboots.isEmpty())
        holder.dismiss()
        assertEquals(HubOperationPhase.REBOOT_CONFIRM, operation().phase)
        assertTrue(repository.reboots.isEmpty())
        holder.reboot()
        holder.reboot()
        assertEquals(listOf("reboot-token"), repository.reboots.map { it.first })
        repository.reboots.single().second(Result.success(Unit))
        assertNull(holder.state.operation)
    }

    @Test
    fun decliningRebootNeverCallsRepository() {
        completeWithReboot()
        holder.dismiss()
        holder.dismiss()
        holder.reboot()
        assertNull(holder.state.operation)
        assertTrue(repository.reboots.isEmpty())
    }

    @Test
    fun operationErrorIsLocalizedDismissibleAndRefreshesInstalledState() {
        load(entry())
        holder.action("example.app")
        repository.installs
            .single()
            .second
            .fail()
        assertEquals(HubOperationPhase.ERROR, operation().phase)
        assertEquals("text:operation_error", operation().message)
        assertFalse(operation().canCancel)
        assertEquals(2, repository.refreshes.size)
        assertTrue(repository.reboots.isEmpty())
        holder.dismiss()
        assertNull(holder.state.operation)
    }

    @Test
    fun hookErrorsAreShownOnCompletionWithoutAutomaticReboot() {
        load(entry())
        holder.action("example.app")
        repository.installs.single().second.succeed(
            HubOperation("example.app", HubStage.COMPLETE, hookErrors = listOf("failure")),
        )
        assertEquals(HubOperationPhase.DONE, operation().phase)
        assertEquals("text:hook_error", operation().message)
        assertTrue(repository.reboots.isEmpty())
    }

    @Test
    fun rebootFailureIsLocalizedAndCanBeDismissed() {
        completeWithReboot()
        holder.dismiss()
        holder.reboot()
        repository.reboots.single().second(Result.failure(IllegalStateException("private details")))
        assertEquals(HubOperationPhase.ERROR, operation().phase)
        assertEquals("text:reboot_error", operation().message)
        holder.dismiss()
        assertNull(holder.state.operation)
    }

    @Test
    fun destroyGuardsCommittedOperationAndPendingRebootCallbacks() {
        completeWithReboot()
        holder.dismiss()
        holder.reboot()
        holder.destroy()
        val snapshot = holder.state
        repository.installs
            .single()
            .second
            .fail()
        repository.installs
            .single()
            .second
            .succeed(HubOperation("example.app", HubStage.COMPLETE))
        repository.reboots.single().second(Result.failure(IllegalStateException()))
        assertEquals(snapshot, holder.state)
    }

    private fun completeWithReboot() {
        load(entry())
        holder.action("example.app")
        repository.installs
            .single()
            .second
            .succeed(HubOperation("example.app", HubStage.COMPLETE, rebootToken = "reboot-token"))
        assertEquals(HubOperationPhase.DONE, operation().phase)
        assertTrue(repository.reboots.isEmpty())
    }

    @Test
    fun refreshUpdatesOpenModalIconWithoutChangingOperation() {
        val original = entry().let { it.copy(app = it.app.copy(icon = "https://example.com/old.png")) }
        load(original)
        holder.action("example.app")
        holder.confirm()
        repository.installs
            .last()
            .second
            .succeed(HubOperation("example.app", HubStage.DOWNLOADING, 512, 2048))
        val downloading = operation()
        holder.refresh()
        val updated = original.copy(app = original.app.copy(icon = "https://example.com/new.png"))
        repository.refreshes.last().succeed(HubSnapshot(listOf(updated)))
        assertEquals(downloading.copy(iconUrl = updated.app.icon.orEmpty()), operation())
        assertEquals(
            updated.app.icon,
            holder.state.cards
                .single()
                .iconUrl,
        )
        repository.installs
            .last()
            .second
            .succeed(HubOperation("example.app", HubStage.COMPLETE, 2048, 2048))
        val done = operation()
        repository.refreshes.last().succeed(HubSnapshot(listOf(original)))
        assertEquals(done.copy(iconUrl = original.app.icon.orEmpty()), operation())
        holder.refresh()
        repository.refreshes.last().succeed(HubSnapshot(emptyList()))
        assertEquals(done.copy(iconUrl = ""), operation())
        assertTrue(holder.state.cards.isEmpty())
    }

    private fun load(vararg entries: HubEntry) {
        holder.start()
        repository.refreshes.last().succeed(HubSnapshot(entries.toList()))
    }

    private fun packages() = holder.state.cards.map { it.packageName }

    private fun operation() = requireNotNull(holder.state.operation)

    private fun entry(
        packageName: String = "example.app",
        name: String = "Ứng dụng",
        summary: String = "Mô tả",
        tags: List<String> = emptyList(),
        status: HubStatus = HubStatus.AVAILABLE,
        installed: HubInstalled? = null,
        missing: List<String> = emptyList(),
    ) = HubEntry(
        HubApp(
            packageName,
            name,
            summary,
            tags,
            null,
            missing,
            listOf(HubRelease(HubArtifact(2, "a".repeat(64), "https://example.com/app.apk", 1048576), "2026-01-02", "beta", emptyList())),
            emptyList(),
            emptyList(),
            emptyList(),
        ),
        installed,
        status,
        missing,
    )

    private class Pending<T>(
        private val callback: (Result<T>) -> Unit,
    ) : ForegroundWork() {
        var cancellations = 0
        override var canCancel = true

        override fun cancel() {
            cancellations++
        }

        fun succeed(value: T) {
            if (value is HubOperation && value.stage == HubStage.INSTALLING) canCancel = false
            callback(Result.success(value))
        }

        fun fail() = callback(Result.failure(IllegalStateException("private details")))
    }

    private class FakeRepository : HubRepository {
        val refreshes = mutableListOf<Pending<HubSnapshot>>()
        val installs = mutableListOf<Pair<String, Pending<HubOperation>>>()
        val uninstalls = mutableListOf<Pair<String, Pending<HubOperation>>>()
        val reboots = mutableListOf<Pair<String, (Result<Unit>) -> Unit>>()
        var foregroundCancellations = 0

        override fun refresh(callback: (Result<HubSnapshot>) -> Unit): ForegroundWork = Pending(callback).also(refreshes::add)

        override fun install(
            packageName: String,
            callback: (Result<HubOperation>) -> Unit,
        ): ForegroundWork = Pending(callback).also { installs.add(packageName to it) }

        override fun uninstall(
            packageName: String,
            callback: (Result<HubOperation>) -> Unit,
        ): ForegroundWork = Pending(callback).also { uninstalls.add(packageName to it) }

        override fun loadIcon(
            identity: app.coon.feature.hub.domain.HubIconIdentity,
            callback: (Result<File>) -> Unit,
        ): ForegroundWork = error("State holder must not load icons")

        override fun cancelForegroundWork() {
            foregroundCancellations++
        }

        override fun confirmReboot(
            token: String,
            callback: (Result<Unit>) -> Unit,
        ) {
            reboots.add(token to callback)
        }
    }
}
