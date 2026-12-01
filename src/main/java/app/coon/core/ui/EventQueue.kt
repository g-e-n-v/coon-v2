package app.coon.core.ui

class EventQueue<E>(
    private val canObserve: () -> Boolean,
    private val canEmit: () -> Boolean,
) {
    private val events = ArrayDeque<E>()
    private var listener: (() -> Unit)? = null

    fun observeEvents(listener: () -> Unit) {
        if (canObserve()) this.listener = listener
    }

    fun next(): E? = if (canEmit()) events.firstOrNull() else null

    fun acknowledge() {
        if (events.isNotEmpty()) events.removeFirst()
    }

    fun enqueue(event: E) {
        if (!canEmit()) return
        events.addLast(event)
        listener?.invoke()
    }

    /** Rút toàn bộ event khả dụng: mỗi event qua [consume] rồi acknowledge; dừng khi hết hoặc không phát được. */
    fun drain(consume: (E) -> Unit) {
        while (true) {
            val event = next() ?: return
            consume(event)
            acknowledge()
        }
    }

    fun poke() {
        listener?.invoke()
    }

    fun detach() {
        listener = null
    }

    fun clear() {
        events.clear()
    }
}
