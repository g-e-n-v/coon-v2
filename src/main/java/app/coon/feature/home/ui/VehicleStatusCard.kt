package app.coon.feature.home.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import app.coon.R
import app.coon.core.designsystem.CoonTokens
import app.coon.core.designsystem.coonTokens
import app.coon.core.designsystem.observeTheme
import app.coon.feature.home.domain.isLowPressure

private const val TIRE_FRAME_WIDTH = 300
private const val TIRE_FRAME_HEIGHT = 169

internal class VehicleStatusCard(
    context: Context,
) : ViewGroup(context) {
    private val surface = HomeGlassDrawable(Color.TRANSPARENT, CARD_RADIUS)
    private val tireArtwork = TireArtwork(context)
    private val pressures = List(TIRE_LABELS.size) { label(PRESSURE_SIZE, R.font.lexend_regular, Gravity.CENTER) }
    private val tireLines = List(TIRE_LABELS.size) { View(context).also { addView(it) } }
    private val pressureUnits =
        List(TIRE_LABELS.size) { label(UNIT_SIZE, R.font.lexend_regular, Gravity.CENTER, decorative = true) }
    private val range = label(RANGE_SIZE, R.font.lexend_medium)
    private val fuelIcon =
        ImageView(context).apply {
            setImageResource(R.drawable.ic_gas_station_linear)
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }
    private val fuelGauge = VehicleFuelGauge(context)
    private val odometerLabel =
        label(ROW_LABEL_SIZE, R.font.lexend_regular).apply { setText(R.string.vehicle_odometer_label) }
    private val odometer = label(VALUE_SIZE, R.font.lexend_regular)
    private val consumptionLabel =
        label(ROW_LABEL_SIZE, R.font.lexend_regular).apply { setText(R.string.vehicle_consumption_row) }
    private val average = label(VALUE_SIZE, R.font.lexend_regular)
    private var ink = Color.TRANSPARENT
    private var lowInk = Color.TRANSPARENT
    private var mutedInk = Color.TRANSPARENT
    private var lowTires = BooleanArray(TIRE_LABELS.size)
    private var rangeValue: Int? = null
    private var fuelValue: Int? = null
    private var odometerValue: String? = null
    private var averageValue: String? = null

    init {
        background = surface
        addView(tireArtwork, 0)
        addView(fuelGauge)
        addView(fuelIcon)
        pressureUnits.forEach { it.setText(R.string.vehicle_pressure_unit) }
        observeTheme(::refreshTheme)
        refreshTheme(coonTokens(context))
        render(emptyList(), null, null, null, null)
    }

    fun render(
        pressuresKpa: List<Int?>,
        rangeKm: Int?,
        fuelPercent: Int?,
        odometerKm: String?,
        averageConsumption: String?,
    ) {
        lowTires = BooleanArray(TIRE_LABELS.size) { index -> isLowPressure(pressuresKpa.getOrNull(index)) }
        pressures.forEachIndexed { index, view ->
            val value = pressuresKpa.getOrNull(index)?.toString()
            view.text = display(value)
            view.setTextColor(if (lowTires[index]) lowInk else ink)
            view.contentDescription =
                description(TIRE_LABELS[index], value, R.string.vehicle_pressure_unit)
        }
        tireArtwork.refresh(lowTires)
        rangeValue = rangeKm
        fuelValue = fuelPercent
        odometerValue = odometerKm
        averageValue = averageConsumption
        renderMetrics()
    }

    fun refreshTheme(tokens: CoonTokens) {
        surface.updateFill(tokens.tile)
        ink = tokens.ink
        lowInk = tokens.dangerInk
        mutedInk = tokens.mutedInk
        pressures.forEachIndexed { index, view -> view.setTextColor(if (lowTires[index]) lowInk else ink) }
        pressureUnits.forEach { it.setTextColor(tokens.faintInk) }
        tireLines.forEach { it.setBackgroundColor((tokens.ink and RGB_MASK) or LINE_ALPHA) }
        range.setTextColor(tokens.ink)
        fuelIcon.imageTintList = ColorStateList.valueOf(tokens.mutedInk)
        odometerLabel.setTextColor(tokens.mutedInk)
        odometer.setTextColor(tokens.ink)
        consumptionLabel.setTextColor(tokens.mutedInk)
        average.setTextColor(tokens.ink)
        tireArtwork.refresh(lowTires)
        renderMetrics()
    }

    private fun renderMetrics() {
        range.text = withUnit(rangeValue?.toString(), R.string.vehicle_distance_unit, RANGE_SIZE)
        range.contentDescription =
            description(R.string.vehicle_range_label, rangeValue?.toString(), R.string.vehicle_distance_unit)
        fuelGauge.render(fuelValue)
        fuelGauge.contentDescription =
            description(R.string.vehicle_fuel_label, fuelValue?.toString(), R.string.vehicle_fuel_unit)
        odometer.text = withUnit(odometerValue, R.string.vehicle_distance_unit, VALUE_SIZE)
        odometer.contentDescription =
            description(R.string.vehicle_odometer_accessibility, odometerValue, R.string.vehicle_distance_unit)
        average.text = withUnit(averageValue, R.string.vehicle_consumption_unit, VALUE_SIZE)
        average.contentDescription =
            description(R.string.vehicle_average_label, averageValue, R.string.vehicle_consumption_unit)
    }

    private fun display(value: String?): String =
        if (value.isNullOrBlank()) context.getString(R.string.vehicle_value_unavailable) else value

    private fun withUnit(
        value: String?,
        unit: Int,
        size: Float,
    ): CharSequence {
        val text = display(value)
        return SpannableString(text + context.getString(unit)).apply {
            setSpan(ForegroundColorSpan(mutedInk), text.length, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(RelativeSizeSpan(UNIT_SIZE / size), text.length, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun description(
        label: Int,
        value: String?,
        unit: Int,
    ): String =
        context.getString(
            R.string.vehicle_metric_description,
            context.getString(label),
            if (value.isNullOrBlank()) {
                context.getString(R.string.vehicle_unavailable_description)
            } else {
                "$value ${context.getString(unit).trim()}"
            },
        )

    private fun label(
        size: Float,
        font: Int,
        alignment: Int = Gravity.LEFT,
        decorative: Boolean = false,
    ): TextView =
        TextView(context).apply {
            textSize = size
            typeface = resources.getFont(font)
            includeFontPadding = false
            fontFeatureSettings = "tnum"
            gravity = alignment or Gravity.CENTER_VERTICAL
            setSingleLine()
            ellipsize = TextUtils.TruncateAt.END
            importantForAccessibility =
                if (decorative) IMPORTANT_FOR_ACCESSIBILITY_NO else IMPORTANT_FOR_ACCESSIBILITY_YES
            addView(this)
        }

    override fun onMeasure(
        widthMeasureSpec: Int,
        heightMeasureSpec: Int,
    ) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))
        measure(tireArtwork, TIRE_FRAME_WIDTH, TIRE_FRAME_HEIGHT)
        pressures.forEach { measure(it, PRESSURE_WIDTH, VALUE_HEIGHT) }
        pressureUnits.forEach { measure(it, PRESSURE_WIDTH, UNIT_HEIGHT) }
        tireLines.forEach { measure(it, LINE_WIDTH, 1) }
        measure(fuelIcon, FUEL_ICON_SIZE, FUEL_ICON_SIZE)
        measure(fuelGauge, measuredWidth - PADDING * 2, BAR_HEIGHT)
        val halfWidth = ((measuredWidth - PADDING * 2) - COLUMN_GAP) / 2
        measure(range, measuredWidth - PADDING * 2 - FUEL_ICON_SIZE - COLUMN_GAP, VALUE_HEIGHT, atMost = true)
        measure(odometerLabel, halfWidth, ROW_LABEL_HEIGHT, atMost = true)
        measure(odometer, halfWidth, VALUE_HEIGHT, atMost = true)
        measure(consumptionLabel, halfWidth, ROW_LABEL_HEIGHT, atMost = true)
        measure(average, halfWidth, VALUE_HEIGHT, atMost = true)
    }

    override fun onLayout(
        changed: Boolean,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
    ) {
        val imageLeft = (width - ARTWORK_WIDTH) / 2
        place(
            tireArtwork,
            imageLeft + ARTWORK_WIDTH / 2 - TIRE_FRAME_WIDTH / 2,
            PADDING + ARTWORK_HEIGHT / 2 - TIRE_FRAME_HEIGHT / 2,
        )
        pressures.forEachIndexed { index, view ->
            val x =
                if (index % 2 == 1) {
                    imageLeft + ARTWORK_WIDTH + PRESSURE_GAP
                } else {
                    imageLeft - PRESSURE_GAP - PRESSURE_WIDTH
                }
            val y = PADDING + if (index < 2) FRONT_ROW_TOP else REAR_ROW_TOP
            place(view, x, y)
            place(pressureUnits[index], x, y + VALUE_HEIGHT)
            val lineX = if (index % 2 == 0) imageLeft - LINE_WIDTH else imageLeft + ARTWORK_WIDTH
            place(tireLines[index], lineX, y + (VALUE_HEIGHT + UNIT_HEIGHT) / 2)
        }
        place(fuelIcon, PADDING, RANGE_TOP + (RANGE_ROW_HEIGHT - FUEL_ICON_SIZE) / 2)
        place(range, width - PADDING - range.measuredWidth, RANGE_TOP)
        place(fuelGauge, PADDING, BAR_TOP)
        place(odometerLabel, PADDING, ODOMETER_TOP)
        place(odometer, width - PADDING - odometer.measuredWidth, ODOMETER_TOP)
        place(consumptionLabel, PADDING, CONSUMPTION_TOP)
        place(average, width - PADDING - average.measuredWidth, CONSUMPTION_TOP)
    }

    private fun measure(
        view: View,
        width: Int,
        height: Int,
        atMost: Boolean = false,
    ) = view.measure(
        MeasureSpec.makeMeasureSpec(width.coerceAtLeast(0), if (atMost) MeasureSpec.AT_MOST else MeasureSpec.EXACTLY),
        MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
    )

    private fun place(
        view: View,
        x: Int,
        y: Int,
    ) = view.layout(x, y, x + view.measuredWidth, y + view.measuredHeight)

    private companion object {
        const val CARD_RADIUS = 28f
        const val RANGE_SIZE = 28f
        const val VALUE_SIZE = 24f
        const val ROW_LABEL_SIZE = 20f
        const val PRESSURE_SIZE = 24f
        const val UNIT_SIZE = 20f
        const val PADDING = 24
        const val COLUMN_GAP = 16
        const val FUEL_ICON_SIZE = 32
        const val ARTWORK_WIDTH = 169
        const val ARTWORK_HEIGHT = 300
        const val PRESSURE_WIDTH = 48
        const val PRESSURE_GAP = 24
        const val LINE_WIDTH = 16
        const val RGB_MASK = 0x00ffffff
        const val LINE_ALPHA = 0x33000000
        const val FRONT_ROW_TOP = 45
        const val REAR_ROW_TOP = 191
        const val VALUE_HEIGHT = 30
        const val ROW_LABEL_HEIGHT = 24
        const val UNIT_HEIGHT = 24
        const val RANGE_ROW_HEIGHT = 32
        const val BAR_HEIGHT = 8
        const val RANGE_TOP = 348
        const val BAR_TOP = 388
        const val ODOMETER_TOP = 412
        const val CONSUMPTION_TOP = 450
        val TIRE_LABELS =
            intArrayOf(
                R.string.vehicle_tire_front_left,
                R.string.vehicle_tire_front_right,
                R.string.vehicle_tire_rear_left,
                R.string.vehicle_tire_rear_right,
            )
    }
}

private class TireArtwork(
    context: Context,
) : ViewGroup(context) {
    private val artwork =
        ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
            setImageResource(R.drawable.tire_pressure_card)
        }
    private val marks =
        List(TIRE_COUNT) {
            ImageView(context).apply { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
        }

    init {
        rotation = ROTATION
        addView(artwork)
        marks.forEach { addView(it) }
        refresh(BooleanArray(TIRE_COUNT))
    }

    fun refresh(lowTires: BooleanArray) {
        marks.forEachIndexed { index, view ->
            view.setImageResource(if (lowTires[index]) TIRE_MARK_LOW[index] else TIRE_MARK_NORMAL[index])
        }
    }

    override fun onMeasure(
        widthMeasureSpec: Int,
        heightMeasureSpec: Int,
    ) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))
    }

    override fun onLayout(
        changed: Boolean,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
    ) {
        artwork.layout(0, 0, TIRE_FRAME_WIDTH, TIRE_FRAME_HEIGHT)
        TIRE_MARK_POSITIONS.forEachIndexed { index, position ->
            marks[index].layout(position[0], position[1], position[0] + MARK_WIDTH, position[1] + MARK_HEIGHT)
        }
    }

    private companion object {
        const val TIRE_COUNT = 4
        const val ROTATION = 90f
        const val MARK_WIDTH = 40
        const val MARK_HEIGHT = 15
        val TIRE_MARK_POSITIONS =
            arrayOf(
                intArrayOf(52, 117),
                intArrayOf(52, 37),
                intArrayOf(198, 117),
                intArrayOf(198, 37),
            )
        val TIRE_MARK_NORMAL =
            intArrayOf(
                R.drawable.ic_tire_normal_left_front,
                R.drawable.ic_tire_normal_right_front,
                R.drawable.ic_tire_normal_left_rear,
                R.drawable.ic_tire_normal_right_rear,
            )
        val TIRE_MARK_LOW =
            intArrayOf(
                R.drawable.ic_tire_error_left_front,
                R.drawable.ic_tire_error_right_front,
                R.drawable.ic_tire_error_left_rear,
                R.drawable.ic_tire_error_right_rear,
            )
    }
}

private class VehicleFuelGauge(
    context: Context,
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gauge = Path()
    private var percent = 0
    private var track = Color.TRANSPARENT
    private var fill = Color.TRANSPARENT

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        observeTheme(::refreshTheme)
        refreshTheme(coonTokens(context))
    }

    fun render(percent: Int?) {
        this.percent = (percent ?: 0).coerceIn(0, PERCENT_MAX)
        invalidate()
    }

    fun refreshTheme(tokens: CoonTokens) {
        track = (tokens.ink and RGB_MASK) or TRACK_ALPHA
        fill = tokens.accent
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val radius = height / 2f
        gauge.reset()
        gauge.addRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(gauge)
        val cellWidth = (width - (SEGMENTS - 1) * SEGMENT_GAP) / SEGMENTS.toFloat()
        paint.style = Paint.Style.FILL
        for (segment in 0 until SEGMENTS) {
            val left = segment * (cellWidth + SEGMENT_GAP)
            val fillFraction = ((percent - segment * PERCENT_PER_SEGMENT) / PERCENT_PER_SEGMENT.toFloat()).coerceIn(0f, 1f)
            paint.color = track
            canvas.drawRect(left, 0f, left + cellWidth, height.toFloat(), paint)
            if (fillFraction > 0f) {
                paint.color = fill
                canvas.drawRect(left, 0f, left + cellWidth * fillFraction, height.toFloat(), paint)
            }
        }
        canvas.restore()
    }

    private companion object {
        const val PERCENT_MAX = 100
        const val SEGMENTS = 5
        const val PERCENT_PER_SEGMENT = PERCENT_MAX / SEGMENTS
        const val SEGMENT_GAP = 4
        const val RGB_MASK = 0x00ffffff
        const val TRACK_ALPHA = 0x1a000000
    }
}
