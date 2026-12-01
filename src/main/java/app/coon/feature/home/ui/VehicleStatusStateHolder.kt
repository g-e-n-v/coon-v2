package app.coon.feature.home.ui

import app.coon.core.ui.StateHolderCore
import app.coon.feature.home.data.datasource.system.VehicleStatusDataSource
import app.coon.feature.home.domain.VehicleStatusState

class VehicleStatusStateHolder(
    private val source: VehicleStatusDataSource,
) : StateHolderCore<VehicleStatusState>(defaultState = { VehicleStatusState() }) {
    override fun register(token: Int) {
        track(
            source.observe { next ->
                if (isCurrent(token)) publish(next)
            },
        )
    }
}
