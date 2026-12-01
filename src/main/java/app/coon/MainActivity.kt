package app.coon

import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.View
import app.coon.app.AppContainer
import app.coon.app.AppsSession
import app.coon.app.CoonNavigation
import app.coon.app.CoonStage
import app.coon.app.Destination
import app.coon.app.HomeSession
import app.coon.app.HubSession
import app.coon.app.Session
import app.coon.app.SettingsSession
import app.coon.app.StatusBarSession
import app.coon.app.hubPackageFromLink
import app.coon.core.designsystem.ThemeSource
import app.coon.core.designsystem.coonTokens

@Suppress("TooManyFunctions") // Single shell: 9 lifecycle overrides plus stage orchestration.
class MainActivity : Activity() {
    private lateinit var navigation: CoonNavigation
    private lateinit var stage: CoonStage
    private val sessions = mutableMapOf<Destination, Session>()
    private val home get() = sessions[Destination.HOME] as? HomeSession
    private val apps get() = sessions[Destination.APPS] as? AppsSession
    private val hub get() = sessions[Destination.HUB] as? HubSession
    private val settings get() = sessions[Destination.SETTINGS] as? SettingsSession
    private var status: StatusBarSession? = null
    private var hubPackage: String? = null
    private var pendingApkUri: String? = null
    private var started = false
    private var renderedDestination: Destination? = null

    private val container: AppContainer
        get() = (application as CoonApplication).container

    private fun ensureStatus(): StatusBarSession =
        status ?: StatusBarSession(
            container.weather,
            container.connectivity,
            container.vehicleStatus,
            stage.statusBar,
        ).also { status = it }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureWindow()
        navigation =
            CoonNavigation(
                savedInstanceState?.let {
                    CoonNavigation.Snapshot(
                        it.getInt("destination"),
                        it.getInt("paint"),
                        it.getBoolean("homeParent", true),
                        it.getIntArray("backStack")?.toList(),
                    )
                },
            )
        hubPackage = savedInstanceState?.getString("hubPackage")
        pendingApkUri = savedInstanceState?.getString("pendingApk")
        if (savedInstanceState == null) handleLink(intent)
        stage =
            CoonStage(this) { index ->
                navigation.navigate(Destination.entries[index])
                renderDestination()
            }
        setContentView(stage)
        renderDestination()
        deliverPendingApk()
    }

    override fun onStart() {
        super.onStart()
        started = true
        container.startSystemSessions()
        if (navigation.selected == Destination.HOME) {
            sessions[Destination.HOME]?.start()
        } else {
            ensureStatus().start()
            sessions[navigation.selected]?.start()
        }
    }

    override fun onResume() {
        super.onResume()
        home?.refreshConnectivity()
        settings?.refresh()
    }

    override fun onStop() {
        started = false
        sessions.values.forEach { it.stop() }
        status?.stop()
        container.stopSystemSessions()
        super.onStop()
    }

    override fun onDestroy() {
        sessions.values.forEach { it.destroy() }
        sessions.clear()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (handleLink(intent)) {
            renderDestination()
            deliverPendingApk()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        val snapshot = navigation.snapshot()
        outState.putInt("destination", snapshot.selectedIndex)
        outState.putInt("paint", snapshot.paintIndex)
        outState.putBoolean("homeParent", snapshot.homeParent)
        outState.putIntArray("backStack", snapshot.backStack?.toIntArray())
        outState.putString("hubPackage", hubPackage)
        outState.putString("pendingApk", pendingApkUri)
        super.onSaveInstanceState(outState)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        ThemeSource.bump(coonTokens(this))
        settings?.handleLocaleChange()
    }

    @Deprecated("Deprecated in framework")
    override fun onBackPressed() {
        if (sessions[navigation.selected]?.handleBack() == true) return
        if (navigation.back()) renderDestination() else finish()
    }

    private fun handleLink(intent: Intent?): Boolean {
        val newTask = intent != null && intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0
        val apkUri = apkUriFromIntent(intent)
        val handled =
            if (apkUri != null) {
                if (navigation.selected != Destination.APPS) navigation.navigate(Destination.APPS)
                pendingApkUri = apkUri
                true
            } else {
                navigation.openLink(intent?.dataString, newTask = newTask)
            }
        if (handled && navigation.selected == Destination.HUB) {
            hubPackage = hubPackageFromLink(intent?.dataString)
            hubPackage?.let { hub?.openPackage(it) }
        }
        if (handled && newTask && intent.flags and Intent.FLAG_ACTIVITY_CLEAR_TASK == 0) {
            startActivity(Intent(intent).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK))
            finish()
            @Suppress("DEPRECATION") // overrideActivityTransition (replacement) is API 34+; HU runs API 28.
            overridePendingTransition(0, 0)
            return false
        }
        return handled
    }

    private fun apkUriFromIntent(intent: Intent?): String? {
        // Intent-filter VIEW mimeType trong manifest là cổng định tuyến; mọi VIEW kèm MIME type tới đây đều là tệp cài.
        if (intent?.action != Intent.ACTION_VIEW || intent.type == null) return null
        return intent.dataString
    }

    private fun deliverPendingApk() {
        val uri = pendingApkUri ?: return
        val session = apps ?: return
        if (navigation.selected != Destination.APPS) return
        session.openApk(uri)
        pendingApkUri = null
    }

    @Suppress("DEPRECATION") // WindowInsetsController / edge-to-edge replacements are API 30+/35+; HU runs API 28.
    private fun configureWindow() {
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
    }

    private fun openHubPackage(packageName: String) {
        if (navigation.selected != Destination.HUB) {
            navigation.navigate(Destination.HUB)
            renderDestination()
        }
        hubPackage = packageName
        hub?.openPackage(packageName)
    }

    private fun renderDestination() {
        val destination = navigation.selected
        stage.rail.select(destination.ordinal)
        if (destination == renderedDestination) return
        renderedDestination = destination
        sessions.values.forEach { it.stop() }
        val isHome = destination == Destination.HOME
        stage.setStatusBarVisible(!isHome)
        if (isHome) {
            status?.stop()
        } else if (started) {
            ensureStatus().start()
        }
        show(destination)
    }

    private fun ensureSession(destination: Destination): Session? {
        sessions[destination]?.let { return it }
        return createSession(destination)?.also { sessions[destination] = it }
    }

    private fun createSession(destination: Destination): Session? =
        when (destination) {
            Destination.HOME ->
                HomeSession(
                    this,
                    container.systemTheme,
                    container.connectivity,
                    container.projection,
                    container.vehicleStatus,
                    container.climate,
                    container.vehicleControls,
                    container.weather,
                ) { navigation.paintIndex = it }
            Destination.APPS -> AppsSession(this, container.apps, container.apkInstaller, stage)
            Destination.HUB ->
                HubSession(this, container.hub, stage).also { session ->
                    hubPackage?.let { session.openPackage(it) }
                }
            Destination.SETTINGS -> SettingsSession(this, container.settingsRepository, ::openHubPackage, stage)
            else -> null
        }

    private fun show(destination: Destination) {
        val session = ensureSession(destination)
        if (session == null) {
            stage.show(null)
            return
        }
        if (destination == Destination.HOME) home?.screen?.setPaint(navigation.paintIndex)
        stage.show(session.screen)
        if (started) session.start()
    }
}
