package app.coon.feature.settings.data

internal data class WifiBootJobIdentity(
    val jobId: Int,
    val bootCount: Int,
    val startElapsedMs: Long,
)
