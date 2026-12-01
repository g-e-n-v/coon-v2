package app.coon.feature.hub.domain

import app.coon.core.data.SELF_PACKAGE
import java.net.URI

data class HubIconIdentity(
    val packageName: String,
    val url: String,
)

data class HubArtifact(
    val versionCode: Long,
    val sha256: String,
    val apk: String,
    val size: Long,
)

data class HubRelease(
    val artifact: HubArtifact,
    val releaseAt: String,
    val status: String,
    val notes: List<String>,
)

data class HubApp(
    val packageName: String,
    val name: String,
    val summary: String,
    val tags: List<String>,
    val icon: String?,
    val requires: List<String>,
    val releases: List<HubRelease>,
    val factories: List<HubFactory>,
    val postInstall: List<String>,
    val postRollback: List<String>,
) {
    val latest: HubRelease? get() = releases.maxByOrNull { it.artifact.versionCode }
}

data class HubFactory(
    val versionCode: Long,
    val sha256: String? = null,
    val apk: String? = null,
    val size: Long? = null,
)

data class HubInstalled(
    val versionCode: Long,
    val system: Boolean,
    val updatedSystem: Boolean,
)

enum class HubStatus { AVAILABLE, UPDATE, INSTALLED, NEWER, SELF }

data class HubEntry(
    val app: HubApp,
    val installed: HubInstalled?,
    val status: HubStatus,
    val missingDependencies: List<String>,
) {
    val canInstall: Boolean get() = status == HubStatus.AVAILABLE || status == HubStatus.UPDATE
    val canUninstall: Boolean get() = status != HubStatus.SELF && installed != null && (!installed.system || installed.updatedSystem)
}

data class HubSnapshot(
    val entries: List<HubEntry>,
    val cached: Boolean = false,
)

enum class HubStage { DOWNLOADING, VERIFYING, INSTALLING, UNINSTALLING, COMPLETE }

data class HubOperation(
    val packageName: String,
    val stage: HubStage,
    val bytes: Long = 0,
    val total: Long = 0,
    val rebootToken: String? = null,
    val hookErrors: List<String> = emptyList(),
    val permissionErrors: List<String> = emptyList(),
) {
    val cancellable: Boolean get() = stage == HubStage.DOWNLOADING || stage == HubStage.VERIFYING
}

object HubRules {
    val packagePattern = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")

    fun https(value: String): Boolean =
        runCatching {
            val uri = URI(value)
            uri.scheme == "https" && !uri.host.isNullOrEmpty() && uri.userInfo == null && uri.fragment == null
        }.getOrDefault(false)

    fun entry(
        app: HubApp,
        installed: HubInstalled?,
        present: Set<String>,
    ): HubEntry {
        val latest = requireNotNull(app.latest).artifact
        val status =
            when {
                app.packageName == SELF_PACKAGE -> HubStatus.SELF
                installed == null -> HubStatus.AVAILABLE
                installed.versionCode > latest.versionCode -> HubStatus.NEWER
                installed.versionCode == latest.versionCode -> HubStatus.INSTALLED
                else -> HubStatus.UPDATE
            }
        return HubEntry(app, installed, status, app.requires.filterNot { it in present })
    }
}
