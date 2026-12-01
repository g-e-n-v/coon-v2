package app.coon.core.data.datasource.system

/**
 * Nguồn multicast sống theo process (ADR-0025): `observe()` là multicast và phát lại snapshot
 * gần nhất ngay; session chỉ được tạo một lần khi observer đầu attach, và chỉ [release]
 * (gọi tập trung qua `ForegroundSources.releaseAll`) đóng tài nguyên thật.
 * Concrete source chỉ còn phần duy nhất của nó trong `startSession`.
 */
class ForegroundSource<S : Any, T : AutoCloseable>(
    private val sources: ForegroundSources,
    private val startSession: (onPublish: (S) -> Unit) -> T,
) {
    init {
        sources.register(this)
    }

    private var session: T? = null
    private var snapshot: S? = null
    private val listeners = mutableListOf<(S) -> Unit>()

    fun observe(listener: (S) -> Unit): () -> Unit {
        listeners += listener
        snapshot?.let(listener)
        if (session == null) session = startSession { value -> publish(value) }
        return { listeners -= listener }
    }

    fun current(): S? = snapshot

    fun publish(value: S) {
        snapshot = value
        for (listener in listeners.toList()) {
            if (snapshot !== value) break
            if (listener in listeners) listener(value)
        }
    }

    fun withSession(action: (T) -> Unit) {
        session?.let(action)
    }

    fun release() {
        session?.close()
        session = null
        sources.unregister(this)
    }
}
