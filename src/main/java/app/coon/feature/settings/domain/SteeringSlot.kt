package app.coon.feature.settings.domain

enum class SteeringAction {
    NONE,
    MEDIA_SOURCE,
    CAMERA_360,
    OPEN_COON,
    CAR_SETTINGS,
    ANDROID_AUTO,
    GO_HOME,
}

enum class SteeringGroup {
    GELLY,
    MODE,
}

enum class SteeringGesture {
    SINGLE,
    DOUBLE,
    LONG,
}

data class SteeringSlot(
    val group: SteeringGroup,
    val gesture: SteeringGesture,
    val action: SteeringAction,
) {
    companion object {
        val DEFAULTS: List<SteeringSlot> =
            listOf(
                SteeringGroup.GELLY,
                SteeringGroup.MODE,
            ).flatMap { group ->
                SteeringGesture.entries.map { gesture ->
                    val action =
                        when {
                            group == SteeringGroup.GELLY && gesture == SteeringGesture.SINGLE -> SteeringAction.GO_HOME
                            group == SteeringGroup.MODE && gesture == SteeringGesture.SINGLE -> SteeringAction.MEDIA_SOURCE
                            else -> SteeringAction.NONE
                        }
                    SteeringSlot(group, gesture, action)
                }
            }
    }
}
