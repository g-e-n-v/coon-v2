package app.coon.core.connectivity.data.datasource.system

import app.coon.core.connectivity.domain.ConnectivityState

interface ConnectivityDataSource {
    fun observe(listener: (ConnectivityState) -> Unit): () -> Unit

    fun refresh()
}

internal class ConnectivityRefresh(
    private val execute: (() -> Unit) -> Unit,
    private val dispatch: (() -> Unit) -> Unit,
    private val read: (ConnectivityState) -> ConnectivityState,
    private val publish: (ConnectivityState) -> Unit,
) {
    @Volatile private var active = true

    @Volatile private var generation = 0
    private var pending = false
    private var state = ConnectivityState()

    fun refresh() {
        if (!active) return
        generation++
        if (pending) return
        pending = true
        enqueueRead()
    }

    private fun enqueueRead() {
        execute {
            if (!active) return@execute
            val token = generation
            val result = read(state)
            if (!active) return@execute
            state = result
            dispatch {
                if (!active) return@dispatch
                if (token != generation) {
                    enqueueRead()
                } else {
                    pending = false
                    publish(result)
                }
            }
        }
    }

    fun close() {
        active = false
        generation++
    }
}
