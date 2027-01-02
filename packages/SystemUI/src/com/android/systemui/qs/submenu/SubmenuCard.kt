/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.submenu

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.compose.ui.graphics.painter.rememberDrawablePainter
import com.android.internal.graphics.drawable.BackgroundBlurDrawable
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.qs.panels.shared.model.NothingQsPalette
import com.android.systemui.qs.panels.ui.compose.AxQsValueSlider
import com.android.systemui.qs.panels.ui.compose.ModularQsTheme
import com.android.systemui.qs.shared.style.glassBlurRegion
import com.android.systemui.res.R
import com.android.systemui.statusbar.pipeline.wifi.ui.compose.StyledWifiIcon
import com.android.systemui.statusbar.pipeline.wifi.ui.model.WifiSignal

/**
 * The card of a submenu: its title with the switch, the list that scrolls and the button at the
 * bottom, which always stays visible.
 *
 * @param isBlurred whether what is behind the card is blurred, so that it can be seen through
 * @param glass how much of the card is glass, from 0 to 1, or null if it never is
 */
@Composable
internal fun SubmenuCard(
    submenu: Submenu,
    look: SubmenuLook,
    isBlurred: Boolean,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    glass: (() -> Float)? = null,
) {
    val shape = RoundedCornerShape(look.corner)
    val surface =
        if (glass != null) {
            // It has the blur radius of the backdrop, which needs no blur of its own then.
            Modifier.glassBlurRegion(
                    shape,
                    material = BackgroundBlurDrawable.MATERIAL_HYPER_OS_GLASS,
                    blurRadius =
                        LocalResources.current.getDimensionPixelSize(
                            R.dimen.global_actions_blur_radius
                        ),
                )
                .drawBehind {
                    drawRoundRect(
                        look.card,
                        cornerRadius = CornerRadius(look.corner.toPx()),
                        alpha = 1f - glass(),
                    )
                }
        } else {
            Modifier.background(if (isBlurred) look.card else look.plainCard, shape)
                .then(if (look.rim != null) Modifier.border(1.dp, look.rim, shape) else Modifier)
        }
    val title = submenu.title
    CompositionLocalProvider(LocalContentColor provides look.content) {
        Column(
            modifier
                .heightIn(max = look.maxHeight)
                .then(surface)
                .semantics { paneTitle = title }
        ) {
            val question = submenu.question
            if (question != null) {
                SubmenuQuestionContent(question, look)
                return@Column
            }
            val notice = submenu.notice
            val footer = submenu.footer
            val sections = submenu.sections.filter { it.isShown }
            SubmenuHeader(
                title = title,
                toggle = submenu.toggle,
                onToggle = submenu::onToggle,
                isLoading =
                    look.progress == SubmenuLook.Progress.HEADER && sections.any { it.isLoading },
                look = look,
            )
            val list =
                Modifier.fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(min = look.minListHeight)
            LazyColumn(list) {
                if (notice != null) {
                    item(key = NOTICE_KEY) { SubmenuNotice(notice, look) }
                }
                sections.forEachIndexed { index, section ->
                    item(key = "$START_KEY${section.key}") {
                        SubmenuSectionStart(section, look, isFirst = index == 0)
                    }
                    itemsIndexed(
                        section.rows,
                        key = { _, row -> "${section.key}/${row.key}" },
                    ) { rowIndex, _ ->
                        SubmenuRowItem(section, rowIndex, submenu, look)
                    }
                }
                if (footer != null) {
                    item(key = FOOTER_KEY) { SubmenuFooter(footer, look) }
                }
            }
            SubmenuButtons(
                action = submenu.action ?: stringResource(R.string.notification_more_settings),
                onAction = submenu::onAction,
                onDone = onDone,
                look = look,
            )
        }
    }
}

@Composable
private fun SubmenuHeader(
    title: String,
    toggle: SubmenuTrailing.Toggle?,
    onToggle: (Boolean) -> Unit,
    isLoading: Boolean,
    look: SubmenuLook,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .then(
                    if (toggle != null) {
                        // The whole line is the switch, as a larger target and for TalkBack.
                        Modifier.toggleable(
                            value = toggle.isChecked,
                            enabled = toggle.isEnabled,
                            role = Role.Switch,
                            interactionSource = null,
                            indication = null,
                            onValueChange = onToggle,
                        )
                    } else {
                        Modifier
                    }
                )
                .heightIn(min = look.headerHeight)
                .padding(horizontal = look.inset),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = look.title,
            color = look.content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (isLoading) {
            Spacer(Modifier.width(12.dp))
            SubmenuProgress(look)
        }
        if (toggle != null) {
            Spacer(Modifier.width(12.dp))
            SubmenuSwitch(toggle, look)
        }
    }
}

/** The title of a section, or the space that it has without one. */
@Composable
private fun SubmenuSectionStart(section: SubmenuSection, look: SubmenuLook, isFirst: Boolean) {
    val title = section.title
    if (title == null) {
        if (!isFirst) Spacer(Modifier.height(SectionGap))
        return
    }
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = look.sectionTitleHeight)
                .padding(horizontal = look.sectionTitleInset)
                .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val isAtEnd = look.progress == SubmenuLook.Progress.END_OF_TITLE
        Text(
            text = title,
            style = look.sectionTitle,
            color = look.secondaryContent,
            modifier = Modifier.weight(1f, fill = isAtEnd).semantics { heading() },
        )
        if (section.isLoading && look.progress != SubmenuLook.Progress.HEADER) {
            Spacer(Modifier.width(8.dp))
            SubmenuProgress(look)
        }
    }
}

@Composable
private fun SubmenuProgress(look: SubmenuLook) {
    CircularProgressIndicator(
        modifier = Modifier.size(ProgressSize),
        color = look.secondaryContent,
        trackColor = Color.Transparent,
        strokeWidth = 1.5.dp,
    )
}

@Composable
private fun SubmenuNotice(text: String, look: SubmenuLook) {
    Text(
        text = text,
        style = look.rows.summary,
        color = look.secondaryContent,
        textAlign = TextAlign.Center,
        modifier =
            Modifier.fillMaxWidth().padding(horizontal = look.sectionTitleInset, vertical = 16.dp),
    )
}

@Composable
private fun SubmenuFooter(text: String, look: SubmenuLook) {
    Text(
        text = text,
        style = look.rows.summary,
        color = look.secondaryContent,
        modifier =
            Modifier.fillMaxWidth().padding(horizontal = look.sectionTitleInset, vertical = 12.dp),
    )
}

/** The row at [index] of [section]. What is connected has a surface of its own for each row. */
@Composable
private fun SubmenuRowItem(
    section: SubmenuSection,
    index: Int,
    submenu: Submenu,
    look: SubmenuLook,
) {
    val row = section.rows[index]
    SubmenuRowItem(
        row = row,
        isFirst = section.rows.getOrNull(index - 1)?.isActive != row.isActive || row.isActive,
        isLast = section.rows.getOrNull(index + 1)?.isActive != row.isActive || row.isActive,
        look = look,
        onClick = { submenu.onRowClick(row) },
        onTrailingClick = { submenu.onRowTrailingClick(row) },
        onSlide = { value, isFinished -> submenu.onRowSlide(row, value, isFinished) },
    )
    if (row.isActive && index < section.rows.lastIndex && look.rows.corner > 0.dp) {
        Spacer(Modifier.height(ActiveGap))
    }
}

/** A row, with round corners where its group starts and ends. */
@Composable
private fun SubmenuRowItem(
    row: SubmenuRow,
    isFirst: Boolean,
    isLast: Boolean,
    look: SubmenuLook,
    onClick: () -> Unit,
    onTrailingClick: () -> Unit,
    onSlide: (value: Float, isFinished: Boolean) -> Unit,
) {
    val rows = look.rows
    val top = if (isFirst) rows.corner else 0.dp
    val bottom = if (isLast) rows.corner else 0.dp
    if (row.slider != null) {
        SubmenuSliderRow(
            row = row,
            slider = row.slider,
            shape = RoundedCornerShape(top, top, bottom, bottom),
            look = look,
            onTrailingClick = onTrailingClick,
            onSlide = onSlide,
        )
        return
    }
    val surface by
        animateColorAsState(
            if (row.isActive) rows.activeSurface else rows.surface,
            label = "SubmenuRowSurface",
        )
    val toggle = row.trailing as? SubmenuTrailing.Toggle
    val touch =
        when {
            row.isClickable ->
                Modifier.clickable(
                    enabled = row.isEnabled,
                    onClickLabel = row.clickLabel,
                    role = Role.Button,
                    onClick = onClick,
                )
            toggle != null ->
                Modifier.toggleable(
                    value = toggle.isChecked,
                    enabled = row.isEnabled && toggle.isEnabled,
                    role = Role.Switch,
                    onValueChange = { onTrailingClick() },
                )
            // Only tells something, so TalkBack reads it in one piece.
            else -> Modifier.semantics(mergeDescendants = true) {}
        }
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .padding(horizontal = rows.inset)
                .clip(RoundedCornerShape(top, top, bottom, bottom))
                .background(surface)
                .then(touch)
                .heightIn(min = if (row.isActive) rows.activeMinHeight else rows.minHeight)
                .padding(horizontal = rows.padding, vertical = 6.dp)
                .alpha(if (row.isEnabled) 1f else DISABLED_ALPHA),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SubmenuRowIcon(row, look)
        Spacer(Modifier.width(rows.iconGap))
        Column(Modifier.weight(1f)) {
            Text(
                text = row.title,
                style = rows.title,
                color = if (row.isActive) rows.activeContent else look.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!row.summary.isNullOrEmpty()) {
                Text(
                    text = row.summary,
                    style = rows.summary,
                    color = if (row.isActive) rows.activeSummary else look.secondaryContent,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        if (row.trailing != null) {
            Spacer(Modifier.width(8.dp))
            SubmenuRowTrailing(row, row.trailing, look, onTrailingClick)
        }
    }
}

/** What [row] has a slider for, in the slider of the panel of the style. */
@Composable
private fun SubmenuSliderRow(
    row: SubmenuRow,
    slider: SubmenuSlider,
    shape: Shape,
    look: SubmenuLook,
    onTrailingClick: () -> Unit,
    onSlide: (value: Float, isFinished: Boolean) -> Unit,
) {
    // An upright one needs a screen that is high enough.
    val upright =
        look.largeSlider.takeIf {
            slider.isLarge && LocalConfiguration.current.screenHeightDp >= UPRIGHT_MIN_HEIGHT
        }
    // Follows the finger, also where the value only changes once it is let go.
    var dragged by remember(slider.value) { mutableStateOf<Float?>(null) }
    var last by remember { mutableStateOf<Float?>(null) }
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .padding(horizontal = look.rows.inset)
                .clip(shape)
                .background(if (slider.isLarge) Color.Transparent else look.rows.surface)
                .padding(horizontal = look.rows.padding, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (row.title.isNotEmpty() || row.trailing != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = row.title,
                    style = look.rows.title,
                    color = look.content,
                    modifier = Modifier.weight(1f),
                )
                if (row.trailing != null) {
                    SubmenuRowTrailing(row, row.trailing, look, onTrailingClick)
                }
            }
        }
        ModularQsTheme(
            style = look.style,
            nothingPalette = NothingQsPalette.TRANSLUCENT,
            colorOsArtFill = false,
            // Only for tiles, which a submenu does not have.
            colorOsColorfulTiles = false,
        ) {
            AxQsValueSlider(
                value = (dragged ?: slider.value).coerceIn(slider.range),
                valueRange = slider.range,
                onValueChange = {
                    dragged = it
                    last = it
                    onSlide(it, false)
                },
                onValueChangeFinished = {
                    last?.let { onSlide(it, true) }
                    last = null
                    dragged = null
                },
                label = slider.label,
                vertical = upright != null,
                enabled = slider.isEnabled,
                hapticsViewModelFactory = slider.haptics,
                icon = {
                    SubmenuIcon(
                        icon = slider.icon,
                        tileSpec = slider.tileSpec,
                        isActive = slider.value > slider.range.start,
                        look = look,
                        tint = LocalContentColor.current,
                        modifier = it,
                    )
                },
                modifier =
                    if (upright != null) Modifier.size(upright)
                    else Modifier.fillMaxWidth().height(look.sliderHeight),
            )
        }
    }
}

/** [icon], or the one that the tile [tileSpec] has in the style. */
@Composable
private fun SubmenuIcon(
    icon: Icon?,
    tileSpec: String?,
    isActive: Boolean,
    look: SubmenuLook,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val own = tileSpec?.let { look.tileIcons?.tile(it, isActive) }
    // Some of them are animated or have layers, which Compose can't load as a resource.
    val drawable =
        remember(context, own, icon) {
            when {
                own != null -> context.getDrawable(own)
                icon is Icon.Loaded -> icon.drawable
                icon is Icon.Resource -> context.getDrawable(icon.resId)
                else -> null
            }
        } ?: return
    Icon(rememberDrawablePainter(drawable), contentDescription = null, modifier, tint)
}

@Composable
private fun SubmenuRowIcon(row: SubmenuRow, look: SubmenuLook) {
    // Without an icon only the space for it is left, as for an option that isn't picked.
    val circle = look.rows.iconCircle
    val hasIcon = row.icon != null || row.wifiLevel != null
    val tint = if (row.isActive) look.rows.activeIcon else look.content
    Box(
        modifier =
            if (circle != null) {
                Modifier.size(circle.size)
                    .background(
                        when {
                            !hasIcon -> Color.Transparent
                            row.isActive -> circle.activeColor
                            else -> circle.color
                        },
                        CircleShape,
                    )
            } else {
                Modifier.size(look.rows.iconSize)
            },
        contentAlignment = Alignment.Center,
    ) {
        if (row.wifiLevel != null) {
            CompositionLocalProvider(LocalContentColor provides tint) {
                StyledWifiIcon(
                    shape = look.wifi,
                    signal = WifiSignal(row.wifiLevel, hasInternet = true),
                    height = look.rows.iconSize * WIFI_HEIGHT_PART,
                    contentDescription = null,
                )
            }
        } else {
            SubmenuIcon(
                icon = row.icon,
                tileSpec = row.tileSpec,
                isActive = row.isActive,
                look = look,
                tint = tint,
                modifier = Modifier.size(look.rows.iconSize),
            )
        }
    }
}

@Composable
private fun SubmenuRowTrailing(
    row: SubmenuRow,
    trailing: SubmenuTrailing,
    look: SubmenuLook,
    onClick: () -> Unit,
) {
    val color = if (row.isActive) look.rows.activeSummary else look.secondaryContent
    when (trailing) {
        SubmenuTrailing.Lock ->
            Icon(
                painterResource(R.drawable.ic_qs_submenu_lock),
                contentDescription = null,
                Modifier.size(TrailingIconSize),
                color,
            )
        is SubmenuTrailing.Button ->
            Box(
                modifier =
                    Modifier.size(width = ButtonTouchWidth, height = TouchHeight)
                        .clip(CircleShape)
                        .clickable(enabled = row.isEnabled, role = Role.Button, onClick = onClick)
                        .semantics { contentDescription = trailing.label },
                contentAlignment = Alignment.CenterEnd,
            ) {
                SubmenuIcon(
                    icon = Icon.Resource(trailing.icon, contentDescription = null),
                    tileSpec = null,
                    isActive = false,
                    look = look,
                    tint = color,
                    modifier = Modifier.size(TrailingIconSize),
                )
            }
        is SubmenuTrailing.Toggle ->
            if (row.isClickable) {
                Box(
                    modifier =
                        Modifier.defaultMinSize(minHeight = TouchHeight)
                            .toggleable(
                                value = trailing.isChecked,
                                enabled = row.isEnabled && trailing.isEnabled,
                                role = Role.Switch,
                                interactionSource = null,
                                indication = null,
                                onValueChange = { onClick() },
                            )
                            .semantics { contentDescription = row.title },
                    contentAlignment = Alignment.Center,
                ) {
                    SubmenuSwitch(trailing, look)
                }
            } else {
                SubmenuSwitch(trailing, look)
            }
    }
}

/** Only the drawing, what is around it takes the touches. */
@Composable
private fun SubmenuSwitch(toggle: SubmenuTrailing.Toggle, look: SubmenuLook) {
    val track by
        animateColorAsState(
            if (toggle.isChecked) look.accent else look.switchOff,
            label = "SubmenuSwitchTrack",
        )
    val place by
        animateFloatAsState(if (toggle.isChecked) 1f else -1f, label = "SubmenuSwitchThumb")
    Box(
        modifier =
            Modifier.size(look.switchSize)
                .alpha(if (toggle.isEnabled) 1f else DISABLED_ALPHA)
                .background(track, CircleShape)
                .padding(SwitchInset),
        // At the other side where the text runs from right to left.
        contentAlignment = BiasAlignment(horizontalBias = place, verticalBias = 0f),
    ) {
        Box(
            Modifier.size(look.switchSize.height - SwitchInset * 2)
                .background(Color.White, CircleShape)
        )
    }
}

@Composable
private fun SubmenuButtons(
    action: String,
    onAction: () -> Unit,
    onDone: () -> Unit,
    look: SubmenuLook,
) {
    val button = look.button
    val shape = button.corner?.let { RoundedCornerShape(it) } ?: RoundedCornerShape(percent = 50)
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .padding(horizontal = look.buttonInset)
                .padding(top = button.top, bottom = button.bottom),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SubmenuButton(
            text = action,
            shape = shape,
            look = look,
            onClick = onAction,
            modifier = Modifier.weight(1f),
        )
        if (button.hasDone) {
            Box(Modifier.size(1.dp, 16.dp).background(Color.White.copy(alpha = .2f)))
            SubmenuButton(
                text = stringResource(R.string.quick_settings_done),
                shape = shape,
                look = look,
                onClick = onDone,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** A question of the submenu, which fills the card until it is answered. */
@Composable
private fun ColumnScope.SubmenuQuestionContent(question: SubmenuQuestion, look: SubmenuLook) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = look.inset)
                .padding(top = look.inset)
    ) {
        Text(
            text = question.title,
            style = look.title,
            color = look.content,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = question.message,
            style = look.rows.title,
            color = look.content,
            modifier = Modifier.padding(vertical = 12.dp),
        )
    }
    val button = look.button
    val shape = button.corner?.let { RoundedCornerShape(it) } ?: RoundedCornerShape(percent = 50)
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .padding(horizontal = look.buttonInset)
                .padding(top = button.top, bottom = button.bottom),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val half = Modifier.weight(1f)
        SubmenuButton(question.cancel, shape, look, question.onCancel, half)
        SubmenuButton(question.confirm, shape, look, question.onConfirm, half)
    }
}

@Composable
private fun SubmenuButton(
    text: String,
    shape: Shape,
    look: SubmenuLook,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .clip(shape)
                .background(look.button.surface)
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = look.button.height)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = look.button.text,
            color = look.content,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private const val NOTICE_KEY = "notice"
private const val START_KEY = "start/"
private const val FOOTER_KEY = "footer"
/** An icon for Wi-Fi is wider than high, and as wide as the others. */
private const val WIFI_HEIGHT_PART = .75f
/** The height of a screen in dp that an upright slider fits on with the rest of the card. */
private const val UPRIGHT_MIN_HEIGHT = 480
private const val DISABLED_ALPHA = .4f

private val SectionGap = 12.dp
private val ActiveGap = 8.dp
private val ProgressSize = 14.dp
private val TrailingIconSize = 22.dp
private val TouchHeight = 48.dp
private val ButtonTouchWidth = 40.dp
private val SwitchInset = 4.dp
