package app.coon.core.vehicle

import app.coon.core.data.datasource.system.SessionRuntime

class VehicleSessionResources(
    val runtime: SessionRuntime,
    val link: VehicleLink,
)

class VehicleSessionOwner(
    private val create: () -> VehicleSessionResources,
) {
    private class Consumer(
        val listener: (VehicleSessionResources?) -> Unit,
        var requested: Boolean = true,
    )

    private val consumers = mutableListOf<Consumer>()
    private var foreground = false
    private var closing = false
    private var failure: Throwable? = null
    private var resources: VehicleSessionResources? = null

    fun start() {
        failure?.let { throw it }
        if (foreground) return
        foreground = true
        ensureResources()
    }

    fun observe(listener: (VehicleSessionResources?) -> Unit): () -> Unit {
        failure?.let { throw it }
        val consumer = consumers.firstOrNull { it.listener === listener }
        if (consumer == null) consumers += Consumer(listener) else consumer.requested = true
        listener(resources)
        ensureResources()
        return { consumers.firstOrNull { it.listener === listener }?.requested = false }
    }

    fun stop() {
        foreground = false
        val previous = resources ?: return
        resources = null
        closing = true
        var cleanupFailure: Throwable? = null
        for (consumer in consumers.toList()) {
            try {
                consumer.listener(null)
            } catch (error: Exception) {
                if (cleanupFailure == null) cleanupFailure = error else cleanupFailure.addSuppressed(error)
            }
        }
        consumers.removeAll { !it.requested }
        previous.runtime.close(
            finalize = previous.link::release,
            onClosed = { error ->
                closing = false
                val failed = cleanupFailure ?: error
                if (failed != null) {
                    if (cleanupFailure != null && error != null) failed.addSuppressed(error)
                    failure = failed
                    throw failed
                }
                ensureResources()
            },
        )
    }

    private fun ensureResources() {
        if (!foreground || closing || resources != null) return
        if (consumers.none { it.requested }) return
        val current = create()
        resources = current
        for (consumer in consumers.toList()) {
            if (resources !== current || !foreground) break
            if (consumer.requested && consumer in consumers) consumer.listener(current)
        }
    }
}
