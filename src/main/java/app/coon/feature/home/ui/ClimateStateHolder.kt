package app.coon.feature.home.ui

import app.coon.core.ui.StateHolderCore
import app.coon.feature.home.data.datasource.system.ClimateDataSource
import app.coon.feature.home.domain.ClimateState

class ClimateStateHolder(
    private val source: ClimateDataSource,
) : StateHolderCore<ClimateState>(defaultState = { ClimateState() }) {
    override fun register(token: Int) {
        track(
            source.observe { next ->
                if (isCurrent(token)) publish(next)
            },
        )
    }

    fun toggleFace() {
        if (isActive) source.toggleFace()
    }

    fun toggleLeg() {
        if (isActive) source.toggleLeg()
    }

    fun cycleSeat(driver: Boolean) {
        if (isActive) source.cycleSeat(driver)
    }
}
