/*
 * Copyright (C) 2026 The PenguinOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.volume

import android.animation.ValueAnimator
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Insets
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DimenRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.util.lerp
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.CHAIN_PACKED
import androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID
import androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.UNSET
import androidx.core.view.children
import androidx.core.view.doOnPreDraw
import androidx.core.view.updateLayoutParams
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.app.animation.Interpolators
import com.android.app.tracing.coroutines.launchInTraced
import com.android.app.tracing.coroutines.launchTraced
import com.android.internal.graphics.drawable.BackgroundBlurDrawable
import com.android.systemui.cos.CosFont
import com.android.systemui.cos.VolumePanelLook
import com.android.systemui.cos.rememberCosFont
import com.android.systemui.res.R
import com.android.systemui.volume.dialog.sliders.ui.COS_VOLUME_HELD_SCALE
import com.android.systemui.volume.dialog.sliders.ui.COS_VOLUME_HELD_SHIFT
import com.android.systemui.volume.dialog.sliders.ui.CosVolumeSlim
import com.android.systemui.volume.dialog.sliders.ui.VolumePanelSlider
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach

/**
 * The volume panel of ColorOS: one slider at the edge of the screen, which opens into a panel over
 * the whole blurred screen, with all sliders in the middle. A touch beside them closes it.
 */
internal class CosVolumePanel(
    private val view: ConstraintLayout,
    private val host: VolumePanelLook.PanelHost,
    private val moreButton: ImageButton,
) {
    private val resources = view.resources
    private val main = host.mainSliderContainer
    private val floating = host.floatingSlidersContainer
    private val ringer: View = view.requireViewById(R.id.volume_dialog_top_section_container)
    private val buttonRow: LinearLayout =
        view.requireViewById(R.id.volume_dialog_bottom_section_container)

    private val settingsButton: View = view.requireViewById(R.id.volume_dialog_settings)
    private val captionsButton: View = view.requireViewById(R.id.odi_captions_icon)
    private val appVolumeButton: View = view.requireViewById(R.id.app_volume_icon)

    private val outside = addOutside()
    private val titleIcon = addTitleIcon()
    private val title = addText(R.string.volume_panel_cos_title, below = titleIcon)
    private val settingsName =
        addText(com.android.internal.R.string.global_action_settings, below = buttonRow)

    /** What only the expanded panel has, besides its sliders. */
    private val expandedOnly: List<View> =
        listOf(titleIcon, title, ringer, settingsButton, settingsName)

    /** The pills under the bar, from the top. The expanded panel does not have them. */
    private val pills: List<View> = listOf(moreButton, appVolumeButton, captionsButton)

    private val backdrop = Surface(view)
    private val pillSurfaces = pills.map { Surface(it) }
    private var areCaptionsOn = false
    private var backdropAnimator: ValueAnimator? = null
    /** How far the backdrop is there for the expanded panel, and how far the panel is shown. */
    private var backdropAmount = 0f
    private var shownAmount = 1f

    private var insets: Insets =
        view.rootWindowInsets?.getInsets(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
        ) ?: Insets.NONE
    private var isOpen = false
    private var areColumnsOpen = false

    private val blurSupport: StateFlow<Boolean> =
        if (host.showBlur) host.isBlurSupported else MutableStateFlow(false)
    private val areNamesShown = MutableStateFlow(false)

    // The dialog has the other direction on the left side.
    private val isOnLeft: Boolean
        get() = view.layoutDirection == View.LAYOUT_DIRECTION_RTL

    private val isLandscape: Boolean
        get() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    /** Whether [main], the first column in the language, is at the left of the others. */
    private val isMainAtLeft: Boolean
        get() = resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_LTR

    private val barBias: Float
        get() = if (isLandscape) BAR_BIAS_LANDSCAPE else BAR_BIAS

    fun CoroutineScope.bind() {
        view.updateLayoutParams<ViewGroup.LayoutParams> {
            width = ViewGroup.LayoutParams.MATCH_PARENT
        }
        // Not on the panel itself, which moves and fades.
        (view.parent as? View)?.background = backdrop.drawable
        applyBackdrop()
        pills.zip(pillSurfaces) { pill, surface -> pill.background = surface.drawable }
        buttonRow.removeView(appVolumeButton)
        buttonRow.addView(appVolumeButton, buttonRow.indexOfChild(moreButton) + 1)
        moreButton.imageTintList = ColorStateList.valueOf(MORE_ICON_COLOR)
        moreButton.setImageResource(R.drawable.ic_volume_panel_cos_more)
        moreButton.contentDescription = view.context.getString(R.string.volume_panel_expand)
        // A touch beside the sliders closes the expanded panel, so it needs no button for that.
        moreButton.setOnClickListener { if (!isOpen) host.toggleExpanded() }
        host.addTouchableBounds(moreButton, outside)
        settingsName.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        title.isAccessibilityHeading = true
        expandedOnly.forEach { it.hide() }
        coverOutside(false)
        place()
        view.addOnLayoutChangeListener { _, l, t, r, b, oldL, oldT, oldR, oldB ->
            // The screen was turned.
            if (r - l != oldR - oldL || b - t != oldB - oldT) view.post { place() }
        }

        host.isExpanded
            .onEach { isExpanded -> arrange(isExpanded) }
            .launchInTraced("CVP#isExpanded", this)
        launchTraced("CVP#surfaces") {
            blurSupport.collect { applySurfaces() }
        }
        bindSlim()
    }

    /** While the bar is slim or held, the pills below it go along with it. */
    private fun CoroutineScope.bindSlim() {
        val density = resources.displayMetrics.density
        val slimShift = px(R.dimen.volume_panel_cos_slider_width) * (1f - SLIM_WIDTH) * 0.5f
        val heldShift = density * COS_VOLUME_HELD_SHIFT.value
        val heldDrop = px(R.dimen.volume_panel_cos_slider_height) * (COS_VOLUME_HELD_SCALE - 1f)
        combine(CosVolumeSlim.slim, CosVolumeSlim.held) { slim, held -> slim to held }
            .onEach { (slim, held) ->
                if (isOpen) return@onEach
                val scale = if (slim) 0f else if (held) COS_VOLUME_HELD_SCALE else 1f
                val outward = if (isOnLeft) -1f else 1f
                for (pill in pills) {
                    pill
                        .animate()
                        .scaleX(scale)
                        .scaleY(scale)
                        .translationX(
                            if (slim) slimShift * outward
                            else if (held) -heldShift * outward
                            else 0f
                        )
                        .translationY(if (held && !slim) heldDrop else 0f)
                        .setStartDelay(0)
                        .setDuration(if (slim) 450 else 600)
                        .setInterpolator(Interpolators.EMPHASIZED_DECELERATE)
                }
            }
            .launchInTraced("CVP#slim", this)
    }

    /** The pill of the captions is filled while they are on. */
    fun onCaptionsChanged(isOn: Boolean) {
        areCaptionsOn = isOn
        applySurfaces()
    }

    fun applyInsets(insets: Insets) {
        if (this.insets == insets) return
        this.insets = insets
        place()
    }

    /** The bar comes in from the edge. The expanded panel fades with what is behind it. */
    fun applyShown(fraction: Float, isLeft: Boolean) {
        if (isOpen) {
            shownAmount = fraction.coerceIn(0f, 1f)
            view.alpha = shownAmount
            view.translationX = 0f
            applyBackdrop()
        } else {
            val way = (main.width + barEdge()).toFloat()
            view.alpha = ceil(fraction)
            view.translationX = lerp(if (isLeft) -way else way, 0f, fraction)
        }
    }

    /** Called for each of the other sliders whenever there are new ones. */
    fun onColumnAdded(column: View) {
        if (!host.isExpanded.value) return
        // The sliders can be here before the change of the state is.
        arrange(isExpanded = true)
        val columnWidth = columnWidth()
        column.updateLayoutParams<ViewGroup.LayoutParams> { width = columnWidth }
        main.updateLayoutParams<ViewGroup.LayoutParams> { width = columnWidth }
        if (!areColumnsOpen) {
            areColumnsOpen = true
            view.doOnPreDraw { openColumns() }
        }
    }

    private fun arrange(isExpanded: Boolean) {
        if (isOpen == isExpanded) return
        isOpen = isExpanded
        areColumnsOpen = false
        areNamesShown.value = false
        coverOutside(isExpanded)
        place()
        if (isExpanded) {
            pills.forEach { it.hide() }
            expandedOnly.forEach { it.appear() }
            fadeBackdrop(1f, BACKDROP_SHOW_MS)
            // It stays where it is until the other sliders are there.
            main.doOnPreDraw { if (isOpen && !areColumnsOpen) it.moveToBar() }
        } else {
            expandedOnly.forEach { it.hide() }
            fadeBackdrop(0f, 0)
            main.animate().cancel()
            main.translationX = 0f
            main.translationY = 0f
            pills.forEach { it.appear() }
        }
    }

    /** Places one of the two parts of the row of columns beside its [neighbor], from the left. */
    private fun ConstraintLayout.LayoutParams.placeInRow(
        isInRow: Boolean,
        isFirst: Boolean,
        neighbor: Int,
    ) {
        leftToLeft = if (isInRow && isFirst) PARENT_ID else UNSET
        rightToLeft = if (isInRow && isFirst) neighbor else UNSET
        leftToRight = if (isInRow && !isFirst) neighbor else UNSET
        rightToRight = if (isInRow && !isFirst) PARENT_ID else UNSET
    }

    /** Puts the parts of the panel where they are in the bar or in the expanded panel. */
    private fun place() {
        val buttonSize = px(R.dimen.volume_panel_cos_button_size)
        val buttonSpace = px(R.dimen.volume_panel_cos_title_margin)
        main.updateLayoutParams<ConstraintLayout.LayoutParams> {
            topToTop = PARENT_ID
            bottomToTop = UNSET
            bottomToBottom = PARENT_ID
            marginStart = 0
            startToEnd = UNSET
            // The start and the end are those of the side that the panel is at, and the open
            // columns are in the order of the language instead.
            startToStart = if (isOpen) UNSET else PARENT_ID
            endToEnd = if (isOpen) UNSET else PARENT_ID
            placeInRow(isOpen, isFirst = isMainAtLeft, neighbor = floating.id)
            if (isOpen) {
                horizontalChainStyle = CHAIN_PACKED
                horizontalBias = 0.5f
                marginEnd = 0
                width = columnWidth()
                // On its side the screen has no room to have the title and the buttons further off.
                topMargin =
                    px(
                        if (isLandscape) R.dimen.volume_dialog_button_size
                        else R.dimen.volume_panel_cos_slider_box_padding
                    )
                bottomMargin = if (isLandscape) insets.bottom + buttonSize + buttonSpace else 0
                height = px(R.dimen.volume_panel_cos_column_height)
                if (isLandscape) {
                    height = height.coerceAtMost(screenHeight() - topMargin - bottomMargin)
                }
                verticalBias = if (isLandscape) 0.5f else COLUMNS_BIAS
            } else {
                horizontalBias = 1f
                marginEnd = barEdge()
                width = px(R.dimen.volume_panel_cos_slider_frame_width)
                height = px(R.dimen.volume_panel_cos_slider_height)
                // The bias is that of a box with the name below the slider, as in ColorOS.
                topMargin = px(R.dimen.volume_panel_cos_slider_box_padding)
                bottomMargin = px(R.dimen.volume_panel_cos_slider_box_height) - topMargin - height
                verticalBias = barBias
            }
        }
        floating.updateLayoutParams<ConstraintLayout.LayoutParams> {
            topMargin = 0
            bottomMargin = 0
            startToStart = UNSET
            endToStart = if (isOpen) UNSET else R.id.volume_dialog_background
            placeInRow(isOpen, isFirst = !isMainAtLeft, neighbor = main.id)
            horizontalChainStyle = CHAIN_PACKED
            horizontalBias = 0.5f
        }
        // This also decides what the start and the end of its own constraints are.
        floating.layoutDirection =
            if (isOpen) View.LAYOUT_DIRECTION_LOCALE else View.LAYOUT_DIRECTION_INHERIT
        for (column in floating.children) {
            column.updateLayoutParams<ViewGroup.LayoutParams> { width = columnWidth() }
        }
        titleIcon.visibility = if (isLandscape) View.GONE else View.VISIBLE
        settingsName.visibility = if (isLandscape) View.GONE else View.VISIBLE
        titleIcon.updateLayoutParams<ConstraintLayout.LayoutParams> {
            verticalBias = if (isLandscape) TITLE_BIAS_LANDSCAPE else TITLE_BIAS
        }
        ringer.updateLayoutParams<ViewGroup.MarginLayoutParams> {
            bottomMargin = px(R.dimen.volume_panel_cos_ringer_margin)
        }
        placeButtons(buttonSize)
    }

    private fun placeButtons(buttonSize: Int) {
        buttonRow.orientation = LinearLayout.VERTICAL
        buttonRow.updateLayoutParams<ConstraintLayout.LayoutParams> {
            val side = if (isOpen) PARENT_ID else R.id.volume_dialog_background
            startToStart = side
            endToEnd = side
            topToTop = if (isOpen) PARENT_ID else UNSET
            topToBottom = if (isOpen) UNSET else main.id
            bottomToBottom = if (isOpen) PARENT_ID else UNSET
            topMargin = if (isOpen) 0 else px(R.dimen.volume_panel_cos_more_margin)
            bottomMargin = if (isOpen && isLandscape) insets.bottom else 0
            verticalBias = if (isLandscape) 1f else BUTTONS_BIAS
        }
        settingsButton.updateLayoutParams<ViewGroup.MarginLayoutParams> {
            width = if (isOpen) buttonSize else 0
            height = width
        }
        for (pill in pills) {
            pill.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                width = if (isOpen) 0 else px(R.dimen.volume_panel_cos_slider_width)
                height = if (isOpen) 0 else px(R.dimen.volume_panel_cos_more_height)
                topMargin =
                    if (isOpen || pill === moreButton) 0
                    else px(R.dimen.volume_panel_cos_more_margin)
            }
        }
        pillSurfaces.forEach { it.setRadius(px(R.dimen.volume_panel_cos_more_height) / 2f) }
    }

    private fun screenWidth(): Int =
        view.width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels

    private fun screenHeight(): Int =
        view.height.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels

    /** How far the bar is from the edge of the screen. */
    private fun barEdge(): Int {
        val edge =
            (if (isOnLeft) insets.left else insets.right) + px(R.dimen.volume_panel_cos_slider_edge)
        return if (isLandscape) max(edge, px(R.dimen.volume_panel_cos_slider_edge_land)) else edge
    }

    /** The width of a slider with its name, or what fits when there are many of them. */
    private fun columnWidth(): Int {
        val room = screenWidth() - 2 * px(R.dimen.volume_panel_cos_column_edge)
        return minOf(px(R.dimen.volume_panel_cos_column_width), room / (floating.childCount + 1))
    }

    /** All sliders come out of the place of the bar, the one that goes the furthest first. */
    private fun openColumns() {
        if (!isOpen) return
        areNamesShown.value = true
        val columns = (floating.children + main).sortedByDescending { abs(it.wayToBarX()) }
        columns.forEachIndexed { index, column ->
            column.animate().cancel()
            column.moveToBar()
            if (column !== main) column.alpha = 0f
            column
                .animate()
                .alpha(1f)
                .translationX(0f)
                .translationY(0f)
                .setStartDelay(index * COLUMN_DELAY_MS)
                .setDuration((COLUMN_MS - index * COLUMN_STEP_MS).coerceAtLeast(COLUMN_MIN_MS))
                .setInterpolator(Interpolators.EMPHASIZED_DECELERATE)
        }
    }

    private fun View.moveToBar() {
        translationX = wayToBarX()
        translationY = wayToBarY()
    }

    private fun View.wayToBarX(): Float {
        val fromEdge = barEdge() + px(R.dimen.volume_panel_cos_slider_frame_width) / 2f
        val barCenter = if (isOnLeft) fromEdge else view.width - fromEdge
        val parentLeft = if (this === main) 0 else floating.left
        return barCenter - (parentLeft + left + width / 2f)
    }

    private fun View.wayToBarY(): Float {
        val barTop =
            (view.height - px(R.dimen.volume_panel_cos_slider_box_height)) * barBias +
                px(R.dimen.volume_panel_cos_slider_box_padding)
        val parentTop = if (this === main) 0 else floating.top
        return barTop - (parentTop + top)
    }

    private fun View.appear() {
        animate().cancel()
        alpha = 0f
        scaleX = HIDDEN_SCALE
        scaleY = HIDDEN_SCALE
        isEnabled = true
        animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setStartDelay(150)
            .setDuration(350)
            .setInterpolator(Interpolators.EMPHASIZED_DECELERATE)
    }

    /** Takes the touches beside the sliders, or leaves them to the app. */
    private fun coverOutside(isCovered: Boolean) {
        outside.visibility = if (isCovered) View.VISIBLE else View.INVISIBLE
        outside.scaleX = if (isCovered) 1f else 0f
        outside.scaleY = if (isCovered) 1f else 0f
    }

    /** Without a size on the screen it does not take the touches for the app behind it. */
    private fun View.hide() {
        animate().cancel()
        alpha = 0f
        scaleX = 0f
        scaleY = 0f
        isEnabled = false
    }

    private fun applySurfaces() {
        val blur = blurSupport.value
        backdrop.show(
            if (blur) R.color.volume_panel_cos_backdrop_blur
            else R.color.volume_panel_cos_backdrop_fallback,
            if (blur) px(R.dimen.volume_panel_cos_backdrop_blur_radius) else 0,
        )
        val blurRadius = if (blur) px(R.dimen.volume_panel_cos_slider_blur_radius) else 0
        pills.zip(pillSurfaces) { pill, surface ->
            if (pill === captionsButton && areCaptionsOn) {
                surface.show(R.color.volume_panel_cos_fill_fallback, 0)
            } else {
                surface.show(
                    if (blur) R.color.volume_panel_cos_track_blur
                    else R.color.volume_panel_cos_track_fallback,
                    blurRadius,
                )
            }
        }
    }

    private fun fadeBackdrop(amount: Float, duration: Long) {
        backdropAnimator?.cancel()
        backdropAnimator =
            ValueAnimator.ofFloat(backdropAmount, amount).apply {
                this.duration = duration
                interpolator = Interpolators.STANDARD
                addUpdateListener {
                    backdropAmount = it.animatedValue as Float
                    applyBackdrop()
                }
                start()
            }
    }

    /** Only the opacity changes, as each new radius would be one more blur for the frame. */
    private fun applyBackdrop() {
        backdrop.drawable.alpha = (255 * backdropAmount * shownAmount).toInt()
    }

    /** The rest of the screen behind the expanded panel. */
    private fun addOutside(): View =
        View(view.context).also {
            it.contentDescription = view.context.getString(R.string.accessibility_desc_close)
            it.isSoundEffectsEnabled = false
            it.setOnClickListener { host.dismiss() }
            view.addView(
                it,
                0,
                ConstraintLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
        }

    private fun addTitleIcon(): ImageView =
        ImageView(view.context).also {
            val size = px(R.dimen.volume_panel_cos_title_icon_size)
            it.id = View.generateViewId()
            it.setImageResource(R.drawable.ic_volume_panel_cos_title)
            it.imageTintList = ColorStateList.valueOf(Color.WHITE)
            it.scaleType = ImageView.ScaleType.FIT_CENTER
            it.layoutDirection = View.LAYOUT_DIRECTION_LTR
            it.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            view.addView(
                it,
                ConstraintLayout.LayoutParams(size, size).apply {
                    startToStart = PARENT_ID
                    endToEnd = PARENT_ID
                    topToTop = PARENT_ID
                    bottomToBottom = PARENT_ID
                },
            )
        }

    private fun addText(@StringRes text: Int, below: View): TextView =
        TextView(view.context).also {
            it.id = View.generateViewId()
            it.setText(text)
            it.setTextColor(Color.WHITE)
            it.setTextSize(TypedValue.COMPLEX_UNIT_SP, TITLE_SIZE_SP)
            it.typeface = CosFont.typeface(view.context, 400)
            it.maxLines = 1
            it.ellipsize = TextUtils.TruncateAt.END
            it.gravity = Gravity.CENTER
            view.addView(
                it,
                ConstraintLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    )
                    .apply {
                        startToStart = PARENT_ID
                        endToEnd = PARENT_ID
                        topToBottom = below.id
                        topMargin = px(R.dimen.volume_panel_cos_title_margin)
                    },
            )
        }

    private fun px(@DimenRes dimen: Int): Int = resources.getDimensionPixelSize(dimen)

    @Composable
    fun Slider(slider: VolumePanelLook.SliderHost) {
        val isExpanded by slider.isExpanded.collectAsStateWithLifecycle()
        val isBlurred by blurSupport.collectAsStateWithLifecycle()
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            VolumePanelSlider(
                viewModel = slider.viewModel,
                overscrollViewModel = slider.overscrollViewModel,
                hapticsViewModelFactory = slider.hapticsViewModelFactory,
                isVolumeDialogVertical = true,
                panelStyle = VolumePanelStyle.COLOR_OS,
                showLabel = isExpanded,
                isBlurred = isBlurred,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            if (isExpanded) SliderName(slider)
        }
    }

    /** The name of the stream under its slider, which the slider itself has for TalkBack. */
    @Composable
    private fun SliderName(slider: VolumePanelLook.SliderHost) {
        val state by slider.viewModel.state.collectAsStateWithLifecycle(null)
        val isShown by areNamesShown.collectAsStateWithLifecycle()
        val alpha by
            animateFloatAsState(if (isShown) 1f else 0f, tween(NAME_MS), label = "cosVolumeName")
        val size = dimensionResource(R.dimen.volume_panel_cos_name_size)
        Text(
            text = state?.label.orEmpty(),
            color = ComposeColor.White,
            // It has to fit under the slider with any size of the font.
            fontSize = with(LocalDensity.current) { size.toSp() },
            lineHeight = with(LocalDensity.current) { (size * 1.25f).toSp() },
            fontFamily = rememberCosFont(),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier.padding(top = dimensionResource(R.dimen.volume_panel_cos_name_margin))
                    .height(dimensionResource(R.dimen.volume_panel_cos_name_height))
                    .graphicsLayer { this.alpha = alpha }
                    .clearAndSetSemantics {},
        )
    }

    /** A color, with a blur of the screen behind [view] under it where the system has one. */
    private inner class Surface(private val view: View) {
        private val blur: BackgroundBlurDrawable? =
            if (host.showBlur) view.viewRootImpl?.createBackgroundBlurDrawable() else null
        private val fill = GradientDrawable()
        val drawable: Drawable =
            if (blur != null) LayerDrawable(arrayOf<Drawable>(blur, fill)) else fill

        init {
            blur?.setBlurRadius(0)
            // The color is its own, also while Liquid Glass is on.
            blur?.setMaterial(BackgroundBlurDrawable.MATERIAL_PLAIN)
        }

        fun setRadius(radius: Float) {
            blur?.setCornerRadius(radius)
            fill.cornerRadius = radius
        }

        fun show(color: Int, blurRadius: Int) {
            blur?.setBlurRadius(blurRadius)
            // Without a blur it would cut a hole into what is behind this surface.
            blur?.alpha = if (blurRadius > 0) fill.alpha else 0
            fill.setColor(view.context.getColor(color))
        }
    }

    private companion object {
        /** Where the bar and the parts of the expanded panel are in the height of the screen. */
        const val BAR_BIAS = 0.25f
        const val BAR_BIAS_LANDSCAPE = 0.35f
        const val COLUMNS_BIAS = 0.47f
        const val TITLE_BIAS = 0.12f
        const val TITLE_BIAS_LANDSCAPE = 0.04f
        const val BUTTONS_BIAS = 0.8f

        const val TITLE_SIZE_SP = 16f
        const val MORE_ICON_COLOR = 0xE6FFFFFF.toInt()
        const val SLIM_WIDTH = 0.16f
        const val HIDDEN_SCALE = 0.8f

        const val BACKDROP_SHOW_MS = 200L
        const val COLUMN_MS = 900L
        const val COLUMN_STEP_MS = 100L
        const val COLUMN_MIN_MS = 300L
        const val COLUMN_DELAY_MS = 33L
        const val NAME_MS = 200
    }
}
