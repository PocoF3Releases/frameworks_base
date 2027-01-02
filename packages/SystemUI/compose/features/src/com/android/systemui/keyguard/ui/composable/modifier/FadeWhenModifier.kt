/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.keyguard.ui.composable.modifier

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow

/** Fades the composable out while [isHidden]. It keeps its place, so that nothing else moves. */
@Composable
fun Modifier.fadeWhen(isHidden: StateFlow<Boolean>): Modifier {
    val hidden by isHidden.collectAsStateWithLifecycle()
    val visibleAlpha by animateFloatAsState(if (hidden) 0f else 1f, label = "fadeWhen")
    return graphicsLayer { alpha = visibleAlpha }
}
