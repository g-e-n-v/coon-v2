@file:Suppress("DEPRECATION")

package app.coon.core.vehicle

import android.car.Car
import android.car.hardware.CarPropertyValue
import android.car.hardware.property.CarPropertyManager
import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.util.Log

internal fun gatedLog(tag: String): (String) -> Unit = { message -> if (Log.isLoggable(tag, Log.DEBUG)) Log.d(tag, message) }

internal class AndroidCarGateway(
    private val createConnection: (() -> Unit, () -> Unit) -> Connection,
    private val dispatch: (() -> Unit) -> Unit,
    private val permissionGranted: (String) -> Boolean,
    private val diagnostic: (String) -> Unit,
    private val isActive: () -> Boolean = { true },
) : CarGateway {
    constructor(
        context: Context,
        dispatch: (() -> Unit) -> Unit,
        diagnostic: (String) -> Unit,
        isActive: () -> Boolean,
    ) : this(
        createConnection = { ready, gone -> PlatformConnection(context.applicationContext, ready, gone) },
        dispatch = dispatch,
        permissionGranted = { context.applicationContext.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED },
        diagnostic = diagnostic,
        isActive = isActive,
    )

    internal interface Connection {
        fun connect()

        fun properties(): Properties

        fun disconnect()
    }

    internal interface Properties {
        fun registration(
            onChange: (VehicleReading) -> Unit,
            onError: (Int, Int) -> Unit,
        ): Registration

        fun read(
            spec: VehiclePropertySpec,
            area: Int,
        ): VehicleReading?

        fun readInt(
            id: Int,
            area: Int,
        ): Int?

        fun writeInt(
            id: Int,
            area: Int,
            value: Int,
        )
    }

    internal interface Registration {
        fun register(id: Int)

        fun unregister()
    }

    private class Session(
        var onReady: () -> Unit,
        var onDisconnected: () -> Unit,
        var onFailed: (Throwable) -> Unit,
    ) {
        var active = true

        var connecting = true

        var connected = false

        var serviceGeneration = 0

        var registrationGeneration = 0

        var properties: Properties? = null

        var connection: Connection? = null
        var registration: Registration? = null

        fun unregister() {
            registration?.unregister()
            registration = null
        }
    }

    private var session: Session? = null

    override fun connect(
        onReady: () -> Unit,
        onDisconnected: () -> Unit,
        onFailed: (Throwable) -> Unit,
    ) {
        val previous = session
        if (previous != null && (previous.connected || previous.connecting)) {
            previous.onReady = onReady
            previous.onDisconnected = onDisconnected
            previous.onFailed = onFailed
            if (previous.connected) onReady()
            return
        }
        disconnect()
        val current = Session(onReady, onDisconnected, onFailed)
        session = current
        try {
            val created =
                createConnection(
                    { dispatch { serviceReady(current) } },
                    { dispatch { serviceGone(current) } },
                )
            current.connection = created
            if (current.active && isActive()) created.connect() else closeResources(current)
        } catch (error: Exception) {
            if (current.active && isActive()) {
                current.connecting = false
                current.onFailed(error)
            } else {
                throw error
            }
        }
    }

    private fun serviceReady(current: Session) {
        if (!current.active || !isActive() || current.connected) return
        try {
            current.properties = checkNotNull(current.connection).properties()
        } catch (error: Exception) {
            if (current.active && isActive()) {
                current.connecting = false
                current.onFailed(error)
            }
            return
        }
        if (!current.active || !isActive()) return
        current.connecting = false
        current.connected = true
        current.onReady()
    }

    private fun serviceGone(current: Session) {
        if (!current.active || !isActive()) return
        current.serviceGeneration++
        current.registrationGeneration++
        current.connecting = false
        current.connected = false
        current.properties = null
        current.onDisconnected()
    }

    override fun disconnect() {
        val current = session ?: return
        session = null
        current.active = false
        current.connected = false
        current.registrationGeneration++
        closeResources(current)
    }

    private fun closeResources(current: Session) {
        val connection = current.connection
        current.connection = null
        current.properties = null
        val unregister = runCatching { current.unregister() }
        val disconnect = runCatching { connection?.disconnect() }
        val failure = unregister.exceptionOrNull()
        val disconnectFailure = disconnect.exceptionOrNull()
        if (failure != null) {
            if (disconnectFailure != null && disconnectFailure !== failure) failure.addSuppressed(disconnectFailure)
            throw failure
        }
        disconnect.getOrThrow()
    }

    override fun register(
        specs: List<VehiclePropertySpec>,
        onChange: (VehicleReading) -> Unit,
        onError: (propertyId: Int, areaId: Int) -> Unit,
        onFailure: (propertyId: Int, areaId: Int, cause: Throwable) -> Unit,
    ) {
        val current = session ?: return
        val generation = ++current.registrationGeneration
        val serviceGeneration = current.serviceGeneration
        val valid = {
            current.active &&
                isActive() &&
                current.connected &&
                serviceGeneration == current.serviceGeneration &&
                generation == current.registrationGeneration
        }
        current.unregister()
        if (!valid()) return
        val properties = checkNotNull(current.properties) { "CarPropertyManager unavailable" }
        val registration =
            properties.registration(
                onChange = { reading -> dispatch { if (valid()) onChange(reading) } },
                onError = { id, area -> dispatch { if (valid()) onError(id, area) } },
            )
        current.registration = registration
        specs.forEach { spec ->
            if (valid()) {
                diagnostic("readAndObserve ${spec.id} int=${spec.integer}")
                readAndObserve(spec, properties, registration, valid, onChange, onFailure)
            }
        }
        if (valid()) diagnostic("Registered ${specs.size} specs")
    }

    private fun readAndObserve(
        spec: VehiclePropertySpec,
        properties: Properties,
        registration: Registration,
        valid: () -> Boolean,
        onChange: (VehicleReading) -> Unit,
        onFailure: (Int, Int, Throwable) -> Unit,
    ) {
        try {
            if (spec.permission.isNotEmpty() && !permissionGranted(spec.permission)) {
                throw SecurityException("Permission denied: ${spec.id} requires ${spec.permission}")
            }
            if (spec.observeChanges && !spec.static && valid()) registration.register(spec.id)
        } catch (error: Exception) {
            spec.areas.ifEmpty { listOf(0) }.forEach { area ->
                if (valid()) onFailure(spec.id, area, error)
            }
            return
        }
        readBurst(spec, properties, valid, onChange, onFailure)
    }

    private fun readBurst(
        spec: VehiclePropertySpec,
        properties: Properties,
        valid: () -> Boolean,
        onChange: (VehicleReading) -> Unit,
        onFailure: (Int, Int, Throwable) -> Unit,
    ) {
        spec.areas.forEach { area ->
            if (!valid()) return@forEach
            val property =
                try {
                    properties.read(spec, area)
                } catch (error: Exception) {
                    if (valid()) onFailure(spec.id, area, error)
                    return@forEach
                }
            if (!valid()) return@forEach
            if (property == null) {
                onFailure(spec.id, area, IllegalStateException("GET returned null: ${spec.id} area=$area"))
            } else {
                onChange(property)
            }
        }
    }

    override fun unregisterAll() {
        val current = session ?: return
        current.registrationGeneration++
        current.unregister()
    }

    override fun readInt(
        id: Int,
        area: Int,
    ): Int? {
        val current = session
        return if (current?.connected == true && current.active && isActive()) current.properties?.readInt(id, area) else null
    }

    override fun writeInt(
        id: Int,
        area: Int,
        value: Int,
    ) {
        val current = checkNotNull(session) { "Vehicle link is not ready for SET" }
        check(current.active && current.connected && isActive()) { "Vehicle link is not ready for SET" }
        checkNotNull(current.properties) { "CarPropertyManager unavailable for SET" }.writeInt(id, area, value)
    }

    private class PlatformConnection(
        context: Context,
        ready: () -> Unit,
        gone: () -> Unit,
    ) : Connection {
        private val car =
            Car.createCar(
                context,
                object : ServiceConnection {
                    override fun onServiceConnected(
                        name: ComponentName,
                        binder: IBinder,
                    ) = ready()

                    override fun onServiceDisconnected(name: ComponentName) = gone()
                },
            )

        override fun connect() = car.connect()

        override fun properties(): Properties = PlatformProperties(car.getCarManager(Car.PROPERTY_SERVICE) as CarPropertyManager)

        override fun disconnect() = car.disconnect()
    }

    private class PlatformProperties(
        private val manager: CarPropertyManager,
    ) : Properties {
        override fun registration(
            onChange: (VehicleReading) -> Unit,
            onError: (Int, Int) -> Unit,
        ): Registration {
            val callback =
                object : CarPropertyManager.CarPropertyEventCallback {
                    override fun onChangeEvent(value: CarPropertyValue<*>) = onChange(value.reading())

                    override fun onErrorEvent(
                        propertyId: Int,
                        areaId: Int,
                    ) = onError(propertyId, areaId)
                }
            return object : Registration {
                override fun register(id: Int) {
                    check(manager.registerCallback(callback, id, CarPropertyManager.SENSOR_RATE_ONCHANGE)) {
                        "Callback registration rejected: $id"
                    }
                }

                override fun unregister() = manager.unregisterCallback(callback)
            }
        }

        @Suppress("SwallowedException") // int/float đọc lỗi là fallback có chủ đích sang boolean bên dưới.
        override fun read(
            spec: VehiclePropertySpec,
            area: Int,
        ): VehicleReading? {
            val typed =
                try {
                    if (spec.integer) {
                        manager.getProperty(Int::class.javaObjectType, spec.id, area)?.reading()
                    } else {
                        manager.getProperty(Float::class.javaObjectType, spec.id, area)?.reading()
                    }
                } catch (error: Exception) {
                    null
                }
            if (typed?.value != null) return typed
            return manager.getProperty(Boolean::class.javaObjectType, spec.id, area)?.reading()
        }

        override fun readInt(
            id: Int,
            area: Int,
        ): Int =
            runCatching { manager.getIntProperty(id, area) }.getOrElse { first ->
                // Switch Boolean của vendor: fallback đọc Boolean thay vì báo lỗi kiểu.
                try {
                    if (manager.getBooleanProperty(id, area)) 1 else 0
                } catch (second: Exception) {
                    second.addSuppressed(first)
                    throw second
                }
            }

        override fun writeInt(
            id: Int,
            area: Int,
            value: Int,
        ) {
            runCatching { manager.setIntProperty(id, area, value) }.onFailure { first ->
                // Switch Boolean của vendor: fallback ghi Boolean thay vì báo lỗi kiểu.
                try {
                    manager.setBooleanProperty(id, area, value != 0)
                } catch (second: Exception) {
                    second.addSuppressed(first)
                    throw second
                }
            }
        }

        // Switch Boolean của vendor IHU689G: chuẩn hoá về 0/1 để VehicleLink giữ hợp đồng Int.
        private fun CarPropertyValue<*>.reading(): VehicleReading =
            VehicleReading(
                propertyId,
                areaId,
                when (val raw = value) {
                    is Boolean -> if (raw) 1 else 0
                    is Number -> raw
                    else -> null
                },
                status,
                timestamp,
            )
    }
}
