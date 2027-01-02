/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.submenu

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.systemui.cos.rememberCosFont
import com.android.systemui.qs.panels.shared.model.ModularQsStyle
import com.android.systemui.qs.panels.ui.compose.ModularTileIcons
import com.android.systemui.qs.panels.ui.compose.hyperOsTypography
import com.android.systemui.qs.panels.ui.compose.oneUiTypography
import com.android.systemui.statusbar.pipeline.wifi.ui.compose.WifiShape

/** The Quick Settings styles that have submenus of their own. */
internal val ModularQsStyle.hasSubmenus: Boolean
    get() =
        this == ModularQsStyle.COLOR_OS ||
            this == ModularQsStyle.ONE_UI ||
            this == ModularQsStyle.HYPER_OS

/** Whether the submenus are light on dark in both themes. */
internal val ModularQsStyle.hasDarkSubmenus: Boolean
    get() = this != ModularQsStyle.COLOR_OS

/**
 * The sizes and colors of a submenu. HyperOS 4 was measured on a phone, the sizes of ColorOS 17 and
 * One UI 9 are those of their resources. The drawing is our own.
 */
@Immutable
internal data class SubmenuLook(
    val style: ModularQsStyle,
    val width: Dp,
    /** The card is at most this high, and its list at least, where there is the room for it. */
    val maxHeight: Dp,
    val minListHeight: Dp,
    val corner: Dp,
    val card: Color,
    /** The same where nothing behind it can be blurred. */
    val plainCard: Color,
    val rim: Brush?,
    val content: Color,
    val secondaryContent: Color,
    val accent: Color,
    val headerHeight: Dp,
    /** From the edge of the card to the title and to the button. */
    val inset: Dp,
    val buttonInset: Dp,
    val title: TextStyle,
    val rows: Rows,
    val sectionTitle: TextStyle,
    val sectionTitleHeight: Dp,
    val sectionTitleInset: Dp,
    val progress: Progress,
    val wifi: WifiShape,
    /** The icons that the tiles of the style have, null for the usual ones. */
    val tileIcons: ModularTileIcons?,
    val sliderHeight: Dp,
    /** An upright slider that is alone, null where it lies like the others. */
    val largeSlider: DpSize?,
    val switchSize: DpSize,
    val switchOff: Color,
    val button: Button,
    /** How dark it is behind the card, where that is blurred and where it can't be. */
    val blurredDim: Float,
    val plainDim: Float,
    /** Whether the card is the glass of HyperOS where what is behind it is blurred. */
    val hasGlass: Boolean = false,
) {
    /** Where a small ring turns while something is searched for. */
    enum class Progress {
        /** Right after the title of the section. */
        BESIDE_TITLE,
        /** In the line of that title, at its end. */
        END_OF_TITLE,
        /** In the header, before the switch. */
        HEADER,
    }

    @Immutable
    data class Rows(
        /** From the edge of the card to the surface of a row, and from there to its content. */
        val inset: Dp,
        val padding: Dp,
        val minHeight: Dp,
        val activeMinHeight: Dp,
        val corner: Dp,
        val surface: Color,
        /** The surface of a row that is connected or on, with the colors that it has there. */
        val activeSurface: Color,
        val activeContent: Color,
        val activeSummary: Color,
        val activeIcon: Color,
        val iconSize: Dp,
        /** The circle around the icon, null for none, and what it has while the row is on. */
        val iconCircle: IconCircle?,
        val iconGap: Dp,
        val title: TextStyle,
        val summary: TextStyle,
    )

    @Immutable data class IconCircle(val size: Dp, val color: Color, val activeColor: Color)

    @Immutable
    data class Button(
        val height: Dp,
        /** Null for a capsule. */
        val corner: Dp?,
        val surface: Color,
        val text: TextStyle,
        /** The space above and below it. */
        val top: Dp,
        val bottom: Dp,
        /** Whether a second button next to it closes the submenu. */
        val hasDone: Boolean = false,
    )
}

@Composable
internal fun rememberSubmenuLook(style: ModularQsStyle): SubmenuLook {
    val isDark = isSystemInDarkTheme()
    val font = submenuFont(style)
    return remember(style, isDark, font) {
        when (style) {
            ModularQsStyle.COLOR_OS -> colorOsSubmenu(isDark, font)
            ModularQsStyle.ONE_UI -> oneUiSubmenu(font)
            else -> hyperOsSubmenu(font)
        }
    }
}

/** The font that the panel of [style] has, null for the one of the system. */
@Composable
private fun submenuFont(style: ModularQsStyle): FontFamily? =
    when (style) {
        ModularQsStyle.COLOR_OS -> rememberCosFont()
        ModularQsStyle.ONE_UI -> oneUiTypography().titleMedium.fontFamily
        else -> hyperOsTypography(MaterialTheme.typography).titleMedium.fontFamily
    }

private fun hyperOsSubmenu(font: FontFamily?): SubmenuLook {
    val content = Color.White.copy(alpha = .9f)
    val layer = Color.Black.copy(alpha = .2f)
    return SubmenuLook(
        style = ModularQsStyle.HYPER_OS,
        width = 327.dp,
        maxHeight = 498.dp,
        minListHeight = 498.dp,
        corner = 36.dp,
        card = Color.White.copy(alpha = .13f),
        plainCard = Color(0xFF383839),
        rim =
            Brush.verticalGradient(
                0f to Color.White.copy(alpha = .26f),
                .12f to Color.White.copy(alpha = .08f),
                .88f to Color.White.copy(alpha = .08f),
                1f to Color.White.copy(alpha = .22f),
            ),
        content = content,
        secondaryContent = Color.White.copy(alpha = .4f),
        accent = HyperOsBlue,
        headerHeight = 71.dp,
        inset = 22.dp,
        buttonInset = 22.dp,
        title = TextStyle(fontFamily = font, fontSize = 25.sp, fontWeight = FontWeight.Normal),
        rows =
            SubmenuLook.Rows(
                inset = 14.dp,
                padding = 14.dp,
                minHeight = 52.dp,
                activeMinHeight = 71.dp,
                corner = 20.dp,
                surface = layer,
                activeSurface = Color.White.copy(alpha = .92f),
                activeContent = Color.Black,
                activeSummary = Color.Black.copy(alpha = .6f),
                activeIcon = HyperOsBlue,
                iconSize = 24.dp,
                iconCircle = null,
                iconGap = 16.dp,
                title =
                    TextStyle(fontFamily = font, fontSize = 16.sp, fontWeight = FontWeight.Medium),
                summary = TextStyle(fontFamily = font, fontSize = 13.sp),
            ),
        sectionTitle = TextStyle(fontFamily = font, fontSize = 13.sp),
        sectionTitleHeight = 38.dp,
        sectionTitleInset = 26.dp,
        progress = SubmenuLook.Progress.BESIDE_TITLE,
        wifi = WifiShape.HYPER_OS,
        tileIcons = null,
        sliderHeight = 50.dp,
        largeSlider = DpSize(110.dp, 242.dp),
        switchSize = DpSize(49.dp, 28.dp),
        switchOff = Color.White.copy(alpha = .2f),
        button =
            SubmenuLook.Button(
                height = 50.dp,
                corner = 16.dp,
                surface = layer,
                text =
                    TextStyle(fontFamily = font, fontSize = 15.sp, fontWeight = FontWeight.Medium),
                top = 22.dp,
                bottom = 22.dp,
            ),
        blurredDim = .55f,
        plainDim = PLAIN_DIM,
        hasGlass = true,
    )
}

private fun colorOsSubmenu(isDark: Boolean, font: FontFamily?): SubmenuLook {
    val ink = if (isDark) Color.White else Color.Black
    val content = ink.copy(alpha = .9f)
    val secondary = ink.copy(alpha = .54f)
    val accent = if (isDark) ColorOsBlueDark else ColorOsBlue
    return SubmenuLook(
        style = ModularQsStyle.COLOR_OS,
        width = 312.dp,
        maxHeight = 491.dp,
        minListHeight = 160.dp,
        corner = 36.dp,
        card = if (isDark) Color.Black.copy(alpha = .6f) else Color.White.copy(alpha = .6f),
        plainCard = if (isDark) Color(0xFF434343) else Color.White,
        rim = null,
        content = content,
        secondaryContent = secondary,
        accent = accent,
        headerHeight = 77.dp,
        inset = 20.dp,
        buttonInset = 16.dp,
        title = TextStyle(fontFamily = font, fontSize = 20.sp, fontWeight = FontWeight.Medium),
        rows =
            SubmenuLook.Rows(
                inset = 0.dp,
                padding = 20.dp,
                minHeight = 48.dp,
                activeMinHeight = 65.dp,
                corner = 0.dp,
                surface = Color.Transparent,
                activeSurface = Color.Transparent,
                activeContent = accent,
                activeSummary = secondary,
                activeIcon = accent,
                iconSize = 24.dp,
                iconCircle = null,
                iconGap = 16.dp,
                title = TextStyle(fontFamily = font, fontSize = 16.sp),
                summary = TextStyle(fontFamily = font, fontSize = 12.sp),
            ),
        sectionTitle =
            TextStyle(fontFamily = font, fontSize = 12.sp, fontWeight = FontWeight.Medium),
        sectionTitleHeight = 40.dp,
        sectionTitleInset = 20.dp,
        progress = SubmenuLook.Progress.END_OF_TITLE,
        wifi = WifiShape.COLOR_OS,
        tileIcons = ModularTileIcons.COLOROS,
        sliderHeight = 48.dp,
        largeSlider = DpSize(130.dp, 320.dp),
        switchSize = DpSize(44.dp, 26.dp),
        switchOff = ink.copy(alpha = .15f),
        button =
            SubmenuLook.Button(
                height = 44.dp,
                corner = null,
                surface = ink.copy(alpha = if (isDark) .15f else .06f),
                text =
                    TextStyle(fontFamily = font, fontSize = 16.sp, fontWeight = FontWeight.Medium),
                top = 8.dp,
                bottom = 16.dp,
            ),
        blurredDim = if (isDark) .3f else .1f,
        plainDim = PLAIN_DIM,
    )
}

private fun oneUiSubmenu(font: FontFamily?): SubmenuLook {
    return SubmenuLook(
        style = ModularQsStyle.ONE_UI,
        width = 360.dp,
        maxHeight = 460.dp,
        minListHeight = 180.dp,
        corner = 34.dp,
        card = Color.Black.copy(alpha = .24f),
        plainCard = Color(0xFF2E2E2E),
        rim = Brush.verticalGradient(listOf(OneUiRim, OneUiRim)),
        content = OneUiContent,
        secondaryContent = OneUiContent.copy(alpha = .65f),
        accent = OneUiBlue,
        headerHeight = 72.dp,
        inset = 24.dp,
        buttonInset = 24.dp,
        title = TextStyle(fontFamily = font, fontSize = 28.sp, fontWeight = FontWeight.SemiBold),
        rows =
            SubmenuLook.Rows(
                inset = 0.dp,
                padding = 24.dp,
                minHeight = 54.dp,
                activeMinHeight = 54.dp,
                corner = 0.dp,
                surface = Color.Transparent,
                activeSurface = Color.Transparent,
                activeContent = OneUiContent,
                activeSummary = OneUiContent.copy(alpha = .65f),
                activeIcon = Color.White,
                iconSize = 22.dp,
                iconCircle =
                    SubmenuLook.IconCircle(36.dp, Color.White.copy(alpha = .15f), OneUiBlue),
                iconGap = 18.dp,
                title = TextStyle(fontFamily = font, fontSize = 17.sp),
                summary = TextStyle(fontFamily = font, fontSize = 13.sp),
            ),
        sectionTitle =
            TextStyle(fontFamily = font, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
        sectionTitleHeight = 42.dp,
        sectionTitleInset = 24.dp,
        progress = SubmenuLook.Progress.HEADER,
        wifi = WifiShape.ONE_UI,
        tileIcons = ModularTileIcons.ONE_UI,
        sliderHeight = 44.dp,
        largeSlider = null,
        switchSize = DpSize(46.dp, 26.dp),
        switchOff = Color.White.copy(alpha = .25f),
        button =
            SubmenuLook.Button(
                height = 46.dp,
                corner = null,
                surface = Color.Transparent,
                text =
                    TextStyle(
                        fontFamily = font,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                top = 6.dp,
                bottom = 10.dp,
                hasDone = true,
            ),
        blurredDim = .4f,
        plainDim = PLAIN_DIM,
    )
}

private const val PLAIN_DIM = .88f

private val HyperOsBlue = Color(0xFF4A80F7)
private val ColorOsBlue = Color(0xFF0066FF)
private val ColorOsBlueDark = Color(0xFF4D94FF)
private val OneUiBlue = Color(0xFF387AFF)
private val OneUiContent = Color(0xFFFAFAFF)
private val OneUiRim = Color(0x0DFFFFFF)
