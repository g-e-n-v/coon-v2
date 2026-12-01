package app.coon.app

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import app.coon.R
import app.coon.core.connectivity.domain.ConnectionStatus
import app.coon.core.connectivity.domain.ConnectivityState
import app.coon.core.connectivity.domain.labelResource
import app.coon.core.designsystem.CoonTokens
import app.coon.core.designsystem.coonTokens
import app.coon.core.designsystem.observeTheme
import app.coon.core.weather.domain.WeatherSnapshot
import app.coon.core.weather.domain.temperatureText
import app.coon.core.weather.domain.weatherLook

private const val STATUS_BAR_HEIGHT = 56
private const val STATUS_ICON_SIZE = 32
private const val STATUS_WEATHER_ICON_SIZE = 32
private const val STATUS_INNER_GAP = 12
private const val STATUS_BLOCK_GAP = 32
private const val STATUS_EDGE_PADDING = 56
private const val STATUS_TEXT_SIZE = 20f

internal class CoonStatusBar(
    context: Context,
) : ViewGroup(context) {
    private var weatherIcon = STATUS_ICON_UNSET
    private var weatherLabel = 0
    private var temperatureC: Int? = null

    private val weatherIconView = statusIcon()
    private val weatherText = statusLabel(tabular = true)
    private val wifiIconView = statusIcon()
    private val wifiText = statusLabel()
    private val bluetoothIconView = statusIcon()
    private val bluetoothText = statusLabel()

    init {
        addView(weatherIconView)
        addView(weatherText)
        addView(wifiIconView)
        addView(wifiText)
        addView(bluetoothIconView)
        addView(bluetoothText)
        observeTheme(::refreshTheme)
        refreshTheme(coonTokens(context))
        renderWeather(null)
        updateConnectivity(ConnectivityState())
    }

    fun updateTemperature(celsius: Int?) {
        temperatureC = celsius
        renderWeatherText()
    }

    fun updateConnectivity(state: ConnectivityState) {
        wifiIconView.setImageResource(
            when {
                state.wifi.status == ConnectionStatus.OFF -> R.drawable.ic_wifi_off
                else -> R.drawable.ic_wifi
            },
        )
        wifiText.text =
            state.wifi.status
                .labelResource()
                ?.let(context::getString)
                ?: (state.wifi.name ?: context.getString(R.string.connectivity_wifi))
        bluetoothIconView.setImageResource(R.drawable.ic_bluetooth)
        bluetoothText.text =
            state.bluetooth.status
                .labelResource()
                ?.let(context::getString)
                ?: (state.bluetooth.name ?: context.getString(R.string.connectivity_bluetooth))
    }

    fun refreshTheme(tokens: CoonTokens) {
        weatherText.setTextColor(tokens.ink)
        wifiText.setTextColor(tokens.ink)
        bluetoothText.setTextColor(tokens.ink)
        listOf(wifiIconView, bluetoothIconView).forEach {
            it.imageTintList =
                android.content.res.ColorStateList
                    .valueOf(tokens.mutedInk)
        }
    }

    fun renderWeather(snapshot: WeatherSnapshot?) {
        val look = weatherLook(snapshot)
        weatherIcon = look.icon
        weatherLabel = look.label
        weatherIconView.setImageResource(look.icon)
        weatherIconView.contentDescription = context.getString(look.label)
        renderWeatherText()
    }

    private fun renderWeatherText() {
        val label = if (weatherLabel != 0) context.getString(weatherLabel) else context.getString(R.string.ambient_value_unavailable)
        val temperature = temperatureText(temperatureC)
        weatherText.text = temperature?.let { "$label $it" } ?: label
    }

    private fun statusLabel(tabular: Boolean = false): TextView =
        TextView(context).apply {
            includeFontPadding = false
            textSize = STATUS_TEXT_SIZE
            if (tabular) fontFeatureSettings = "'tnum'"
            typeface = resources.getFont(R.font.lexend_light)
            gravity = android.view.Gravity.CENTER_VERTICAL
            setSingleLine()
        }

    private fun statusIcon(): ImageView =
        ImageView(context).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }

    override fun onMeasure(
        widthMeasureSpec: Int,
        heightMeasureSpec: Int,
    ) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), STATUS_BAR_HEIGHT)
        val contentWidth = (measuredWidth - STATUS_EDGE_PADDING * 2).coerceAtLeast(0)
        measureAtMost(weatherText, contentWidth - STATUS_WEATHER_ICON_SIZE - STATUS_INNER_GAP)
        measureAtMost(wifiText, contentWidth - STATUS_ICON_SIZE - STATUS_INNER_GAP)
        measureAtMost(bluetoothText, contentWidth - STATUS_ICON_SIZE - STATUS_INNER_GAP)
        measureExactly(weatherIconView, STATUS_WEATHER_ICON_SIZE)
        measureExactly(wifiIconView, STATUS_ICON_SIZE)
        measureExactly(bluetoothIconView, STATUS_ICON_SIZE)
    }

    override fun onLayout(
        changed: Boolean,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
    ) {
        var edge = width - STATUS_EDGE_PADDING
        edge = layoutBlock(bluetoothIconView, bluetoothText, edge)
        edge = layoutBlock(wifiIconView, wifiText, edge)
        layoutBlock(weatherIconView, weatherText, edge)
    }

    private fun layoutBlock(
        icon: ImageView,
        text: TextView,
        rightEdge: Int,
    ): Int {
        val textTop = (STATUS_BAR_HEIGHT - text.measuredHeight) / 2
        text.layout(rightEdge - text.measuredWidth, textTop, rightEdge, textTop + text.measuredHeight)
        val iconSize = icon.measuredWidth
        val iconLeft = rightEdge - text.measuredWidth - STATUS_INNER_GAP - iconSize
        val iconTop = (STATUS_BAR_HEIGHT - icon.measuredHeight) / 2
        icon.layout(iconLeft, iconTop, iconLeft + iconSize, iconTop + icon.measuredHeight)
        return iconLeft - STATUS_BLOCK_GAP
    }
}

private const val STATUS_ICON_UNSET = 0

private fun ViewGroup.measureAtMost(
    child: View,
    maxWidth: Int,
) {
    child.measure(
        View.MeasureSpec.makeMeasureSpec(maxWidth.coerceAtLeast(0), View.MeasureSpec.AT_MOST),
        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
    )
}

private fun ViewGroup.measureExactly(
    child: View,
    size: Int,
) {
    child.measure(
        View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY),
    )
}
