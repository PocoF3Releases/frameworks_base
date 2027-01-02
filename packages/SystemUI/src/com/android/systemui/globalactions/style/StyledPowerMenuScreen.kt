/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.globalactions.style

import android.content.Context
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.android.systemui.globalactions.GlobalActionsDialogLite.Action
import com.android.systemui.res.R
import kotlin.math.abs

/** All pages of the power menu in a [look]. */
@Composable
internal fun StyledPowerMenuScreen(
    look: PowerMenuLook,
    navigator: PowerMenuNavigator<Action>,
    version: Int,
    openness: () -> Float,
    notice: CharSequence?,
    hasLongPress: (Action) -> Boolean,
    onLongPress: (Action) -> Unit,
    onKeySettings: (() -> Unit)?,
    onBack: () -> Unit,
    onTapOutside: () -> Unit,
    onClose: () -> Unit,
) {
    val menu = PowerMenuScope(look, navigator, version, hasLongPress, onLongPress)
    val currentOnTapOutside by rememberUpdatedState(onTapOutside)
    MaterialTheme(colorScheme = remember { darkColorScheme() }) {
        Box(
            Modifier.fillMaxSize()
                .pointerInput(Unit) { detectTapGestures { currentOnTapOutside() } }
                .graphicsLayer {
                    val amount = openness()
                    alpha = amount
                    scaleX = CLOSED_SCALE + (1 - CLOSED_SCALE) * amount
                    scaleY = scaleX
                }
                .semantics {
                    dismiss {
                        onClose()
                        true
                    }
                }
                .safeDrawingPadding(),
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(navigator.page, animationSpec = tween(PAGE_MILLIS), label = "page") { page ->
                when (page) {
                    PowerMenuPage.Main -> menu.MainPage(notice, onKeySettings)
                    is PowerMenuPage.More ->
                        menu.ListPage(
                            title = stringResource(com.android.internal.R.string.more_item_label),
                            actions = page.actions,
                            onBack = onBack,
                        )
                    PowerMenuPage.Restart ->
                        menu.ListPage(
                            title =
                                stringResource(com.android.internal.R.string.global_action_restart),
                            actions = navigator.content.restartOptions,
                            onBack = onBack,
                        )
                    PowerMenuPage.Users ->
                        menu.ListPage(
                            title = stringResource(R.string.global_action_users),
                            actions = navigator.content.users,
                            onBack = onBack,
                            isTinted = false,
                        )
                    PowerMenuPage.SoundModes ->
                        menu.ListPage(
                            title = stringResource(R.string.qs_sound_tile_label),
                            actions = navigator.content.soundModes,
                            onBack = onBack,
                        )
                    is PowerMenuPage.Confirm -> menu.ConfirmPage(page.action, onBack)
                }
            }
        }
    }
}

/** What all parts of the menu need. [version] is here so that a new state draws them again. */
private class PowerMenuScope(
    val look: PowerMenuLook,
    val navigator: PowerMenuNavigator<Action>,
    val version: Int,
    val hasLongPress: (Action) -> Boolean,
    val onLongPress: (Action) -> Unit,
) {
    val content
        get() = navigator.content

    fun fillOf(action: Action): Color =
        when (navigator.roleOf(action)) {
            PowerMenuRole.POWER_OFF -> look.powerOffFill
            PowerMenuRole.RESTART -> look.restartFill
            PowerMenuRole.EMERGENCY -> look.emergencyFill
            PowerMenuRole.LOCKDOWN -> look.lockdownFill
            else -> look.buttonFill
        }

    /** Says how to slide and offers both actions without it. They ask first, like the names do. */
    @Composable
    fun Modifier.sliderSemantics(
        first: Action?,
        second: Action?,
        isVertical: Boolean,
        isRtl: Boolean,
    ): Modifier {
        val context = LocalContext.current
        val firstHint =
            when {
                isVertical -> R.string.power_menu_slide_up
                isRtl -> R.string.power_menu_slide_right
                else -> R.string.power_menu_slide_left
            }
        val secondHint =
            when {
                isVertical -> R.string.power_menu_slide_down
                isRtl -> R.string.power_menu_slide_left
                else -> R.string.power_menu_slide_right
            }
        val firstLabel = first?.let { labelOf(it, context) }
        val secondLabel = second?.let { labelOf(it, context) }
        val description =
            listOfNotNull(
                    firstLabel?.let { stringResource(firstHint, it) },
                    secondLabel?.let { stringResource(secondHint, it) },
                )
                .joinToString("\n")
        return semantics {
            contentDescription = description
            customActions =
                listOfNotNull(first?.to(firstLabel), second?.to(secondLabel)).map { (action, label) ->
                    CustomAccessibilityAction(label.orEmpty()) {
                        navigator.onTap(action)
                        true
                    }
                }
        }
    }

    /** A tap and, where the action has one, a long press. */
    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    fun Modifier.actionClickable(action: Action): Modifier =
        combinedClickable(
            enabled = action.isEnabled,
            role = Role.Button,
            onLongClick =
                if (hasLongPress(action)) {
                    { onLongPress(action) }
                } else {
                    null
                },
            onClick = { navigator.onTap(action) },
        )
}

@Composable
private fun PowerMenuScope.MainPage(notice: CharSequence?, onKeySettings: (() -> Unit)?) {
    val title = stringResource(com.android.internal.R.string.global_actions)
    val slide = remember { mutableFloatStateOf(0f) }
    // While the knob is on its way only its action counts.
    val besides = Modifier.graphicsLayer { alpha = 1f - abs(slide.floatValue) }
    val slider = look.slider?.takeIf { content.powerOff != null || content.restart != null }
    val lock = content.lockdown?.takeIf { slider != null && look.hasLockOnTop }
    PowerMenuFrame(
        modifier = Modifier.fillMaxSize().semantics { paneTitle = title },
        top = {
            if (lock != null && slider != null) LockButton(lock, slider.width, besides)
            if (notice != null) Notice(notice)
        },
        middle = { if (slider != null) SliderWithNames(slider, slide) else ButtonGrid() },
        bottom = {
            if (slider != null) {
                if (look.hasTextButtons) TextButtonRow(besides) else ButtonRow(lock, besides)
                if (look.hasRestartHint) RestartHint(besides)
            }
            if (onKeySettings != null) KeySettingsLink(onKeySettings)
        },
    )
}

/** The lockdown, which is in reach also where there is no room for it in the row. */
@Composable
private fun PowerMenuScope.LockButton(action: Action, size: Dp, modifier: Modifier) {
    Column(
        modifier
            .padding(top = 8.dp, bottom = 8.dp)
            .size(size)
            .clip(CircleShape)
            .background(look.buttonFill)
            .actionClickable(action)
            .padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        iconOf(action, look.buttonIconSize)?.let {
            Image(
                it,
                contentDescription = null,
                modifier = Modifier.size(look.buttonIconSize),
                colorFilter = WhiteTint,
            )
        }
        Text(
            labelOf(action, LocalContext.current),
            style = textStyle(10.sp, FontWeight.Medium, look.labelColor),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The actions beside the slider as texts, each one on a pill. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PowerMenuScope.TextButtonRow(modifier: Modifier) {
    if (content.others.isEmpty()) return
    val row = content.row(MAX_TEXT_ROW)
    FlowRow(
        modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        for (action in row.shown) {
            TextButton(
                labelOf(action, LocalContext.current),
                Modifier.actionClickable(action)
                    .alpha(if (action.isEnabled) 1f else DISABLED_ALPHA),
            )
        }
        if (row.more.isNotEmpty()) {
            TextButton(
                stringResource(com.android.internal.R.string.more_item_label),
                Modifier.clickable(role = Role.Button) { navigator.openMore(row.more) },
            )
        }
    }
}

/** A pill with [label]. The room around it belongs to what [clickable] does. */
@Composable
private fun PowerMenuScope.TextButton(label: String, clickable: Modifier) {
    Box(
        Modifier.clip(CircleShape).then(clickable).heightIn(min = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = textStyle(look.labelSize, FontWeight.Medium, White60),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier.background(look.buttonFill, CircleShape)
                    .padding(horizontal = 20.dp, vertical = 8.dp),
        )
    }
}

/** How to restart a device that does not react any more, when this menu would not open either. */
@Composable
private fun PowerMenuScope.RestartHint(modifier: Modifier) {
    Text(
        stringResource(R.string.power_menu_restart_hint),
        style = textStyle(14.sp, FontWeight.Medium, White60),
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(horizontal = 40.dp).padding(bottom = 20.dp),
    )
}

/** The way to choose what the power button does, as it may have opened this menu by mistake. */
@Composable
private fun PowerMenuScope.KeySettingsLink(onClick: () -> Unit) {
    val inset = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()
    Box(
        Modifier.padding(bottom = (KeySettingsBottom - inset).coerceAtLeast(8.dp))
            .clip(RoundedCornerShape(26.dp))
            .background(KeySettingsFill)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp)
            .widthIn(min = 200.dp)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(R.string.power_menu_key_settings),
            style = textStyle(17.sp, FontWeight.SemiBold, look.labelColor),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Something that the user has to know, like that Extend Unlock is off from now on. */
@Composable
private fun PowerMenuScope.Notice(text: CharSequence) {
    Text(
        text.toString(),
        style = textStyle(14.sp, FontWeight.Medium),
        modifier =
            Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                .background(look.buttonFill, CircleShape)
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** The slider and the names of its two actions, which are buttons for who can't or won't drag. */
@Composable
private fun PowerMenuScope.SliderWithNames(
    slider: PowerMenuLook.Slider,
    slide: MutableFloatState,
) {
    val first = if (slider.isPowerOffFirst) content.powerOff else content.restart
    val second = if (slider.isPowerOffFirst) content.restart else content.powerOff
    val firstSide = first?.let { PowerSliderSide(iconOf(it, slider.iconSize), fillOf(it)) }
    val secondSide = second?.let { PowerSliderSide(iconOf(it, slider.iconSize), fillOf(it)) }
    val fontScale = LocalDensity.current.fontScale
    val firstAlpha =
        Modifier.graphicsLayer { alpha = otherSideAlpha(slide.floatValue.coerceAtLeast(0f)) }
    val secondAlpha =
        Modifier.graphicsLayer { alpha = otherSideAlpha((-slide.floatValue).coerceAtLeast(0f)) }
    BoxWithConstraints(contentAlignment = Alignment.Center) {
        // Room for a name of one line above and below, or of two lines beside the slider.
        val nameHeight = NameMinHeight + slider.nameGap
        val nameWidth = NameMinWidth * fontScale.coerceIn(1f, 1.5f) + slider.nameGap
        val fit =
            PowerSliderFit.of(
                slider.length.value,
                minLength = (slider.knobSize * 2 + slider.inset * 2).value,
                width = maxWidth.value,
                height = maxHeight.value,
                nameWidth = nameWidth.value,
                nameHeight = nameHeight.value,
            )
        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val bar =
            @Composable {
                PowerSlider(
                    look = slider,
                    first = firstSide,
                    second = secondSide,
                    isVertical = fit.isVertical,
                    length = fit.length.dp,
                    slide = slide,
                    onSlid = { end ->
                        val action = if (end == PowerSliderEnd.FIRST) first else second
                        if (action != null) navigator.onSlid(action)
                    },
                    modifier = Modifier.sliderSemantics(first, second, fit.isVertical, isRtl),
                )
            }
        if (fit.isVertical) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                SliderName(
                    first,
                    slider,
                    firstAlpha.padding(bottom = slider.nameGap).offset(y = slider.nameShift),
                )
                bar()
                SliderName(
                    second,
                    slider,
                    secondAlpha.padding(top = slider.nameGap).offset(y = -slider.nameShift),
                )
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val name = Modifier.width(nameWidth - slider.nameGap)
                SliderName(first, slider, firstAlpha.padding(end = slider.nameGap).then(name))
                bar()
                SliderName(
                    second,
                    slider,
                    secondAlpha.padding(start = slider.nameGap).then(name),
                )
            }
        }
    }
}

@Composable
private fun PowerMenuScope.SliderName(
    action: Action?,
    slider: PowerMenuLook.Slider,
    modifier: Modifier,
) {
    if (action == null) {
        // Keeps the slider in the middle.
        Spacer(modifier.heightIn(min = NameMinHeight))
        return
    }
    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .actionClickable(action)
            .heightIn(min = NameMinHeight)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            labelOf(action, LocalContext.current),
            style = textStyle(slider.nameSize, FontWeight.Medium, look.labelColor),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * What is beside the slider, in one row, but without [apart]. What does not fit is behind "More".
 */
@Composable
private fun PowerMenuScope.ButtonRow(apart: Action?, modifier: Modifier) {
    if (content.others.all { it == apart }) return
    BoxWithConstraints(
        modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        val itemWidth = ItemWidth * LocalDensity.current.fontScale.coerceIn(1f, 1.4f)
        val places = (maxWidth / itemWidth).toInt().coerceIn(2, MAX_ROW)
        val row = content.row(places, apart)
        Row(verticalAlignment = Alignment.Top) {
            for (action in row.shown) ActionButton(action, itemWidth)
            if (row.more.isNotEmpty()) MoreButton(row.more, itemWidth)
        }
    }
}

/** Everything as round buttons, with power off and restart first. */
@Composable
private fun PowerMenuScope.ButtonGrid() {
    BoxWithConstraints {
        val large = listOfNotNull(content.powerOff, content.restart)
        val isWide = maxWidth > maxHeight
        val itemWidth = GridItemWidth * LocalDensity.current.fontScale.coerceIn(1f, 1.4f)
        // Two beside each other are further apart than three.
        val pairWidth = min(PairItemWidth, maxWidth / 2).coerceAtLeast(itemWidth)
        val fits = (maxWidth / itemWidth).toInt().coerceAtLeast(1)
        val row = content.row(if (isWide) (2 * fits - large.size).coerceAtLeast(2) else MAX_GRID)
        val others = row.shown.size + if (row.more.isEmpty()) 0 else 1
        // Two by two while that is enough, like the large ones above them.
        val columns = if (others <= 2) 2 else 3
        val rowGap = if (large.size + others == 4) look.squareRowGap else look.rowGap
        Column(
            Modifier.fillMaxWidth()
                .verticalScroll(rememberScrollState())
                // The real one is above the middle of the screen.
                .padding(bottom = if (isWide) 0.dp else GridRise * 2),
            verticalArrangement = Arrangement.spacedBy(rowGap),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (isWide) {
                CenteredFlow(fits, rowGap) {
                    for (action in large) ActionButton(action, itemWidth)
                    for (action in row.shown) ActionButton(action, itemWidth)
                    if (row.more.isNotEmpty()) MoreButton(row.more, itemWidth)
                }
            } else {
                CenteredFlow(2, rowGap) { for (action in large) ActionButton(action, pairWidth) }
                val width = if (columns == 2) pairWidth else itemWidth
                CenteredFlow(columns.coerceAtMost(fits), rowGap) {
                    for (action in row.shown) ActionButton(action, width)
                    if (row.more.isNotEmpty()) MoreButton(row.more, width)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CenteredFlow(columns: Int, rowGap: Dp, content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.Center,
        verticalArrangement = Arrangement.spacedBy(rowGap),
        maxItemsInEachRow = columns,
    ) {
        content()
    }
}

/** A page with a title, the [actions] as buttons and a way back. */
@Composable
private fun PowerMenuScope.ListPage(
    title: String,
    actions: List<Action>,
    onBack: () -> Unit,
    isTinted: Boolean = true,
) {
    SubPage(title, stringResource(R.string.accessibility_back), onBack) {
        val itemWidth = GridItemWidth * LocalDensity.current.fontScale.coerceIn(1f, 1.4f)
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val columns = (maxWidth / itemWidth).toInt().coerceIn(1, MAX_ROW)
            CenteredFlow(if (actions.size == 4 && columns == 3) 2 else columns, look.rowGap) {
                for (action in actions) ActionButton(action, itemWidth, isTinted)
            }
        }
    }
}

/** Asks whether [action] is meant, with one large button for it. */
@Composable
private fun PowerMenuScope.ConfirmPage(action: Action, onBack: () -> Unit) {
    val label = labelOf(action, LocalContext.current)
    SubPage(title = null, stringResource(R.string.cancel), onBack, paneTitle = label) {
        RoundButton(
            label = label,
            icon = iconOf(action, ConfirmIconSize),
            size = ConfirmButtonSize,
            fill = fillOf(action),
            labelSize = 18.sp,
            modifier =
                Modifier.widthIn(min = GridItemWidth)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(role = Role.Button) { navigator.onConfirm(action) },
            iconSize = ConfirmIconSize,
        )
    }
}

@Composable
private fun PowerMenuScope.SubPage(
    title: String?,
    backLabel: String,
    onBack: () -> Unit,
    paneTitle: String = title.orEmpty(),
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().semantics { this.paneTitle = paneTitle }) {
        Column(
            Modifier.fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = this@BoxWithConstraints.maxHeight)
                .padding(horizontal = 16.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (title != null) {
                Text(
                    title,
                    style = textStyle(20.sp, FontWeight.SemiBold),
                    modifier = Modifier.semantics { heading() },
                )
            }
            content()
            Text(
                backLabel,
                style = textStyle(15.sp, FontWeight.Medium),
                modifier =
                    Modifier.clip(CircleShape)
                        .background(look.buttonFill)
                        .clickable(role = Role.Button, onClick = onBack)
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 28.dp, vertical = 13.dp),
            )
        }
    }
}

@Composable
private fun PowerMenuScope.ActionButton(action: Action, width: Dp, isTinted: Boolean = true) {
    val iconSize = if (ownIconOf(action) != null) look.roleIconSize else look.buttonIconSize
    RoundButton(
        label = labelOf(action, LocalContext.current),
        icon = iconOf(action, if (isTinted) iconSize else look.buttonSize),
        size = look.buttonSize,
        fill = fillOf(action),
        labelSize = look.labelSize,
        modifier =
            Modifier.width(width)
                .clip(RoundedCornerShape(16.dp))
                .actionClickable(action)
                .alpha(if (action.isEnabled) 1f else DISABLED_ALPHA),
        iconSize = iconSize,
        isTinted = isTinted,
    )
}

@Composable
private fun PowerMenuScope.MoreButton(actions: List<Action>, width: Dp) {
    val context = LocalContext.current
    RoundButton(
        label = stringResource(com.android.internal.R.string.more_item_label),
        icon =
            remember(context) {
                context
                    .getDrawable(R.drawable.ic_more_vert)
                    ?.mutate()
                    ?.toBitmap(MORE_ICON_PX, MORE_ICON_PX)
                    ?.asImageBitmap()
            },
        size = look.buttonSize,
        fill = look.buttonFill,
        labelSize = look.labelSize,
        modifier =
            Modifier.width(width)
                .clip(RoundedCornerShape(16.dp))
                .clickable(role = Role.Button) { navigator.openMore(actions) },
    )
}

/** An icon in a circle with the [label] under it. One that is not tinted fills the circle. */
@Composable
private fun PowerMenuScope.RoundButton(
    label: String,
    icon: ImageBitmap?,
    size: Dp,
    fill: Color,
    labelSize: TextUnit,
    modifier: Modifier,
    iconSize: Dp = look.buttonIconSize,
    isTinted: Boolean = true,
) {
    Column(
        modifier.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(size).background(fill, CircleShape), contentAlignment = Alignment.Center) {
            if (icon != null) {
                Image(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(if (isTinted) iconSize else size),
                    colorFilter = if (isTinted) WhiteTint else null,
                )
            }
        }
        Spacer(Modifier.height(look.labelGap))
        Text(
            label,
            style = textStyle(labelSize, look.labelWeight, look.labelColor),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun PowerMenuScope.iconOf(action: Action, size: Dp): ImageBitmap? {
    val context = LocalContext.current
    val pixels = with(LocalDensity.current) { size.roundToPx() }
    val own = ownIconOf(action)
    return remember(context, action, version, pixels, own) {
        val icon = own?.let(context::getDrawable) ?: action.getIcon(context)
        icon?.toBitmap(pixels, pixels)?.asImageBitmap()
    }
}

/** The icon that the system has for [action], but not for one of the ways to restart. */
private fun PowerMenuScope.ownIconOf(action: Action): Int? =
    look.icons[navigator.roleOf(action)]?.takeIf { action !in content.restartOptions }

private fun labelOf(action: Action, context: Context): String =
    action.message?.toString()
        ?: action.messageResId.takeIf { it != 0 }?.let(context::getString).orEmpty()

private fun PowerMenuScope.textStyle(
    size: TextUnit,
    weight: FontWeight,
    color: Color = Color.White,
) =
    TextStyle(
        color = color,
        fontSize = size,
        fontWeight = weight,
        fontFamily = look.fontFamily,
        textAlign = TextAlign.Center,
    )

private val WhiteTint = ColorFilter.tint(Color.White)
private val White60 = Color.White.copy(alpha = .6f)
private val NameMinHeight = 48.dp
private val NameMinWidth = 104.dp
private val ItemWidth = 84.dp
private val GridItemWidth = 116.dp
private val PairItemWidth = 150.dp
/** How far the middle of the grid of One UI is above the one of the screen. */
private val GridRise = 57.dp
/** From the lower edge of the screen to the link of One UI, whatever bar is there. */
private val KeySettingsBottom = 84.dp
private val KeySettingsFill = Color(0xFF2D2D30)
private val ConfirmButtonSize = 96.dp
private val ConfirmIconSize = 40.dp
private const val MORE_ICON_PX = 96
private const val MAX_ROW = 4
private const val MAX_TEXT_ROW = 3
private const val MAX_GRID = 6
private const val CLOSED_SCALE = .94f
private const val DISABLED_ALPHA = .4f
private const val PAGE_MILLIS = 150
