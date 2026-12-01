package app.coon.feature.hub.ui

import app.coon.core.data.ForegroundWork
import app.coon.feature.hub.domain.HubIconIdentity

private const val ICON_CACHE_BYTES = 2 * 1024 * 1024

internal class HubIconOwner<T : Any>(
    private val load: (HubIconIdentity, (T?) -> Unit) -> ForegroundWork,
    private val sizeOf: (T) -> Int,
    private val maxBytes: Int = ICON_CACHE_BYTES,
) {
    private class Binding<T>(
        val identity: HubIconIdentity,
        val show: (T?) -> Unit,
        var value: T? = null,
    )

    private class Request {
        var cancellation: ForegroundWork? = null
    }

    private val targets = LinkedHashMap<Any, Binding<T>>()
    private val pending = mutableMapOf<HubIconIdentity, Request>()
    private val failures = mutableSetOf<HubIconIdentity>()
    private val cache = LinkedHashMap<HubIconIdentity, T>(16, 0.75f, true)
    private var bytes = 0
    private var active = false

    fun start() {
        if (active) return
        active = true
        failures.clear()
        targets.values
            .map { it.identity }
            .distinct()
            .forEach(::request)
    }

    fun stop() {
        active = false
        val old = pending.values.toList()
        pending.clear()
        old.forEach { it.cancellation?.cancel() }
    }

    fun clear() {
        stop()
        targets.clear()
        failures.clear()
        cache.clear()
        bytes = 0
    }

    fun bind(
        target: Any,
        identity: HubIconIdentity,
        retry: Boolean = false,
        show: (T?) -> Unit,
    ) {
        if (targets[target]?.identity == identity) return
        unbind(target)
        val value = cache[identity]
        targets[target] = Binding(identity, show, value)
        show(value)
        if (retry) failures.remove(identity)
        request(identity)
    }

    fun replace(
        old: Any,
        target: Any,
        show: (T?) -> Unit,
    ) {
        val binding = targets.remove(old) ?: return
        targets[target] = Binding(binding.identity, show, binding.value)
        show(binding.value)
    }

    fun unbind(target: Any) {
        val identity = targets.remove(target)?.identity ?: return
        if (targets.values.none { it.identity == identity }) pending.remove(identity)?.cancellation?.cancel()
    }

    private fun request(identity: HubIconIdentity) {
        if (!active || identity.url.isEmpty()) return
        if (cache.containsKey(identity) || identity in failures || identity in pending) return
        val request = Request()
        pending[identity] = request
        val cancellation =
            load(identity) { value ->
                if (active && pending[identity] === request && targets.values.any { it.identity == identity }) {
                    pending.remove(identity)
                    if (value == null) failures.add(identity) else remember(identity, value)
                    targets.values.filter { it.identity == identity }.toList().forEach {
                        it.value = value
                        it.show(value)
                    }
                }
            }
        if (pending[identity] === request) request.cancellation = cancellation else cancellation.cancel()
    }

    private fun remember(
        identity: HubIconIdentity,
        value: T,
    ) {
        cache.put(identity, value)?.let { bytes -= sizeOf(it) }
        bytes += sizeOf(value)
        val iterator = cache.entries.iterator()
        while (bytes > maxBytes && iterator.hasNext()) {
            bytes -= sizeOf(iterator.next().value)
            iterator.remove()
        }
    }
}
