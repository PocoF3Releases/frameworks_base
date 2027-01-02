/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.shade.ui.composable

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.android.compose.animation.scene.ContentScope
import com.android.compose.modifiers.thenIf
import com.android.systemui.Flags.groupedPrivacyChip
import com.android.systemui.res.R
import com.android.systemui.scene.shared.model.Overlays
import com.android.systemui.shade.ui.viewmodel.ShadeHeaderViewModel
import com.android.systemui.style.ShadeFrame
import com.android.systemui.style.rememberLightFont
import com.android.systemui.style.rememberSystemStyleFont

/** The size of a button to touch, which is larger than what it shows. */
private val ButtonSize = 48.dp

/** How much the font size can enlarge the header, which has a line for each of its texts. */
private const val MAX_FONT_SCALE = 1.3f

/**
 * The status bar over a panel with a [frame]: the carrier and the icons without chips. HyperOS has
 * none there, and ColorOS has them below the time where the panel [isFullWidth], see
 * [ShadeFrameHeader]. The privacy chip is always here. A tap on the icons opens Quick Settings.
 *
 * It has to be as wide as the screen.
 *
 * @param showTime whether the time and the date are in the place of the carrier, for a panel that
 *   does not have them. A tap on them opens the notifications.
 */
@Composable
fun ContentScope.ShadeFrameStatusBar(
    frame: ShadeFrame,
    viewModel: ShadeHeaderViewModel,
    isFullWidth: Boolean,
    modifier: Modifier = Modifier,
    showTime: Boolean = false,
) {
    val hasStatus =
        when (frame) {
            ShadeFrame.ONE_UI -> true
            ShadeFrame.COLOR_OS -> !isFullWidth
            ShadeFrame.HYPER_OS -> false
        }
    val margin = maxOf(frame.headerMargin.dp, ShadeHeader.Dimensions.MinHorizontalPadding)
    CutoutAwareShadeHeader(
        statusBarHeightPx = viewModel.statusBarHeightPx,
        modifier = modifier,
        startContent = {
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier =
                    Modifier.padding(start = margin).layoutId(ShadeHeader.LayoutId.StartContent),
            ) {
                when {
                    showTime -> StatusBarTime(frame, viewModel)
                    hasStatus -> CarrierName(frame, viewModel)
                }
            }
        },
        endContent = {
            Row(
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier.padding(end = margin).layoutId(ShadeHeader.LayoutId.EndContent),
            ) {
                if (hasStatus) {
                    PlainStatusIcons(viewModel, Modifier.weight(1f, fill = false).fillMaxHeight())
                }
                if (!groupedPrivacyChip() && viewModel.isPrivacyChipVisible) {
                    Box(Modifier.fillMaxHeight().padding(start = 8.dp)) {
                        PrivacyChip(
                            privacyList = viewModel.privacyItems,
                            onClick = viewModel::onPrivacyChipClicked,
                            modifier = Modifier.align(Alignment.CenterEnd),
                        )
                    }
                }
            }
        },
    )
}

/**
 * The header of a panel with a [frame]: the time and the date as its system has them. A long press
 * on them opens the settings and the history of notifications, for which HyperOS has no button.
 *
 * @param isFullWidth whether the panel is below [ShadeFrameStatusBar] as the only one there
 * @param onClockClick what a tap on the time does
 * @param buttons the [ShadeFrameButton]s at the end, for which HyperOS has no place
 */
@Composable
fun ContentScope.ShadeFrameHeader(
    frame: ShadeFrame,
    viewModel: ShadeHeaderViewModel,
    isFullWidth: Boolean,
    onClockClick: () -> Unit,
    modifier: Modifier = Modifier,
    buttons: @Composable () -> Unit = {},
) {
    val headerModifier = modifier.element(ShadeFrameElements.Header).fillMaxWidth()
    when (frame) {
        ShadeFrame.COLOR_OS ->
            ColorOsHeader(viewModel, isFullWidth, onClockClick, headerModifier, buttons)
        ShadeFrame.ONE_UI -> OneUiHeader(viewModel, onClockClick, headerModifier, buttons)
        ShadeFrame.HYPER_OS -> HyperOsHeader(viewModel, isFullWidth, onClockClick, headerModifier)
    }
}

/**
 * The carrier and the status icons in a row of their own, as ColorOS has them below its time or its
 * buttons.
 *
 * @param isDualShade whether a tap on the icons opens or closes Quick Settings. In the single shade
 *   only the battery does something.
 */
@Composable
fun ContentScope.ShadeFrameStatusRow(
    frame: ShadeFrame,
    viewModel: ShadeHeaderViewModel,
    modifier: Modifier = Modifier,
    isDualShade: Boolean = true,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        // The icons stay at the end without a carrier too.
        Box(Modifier.weight(1f)) { CarrierName(frame, viewModel, weight = 600) }
        PlainStatusIcons(viewModel, Modifier.padding(start = 16.dp), isDualShade)
    }
}

/** The time and the date in a status bar. */
@Composable
private fun StatusBarTime(frame: ShadeFrame, viewModel: ShadeHeaderViewModel) {
    Row(
        Modifier.clickable(
            interactionSource = null,
            indication = null,
            role = Role.Button,
            onClick = viewModel::onNotificationsChipClicked,
        )
    ) {
        Text(
            text = viewModel.clockViewModel.clockTexts.clockText,
            style = headerStyle(frame, 14.dp, weight = 600),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.alignByBaseline(),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = viewModel.clockViewModel.dateTexts.longerDateText,
            style = headerStyle(frame, 14.dp, weight = 400),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.alignByBaseline(),
        )
    }
}

/** The date over the time, the buttons beside them, and the status icons below. */
@Composable
private fun ContentScope.ColorOsHeader(
    viewModel: ShadeHeaderViewModel,
    isFullWidth: Boolean,
    onClockClick: () -> Unit,
    modifier: Modifier,
    buttons: @Composable () -> Unit,
) {
    val frame = ShadeFrame.COLOR_OS
    Column(modifier.padding(horizontal = frame.headerMargin.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                val dateStyle = headerStyle(frame, 12.dp, weight = 600)
                DateText(viewModel, dateStyle.copy(lineHeight = dateStyle.fontSize * 4 / 3))
                Spacer(Modifier.height(4.dp))
                val clockStyle = headerStyle(frame, 37.dp, weight = 600)
                ClockText(
                    viewModel,
                    clockStyle.copy(lineHeight = clockStyle.fontSize),
                    onClockClick,
                )
            }
            // The circles line up with the date and the cards, and not what reacts around them.
            Row(Modifier.offset(x = 7.dp, y = (-6).dp)) { buttons() }
        }
        if (isFullWidth) ShadeFrameStatusRow(frame, viewModel, Modifier.height(24.dp))
    }
}

/** The time and the date in one row, its middle 49 below that of the status icons. */
@Composable
private fun OneUiHeader(
    viewModel: ShadeHeaderViewModel,
    onClockClick: () -> Unit,
    modifier: Modifier,
    buttons: @Composable () -> Unit,
) {
    val frame = ShadeFrame.ONE_UI
    val statusBarHeight = with(LocalDensity.current) { viewModel.statusBarHeightPx.toDp() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier
                .padding(top = maxOf(25.dp - statusBarHeight / 2, 4.dp))
                .padding(start = frame.headerMargin.dp, end = (frame.headerMargin - 8).dp)
                .heightIn(min = ButtonSize),
    ) {
        Row(Modifier.weight(1f)) {
            ClockText(
                viewModel,
                headerStyle(frame, 23.dp, weight = 600),
                onClockClick,
                Modifier.alignByBaseline(),
            )
            Spacer(Modifier.width(8.dp))
            DateText(
                viewModel,
                headerStyle(frame, 15.dp, weight = 400),
                Modifier.alignByBaseline().weight(1f, fill = false),
            )
        }
        buttons()
    }
}

/** A large, light time, with the date and the carrier in the line below. */
@Composable
private fun HyperOsHeader(
    viewModel: ShadeHeaderViewModel,
    isFullWidth: Boolean,
    onClockClick: () -> Unit,
    modifier: Modifier,
) {
    val frame = ShadeFrame.HYPER_OS
    val statusBarHeight = with(LocalDensity.current) { viewModel.statusBarHeightPx.toDp() }
    val quickSettings = stringResource(R.string.accessibility_desc_quick_settings)
    // The time begins at the same place, however high the status bar is.
    val top = if (isFullWidth) maxOf(49.dp - statusBarHeight, 4.dp) else 4.dp
    Column(modifier.padding(top = top).padding(horizontal = frame.headerMargin.dp)) {
        val style = headerStyle(frame, 48.dp, weight = 300)
        ClockText(
            viewModel,
            style.copy(
                fontFamily = rememberLightFont() ?: style.fontFamily,
                lineHeight = style.fontSize,
            ),
            onClockClick,
            // There are no status icons to tap.
            Modifier.semantics {
                customActions =
                    listOf(
                        CustomAccessibilityAction(quickSettings) {
                            viewModel.onQuickSettingsChipClicked()
                            true
                        }
                    )
            },
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            DateText(viewModel, headerStyle(frame, 13.dp, weight = 400), Modifier.weight(1f))
            CarrierName(frame, viewModel, Modifier.padding(start = 16.dp))
        }
    }
}

@Composable
private fun ClockText(
    viewModel: ShadeHeaderViewModel,
    style: TextStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Text(
        text = viewModel.clockViewModel.clockTexts.clockText,
        style = style,
        maxLines = 1,
        softWrap = false,
        modifier =
            modifier.headerClickable(
                onClick = onClick,
                longClickLabel = stringResource(R.string.notification_settings_button_description),
                onLongClick = viewModel::onNotificationSettingsClicked,
            ),
    )
}

@Composable
private fun DateText(
    viewModel: ShadeHeaderViewModel,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    // The box takes the width of a weight, but only the text reacts.
    Box(modifier) {
        Text(
            text = viewModel.clockViewModel.dateTexts.longerDateText,
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier.headerClickable(
                    onClick = viewModel::onDateClicked,
                    longClickLabel =
                        stringResource(R.string.notification_history_button_description),
                    onLongClick = viewModel::onNotificationHistoryClicked,
                ),
        )
    }
}

/** The name of the carrier, or what there is instead of a network. */
@Composable
private fun CarrierName(
    frame: ShadeFrame,
    viewModel: ShadeHeaderViewModel,
    modifier: Modifier = Modifier,
    weight: Int = 500,
) {
    val carrier = viewModel.carrierText
    if (carrier.isNullOrBlank()) return
    Text(
        text = carrier.toString(),
        style =
            if (frame == ShadeFrame.ONE_UI) headerStyle(frame, 13.dp, weight = 400)
            else headerStyle(frame, 12.dp, weight),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/** The status icons and the battery without a chip behind them. */
@Composable
private fun ContentScope.PlainStatusIcons(
    viewModel: ShadeHeaderViewModel,
    modifier: Modifier = Modifier,
    isDualShade: Boolean = true,
) {
    // There is no chip to get back to the notifications with.
    val isOnQuickSettings = contentKey == Overlays.QuickSettingsShade
    val notifications = stringResource(R.string.accessibility_desc_notification_shade)
    Box(modifier, contentAlignment = Alignment.CenterEnd) {
        ShadeHighlightChip(
            isClickable = isDualShade,
            onClick = viewModel::onQuickSettingsChipClicked,
            clickTargetModifier =
                Modifier.fillMaxHeight().thenIf(isOnQuickSettings) {
                    Modifier.semantics {
                        customActions =
                            listOf(
                                CustomAccessibilityAction(notifications) {
                                    viewModel.onNotificationsChipClicked()
                                    true
                                }
                            )
                    }
                },
        ) {
            StatusIcons(
                viewModel = viewModel,
                systemStatusIconBlocklistInteractor =
                    if (isDualShade) viewModel.emptySystemStatusIconBlocklistInteractor
                    else viewModel.expandedShadeHeaderStatusIconBlocklistInteractor,
                useExpandedFormat = false,
                foregroundColor = Color.White.toArgb(),
                backgroundColor = Color.Black.toArgb(),
                modifier = Modifier.padding(end = 4.dp).weight(1f, fill = false),
            )
            BatteryInfo(
                viewModel = viewModel,
                showIcon = true,
                useExpandedFormat = false,
                textColor = Color.White,
                onClick = viewModel::onBatteryClicked.takeUnless { isDualShade },
            )
        }
    }
}

/**
 * A button for the end of a [ShadeFrameHeader]: an icon in a glass circle on ColorOS, and only the
 * icon on One UI.
 */
@Composable
fun ShadeFrameButton(
    frame: ShadeFrame,
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    longClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val hasCircle = frame == ShadeFrame.COLOR_OS
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier.size(ButtonSize)
                .combinedClickable(
                    interactionSource = null,
                    indication = ripple(bounded = false, radius = 20.dp, color = Color.White),
                    role = Role.Button,
                    onLongClickLabel = longClickLabel,
                    onLongClick = onLongClick,
                    onClick = onClick,
                ),
    ) {
        if (hasCircle) {
            Box(
                Modifier.size(34.dp)
                    .background(Color.White.copy(alpha = .16f), CircleShape)
                    .border(1.dp, CircleRim, CircleShape)
            )
        }
        Icon(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(if (hasCircle) 22.dp else 24.dp),
        )
    }
}

private fun Modifier.headerClickable(
    onClick: () -> Unit,
    longClickLabel: String,
    onLongClick: () -> Unit,
): Modifier =
    combinedClickable(
        interactionSource = null,
        indication = null,
        role = Role.Button,
        onLongClickLabel = longClickLabel,
        onLongClick = onLongClick,
        onClick = onClick,
    )

/** Lit from above and below, as the tiles of ColorOS are. */
private val CircleRim =
    Brush.verticalGradient(
        0f to Color.White.copy(alpha = .5f),
        .5f to Color.White.copy(alpha = .05f),
        1f to Color.White.copy(alpha = .38f),
    )

private val HeaderShadow =
    Shadow(color = Color.Black.copy(alpha = .3f), offset = Offset(0f, 1f), blurRadius = 4f)

/** A white text in the font of [frame], which grows with the font size up to a limit. */
@Composable
private fun headerStyle(frame: ShadeFrame, size: Dp, weight: Int): TextStyle {
    val base = MaterialTheme.typography.bodyMedium
    val family: FontFamily? = rememberSystemStyleFont(frame.style, weight)
    return base.copy(
        color = Color.White,
        fontFamily = family ?: base.fontFamily,
        fontSize = size.toHeaderSp(),
        fontWeight = FontWeight(weight),
        letterSpacing = 0.em,
        // The backdrop of One UI can be rather light.
        shadow = HeaderShadow.takeIf { frame == ShadeFrame.ONE_UI },
        lineHeight = TextUnit.Unspecified,
    )
}

@Composable
@ReadOnlyComposable
private fun Dp.toHeaderSp(): TextUnit =
    with(LocalDensity.current) { (this@toHeaderSp * fontScale.coerceIn(1f, MAX_FONT_SCALE)).toSp() }
