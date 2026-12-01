package app.coon.feature.apps.ui

import app.coon.feature.apps.data.ApkInstaller
import app.coon.feature.apps.domain.ApkInstallView
import app.coon.feature.apps.domain.ApkPhase

/** Khóa message lỗi của slice APK; AppsModalView ánh xạ sang string resource. */
internal const val APK_READ_ERROR = "apps_apk_read_error"
internal const val APK_INSTALL_ERROR = "apps_apk_install_error"

/** Pipeline cài APK từ file manager: đọc-parse → READY → cài silent → DONE/ERROR; sở hữu slice Content.apk. */
internal class AppsApkFlow(
    private val installer: ApkInstaller,
    private val host: AppsFlowHost,
    private val onInstalled: () -> Unit,
) {
    private val guard = FlowGuard(host::flowCurrent)

    fun startPrepare(uri: String) {
        val content = host.flowContent() ?: return
        val lifecycle = host.flowGeneration()
        val revision = guard.restart()
        installer.discard()
        host.flowPublish(content.copy(apk = ApkInstallView(ApkPhase.READING)))
        guard.track(
            installer.prepare(uri) { result ->
                if (!guard.live(lifecycle, revision)) return@prepare
                val current = host.flowContent() ?: return@prepare
                result.fold(
                    onSuccess = { info -> host.flowPublish(current.copy(apk = ApkInstallView(ApkPhase.READY, info))) },
                    onFailure = {
                        host.flowPublish(current.copy(apk = ApkInstallView(ApkPhase.ERROR, message = APK_READ_ERROR)))
                    },
                )
            },
        )
    }

    fun confirmInstall() {
        val content = host.flowContent() ?: return
        val apk = content.apk ?: return
        if (!host.flowActive || apk.phase != ApkPhase.READY) return
        val lifecycle = host.flowGeneration()
        val revision = guard.bump()
        host.flowPublish(content.copy(apk = apk.copy(phase = ApkPhase.INSTALLING)))
        guard.track(
            installer.install { result ->
                if (!guard.live(lifecycle, revision)) return@install
                val current = host.flowContent() ?: return@install
                result.fold(
                    onSuccess = { outcome ->
                        host.flowPublish(
                            current.copy(
                                apk =
                                    ApkInstallView(
                                        phase = ApkPhase.DONE,
                                        info = current.apk?.info,
                                        permissionWarnings = outcome.permissionWarnings,
                                    ),
                            ),
                        )
                        onInstalled()
                    },
                    onFailure = {
                        val error = ApkInstallView(ApkPhase.ERROR, current.apk?.info, message = APK_INSTALL_ERROR)
                        host.flowPublish(current.copy(apk = error))
                    },
                )
            },
        )
    }

    fun close() {
        if (!host.flowActive) return
        val content = host.flowContent() ?: return
        val apk = content.apk ?: return
        if (apk.phase == ApkPhase.INSTALLING) return
        host.flowPublish(discardPending(content) ?: content.copy(apk = null))
    }

    /** Hủy APK chưa cài (READING/READY): bỏ task + xoá tệp cache, trả content mới; null nếu phase khác. */
    fun discardPending(content: AppsUiState.Content): AppsUiState.Content? =
        when (content.apk?.phase) {
            ApkPhase.READING, ApkPhase.READY -> {
                guard.cancel()
                installer.discard()
                content.copy(apk = null)
            }
            else -> null
        }

    /** Stop của holder: hủy APK chưa cài và rút khỏi state; giữ INSTALLING như trước khi rời foreground. */
    fun stop() {
        val content = host.flowContent() ?: return
        discardPending(content)?.let(host::flowPublish)
    }
}
