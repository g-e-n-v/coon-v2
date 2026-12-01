package app.coon.feature.home.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.RippleDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import app.coon.R
import app.coon.core.designsystem.CoonTokens
import app.coon.core.designsystem.coonTokens
import app.coon.core.designsystem.observeTheme
import app.coon.feature.home.domain.ThemeMode
import app.coon.feature.home.domain.VehicleControlKey
import app.coon.feature.home.domain.VehicleControlsState

private const val THEME_CHANGING_ALPHA = 0.5f
private const val SCREEN_PADDING = 32
private const val RAIL_MARGIN = 24
private const val PANEL_PADDING = 16
private const val GAP = 24
private const val LEFT_COLUMN_GAP_COUNT = 3
private const val LEFT_COLUMN_WIDTH = 624
private const val MIDDLE_COLUMN_WIDTH = 672
private const val RIGHT_COLUMN_WIDTH = 408
private const val MIDDLE_COLUMN_LEFT = RAIL_MARGIN + LEFT_COLUMN_WIDTH + GAP
private const val RIGHT_COLUMN_LEFT = MIDDLE_COLUMN_LEFT + MIDDLE_COLUMN_WIDTH + GAP
private const val HEADER_HEIGHT = 288
private const val TILE_COLUMNS = 3
private const val TILE_ROWS = 2
private const val TILE_COUNT = TILE_COLUMNS * TILE_ROWS
private const val THEME_TILE_INDEX = TILE_COUNT - 1
private const val TILE_HEIGHT = 144
private const val TILE_CONTENT_WIDTH = LEFT_COLUMN_WIDTH - GAP * (TILE_COLUMNS - 1)
private const val TILE_WIDTH = TILE_CONTENT_WIDTH / TILE_COLUMNS
private const val TILE_WIDTH_REMAINDER = TILE_CONTENT_WIDTH % TILE_COLUMNS
private const val TILE_GRID_TOP = SCREEN_PADDING + HEADER_HEIGHT + GAP
private const val TILE_GRID_HEIGHT = TILE_ROWS * TILE_HEIGHT + (TILE_ROWS - 1) * GAP
private const val CONNECTIVITY_WIDTH = (LEFT_COLUMN_WIDTH - GAP) / 2
private const val CONNECTIVITY_HEIGHT = 85
private const val PROJECTION_WIDTH = (MIDDLE_COLUMN_WIDTH - GAP) / 2
private const val AMBIENT_MAX_HEIGHT = 216
private const val CAR_HEIGHT = 280
private const val PROJECTION_HEIGHT = 120
private const val MEDIA_HEIGHT = 168
private const val MAP_HEIGHT = 376
private const val VEHICLE_HEIGHT = 504
private const val THEME_ICON_SIZE = 48
private const val THEME_LABEL_MAX_WIDTH = 160
private const val LABEL_TEXT_SIZE = 20f
private const val PANEL_RADIUS = 24f
private const val LARGE_PANEL_RADIUS = 28f
private const val RIPPLE_ALPHA = 0x1f000000
private const val RGB_MASK = 0x00ffffff

class HomeScreen(
    context: Context,
    private val onCycleTheme: () -> Unit,
    onPaintChanged: (Int) -> Unit,
    onWifi: () -> Unit,
    onBluetooth: () -> Unit,
    onAndroidAuto: () -> Unit,
    onCarplay: () -> Unit,
    onClimateFace: () -> Unit,
    onClimateLeg: () -> Unit,
    onClimateSeatDriver: () -> Unit,
    onClimateSeatPassenger: () -> Unit,
    onVehicleControl: (VehicleControlKey) -> Unit,
) : ViewGroup(context) {
    private val panels = mutableListOf<HomeGlassDrawable>()
    private val labels = mutableListOf<TextView>()
    private val a1 = panel(R.string.home_zone_a1)
    private val controls =
        listOf(
            VehicleControlTile(context, R.drawable.ic_hill_descent, R.string.vehicle_control_hill_descent, false) {
                onVehicleControl(VehicleControlKey.HILL_DESCENT)
            },
            VehicleControlTile(context, R.drawable.ic_auto_hold, R.string.vehicle_control_auto_hold, false) {
                onVehicleControl(VehicleControlKey.AUTO_HOLD)
            },
            VehicleControlTile(context, R.drawable.ic_esc_off, R.string.vehicle_control_esc_off, true) {
                onVehicleControl(VehicleControlKey.ESC_OFF)
            },
            VehicleControlTile(context, R.drawable.ic_interior_light, R.string.vehicle_control_interior_light, false) {
                onVehicleControl(VehicleControlKey.INTERIOR_LIGHT)
            },
            VehicleControlTile(context, R.drawable.ic_wireless_charge, R.string.vehicle_control_wireless_charge, false) {
                onVehicleControl(VehicleControlKey.WIRELESS_CHARGE)
            },
        ).also { it.forEach(::addView) }
    private val themeTile = panel()
    private val tiles: List<ViewGroup> = controls + themeTile
    private val climate =
        ClimateCard(context, onClimateFace, onClimateLeg, onClimateSeatDriver, onClimateSeatPassenger).also { addView(it) }
    private val wifi = ConnectivityTile(context, true, onWifi).also { addView(it) }
    private val bluetooth = ConnectivityTile(context, false, onBluetooth).also { addView(it) }
    private val ambient = AmbientStatusCard(context).also { addView(it) }
    private val car = CarDecorCard(context, onPaintChanged).also { addView(it) }
    private val androidAuto =
        ProjectionTile(context, R.string.projection_android_auto, R.drawable.ic_android_auto, onAndroidAuto).also { addView(it) }
    private val carplay =
        ProjectionTile(context, R.string.projection_carplay, R.drawable.ic_carplay, onCarplay).also { addView(it) }
    private val media = panel(R.string.home_zone_b4, LARGE_PANEL_RADIUS)
    private val map = panel(R.string.home_zone_c1, LARGE_PANEL_RADIUS)
    private val vehicle = VehicleStatusCard(context).also { addView(it) }
    private val themeIcon = ImageView(context)
    private val themeLabel = label(R.string.theme_label)
    private var state: HomeUiState = HomeUiState.Loading()

    val paintIndex: Int get() = car.paintIndex
    internal val vehicleCard: VehicleStatusCard get() = vehicle
    internal val ambientCard: AmbientStatusCard get() = ambient
    internal val climateCard: ClimateCard get() = climate

    init {
        clipChildren = false
        clipToPadding = false
        themeTile.apply {
            background =
                RippleDrawable(
                    android.content.res.ColorStateList
                        .valueOf(RIPPLE_ALPHA),
                    background,
                    HomeGlassDrawable(Color.WHITE, PANEL_RADIUS),
                )
            addView(themeIcon)
            addView(themeLabel)
            isFocusable = true
            setOnClickListener { onCycleTheme() }
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        }
        themeIcon.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        themeLabel.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        observeTheme(::refreshTheme)
        refreshTheme(coonTokens(context))
        render(state)
    }

    fun setPaint(index: Int) = car.setPaint(index)

    fun render(state: HomeUiState) {
        val previousMode = (this.state as? HomeUiState.Content)?.themeMode
        this.state = state
        wifi.render(state.connectivity.wifi)
        bluetooth.render(state.connectivity.bluetooth)
        androidAuto.render(state.projection.androidAuto)
        carplay.render(state.projection.carplay)
        val mode = (state as? HomeUiState.Content)?.themeMode
        themeLabel.setText(state.themeLabelResource())
        val changing = (state as? HomeUiState.Content)?.themeChanging == true
        themeTile.isEnabled = mode != null && !changing
        themeIcon.alpha = if (changing) THEME_CHANGING_ALPHA else 1f
        themeLabel.alpha = if (changing) THEME_CHANGING_ALPHA else 1f
        tiles[THEME_TILE_INDEX].contentDescription =
            when (state) {
                is HomeUiState.Loading -> context.getString(R.string.theme_loading)
                is HomeUiState.Content ->
                    context.getString(
                        if (changing) R.string.theme_changing_description else R.string.theme_change_description,
                        themeLabel.text,
                    )
            }
        if (mode != previousMode) {
            themeIcon.setImageResource(
                when (mode) {
                    ThemeMode.LIGHT -> R.drawable.ic_theme_light
                    ThemeMode.DARK -> R.drawable.ic_theme_dark
                    ThemeMode.AUTO -> R.drawable.ic_theme_auto
                    null -> 0
                },
            )
        }
    }

    fun refreshTheme(tokens: CoonTokens) {
        panels.forEach { it.updateFill(tokens.tile) }
        (themeTile.background as RippleDrawable).setColor(
            android.content.res.ColorStateList
                .valueOf((tokens.ink and RGB_MASK) or RIPPLE_ALPHA),
        )
        labels.forEach { it.setTextColor(tokens.mutedInk) }
        themeLabel.setTextColor(tokens.ink)
        themeIcon.imageTintList =
            android.content.res.ColorStateList
                .valueOf(tokens.mutedInk)
        themeIcon.imageTintMode = android.graphics.PorterDuff.Mode.SRC_IN
    }

    fun renderControls(state: VehicleControlsState) {
        val controlsByKey =
            mapOf(
                VehicleControlKey.HILL_DESCENT to state.hillDescent,
                VehicleControlKey.AUTO_HOLD to state.autoHold,
                VehicleControlKey.ESC_OFF to state.escOff,
                VehicleControlKey.INTERIOR_LIGHT to state.interiorLight,
                VehicleControlKey.WIRELESS_CHARGE to state.wirelessCharge,
            )
        VehicleControlKey.entries.forEachIndexed { index, key -> controls[index].render(controlsByKey.getValue(key)) }
    }

    private fun label(text: Int) =
        TextView(context).apply {
            setText(text)
            textSize = LABEL_TEXT_SIZE
            typeface = resources.getFont(R.font.lexend_light)
            includeFontPadding = false
            letterSpacing = 0f
            labels.add(this)
        }

    private fun panel(
        text: Int = 0,
        radius: Float = PANEL_RADIUS,
    ) = HomePanel(context).also {
        if (text != 0) it.addView(label(text))
        it.background = HomeGlassDrawable(Color.TRANSPARENT, radius).also(panels::add)
        addView(it)
    }

    override fun onMeasure(
        widthMeasureSpec: Int,
        heightMeasureSpec: Int,
    ) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))
        val available = measuredHeight - SCREEN_PADDING * 2
        measure(a1, LEFT_COLUMN_WIDTH, HEADER_HEIGHT)
        tiles.forEachIndexed { index, view ->
            val column = index % TILE_COLUMNS
            measure(view, TILE_WIDTH + if (column == 0) TILE_WIDTH_REMAINDER else 0, TILE_HEIGHT)
        }
        val fixedHeight = HEADER_HEIGHT + TILE_GRID_HEIGHT + GAP * LEFT_COLUMN_GAP_COUNT + CONNECTIVITY_HEIGHT
        measure(climate, LEFT_COLUMN_WIDTH, (available - fixedHeight).coerceAtLeast(0))
        measure(wifi, CONNECTIVITY_WIDTH, CONNECTIVITY_HEIGHT)
        measure(bluetooth, CONNECTIVITY_WIDTH, CONNECTIVITY_HEIGHT)
        ambient.measure(
            MeasureSpec.makeMeasureSpec(MIDDLE_COLUMN_WIDTH, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(AMBIENT_MAX_HEIGHT, MeasureSpec.AT_MOST),
        )
        measure(car, MIDDLE_COLUMN_WIDTH, CAR_HEIGHT)
        measure(androidAuto, PROJECTION_WIDTH, PROJECTION_HEIGHT)
        measure(carplay, PROJECTION_WIDTH, PROJECTION_HEIGHT)
        measure(media, MIDDLE_COLUMN_WIDTH, MEDIA_HEIGHT)
        measure(map, RIGHT_COLUMN_WIDTH, MAP_HEIGHT)
        measure(vehicle, RIGHT_COLUMN_WIDTH, VEHICLE_HEIGHT)
        measure(themeIcon, THEME_ICON_SIZE, THEME_ICON_SIZE)
        themeLabel.measure(
            MeasureSpec.makeMeasureSpec(THEME_LABEL_MAX_WIDTH, MeasureSpec.AT_MOST),
            MeasureSpec.makeMeasureSpec(TILE_HEIGHT - PANEL_PADDING * 2, MeasureSpec.AT_MOST),
        )
    }

    override fun onLayout(
        changed: Boolean,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
    ) {
        place(a1, RAIL_MARGIN, SCREEN_PADDING)
        tiles.forEachIndexed { index, view ->
            val column = index % TILE_COLUMNS
            val x = RAIL_MARGIN + column * (TILE_WIDTH + GAP) + if (column == 0) 0 else TILE_WIDTH_REMAINDER
            place(view, x, TILE_GRID_TOP + (index / TILE_COLUMNS) * (TILE_HEIGHT + GAP))
        }
        place(climate, RAIL_MARGIN, TILE_GRID_TOP + TILE_GRID_HEIGHT + GAP)
        place(wifi, RAIL_MARGIN, height - SCREEN_PADDING - CONNECTIVITY_HEIGHT)
        place(bluetooth, RAIL_MARGIN + CONNECTIVITY_WIDTH + GAP, height - SCREEN_PADDING - CONNECTIVITY_HEIGHT)
        place(ambient, MIDDLE_COLUMN_LEFT, SCREEN_PADDING)
        place(
            car,
            MIDDLE_COLUMN_LEFT,
            height - SCREEN_PADDING - MEDIA_HEIGHT - GAP - PROJECTION_HEIGHT - GAP - CAR_HEIGHT,
        )
        val projectionTop = height - SCREEN_PADDING - MEDIA_HEIGHT - GAP - PROJECTION_HEIGHT
        place(androidAuto, MIDDLE_COLUMN_LEFT, projectionTop)
        place(carplay, MIDDLE_COLUMN_LEFT + PROJECTION_WIDTH + GAP, projectionTop)
        place(media, MIDDLE_COLUMN_LEFT, height - SCREEN_PADDING - MEDIA_HEIGHT)
        place(map, RIGHT_COLUMN_LEFT, SCREEN_PADDING)
        place(vehicle, RIGHT_COLUMN_LEFT, SCREEN_PADDING + MAP_HEIGHT + GAP)
        themeIcon.layout(PANEL_PADDING, PANEL_PADDING, PANEL_PADDING + THEME_ICON_SIZE, PANEL_PADDING + THEME_ICON_SIZE)
        val themeLabelBottom = TILE_HEIGHT - PANEL_PADDING
        themeLabel.layout(
            PANEL_PADDING,
            themeLabelBottom - themeLabel.measuredHeight,
            PANEL_PADDING + themeLabel.measuredWidth,
            themeLabelBottom,
        )
    }

    private fun measure(
        view: View,
        width: Int,
        height: Int,
    ) {
        view.measure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
        )
    }

    private fun place(
        view: View,
        x: Int,
        y: Int,
    ) {
        view.layout(x, y, x + view.measuredWidth, y + view.measuredHeight)
    }
}

internal fun HomeUiState.themeLabelResource(): Int =
    when ((this as? HomeUiState.Content)?.themeMode) {
        ThemeMode.LIGHT -> R.string.theme_light
        ThemeMode.DARK -> R.string.theme_dark
        ThemeMode.AUTO -> R.string.theme_auto
        null -> R.string.vehicle_value_unavailable
    }

private class HomePanel(
    context: Context,
) : ViewGroup(context) {
    init {
        clipChildren = false
        clipToPadding = false
    }

    override fun onMeasure(
        widthMeasureSpec: Int,
        heightMeasureSpec: Int,
    ) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))
        for (index in 0 until childCount) {
            getChildAt(index).measure(
                MeasureSpec.makeMeasureSpec((measuredWidth - PANEL_PADDING * 2).coerceAtLeast(0), MeasureSpec.AT_MOST),
                MeasureSpec.makeMeasureSpec((measuredHeight - PANEL_PADDING * 2).coerceAtLeast(0), MeasureSpec.AT_MOST),
            )
        }
    }

    override fun onLayout(
        changed: Boolean,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
    ) {
        for (index in 0 until childCount) {
            val child = getChildAt(index)
            child.layout(
                PANEL_PADDING,
                PANEL_PADDING,
                PANEL_PADDING + child.measuredWidth,
                PANEL_PADDING + child.measuredHeight,
            )
        }
    }
}

internal class HomeGlassDrawable(
    private var fill: Int,
    private val radius: Float,
) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun updateFill(fill: Int) {
        if (this.fill == fill) return
        this.fill = fill
        invalidateSelf()
    }

    override fun draw(canvas: Canvas) {
        paint.color = fill
        canvas.drawRoundRect(
            bounds.left.toFloat(),
            bounds.top.toFloat(),
            bounds.right.toFloat(),
            bounds.bottom.toFloat(),
            radius,
            radius,
            paint,
        )
    }

    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Suppress("OVERRIDE_DEPRECATION") // getOpacity is deprecated in newer SDKs; the API 28 system still queries it.
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
