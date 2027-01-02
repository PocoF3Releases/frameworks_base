/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.submenu

import com.android.systemui.kosmos.Kosmos
import com.android.systemui.util.mockito.mock

/** Shows nothing, as in the styles without submenus of their own. */
val Kosmos.mockStyledSubmenus by Kosmos.Fixture { mock<StyledSubmenus>() }
