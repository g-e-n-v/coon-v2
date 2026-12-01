@file:Suppress("MagicNumber")

package app.coon.feature.hub.ui

import android.content.Context
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import app.coon.R
import app.coon.core.designsystem.CoonTokens
import app.coon.core.designsystem.coonTokens
import app.coon.core.designsystem.observeTheme
import app.coon.core.ui.CoonModalView
import java.text.NumberFormat
import java.util.Locale

internal class HubModalView(
    context: Context,
    private val callbacks: HubCallbacks,
) : CoonModalView(context) {
    var packageName: String? = null
        private set
    private var previous: HubOperationView? = null
    private var progress: ProgressBar? = null
    private var bytesText: TextView? = null
    private var speedText: TextView? = null
    private val format = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).apply { maximumFractionDigits = 1 }

    init {
        onScrimTap = { dismissIfAllowed() }
        showHeaderIcon(R.drawable.hub_box_linear)
        accessibilityPaneTitle = context.getString(R.string.hub_install)
    }

    fun render(value: HubOperationView) {
        packageName = value.packageName
        val old = previous
        previous = value
        title.text =
            if (value.phase ==
                HubOperationPhase.REBOOT_CONFIRM
            ) {
                context.getString(R.string.hub_reboot_title)
            } else {
                context.getString(R.string.hub_action_name, context.getString(value.action.labelResource()), value.name)
            }
        subtitle.visibility = View.VISIBLE
        subtitle.text = value.packageName
        if (old?.copy(downloadedBytes = value.downloadedBytes, totalBytes = value.totalBytes, bytesPerSecond = value.bytesPerSecond) !=
            value
        ) {
            rebuild(value)
        }
        updateTransfer(value)
    }

    override fun refreshTheme(tokens: CoonTokens) {
        super.refreshTheme(tokens)
        progress?.apply {
            progressTintList = ColorStateList.valueOf(tokens.accent)
            progressBackgroundTintList = ColorStateList.valueOf(tokens.modeControl.inset)
        }
        bytesText?.setTextColor(tokens.ink)
        speedText?.setTextColor(tokens.ink)
    }

    private fun rebuild(value: HubOperationView) {
        content.removeAllViews()
        clearFooterButtons()
        progress = null
        bytesText = null
        speedText = null
        value.warnings.forEach { note(it, true) }
        when (value.phase) {
            HubOperationPhase.CONFIRM -> confirmation(value)
            HubOperationPhase.REBOOT_CONFIRM -> {
                note(context.getString(R.string.hub_reboot_warning))
                button(R.string.hub_later, callbacks.onDismiss)
                button(R.string.hub_reboot, callbacks.onReboot)
            }
            HubOperationPhase.ERROR -> {
                note(context.getString(R.string.hub_failed), true)
                value.message?.let { note(it) }
                button(R.string.hub_close, callbacks.onDismiss)
            }
            HubOperationPhase.DONE -> {
                note(value.message ?: context.getString(R.string.hub_completed))
                button(R.string.hub_done, callbacks.onDismiss, accent = true)
            }
            HubOperationPhase.UNINSTALL -> {
                note(
                    context.getString(
                        if (value.action ==
                            HubCardAction.REMOVE_UPDATES
                        ) {
                            R.string.hub_removing_updates
                        } else {
                            R.string.hub_removing
                        },
                    ),
                )
                note(context.getString(R.string.hub_committed))
            }
            else -> {
                steps(value)
                if (value.canCancel && value.phase != HubOperationPhase.INSTALL) {
                    button(R.string.hub_cancel, callbacks.onCancel)
                } else {
                    note(context.getString(R.string.hub_committed))
                }
            }
        }
    }

    private fun confirmation(value: HubOperationView) {
        note(
            context.getString(
                when (value.action) {
                    HubCardAction.UNINSTALL -> R.string.hub_uninstall_warning
                    HubCardAction.REMOVE_UPDATES -> R.string.hub_remove_updates_warning
                    else -> R.string.hub_install_warning
                },
            ),
        )
        button(R.string.hub_cancel, callbacks.onCancel)
        button(
            value.action.labelResource(),
            callbacks.onConfirm,
            danger = value.action == HubCardAction.UNINSTALL || value.action == HubCardAction.REMOVE_UPDATES,
        )
    }

    private fun steps(value: HubOperationView) {
        val phases = listOf(HubOperationPhase.DOWNLOAD, HubOperationPhase.VERIFY, HubOperationPhase.INSTALL)
        val labels = listOf(R.string.hub_download, R.string.hub_verify, R.string.hub_install)
        val icons =
            listOf(R.drawable.hub_download_minimalistic_linear, R.drawable.hub_shield_check_linear, R.drawable.hub_box_linear)
        phases.forEachIndexed { index, phase ->
            val done = phases.indexOf(value.phase) > index
            val row = OperationRow(context, phase, done, value.phase == phase, labels[index], icons[index])
            content.addView(row)
            downloadProgress(value, phase)
        }
    }

    private class OperationRow(
        context: Context,
        phase: HubOperationPhase,
        private val done: Boolean,
        private val active: Boolean,
        label: Int,
        icon: Int,
    ) : LinearLayout(context) {
        private val stepIcon = context.hubIcon(icon, 28)
        private val iconFrame = FrameLayout(context)
        private val labelText = context.hubText(context.getString(label))
        private val tickIcon = if (done) context.hubIcon(R.drawable.hub_check_bold, 28) else null
        private val tick = if (done) FrameLayout(context) else null
        private val status =
            if (!done && active && phase != HubOperationPhase.DOWNLOAD) {
                val statusLabel = if (phase == HubOperationPhase.VERIFY) R.string.hub_verifying else R.string.hub_installing
                context.hubText(context.getString(statusLabel))
            } else {
                null
            }

        init {
            gravity = Gravity.CENTER_VERTICAL
            iconFrame.addView(stepIcon, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
            addView(iconFrame, LayoutParams(48, 48))
            addView(labelText, LayoutParams(0, 72, 1f).apply { marginStart = 16 })
            tick?.let {
                it.addView(tickIcon, FrameLayout.LayoutParams(28, 28))
                addView(it, LayoutParams(28, 28).apply { marginStart = 16 })
            }
            status?.let { addView(it, LayoutParams(-2, -2).apply { marginStart = 16 }) }
            observeTheme { refreshTheme() }
            refreshTheme()
        }

        private fun refreshTheme() {
            val tokens = coonTokens(context)
            val highlight = done || active
            stepIcon.imageTintList = ColorStateList.valueOf(if (highlight) tokens.accent else tokens.mutedInk)
            iconFrame.background = context.hubShape(if (highlight) tokens.glassTint else tokens.modeControl.inset, 20f)
            labelText.setTextColor(tokens.ink)
            tick?.background = context.hubShape(tokens.accent, 14f)
            tickIcon?.imageTintList = ColorStateList.valueOf(tokens.modalPanel)
            status?.setTextColor(tokens.accent)
        }
    }

    private fun downloadProgress(
        value: HubOperationView,
        phase: HubOperationPhase,
    ) {
        if (phase != HubOperationPhase.DOWNLOAD || value.phase != phase) return
        progress =
            ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 1000
                val tokens = coonTokens(context)
                progressTintList = ColorStateList.valueOf(tokens.accent)
                progressBackgroundTintList = ColorStateList.valueOf(tokens.modeControl.inset)
            }
        content.addView(progress, LinearLayout.LayoutParams(-1, 8).apply { setMargins(64, 0, 0, 12) })
        bytesText = context.hubText("", mono = true)
        speedText = context.hubText("", mono = true)
        val transferRow =
            LinearLayout(context).apply {
                addView(bytesText, LinearLayout.LayoutParams(-2, 48))
                addView(View(context), LinearLayout.LayoutParams(0, 48, 1f))
                addView(speedText, LinearLayout.LayoutParams(-2, 48))
            }
        content.addView(transferRow, LinearLayout.LayoutParams(-1, 48).apply { marginStart = 64 })
    }

    private fun updateTransfer(value: HubOperationView) {
        val total = value.totalBytes?.takeIf { it > 0 }
        progress?.apply {
            isIndeterminate = false
            visibility = if (total == null) View.GONE else View.VISIBLE
            if (total != null) progress = ((value.downloadedBytes.toDouble() / total) * 1000).toInt().coerceIn(0, 1000)
        }
        bytesText?.text =
            context.getString(
                R.string.hub_bytes,
                context.getString(R.string.hub_mb, format.format(value.downloadedBytes / 1048576.0)),
                total?.let { context.getString(R.string.hub_mb, format.format(it / 1048576.0)) }
                    ?: context.getString(R.string.hub_unavailable),
            )
        speedText?.text =
            value.bytesPerSecond
                ?.let { context.getString(R.string.hub_speed, format.format(it / 1048576.0)) }
                .orEmpty()
    }

    private fun note(
        text: String,
        warning: Boolean = false,
    ) {
        val note = Note(context, text, warning)
        content.addView(note, LinearLayout.LayoutParams(-1, -2))
    }

    private class Note(
        context: Context,
        value: String,
        private val warning: Boolean,
    ) : TextView(context) {
        init {
            text = value
            textSize = 20f
            typeface = resources.getFont(R.font.lexend_light)
            includeFontPadding = false
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 12, 0, 12)
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            observeTheme { refreshTheme() }
            refreshTheme()
        }

        private fun refreshTheme() {
            val tokens = coonTokens(context)
            setTextColor(if (warning) tokens.modeControl.accents[3] else tokens.ink)
        }
    }

    private fun button(
        label: Int,
        callback: () -> Unit,
        danger: Boolean = false,
        accent: Boolean = false,
    ) {
        addFooterButton(context.getString(label), accent = accent, danger = danger, onClick = callback)
    }

    private fun dismissIfAllowed() {
        val value = previous ?: return
        when {
            value.phase == HubOperationPhase.DONE ||
                value.phase == HubOperationPhase.ERROR ||
                value.phase == HubOperationPhase.REBOOT_CONFIRM -> callbacks.onDismiss()
            value.canCancel && value.phase != HubOperationPhase.INSTALL && value.phase != HubOperationPhase.UNINSTALL ->
                callbacks
                    .onCancel()
        }
    }
}
