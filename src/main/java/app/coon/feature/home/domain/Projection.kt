package app.coon.feature.home.domain

enum class ProjectionStatus { DISCONNECTED, CONNECTED }

enum class ProjectionTarget { ANDROID_AUTO, CARPLAY }

data class ProjectionState(
    val androidAuto: ProjectionStatus = ProjectionStatus.DISCONNECTED,
    val carplay: ProjectionStatus = ProjectionStatus.DISCONNECTED,
)

fun projectionStatus(widgetNotification: String?): ProjectionStatus =
    if (widgetNotification?.trim()?.lowercase() == "connected") ProjectionStatus.CONNECTED else ProjectionStatus.DISCONNECTED
