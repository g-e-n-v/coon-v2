package app.coon.core.vehicle

internal interface CarGateway {
    fun connect(
        onReady: () -> Unit,
        onDisconnected: () -> Unit,
        onFailed: (Throwable) -> Unit,
    )

    fun disconnect()

    fun register(
        specs: List<VehiclePropertySpec>,
        onChange: (VehicleReading) -> Unit,
        onError: (propertyId: Int, areaId: Int) -> Unit,
        onFailure: (propertyId: Int, areaId: Int, cause: Throwable) -> Unit,
    )

    fun unregisterAll()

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

@Suppress("TooManyFunctions") // Machine kết nối + registration union: một trách nhiệm, nhiều bước.
internal class VehicleLinkCore(
    private val gateway: CarGateway,
    private val schedule: (Long, () -> Unit) -> (() -> Unit),
    private val diagnostic: (String) -> Unit,
    private val isActive: () -> Boolean = { true },
) : VehicleLink {
    private class Observer(
        val specs: List<VehiclePropertySpec>,
        val onReading: (VehicleReading) -> Unit,
        val onPropertyError: (Int, Int) -> Unit,
        val onConnected: () -> Unit,
        val onDisconnected: () -> Unit,
        val onSetupFailed: (Throwable) -> Unit,
    )

    private val observers = linkedMapOf<Int, Observer>()
    private var nextObserverId = 0
    private var connected = false
    private var generation = 0
    private var retries = 0
    private var setupFailure: Throwable? = null
    private var released = false
    private var registeredSpecs: List<VehiclePropertySpec> = emptyList()
    private var cancelTimeout: (() -> Unit)? = null
    private var cancelReconnect: (() -> Unit)? = null
    private val running: Boolean
        get() = !released && isActive()

    private fun current(token: Int): Boolean = running && token == generation

    private fun attached(observer: Observer): Boolean = running && observers.containsValue(observer)

    override fun observe(
        specs: List<VehiclePropertySpec>,
        onReading: (VehicleReading) -> Unit,
        onPropertyError: (propertyId: Int, areaId: Int) -> Unit,
        onConnected: () -> Unit,
        onDisconnected: () -> Unit,
        onSetupFailed: (Throwable) -> Unit,
    ): () -> Unit {
        check(!released) { "Vehicle link is released" }
        val id = nextObserverId++
        observers[id] = Observer(specs, onReading, onPropertyError, onConnected, onDisconnected, onSetupFailed)
        diagnostic("Observer $id attached (${specs.size} specs)")
        if (connected) {
            onConnected()
            syncRegistration()
        } else if (observers.size == 1) {
            retries = 0
            setupFailure = null
            connect()
        }
        return { detach(id) }
    }

    override fun readInt(
        id: Int,
        area: Int,
    ): Int? {
        check(!released) { "Vehicle link is released" }
        return gateway.readInt(id, area)
    }

    override fun writeInt(
        id: Int,
        area: Int,
        value: Int,
    ) {
        check(!released) { "Vehicle link is released" }
        gateway.writeInt(id, area, value)
    }

    override fun release() {
        if (released) return
        released = true
        generation++
        cancelTimers()
        observers.clear()
        registeredSpecs = emptyList()
        gateway.disconnect()
    }

    private fun detach(id: Int) {
        if (released) return
        observers.remove(id)
        if (!isActive()) return
        diagnostic("Observer $id detached")
        if (observers.isEmpty()) {
            generation++
            cancelTimers()
            connected = false
            gateway.unregisterAll()
            registeredSpecs = emptyList()
        } else {
            syncRegistration()
        }
    }

    private fun connect() {
        val token = ++generation
        diagnostic("Connecting to CarService")
        cancelTimeout =
            schedule(CONNECT_TIMEOUT_MS) {
                if (current(token) && !connected) {
                    diagnostic("CarService connect timed out")
                    retryOrFail()
                }
            }
        gateway.connect(
            onReady = { if (current(token)) onCarReady() },
            onDisconnected = {
                if (current(token) && connected) {
                    diagnostic("CarService disconnected")
                    connected = false
                    registeredSpecs = emptyList()
                    observers.values
                        .toList()
                        .forEach { if (attached(it)) it.onDisconnected() }
                    retryOrFail()
                }
            },
            onFailed = {
                if (current(token)) {
                    setupFailure = it
                    diagnostic("CarService connect failed: ${it.javaClass.simpleName}")
                    retryOrFail()
                }
            },
        )
    }

    private fun onCarReady() {
        cancelTimers()
        connected = true
        retries = 0
        setupFailure = null
        diagnostic("CarService connected")
        registeredSpecs = emptyList()
        observers.values
            .toList()
            .forEach { if (attached(it)) it.onConnected() }
        syncRegistration()
    }

    private fun retryOrFail() {
        cancelTimers()
        generation++
        if (retries >= MAX_RECONNECTS) {
            val failure = IllegalStateException("CarService reconnect limit reached", setupFailure)
            diagnostic(failure.message ?: "reconnect limit")
            val remaining = observers.values.toList()
            observers.clear()
            remaining.forEach { it.onSetupFailed(failure) }
            gateway.disconnect()
        } else {
            retries++
            val token = generation
            cancelReconnect =
                schedule(RECONNECT_DELAY_MS) {
                    cancelReconnect = null
                    if (current(token) && observers.isNotEmpty()) connect()
                }
        }
    }

    private fun syncRegistration() {
        if (!running) return
        val union = observers.values.flatMap { it.specs }.distinct()
        if (!connected || union == registeredSpecs) {
            registeredSpecs = union
            return
        }
        registeredSpecs = emptyList()
        var failed = false
        runCatching {
            gateway.register(union, ::routeReading, ::routeError) { id, area, cause ->
                failed = true
                routeFailure(id, area, cause)
            }
        }.onFailure {
            failed = true
            registrationFailed(it)
        }
        if (!failed && running && union == observers.values.flatMap { it.specs }.distinct()) registeredSpecs = union
    }

    private fun registrationFailed(cause: Throwable) {
        observers.values
            .toList()
            .forEach { observer ->
                if (attached(observer)) observer.onSetupFailed(cause)
                observer.specs.forEach { spec ->
                    spec.areas.ifEmpty { listOf(0) }.forEach { area ->
                        if (attached(observer)) observer.onPropertyError(spec.id, area)
                    }
                }
            }
    }

    private fun routeReading(reading: VehicleReading) {
        if (!running) return
        observers.values
            .toList()
            .filter { observer -> observer.specs.any { it.id == reading.property } }
            .forEach { if (attached(it)) it.onReading(reading) }
    }

    private fun routeError(
        propertyId: Int,
        areaId: Int,
    ) {
        if (!running) return
        observers.values
            .toList()
            .filter { observer -> observer.specs.any { it.id == propertyId } }
            .forEach { if (attached(it)) it.onPropertyError(propertyId, areaId) }
    }

    private fun routeFailure(
        propertyId: Int,
        areaId: Int,
        cause: Throwable,
    ) {
        if (!running) return
        observers.values
            .toList()
            .filter { observer -> observer.specs.any { it.id == propertyId } }
            .forEach {
                if (attached(it)) it.onSetupFailed(cause)
                if (attached(it)) it.onPropertyError(propertyId, areaId)
            }
    }

    private fun cancelTimers() {
        cancelTimeout?.invoke()
        cancelTimeout = null
        cancelReconnect?.invoke()
        cancelReconnect = null
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 5_000L
        const val RECONNECT_DELAY_MS = 1_000L
        const val MAX_RECONNECTS = 3
    }
}
