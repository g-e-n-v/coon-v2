package app.coon.feature.home.data.datasource.system

import android.os.SystemClock
import app.coon.core.vehicle.VehicleForegroundSource
import app.coon.core.vehicle.VehicleRuntimeSession
import app.coon.core.vehicle.VehicleSessionOwner
import app.coon.core.vehicle.gatedLog
import app.coon.feature.home.domain.VehicleStatusState
import app.coon.feature.home.domain.VehicleStatusVerification

class AndroidVehicleStatusDataSource(
    owner: VehicleSessionOwner,
    private val verification: VehicleStatusVerification = VehicleStatusVerification(),
    private val now: () -> Long = SystemClock::elapsedRealtimeNanos,
    private val diagnostic: (String) -> Unit = gatedLog("CoonVehicleStatus"),
) : VehicleStatusDataSource {
    private val source =
        VehicleForegroundSource<VehicleStatusState, VehicleRuntimeSession>(
            owner,
            reset = { VehicleStatusState() },
            publishOnReset = true,
            startSession = { res, publish ->
                val policy =
                    VehicleStatusPolicy(
                        connection = CarVehicleStatusConnection(res.link, diagnostic),
                        verification = verification,
                        now = now,
                        publish = { state -> res.runtime.post { publish(state) } },
                    )
                VehicleRuntimeSession(res.runtime, onStart = policy::start, onClose = policy::close)
            },
        )

    override fun observe(listener: (VehicleStatusState) -> Unit): () -> Unit = source.observe(listener)
}
