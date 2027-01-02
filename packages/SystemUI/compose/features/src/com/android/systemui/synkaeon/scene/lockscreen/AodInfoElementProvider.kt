/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.synkaeon.scene.lockscreen

import android.app.ActivityManager
import android.content.Context
import android.icu.text.SimpleDateFormat
import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.node.Ref
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.compose.animation.scene.ElementContentScope
import com.android.systemui.clocks.ClockContrast
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.keyguard.domain.interactor.AodInfoInteractor
import com.android.systemui.keyguard.shared.model.AodInfo
import com.android.systemui.keyguard.shared.model.AodText
import com.android.systemui.plugins.keyguard.ui.composable.elements.BaseLockscreenElement.ElementSource
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElement
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElementProvider
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenScope
import com.android.systemui.res.R
import com.android.systemui.shade.ShadeDisplayAware
import com.android.systemui.synkaeon.scene.SynkaeonLockscreenKeys
import java.util.Date
import javax.inject.Inject

/** What the user added to the always-on display. It is never there on the lock screen. */
@SysUISingleton
class AodInfoElementProvider
@Inject
constructor(
    @param:ShadeDisplayAware private val context: Context,
    private val interactor: AodInfoInteractor,
) : LockscreenElementProvider {
    override val elements: List<LockscreenElement> by lazy { listOf(AodInfoElement()) }

    private inner class AodInfoElement : LockscreenElement {
        override val key = SynkaeonLockscreenKeys.AodInfo
        override val context = this@AodInfoElementProvider.context
        override val source = ElementSource.STANDARD

        @Composable
        override fun LockscreenScope<ElementContentScope>.LockscreenElement() {
            val info by interactor.info.collectAsStateWithLifecycle()
            // Keeps what was there while it goes away.
            val shown = remember { Ref<AodInfo>() }
            if (!info.isEmpty) shown.value = info

            // The clock above makes room for it, step by step.
            AnimatedVisibility(
                visible = !info.isEmpty,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
                modifier = Modifier.burnInAware(isClock = false).nonAuthUI(),
            ) {
                shown.value?.let { Info(it) }
            }
        }
    }

    @Composable
    private fun Info(info: AodInfo) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(LINE_SPACE),
            modifier =
                Modifier.padding(start = SIDE_SPACE, end = SIDE_SPACE, bottom = BOTTOM_SPACE)
                    .semantics(mergeDescendants = true) {},
        ) {
            info.text?.let { OwnText(it) }
            info.alarmTime?.let {
                InfoLine(
                    icon = R.drawable.ic_alarm,
                    iconDescription = stringResource(R.string.status_bar_alarm),
                    text = formatTime(it),
                )
            }
            info.music?.let {
                InfoLine(
                    icon = R.drawable.ic_music_note,
                    iconDescription = stringResource(R.string.aod_info_music),
                    text = it,
                )
            }
        }
    }

    @Composable
    private fun InfoLine(@DrawableRes icon: Int, iconDescription: String, text: String) {
        val color = Color(ClockContrast.onAlwaysOnDisplay(android.graphics.Color.WHITE))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ICON_SPACE),
        ) {
            val iconSize = with(LocalDensity.current) { ICON_SIZE.toDp() }
            Icon(
                painter = painterResource(icon),
                contentDescription = iconDescription,
                tint = color,
                modifier = Modifier.size(iconSize),
            )
            Text(
                text = text,
                color = color,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    /** With the clock format of the current user, whose context this is not. */
    @Composable
    private fun formatTime(time: Long): String {
        val locale = LocalConfiguration.current.locales[0]
        val is24Hour =
            DateFormat.is24HourFormat(LocalContext.current, ActivityManager.getCurrentUser())
        return remember(time, locale, is24Hour) {
            val pattern = DateFormat.getBestDateTimePattern(locale, if (is24Hour) "Hm" else "hm")
            SimpleDateFormat(pattern, locale).format(Date(time))
        }
    }

    @Composable
    private fun OwnText(text: AodText) {
        val colors = listOf(Color(text.startColor), Color(text.endColor))
        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        Text(
            text = text.text,
            style =
                MaterialTheme.typography.titleMedium.copy(
                    brush = Brush.horizontalGradient(if (isRtl) colors.reversed() else colors)
                ),
            textAlign = TextAlign.Center,
            maxLines = MAX_LINES,
            overflow = TextOverflow.Ellipsis,
        )
    }

    private companion object {
        val SIDE_SPACE = 32.dp
        val LINE_SPACE = 4.dp
        val ICON_SPACE = 6.dp
        /** Grows with the text. */
        val ICON_SIZE = 16.sp
        val BOTTOM_SPACE = 16.dp
        /** Enough for the longest text at the largest font size of most phones. */
        const val MAX_LINES = 3
    }
}
