/*
 * Copyright (C) 2022 The Android Open Source Project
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

package com.android.settingslib.spa.widget.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.LayoutDirection
import com.android.settingslib.spa.framework.theme.LocalSettingsLook
import com.android.settingslib.spa.framework.theme.SettingsLookStyle
import com.android.settingslib.spa.framework.theme.surfaceTone
import kotlin.math.roundToInt

@Composable
fun SettingsSlider(
    initValue: Int,
    modifier: Modifier = Modifier,
    valueRange: IntRange = 0..100,
    onValueChange: ((value: Int) -> Unit)? = null,
    onValueChangeFinished: (() -> Unit)? = null,
    showSteps: Boolean = false,
) {
    var sliderPosition by rememberSaveable { mutableStateOf(initValue.toFloat()) }
    LocalSettingsLook.current?.let { look ->
        LookSlider(
            look = look,
            value = sliderPosition,
            onValueChange = {
                sliderPosition = it
                onValueChange?.invoke(sliderPosition.roundToInt())
            },
            modifier = modifier,
            valueRange = valueRange.first.toFloat()..valueRange.last.toFloat(),
            steps = if (showSteps) (valueRange.count() - 2) else 0,
            onValueChangeFinished = onValueChangeFinished,
        )
        return
    }
    Slider(
        value = sliderPosition,
        onValueChange = {
            sliderPosition = it
            onValueChange?.invoke(sliderPosition.roundToInt())
        },
        modifier = modifier,
        valueRange = valueRange.first.toFloat()..valueRange.last.toFloat(),
        steps = if (showSteps) (valueRange.count() - 2) else 0,
        onValueChangeFinished = onValueChangeFinished,
        colors = SliderDefaults.colors(
            inactiveTrackColor = MaterialTheme.colorScheme.surfaceTone
        )
    )
}

/** A thick bar that is filled up to a round knob, in the sizes of [look]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LookSlider(
    look: SettingsLookStyle,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChangeFinished: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    val off = look.trackColor(colors.outlineVariant)
    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        onValueChangeFinished = onValueChangeFinished,
        steps = steps,
        valueRange = valueRange,
        thumb = {
            Box(
                Modifier.size(maxOf(look.sliderHeight, look.sliderThumb)),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(look.sliderThumb).background(colors.onPrimary, CircleShape))
            }
        },
        track = { state ->
            Box(
                Modifier.fillMaxWidth().height(look.sliderHeight).drawBehind {
                    val length = state.valueRange.endInclusive - state.valueRange.start
                    val part =
                        if (length > 0f) (state.value - state.valueRange.start) / length else 0f
                    drawBar(off, 1f)
                    drawBar(colors.primary, part)
                }
            )
        },
    )
}

/**
 * Fills [part] of the track from its start, with round ends. The track ends at the middle of the
 * knob, so both ends reach over it.
 */
private fun DrawScope.drawBar(color: Color, part: Float) {
    val end = size.height / 2
    val length = size.width * part
    val left = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - length
    drawRoundRect(
        color = color,
        topLeft = Offset(left - end, 0f),
        size = Size(length + size.height, size.height),
        cornerRadius = CornerRadius(end),
    )
}
