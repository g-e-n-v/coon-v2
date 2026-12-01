@file:Suppress("MagicNumber")

package app.coon.feature.hub.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.RippleDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import app.coon.R
import app.coon.core.designsystem.CoonTokens
import app.coon.core.designsystem.coonTokens
import app.coon.core.designsystem.observeTheme
import app.coon.core.ui.ModalHost
import app.coon.feature.hub.domain.HubIconIdentity

@Suppress("TooManyFunctions")
class HubScreen(
    context: Context,
    private val callbacks: HubCallbacks,
    private val modalHost: ModalHost,
    private val icons: HubIcons,
) : FrameLayout(context) {
    private val content = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val searchRow =
        LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(24, 0, 0, 0)
        }
    private val search = EditText(context)
    private val magnifier = context.hubIcon(R.drawable.hub_magnifer_linear)
    private val clearSearch =
        context
            .hubButton(
                context.getString(R.string.hub_clear_search),
                R.drawable.hub_close_circle_linear,
                height = 56,
            ) { callbacks.onQuery("") }
            .apply {
                text = ""
                minWidth = 72
                contentDescription = context.getString(R.string.hub_clear_search)
            }
    private val tags = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
    private val scroll =
        ScrollView(context).apply {
            isFillViewport = true
            contentDescription = context.getString(R.string.hub_list)
        }
    private val body = FrameLayout(context)
    private val cardViews = LinkedHashMap<String, HubCardView>()
    private var state = HubViewState()
    private var updatingQuery = false
    private var modal: HubModalView? = null
    private var forceRender = false

    init {
        addView(content, LayoutParams(-1, -1))
        val pane =
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(32, 0, 32, 32)
            }
        content.addView(pane, LinearLayout.LayoutParams(-1, 0, 1f))
        searchRow.addView(magnifier)
        search.apply {
            textSize = 24f
            typeface = resources.getFont(R.font.lexend_light)
            setSingleLine()
            hint = context.getString(R.string.hub_search)
            contentDescription = context.getString(R.string.hub_search_description)
            background = null
            setPadding(16, 0, 0, 0)
            addTextChangedListener(
                object : TextWatcher {
                    override fun beforeTextChanged(
                        s: CharSequence?,
                        start: Int,
                        count: Int,
                        after: Int,
                    ) = Unit

                    override fun onTextChanged(
                        s: CharSequence?,
                        start: Int,
                        before: Int,
                        count: Int,
                    ) {
                        if (!updatingQuery) callbacks.onQuery(s.toString())
                    }

                    override fun afterTextChanged(s: Editable?) = Unit
                },
            )
        }
        searchRow.addView(search, LinearLayout.LayoutParams(0, 72, 1f))
        searchRow.addView(clearSearch, LinearLayout.LayoutParams(72, 72))
        pane.addView(searchRow, LinearLayout.LayoutParams(-1, 72))
        val tagScroll =
            HorizontalScrollView(context).apply {
                isHorizontalScrollBarEnabled = false
                contentDescription = context.getString(R.string.hub_tags)
                addView(tags)
            }
        pane.addView(tagScroll, LinearLayout.LayoutParams(-1, 72).apply { setMargins(0, 16, 0, 16) })
        scroll.addView(body, FrameLayout.LayoutParams(-1, -1))
        pane.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        observeTheme(::refreshTheme)
        refreshTheme(coonTokens(context))
    }

    fun render(value: HubViewState) {
        val old = state
        state = value
        if (search.text.toString() != value.query) {
            updatingQuery = true
            search.setText(value.query)
            search.setSelection(search.length())
            updatingQuery = false
        }
        clearSearch.visibility = if (value.query.isEmpty()) View.GONE else View.VISIBLE
        if (forceRender || old.tags != value.tags || old.selectedTag != value.selectedTag) renderTags()
        if (forceRender || Triple(old.cards, old.loading, old.error) != Triple(value.cards, value.loading, value.error)) renderBody()
        renderModal(value.operation)
        forceRender = false
    }

    fun refreshTheme(tokens: CoonTokens) {
        search.setTextColor(tokens.ink)
        search.setHintTextColor(tokens.mutedInk)
        searchRow.background = context.hubShape(tokens.tile, 20f)
        clearSearch.compoundDrawables[0]?.setTint(tokens.mutedInk)
        magnifier.imageTintList = ColorStateList.valueOf(tokens.mutedInk)
        clearSearch.background =
            RippleDrawable(
                ColorStateList.valueOf(tokens.modeControl.rippleInk),
                null,
                context.hubShape(tokens.modeControl.rippleInk, 36f),
            )
        renderTags()
        if (needsBodyRender()) renderBody()
        forceRender = false
    }

    private fun needsBodyRender(): Boolean = cardViews.isEmpty() && (state.loading || state.error != null || state.cards.isEmpty())

    fun restoreScrollPosition(y: Int) {
        scroll.post { scroll.scrollTo(0, y.coerceAtLeast(0)) }
    }

    fun handleBack(): Boolean {
        val operation = state.operation
        if (operation != null) {
            when {
                operation.phase == HubOperationPhase.DONE ||
                    operation.phase == HubOperationPhase.ERROR ||
                    operation.phase == HubOperationPhase.REBOOT_CONFIRM -> callbacks.onDismiss()
                operation.canCancel && operation.phase != HubOperationPhase.INSTALL && operation.phase != HubOperationPhase.UNINSTALL ->
                    callbacks
                        .onCancel()
            }
            return true
        }
        if (search.hasFocus()) {
            search.clearFocus()
            (context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(windowToken, 0)
            return true
        }
        return false
    }

    fun closeModal() {
        renderModal(null)
    }

    private fun renderTags() {
        tags.removeAllViews()
        val tokens = coonTokens(context)
        state.tags.forEach { tag ->
            val key = tag.name.takeUnless { it == context.getString(R.string.hub_all) }
            val selected = key == state.selectedTag
            val ink = if (selected) tokens.accent else tokens.mutedInk
            val chip =
                LinearLayout(context).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(24, 0, 24, 0)
                    background =
                        context
                            .hubShape(if (selected) tokens.glassTint else tokens.tile, 24f)
                            .apply { setStroke(1, if (selected) tokens.accent else tokens.border) }
                    setOnClickListener { callbacks.onTag(key) }
                    contentDescription = context.getString(R.string.hub_tag_count, tag.name, tag.count)
                    addView(context.hubText(tag.name, regular = true).apply { setTextColor(ink) })
                    addView(
                        context.hubText(tag.count.toString(), regular = true, mono = true).apply { setTextColor(ink) },
                        LinearLayout.LayoutParams(-2, -2).apply { marginStart = 12 },
                    )
                }
            tags.addView(chip, LinearLayout.LayoutParams(-2, 48).apply { marginEnd = 24 })
        }
    }

    private fun renderBody() {
        val y = scroll.scrollY
        when {
            state.error != null -> {
                resetCards()
                message(
                    R.drawable.hub_cloud_cross_linear,
                    R.string.hub_error_title,
                    state.error ?: context.getString(R.string.hub_error_hint),
                    R.string.hub_retry,
                    callbacks.onRetry,
                )
            }
            state.loading -> {
                resetCards()
                renderLoading()
            }
            state.cards.isEmpty() -> {
                resetCards()
                message(
                    R.drawable.hub_magnifer_linear,
                    R.string.hub_empty_title,
                    context.getString(R.string.hub_empty_hint),
                    R.string.hub_reset,
                    callbacks.onReset,
                )
            }
            else -> renderCards()
        }
        restoreScrollPosition(y)
    }

    private fun resetCards() {
        cardViews.values.forEach { icons.unbind(it.icon) }
        cardViews.clear()
        body.removeAllViews()
    }

    private fun renderCards() {
        val list =
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, 0, 0, 32)
            }
        state.cards.chunked(3).forEachIndexed { rowIndex, row ->
            val rowView = HubRowView(context)
            row.forEach { model ->
                val existing = cardViews[model.packageName]
                val card =
                    existing ?: HubCardView(
                        context,
                        model,
                        onAction = { packageName -> callbacks.onCardAction(packageName) },
                        onRemoveUpdates = { packageName -> callbacks.onRemoveUpdates(packageName) },
                    ).also { cardViews[model.packageName] = it }
                card.bind(model)
                (card.parent as? ViewGroup)?.removeView(card)
                rowView.addView(card)
                icons.bind(HubIconIdentity(model.packageName, model.iconUrl), card.icon, onBitmap = card::onIconBitmapSet)
            }
            list.addView(rowView, LinearLayout.LayoutParams(-1, -2).apply { topMargin = if (rowIndex == 0) 0 else 24 })
        }
        body.removeAllViews()
        body.addView(list, LayoutParams(-1, -2))
        val wanted = state.cards.mapTo(HashSet()) { it.packageName }
        cardViews.keys.filterNot { it in wanted }.toList().forEach { packageName ->
            val removed = cardViews.remove(packageName)
            removed?.let { icons.unbind(it.icon) }
        }
    }

    private fun renderLoading() {
        val list =
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, 0, 0, 32)
                contentDescription = context.getString(R.string.hub_loading)
            }
        repeat(2) { rowIndex ->
            val row =
                LinearLayout(context).apply {
                    if (rowIndex > 0) setPadding(0, 24, 0, 0)
                }
            repeat(3) { index ->
                val skeleton =
                    LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(24, 24, 24, 24)
                        background = context.hubShape(coonTokens(context).tile)
                    }
                listOf(56, 24, 24, 72).forEach { height ->
                    skeleton.addView(
                        View(context).apply { background = context.hubShape(coonTokens(context).modeControl.inset) },
                        LinearLayout.LayoutParams(-1, height).apply {
                            bottomMargin =
                                16
                        },
                    )
                }
                row.addView(
                    skeleton,
                    LinearLayout.LayoutParams(0, 288, 1f).apply { marginEnd = if (index == 2) 0 else 24 },
                )
            }
            list.addView(row, LinearLayout.LayoutParams(-1, -2))
        }
        body.addView(list, LayoutParams(-1, -2))
    }

    private fun message(
        icon: Int,
        title: Int,
        hint: String,
        action: Int,
        callback: () -> Unit,
    ) {
        val panel =
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = context.hubShape(coonTokens(context).tile, 28f)
            }
        panel.addView(context.hubIcon(icon, 72))
        panel.addView(context.hubText(context.getString(title), 36f), LinearLayout.LayoutParams(-2, 72))
        panel.addView(context.hubText(hint, 24f, true), LinearLayout.LayoutParams(-2, 72))
        panel.addView(context.hubButton(context.getString(action), height = 56, onClick = callback), LinearLayout.LayoutParams(-2, 56))
        body.addView(panel, LayoutParams(-1, -1))
    }

    private fun renderModal(operation: HubOperationView?) {
        if (operation == null) {
            modal?.let {
                icons.unbind(it.icon)
                modalHost.detach(it)
            }
            modal = null
            content.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
            return
        }
        if (modal == null || modal?.packageName != operation.packageName) {
            modal?.let {
                icons.unbind(it.icon)
                modalHost.detach(it)
            }
            modal = HubModalView(context, callbacks).also { modalHost.attach(it) }
            content.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
        modal?.render(operation)
        modal?.icon?.let { target ->
            icons.bind(HubIconIdentity(operation.packageName, operation.iconUrl), target, retry = true)
        }
    }
}
