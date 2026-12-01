package app.coon.core.vehicle

data class VehiclePropertySpec(
    val id: Int,
    val areas: List<Int>,
    val permission: String,
    val integer: Boolean = false,
    val static: Boolean = false,
    val observeChanges: Boolean = true,
)

data class VehicleReading(
    val property: Int,
    val area: Int,
    val value: Number?,
    val status: Int,
    val timestampNanos: Long,
)

interface VehicleLink {
    fun observe(
        specs: List<VehiclePropertySpec>,
        onReading: (VehicleReading) -> Unit,
        onPropertyError: (propertyId: Int, areaId: Int) -> Unit,
        onConnected: () -> Unit,
        onDisconnected: () -> Unit,
        onSetupFailed: (Throwable) -> Unit,
    ): () -> Unit

    fun readInt(
        id: Int,
        area: Int,
    ): Int?

    fun writeInt(
        id: Int,
        area: Int,
        value: Int,
    )

    fun release()
}
