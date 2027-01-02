/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.bouncer.ui.composable

import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.compose.animation.scene.ContentScope
import com.android.systemui.bouncer.ui.viewmodel.BouncerOverlayContentViewModel
import com.android.systemui.bouncer.ui.viewmodel.PasswordBouncerViewModel
import com.android.systemui.bouncer.ui.viewmodel.PatternBouncerViewModel
import com.android.systemui.bouncer.ui.viewmodel.PinBouncerViewModel
import com.android.systemui.fold.ui.viewmodel.FoldPostureViewModel
import com.android.systemui.lifecycle.rememberViewModel
import com.android.systemui.res.R
import com.android.systemui.style.SystemStyle

/**
 * Whether the bouncer is split around the fold of a phone that is half folded. None of the systems
 * has pictures of that, so AOSP arranges it, with the keys and colors of the style.
 */
@Composable
internal fun isBouncerSplitAtFold(viewModel: BouncerOverlayContentViewModel): Boolean {
    val context = LocalContext.current
    val fold =
        rememberViewModel("foldViewModel", context) {
            viewModel.foldPostureViewModelFactory.create(context.displayId)
        }
    return fold.foldPosture == FoldPostureViewModel.FoldPosture.Tabletop &&
        viewModel.isFoldSplitRequired
}

/** The bouncer of a phone held upright, laid out like the one of the system that [look] is from. */
@Composable
internal fun ContentScope.StyledStandardLayout(
    viewModel: BouncerOverlayContentViewModel,
    look: BouncerLook,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val method =
            when (viewModel.authMethodViewModel) {
                is PinBouncerViewModel -> Method.PIN
                is PatternBouncerViewModel -> Method.PATTERN
                is PasswordBouncerViewModel -> Method.PASSWORD
                else -> Method.NONE
            }
        val page = BouncerPage(viewModel, look, method, maxHeight)
        when (look.style) {
            SystemStyle.HYPER_OS -> HyperOsPage(page)
            SystemStyle.ONE_UI -> OneUiPage(page)
            else -> ColorOsPage(page)
        }
    }
}

private enum class Method {
    PIN,
    PATTERN,
    PASSWORD,
    NONE,
}

private class BouncerPage(
    val viewModel: BouncerOverlayContentViewModel,
    val look: BouncerLook,
    val method: Method,
    val height: Dp,
) {
    /** The height of what the user enters it with. The password has the keyboard below the page. */
    val inputHeight: Dp
        get() =
            when (method) {
                Method.PIN -> look.pad.keySize * 4 + look.pad.rowGap * 3
                Method.PATTERN -> look.pattern.size
                Method.PASSWORD -> look.field.size.height
                Method.NONE -> 0.dp
            }

    /**
     * How much of the distances there is room for, when [fixed] is the height of all the rest and
     * [gaps] of the distances. Less than 1 on a small screen and over a keyboard.
     */
    fun gapScale(fixed: Dp, gaps: Dp): Float =
        bouncerGapScale(height.value, fixed.value, gaps.value)
}

@VisibleForTesting
fun bouncerGapScale(height: Float, fixed: Float, gaps: Float): Float =
    if (gaps <= 0f) 1f else ((height - fixed) / gaps).coerceIn(0f, 1f)

@Composable
private fun ContentScope.Input(page: BouncerPage, isDeleteElsewhere: Boolean = false) {
    if (page.method == Method.PASSWORD) {
        OutputArea(viewModel = page.viewModel)
    } else {
        InputArea(
            viewModel = page.viewModel,
            pinButtonRowVerticalSpacing = page.look.pad.rowGap,
            centerPatternDotsVertically = true,
            isDeleteElsewhere = isDeleteElsewhere,
        )
    }
}

/**
 * HyperOS: the message is at the top, the rest hangs at the bottom. Below the keys are the
 * emergency call and the word to delete, without buttons around them.
 */
@Composable
private fun ContentScope.HyperOsPage(page: BouncerPage) {
    with(page) {
        val footer = 48.dp
        val footerBottom =
            when (method) {
                Method.PIN -> 34.dp
                Method.PATTERN -> 45.dp
                else -> 5.dp
            }
        val dots = if (method == Method.PIN) look.dots.height else 0.dp
        val belowDots = if (method == Method.PIN) 43.dp else 0.dp
        val scale =
            gapScale(
                MessageRoom + dots + inputHeight + footer,
                HyperOsTop + belowDots + footerBottom,
            )
        PageColumn {
            Spacer(Modifier.height(HyperOsTop * scale))
            StatusMessage(viewModel.message, Modifier.padding(horizontal = 35.dp))
            Spacer(Modifier.weight(1f))
            if (method == Method.PIN) {
                OutputArea(viewModel)
                Spacer(Modifier.height(belowDots * scale))
            }
            // The lowest dots reach below the edge of their field, toward the footer.
            val shift = if (method == Method.PATTERN) 17.5.dp else 0.dp
            Box(Modifier.offset(y = shift)) { Input(page, isDeleteElsewhere = true) }
            if (method == Method.PASSWORD) Spacer(Modifier.weight(1f))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.width(HyperOsFooterWidth).height(footer),
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    ActionArea(viewModel)
                }
                if (method == Method.PIN) {
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        (viewModel.authMethodViewModel as? PinBouncerViewModel)?.let {
                            PinDeleteText(it, look)
                        }
                    }
                }
            }
            Spacer(Modifier.height(footerBottom * scale))
        }
    }
}

/** ColorOS: everything is a block in the middle, only the emergency call is at the lower edge. */
@Composable
private fun ContentScope.ColorOsPage(page: BouncerPage) {
    with(page) {
        val belowMessage =
            when (method) {
                Method.PIN -> 27.dp
                Method.PATTERN -> 148.dp
                else -> 8.dp
            }
        val dots = if (method == Method.PIN) look.dots.height else 0.dp
        val belowDots = if (method == Method.PIN) 71.dp else 0.dp
        val bottom = 32.dp
        val scale =
            gapScale(
                ColorOsMessage + dots + inputHeight + ActionHeight,
                ColorOsTop + belowMessage + belowDots + bottom + 24.dp,
            )
        PageColumn {
            Spacer(Modifier.height(ColorOsTop * scale))
            Spacer(Modifier.weight(1f))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.heightIn(min = ColorOsMessage).padding(horizontal = 24.dp),
            ) {
                StatusMessage(viewModel.message)
            }
            Spacer(Modifier.height(belowMessage * scale))
            if (method == Method.PIN) {
                OutputArea(viewModel)
                Spacer(Modifier.height(belowDots * scale))
            }
            Input(page)
            Spacer(Modifier.height(24.dp * scale))
            Spacer(Modifier.weight(1f))
            ActionArea(viewModel)
            Spacer(Modifier.height(bottom * scale))
        }
    }
}

/** One UI: a lock at the top, and all the rest hangs at the bottom. */
@Composable
private fun ContentScope.OneUiPage(page: BouncerPage) {
    with(page) {
        val belowMessage = if (method == Method.PIN) 14.dp else 16.dp
        val dots = if (method == Method.PIN) look.dots.height else 0.dp
        val belowDots = if (method == Method.PIN) 10.dp else 0.dp
        // The text has 6 dp of its button above and below it.
        val belowInput =
            when (method) {
                Method.PIN -> 26.dp
                Method.PATTERN -> 10.dp
                else -> 16.dp
            }
        val bottom = 18.dp
        val lockTop =
            with(LocalDensity.current) {
                (LocalWindowInfo.current.containerSize.height * ONE_UI_LOCK_TOP).toDp()
            }
        val scale =
            gapScale(
                LockSize + MessageRoom + dots + inputHeight + ActionHeight,
                lockTop + belowMessage + belowDots + belowInput + bottom,
            )
        PageColumn {
            Spacer(Modifier.height(lockTop * scale))
            if (viewModel.isFaceAuthRetryButtonSupported) {
                // That button has the same place.
                Spacer(Modifier.size(LockSize))
            } else {
                Icon(
                    painterResource(R.drawable.ic_lock_locked),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(LockSize),
                )
            }
            Spacer(Modifier.weight(1f))
            StatusMessage(viewModel.message, Modifier.padding(horizontal = 24.dp))
            Spacer(Modifier.height(belowMessage * scale))
            if (method == Method.PIN) {
                OutputArea(viewModel)
                Spacer(Modifier.height(belowDots * scale))
            }
            Input(page)
            Spacer(Modifier.height(belowInput * scale))
            ActionArea(viewModel)
            Spacer(Modifier.height(bottom * scale))
        }
    }
}

@Composable
private fun PageColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize(),
        content = content,
    )
}

/** What two lines of a message and one below them need. */
private val MessageRoom = 72.dp
private val ActionHeight = 48.dp
private val LockSize = 24.dp
private val HyperOsTop = 105.dp
private val HyperOsFooterWidth = 310.dp
private val ColorOsTop = 100.dp
private val ColorOsMessage = 78.dp
private const val ONE_UI_LOCK_TOP = .05f
