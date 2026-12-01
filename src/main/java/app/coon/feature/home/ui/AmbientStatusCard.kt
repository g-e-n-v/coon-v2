@file:Suppress("TooManyFunctions")

package app.coon.feature.home.ui

import android.content.Context
import android.graphics.Color
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import app.coon.R
import app.coon.core.designsystem.CoonTokens
import app.coon.core.designsystem.coonTokens
import app.coon.core.designsystem.observeTheme
import app.coon.core.weather.domain.temperatureText
import app.coon.core.weather.domain.weatherLook
import app.coon.feature.home.domain.AmbientClock
import app.coon.feature.home.domain.SunEvent
import app.coon.feature.home.domain.nextSunEvent
import java.util.Calendar
import java.util.Locale

internal class AmbientStatusCard(
    context: Context,
) : ViewGroup(context) {
    private val time =
        TextView(context).apply {
            includeFontPadding = false
            textSize = TIME_SIZE
            fontFeatureSettings = FONT_TNUM
            typeface = resources.getFont(R.font.lexend_medium)
            gravity = Gravity.CENTER_VERTICAL
        }
    private val date = styledLabel(CAPTION_SIZE)
    private val temperature = styledLabel(CAPTION_SIZE, tabular = true)
    private val conditionIcon = decorativeIcon().apply { translationY = 4f }
    private val conditionLabel = styledLabel(MICRO_SIZE)
    private val sunIcon = decorativeIcon()
    private val sunTime = styledLabel(MICRO_SIZE, tabular = true)
    private val updated = styledLabel(UPDATED_SIZE, tabular = true).apply { visibility = GONE }

    private var ink = Color.TRANSPARENT
    private var mutedInk = Color.TRANSPARENT
    private var faintInk = Color.TRANSPARENT
    private var lastLook: app.coon.core.weather.domain.WeatherLook? = null
    private var lastSun: SunEvent? = null

    init {
        clipChildren = false
        clipToPadding = false
        addView(time)
        addView(date)
        addView(temperature)
        addView(conditionIcon)
        addView(conditionLabel)
        addView(sunIcon)
        addView(sunTime)
        addView(updated)
        sunIcon.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        observeTheme(::refreshTheme)
        refreshTheme(coonTokens(context))
        temperature.text = temperatureText(null) ?: context.getString(R.string.ambient_value_unavailable)
        render(AmbientStatusUiState())
    }

    fun render(state: AmbientStatusUiState) {
        val clock = state.clock
        val unavailable = context.getString(R.string.ambient_value_unavailable)
        val newTime = clock?.let { clockText(it) } ?: unavailable
        if (newTime.toString() != time.text.toString()) time.text = newTime
        val newDate = clock?.let { dateText(it) } ?: unavailable
        if (newDate.toString() != date.text.toString()) date.text = newDate
        val look = weatherLook(state.weather)
        if (look != lastLook) {
            lastLook = look
            conditionIcon.setImageResource(look.icon)
            conditionLabel.setText(look.label)
        }
        val sun =
            clock?.let { nextSunEvent(it.minuteOfDay, state.weather) }
                ?: SunEvent(R.drawable.ic_sunrise, R.string.ambient_sun_generic, null)
        if (sun != lastSun) {
            lastSun = sun
            sunIcon.setImageResource(sun.icon)
            sunTime.text =
                sun.minuteOfDay?.let { "%02d:%02d".format(Locale.ROOT, it / MINUTES_PER_HOUR, it % MINUTES_PER_HOUR) }
                    ?: unavailable
            sunIcon.contentDescription = context.getString(sun.label)
        }
        renderUpdatedAt(state)
    }

    private fun renderUpdatedAt(state: AmbientStatusUiState) {
        val millis = state.updatedAtMillis
        if (millis == null) {
            updated.visibility = GONE
            return
        }
        val newUpdatedAt = updatedAtText(millis, state.updatedAtToday)
        if (newUpdatedAt != updated.text) updated.text = newUpdatedAt
        updated.visibility = VISIBLE
    }

    private fun updatedAtText(
        millis: Long,
        today: Boolean,
    ): String {
        val calendar = Calendar.getInstance().apply { timeInMillis = millis }
        val clock = "%02d:%02d".format(Locale.ROOT, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE))
        val value =
            if (today) {
                clock
            } else {
                "%02d/%02d %s".format(Locale.ROOT, calendar.get(Calendar.DAY_OF_MONTH), calendar.get(Calendar.MONTH) + 1, clock)
            }
        return context.getString(R.string.ambient_updated_at, value)
    }

    fun renderOutsideTemperature(celsius: Int?) {
        temperature.text = temperatureText(celsius) ?: context.getString(R.string.ambient_value_unavailable)
    }

    fun refreshTheme(tokens: CoonTokens) {
        ink = tokens.ink
        mutedInk = tokens.mutedInk
        faintInk = tokens.faintInk
        applyColors()
    }

    private fun applyColors() {
        time.setTextColor(ink)
        temperature.setTextColor(ink)
        date.setTextColor(mutedInk)
        conditionLabel.setTextColor(mutedInk)
        sunTime.setTextColor(mutedInk)
        updated.setTextColor(faintInk)
        sunIcon.imageTintList =
            android.content.res.ColorStateList
                .valueOf(mutedInk)
        (date.text as? SpannableString)?.let(::recolorDate)
        (time.text as? SpannableString)?.let(::recolorTime)
    }

    private fun recolorTime(text: SpannableString) {
        text.getSpans(0, text.length, ForegroundColorSpan::class.java).forEach(text::removeSpan)
        colorSpan(text, ":", faintInk)
    }

    private fun recolorDate(text: SpannableString) {
        text.getSpans(0, text.length, ForegroundColorSpan::class.java).forEach(text::removeSpan)
        val separator = " " + context.getString(R.string.ambient_date_separator) + " "
        colorSpan(text, separator, faintInk)
        colorSpan(text, text.toString().substringBefore(separator), ink)
    }

    private fun clockText(clock: AmbientClock): CharSequence =
        SpannableString(
            "%02d:%02d".format(Locale.ROOT, clock.hour, clock.minute),
        ).also { colorSpan(it, ":", faintInk) }

    private fun dateText(clock: AmbientClock): CharSequence {
        val weekday = context.resources.getStringArray(R.array.ambient_weekdays)[clock.weekdayIndex]
        val value = "%02d/%02d/%04d".format(Locale.ROOT, clock.dayOfMonth, clock.month, clock.year)
        val separator = " " + context.getString(R.string.ambient_date_separator) + " "
        return SpannableString(weekday + separator + value).also(::recolorDate)
    }

    private fun colorSpan(
        text: SpannableString,
        needle: String,
        color: Int,
    ) {
        val at = text.toString().indexOf(needle)
        if (at >= 0) {
            text.setSpan(
                ForegroundColorSpan(color),
                at,
                at + needle.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
        }
    }

    private fun styledLabel(
        size: Float,
        tabular: Boolean = false,
    ): TextView =
        TextView(context).apply {
            includeFontPadding = false
            textSize = size
            if (tabular) fontFeatureSettings = FONT_TNUM
            typeface = resources.getFont(R.font.lexend_light)
            gravity = Gravity.CENTER_VERTICAL
            setSingleLine()
        }

    private fun decorativeIcon(): ImageView =
        ImageView(context).apply {
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }

    override fun onMeasure(
        widthMeasureSpec: Int,
        heightMeasureSpec: Int,
    ) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))
        val contentWidth = (measuredWidth - HORIZONTAL_PADDING * 2).coerceAtLeast(0)
        measureAtMost(time, contentWidth)
        measureAtMost(date, contentWidth)
        measureAtMost(temperature, contentWidth)
        measureAtMost(conditionLabel, contentWidth - WEATHER_ICON_SIZE - ICON_GAP)
        measureAtMost(sunTime, contentWidth - SUN_ICON_SIZE - ICON_GAP)
        measureAtMost(updated, contentWidth)
        measureExactly(conditionIcon, WEATHER_ICON_SIZE)
        measureExactly(sunIcon, SUN_ICON_SIZE)
    }

    override fun onLayout(
        changed: Boolean,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
    ) {
        val timeHeight = time.measuredHeight
        val dateHeight = date.measuredHeight
        val leftHeight = timeHeight + CLOCK_DATE_GAP + dateHeight
        val leftTop = PADDING
        place(time, HORIZONTAL_PADDING, leftTop)
        place(date, HORIZONTAL_PADDING, leftTop + timeHeight + CLOCK_DATE_GAP)

        val temperatureHeight = temperature.measuredHeight
        val labelHeight = conditionLabel.measuredHeight
        val sunHeight = maxOf(SUN_ICON_SIZE, sunTime.measuredHeight)
        val rightHeight = temperatureHeight + ROW_GAP + labelHeight + ROW_GAP + sunHeight
        val rightTop = leftTop + (leftHeight - rightHeight).coerceAtLeast(0) / 2 + RIGHT_OFFSET
        val conditionWidth = WEATHER_ICON_SIZE + ICON_GAP + conditionLabel.measuredWidth
        val sunWidth = SUN_ICON_SIZE + ICON_GAP + sunTime.measuredWidth
        val rightWidth = maxOf(temperature.measuredWidth, conditionWidth, sunWidth)
        val rightLeft = width - HORIZONTAL_PADDING - rightWidth
        val rightEdge = rightLeft + rightWidth
        place(temperature, rightEdge - temperature.measuredWidth, rightTop)
        val conditionTop = rightTop + temperatureHeight + ROW_GAP
        place(conditionIcon, rightEdge - conditionWidth, conditionTop + labelHeight - WEATHER_ICON_SIZE)
        place(conditionLabel, rightEdge - conditionLabel.measuredWidth, conditionTop)
        val sunTop = conditionTop + labelHeight + ROW_GAP
        place(sunIcon, rightEdge - sunWidth, sunTop)
        place(sunTime, rightEdge - sunTime.measuredWidth, sunTop + (SUN_ICON_SIZE - sunTime.measuredHeight) / 2)
        place(
            updated,
            measuredWidth - HORIZONTAL_PADDING - updated.measuredWidth,
            measuredHeight - updated.measuredHeight - HORIZONTAL_PADDING,
        )
    }

    private fun measureAtMost(
        view: View,
        width: Int,
    ) = view.measure(
        MeasureSpec.makeMeasureSpec(width.coerceAtLeast(0), MeasureSpec.AT_MOST),
        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
    )

    private fun measureExactly(
        view: View,
        size: Int,
    ) = view.measure(
        MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY),
        MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY),
    )

    private fun place(
        view: View,
        x: Int,
        y: Int,
    ) = view.layout(x, y, x + view.measuredWidth, y + view.measuredHeight)

    private companion object {
        const val MINUTES_PER_HOUR = 60
        const val PADDING = 24
        const val HORIZONTAL_PADDING = 12
        const val CLOCK_DATE_GAP = 12
        const val ROW_GAP = 8
        const val ICON_GAP = 8
        const val WEATHER_ICON_SIZE = 48
        const val SUN_ICON_SIZE = 32
        const val TIME_SIZE = 88f
        const val CAPTION_SIZE = 24f
        const val MICRO_SIZE = 20f

        // Ngoại lệ có chủ đích, thấp hơn sàn 20sp của coon-ui-design (xem .scratch/home-weather/spec.md).
        const val UPDATED_SIZE = 16f
        const val FONT_TNUM = "tnum"
        const val RIGHT_OFFSET = 12
    }
}
