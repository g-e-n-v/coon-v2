package app.coon.core.vehicle

import android.content.Context
import app.coon.core.data.datasource.system.SessionRuntime

class AndroidVehicleLink internal constructor(
    gateway: CarGateway,
    runtime: SessionRuntime,
    diagnostic: (String) -> Unit = {},
) : VehicleLink {
    constructor(
        context: Context,
        runtime: SessionRuntime,
        diagnostic: (String) -> Unit = gatedLog("CoonVehicle"),
    ) : this(
        AndroidCarGateway(context.applicationContext, { runtime.dispatch(it) }, diagnostic, { runtime.isActive }),
        runtime,
        diagnostic,
    )

    private val core =
        VehicleLinkCore(
            gateway = gateway,
            schedule = runtime::schedule,
            diagnostic = diagnostic,
            isActive = { runtime.isActive },
        )

    override fun observe(
        specs: List<VehiclePropertySpec>,
        onReading: (VehicleReading) -> Unit,
        onPropertyError: (propertyId: Int, areaId: Int) -> Unit,
        onConnected: () -> Unit,
        onDisconnected: () -> Unit,
        onSetupFailed: (Throwable) -> Unit,
    ): () -> Unit = core.observe(specs, onReading, onPropertyError, onConnected, onDisconnected, onSetupFailed)

    override fun readInt(
        id: Int,
        area: Int,
    ): Int? = core.readInt(id, area)

    override fun writeInt(
        id: Int,
        area: Int,
        value: Int,
    ) = core.writeInt(id, area, value)

    override fun release() {
        core.release()
    }
}
