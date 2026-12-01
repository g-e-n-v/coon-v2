package app.coon.feature.home.data.datasource.system

import app.coon.core.vehicle.VehicleLink
import app.coon.core.vehicle.VehiclePropertySpec

internal class CarThemeConnection(
    private val link: VehicleLink,
) : ThemeConnection {
    private var handle: (() -> Unit)? = null
    private var closed = false

    override fun open(
        connected: () -> Unit,
        changed: () -> Unit,
        disconnected: () -> Unit,
        failed: (Throwable) -> Unit,
    ) {
        check(!closed)
        val attached =
            link.observe(
                specs =
                    listOf(
                        VehiclePropertySpec(THEME_PROPERTY, listOf(THEME_AREA), permission = "", integer = true),
                        VehiclePropertySpec(THEME_RAW_PROPERTY, emptyList(), permission = "", observeChanges = false),
                    ),
                onReading = { changed() },
                onPropertyError = { _, _ -> failed(IllegalStateException("Flyme theme property error")) },
                onConnected = connected,
                onDisconnected = disconnected,
                onSetupFailed = failed,
            )
        if (closed) attached() else handle = attached
    }

    override fun read(): Int = checkNotNull(link.readInt(THEME_PROPERTY, THEME_AREA)) { "Flyme theme GET returned null" }

    override fun write(value: Int) {
        link.writeInt(THEME_PROPERTY, THEME_AREA, value)
    }

    override fun close() {
        closed = true
        val attached = handle
        handle = null
        attached?.invoke()
    }
}
