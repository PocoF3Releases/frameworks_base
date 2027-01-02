/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.notification.footer.ui.view

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import androidx.annotation.ColorInt
import androidx.annotation.DimenRes
import androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
import com.android.internal.graphics.ColorUtils
import com.android.systemui.res.R
import com.android.systemui.style.ShadeFrame

/**
 * The footer in a [ShadeFrame]. ColorOS and HyperOS have one round button in the middle that clears
 * everything. One UI has two texts at the sides: the settings of the notifications and "Clear all".
 */
internal class FooterFrame(private val context: Context, val frame: ShadeFrame) {
    private val resources = context.resources

    /** Whether the only button is the round one, which has an X in the place of a text. */
    val hasRoundClear: Boolean = frame != ShadeFrame.ONE_UI

    /** The space at the start and the end of a text. */
    val textPadding: Int = px(R.dimen.oneui_footer_button_padding)

    /** Where the button to clear everything is. */
    fun clearParams(): LayoutParams =
        when (frame) {
            ShadeFrame.COLOR_OS ->
                centered(
                    px(R.dimen.coloros_footer_clear_all_width),
                    px(R.dimen.coloros_footer_clear_all_height),
                )
            ShadeFrame.HYPER_OS ->
                px(R.dimen.hyperos_footer_clear_all_size).let { centered(it, it) }
            ShadeFrame.ONE_UI ->
                LayoutParams(LayoutParams.WRAP_CONTENT, px(R.dimen.oneui_footer_button_height))
                    .apply {
                        topToTop = LayoutParams.PARENT_ID
                        endToEnd = LayoutParams.PARENT_ID
                    }
        }

    /** Where the button for the settings is, which gives way to the one to clear everything. */
    fun settingsParams(): LayoutParams =
        LayoutParams(LayoutParams.WRAP_CONTENT, px(R.dimen.oneui_footer_button_height)).apply {
            topToTop = LayoutParams.PARENT_ID
            startToStart = LayoutParams.PARENT_ID
            endToStart = R.id.dismiss_text
            marginEnd = px(R.dimen.oneui_footer_button_gap)
            horizontalBias = 0f
            constrainedWidth = true
        }

    /**
     * What is behind a button.
     *
     * @param content the color of what is on it
     * @param isOverCards whether a card scrolls below it, which it has to cover then
     */
    fun background(@ColorInt content: Int, isOverCards: Boolean): Drawable {
        val shape = GradientDrawable()
        val drawable =
            when (frame) {
                ShadeFrame.COLOR_OS -> {
                    shape.cornerRadius =
                        resources.getDimension(R.dimen.coloros_footer_clear_all_height) / 2f
                    shape.setColor(
                        if (isOverCards) COLOR_OS_OVER_CARDS
                        else ColorUtils.setAlphaComponent(content, COLOR_OS_FILL_ALPHA)
                    )
                    withCross(shape, content)
                }
                ShadeFrame.HYPER_OS -> {
                    shape.shape = GradientDrawable.OVAL
                    shape.setColor(if (isOverCards) HYPER_OS_OVER_CARDS else HYPER_OS_FILL)
                    shape.setStroke(px(R.dimen.hyperos_footer_clear_all_rim), HYPER_OS_RIM)
                    withCross(shape, content)
                }
                ShadeFrame.ONE_UI -> {
                    shape.cornerRadius = resources.getDimension(R.dimen.oneui_footer_button_corner)
                    val isNight = resources.configuration.isNightModeActive
                    shape.setColor(
                        when {
                            isOverCards -> ONE_UI_OVER_CARDS
                            isNight -> ONE_UI_FILL_NIGHT
                            else -> ONE_UI_FILL
                        }
                    )
                    // It looks lower than it is to touch.
                    val inset = px(R.dimen.oneui_footer_button_inset)
                    InsetDrawable(shape, 0, inset, 0, inset)
                }
            }
        return RippleDrawable(ColorStateList.valueOf(RIPPLE), drawable, /* mask= */ null)
    }

    private fun withCross(shape: Drawable, @ColorInt color: Int): Drawable {
        val cross = checkNotNull(context.getDrawable(R.drawable.ic_close)).mutate()
        cross.setTint(color)
        val size = px(R.dimen.coloros_footer_clear_all_icon)
        return LayerDrawable(arrayOf(shape, cross)).apply {
            setLayerSize(1, size, size)
            setLayerGravity(1, Gravity.CENTER)
        }
    }

    private fun centered(width: Int, height: Int) =
        LayoutParams(width, height).apply {
            topToTop = LayoutParams.PARENT_ID
            startToStart = LayoutParams.PARENT_ID
            endToEnd = LayoutParams.PARENT_ID
        }

    private fun px(@DimenRes id: Int): Int = resources.getDimensionPixelSize(id)

    private companion object {
        /** How much of the color of the X the button of ColorOS is filled with. */
        const val COLOR_OS_FILL_ALPHA = 0x24
        const val COLOR_OS_OVER_CARDS = 0xF2424242.toInt()

        const val HYPER_OS_FILL = 0x4DFFFFFF
        const val HYPER_OS_RIM = 0x66FFFFFF
        const val HYPER_OS_OVER_CARDS = 0xF25A5E62.toInt()

        const val ONE_UI_FILL = 0x47000000
        const val ONE_UI_FILL_NIGHT = 0x52000000
        const val ONE_UI_OVER_CARDS = 0xF22C2D31.toInt()

        const val RIPPLE = 0x33FFFFFF
    }
}
