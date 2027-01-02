/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.notifications.ui.composable

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.compose.animation.Expandable
import com.android.compose.animation.scene.ContentScope
import com.android.systemui.common.shared.model.Text as TextModel
import com.android.systemui.common.shared.model.Text.Companion.loadText
import com.android.systemui.compose.modifiers.sysuiResTag
import com.android.systemui.lifecycle.rememberViewModel
import com.android.systemui.notifications.stack.emptyshade.ui.viewmodel.EmptyShadeViewModel
import com.android.systemui.res.R
import com.android.systemui.scene.shared.model.Overlays
import com.android.systemui.statusbar.notification.stack.ui.viewmodel.NotificationsPlaceholderViewModel
import com.android.systemui.style.ShadeFrame
import com.android.systemui.style.rememberShadeFrame
import com.android.systemui.style.rememberSystemStyleFont

/**
 * Renders the empty shade UI with enter/exit fade animations. This is shown when there are no
 * notifications in the shade.
 */
@Composable
internal fun ContentScope.AnimatedEmptyNotificationShade(
    viewModel: NotificationsPlaceholderViewModel,
    modifier: Modifier = Modifier,
) {
    val isEmptyShadeVisible by
        viewModel.isEmptyShadeVisible.collectAsStateWithLifecycle(initialValue = false)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        AnimatedVisibility(visible = isEmptyShadeVisible, enter = fadeIn(), exit = fadeOut()) {
            EmptyNotificationShade(viewModel)
        }
    }
}

@Composable
private fun ContentScope.EmptyNotificationShade(
    viewModel: NotificationsPlaceholderViewModel,
    modifier: Modifier = Modifier,
) {
    val frame = rememberShadeFrame()
    if (frame != null) {
        // In the notification shade of its own, the line is in the free space below the header.
        val isOnOwnPanel = contentKey == Overlays.NotificationsShade
        val top = if (isOnOwnPanel) LocalConfiguration.current.screenHeightDp.dp / 5 else 32.dp
        StyledEmptyShade(
            frame = frame,
            viewModelFactory = viewModel.emptyShadeViewModelFactory,
            modifier =
                modifier
                    .padding(start = 24.dp, end = 24.dp, top = top, bottom = 32.dp)
                    .element(Notifications.Elements.EmptyShadeContent)
                    .sysuiResTag("empty_shade_content"),
        )
        return
    }
    viewModel.emptyShadeComposer.Content(
        viewModelFactory = viewModel.emptyShadeViewModelFactory,
        modifier =
            modifier
                .element(Notifications.Elements.EmptyShadeContent)
                .sysuiResTag("empty_shade_content"),
    )
}

/**
 * The line of a [frame] that is there without notifications. The systems with a frame have no icon
 * with it, and a plain text in the place of ours. That of a mode which hides notifications stays.
 */
@Composable
private fun StyledEmptyShade(
    frame: ShadeFrame,
    viewModelFactory: EmptyShadeViewModel.Factory,
    modifier: Modifier = Modifier,
) {
    val viewModel = rememberViewModel("StyledEmptyShade-viewModel") { viewModelFactory.create() }
    val context = LocalContext.current
    val locales = LocalConfiguration.current.locales
    val message = viewModel.uiState.message
    val text =
        remember(message, context, locales) {
            if (message == CaughtUp) context.getString(R.string.empty_shade_text)
            else message.loadText(context).orEmpty()
        }
    val label = frame.empty
    val base = MaterialTheme.typography.titleMedium
    Expandable(
        color = Color.Transparent,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier,
        onClick = { target -> viewModel.onEmptyShadeClicked(target) },
        // No ripple, as with the stock one.
        interactionSource = remember { MutableInteractionSource() },
    ) {
        Text(
            text = text,
            color = Color.White.copy(alpha = label.alpha),
            textAlign = TextAlign.Center,
            style =
                base.copy(
                    fontSize = label.size.sp,
                    fontWeight = FontWeight(label.weight),
                    fontFamily =
                        rememberSystemStyleFont(frame.style, label.weight) ?: base.fontFamily,
                ),
            modifier = Modifier.padding(16.dp),
        )
    }
}

/** What the stock shade says without notifications. */
private val CaughtUp = TextModel.Resource(R.string.caught_up_shade_text)
