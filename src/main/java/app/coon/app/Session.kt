package app.coon.app

import android.view.View

interface Session {
    val screen: View

    fun start()

    fun stop()

    fun destroy()

    fun handleBack(): Boolean = false
}
