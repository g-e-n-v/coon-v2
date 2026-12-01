package app.coon.feature.home.ui

import app.coon.core.ui.StateHolderCore
import app.coon.feature.home.data.datasource.system.VehicleControlsDataSource
import app.coon.feature.home.domain.VehicleControlKey
import app.coon.feature.home.domain.VehicleControlsState

class VehicleControlsStateHolder(
    private val source: VehicleControlsDataSource,
) : StateHolderCore<VehicleControlsState>(defaultState = { VehicleControlsState() }) {
    override fun register(token: Int) {
        track(
            source.observe { next ->
                if (isCurrent(token)) publish(next)
            },
        )
    }

    fun toggle(key: VehicleControlKey) {
        if (isActive) source.toggle(key)
    }
}
