/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.look

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceManager
import androidx.test.core.app.ApplicationProvider
import com.android.settingslib.widget.SettingsLookRows
import com.android.settingslib.widget.SettingsPreferenceGroupAdapter
import com.android.settingslib.widget.theme.R as ThemeR
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class SettingsLookTest {

    private val settings = mutableMapOf<String, Int>()
    private val stock =
        ContextThemeWrapper(
            ApplicationProvider.getApplicationContext(),
            ThemeR.style.Theme_SettingsBase_Expressive,
        ).apply { theme.applyStyle(ThemeR.style.PreferenceTheme_SettingsLib_Expressive, false) }
    private val oneUi =
        ContextThemeWrapper(stock, ThemeR.style.Theme_SettingsBase_Expressive).apply {
            theme.applyStyle(ThemeR.style.ThemeOverlay_SettingsLook_Widgets, true)
            theme.applyStyle(R.style.ThemeOverlay_SettingsLook_OneUi, true)
            theme.applyStyle(ThemeR.style.PreferenceTheme_SettingsLib_Expressive, false)
        }

    private val hyperOs =
        ContextThemeWrapper(stock, ThemeR.style.Theme_SettingsBase_Expressive).apply {
            theme.applyStyle(ThemeR.style.ThemeOverlay_SettingsLook_Widgets, true)
            theme.applyStyle(R.style.ThemeOverlay_SettingsLook_HyperOs, true)
            theme.applyStyle(ThemeR.style.PreferenceTheme_SettingsLib_Expressive, false)
        }

    private fun read() = SettingsLookChoice.read { key, default -> settings[key] ?: default }

    @Test
    fun read_nothingSet_isStock() {
        assertThat(read()).isEqualTo(SettingsLookChoice(SettingsLook.STOCK, false))
    }

    @Test
    fun read_followsTheSystemStyle() {
        settings["system_style"] = 8
        assertThat(read().look).isEqualTo(SettingsLook.HYPER_OS)

        settings["settings_look"] = -1
        assertThat(read().look).isEqualTo(SettingsLook.HYPER_OS)
    }

    @Test
    fun read_ownLookWins() {
        settings["system_style"] = 8
        settings["settings_look"] = 0
        assertThat(read().look).isEqualTo(SettingsLook.STOCK)

        settings["settings_look"] = 2
        assertThat(read().look).isEqualTo(SettingsLook.COLOR_OS)
    }

    @Test
    fun read_unknownValue_isStock() {
        settings["settings_look"] = 5
        assertThat(read().look).isEqualTo(SettingsLook.STOCK)
    }

    @Test
    fun read_ownColorsOnlyWithALook() {
        settings["settings_look_gray"] = 1
        assertThat(read().isGray).isFalse()

        settings["settings_look"] = 7
        assertThat(read().isGray).isTrue()
    }

    @Test
    fun read_aLookHasItsOwnColorsUnlessTurnedOff() {
        settings["settings_look"] = 8
        assertThat(read().isGray).isTrue()

        settings["settings_look_gray"] = 0
        assertThat(read().isGray).isFalse()
    }

    @Test
    fun stockTheme_hasNothingOfALook() {
        assertThat(SettingsLook.has(stock, R.attr.settingsLookValueAtEnd)).isFalse()
        assertThat(SettingsLook.drawableOf(stock, R.attr.settingsLookArrow)).isEqualTo(0)
        assertThat(SettingsLook.numberOf(stock, R.attr.settingsLookRowTextWeight, 3f)).isEqualTo(3f)
        assertThat(SettingsLook.colorOf(stock, R.attr.settingsLookAccentColor, 5)).isEqualTo(5)
        assertThat(SettingsLook.headerHeightOf(stock)).isEqualTo(0)
    }

    @Test
    @Config(qualifiers = "w400dp-h869dp-port")
    fun headerHeightOf_oneUi_isAPartOfThePage() {
        val page = 869 * oneUi.resources.displayMetrics.density
        assertThat(SettingsLook.headerHeightOf(oneUi).toFloat()).isWithin(2f).of(0.36f * page)
    }

    @Test
    @Config(qualifiers = "w869dp-h400dp-land")
    fun headerHeightOf_lowPage_hasNoLargeTitle() {
        assertThat(SettingsLook.headerHeightOf(oneUi)).isEqualTo(0)
    }

    @Test
    fun read_dialogsFollowTheSystemStyleAndNotThePages() {
        settings["settings_look"] = 8
        assertThat(read().dialogs).isEqualTo(SettingsLook.STOCK)

        settings["system_style"] = 7
        assertThat(read().dialogs).isEqualTo(SettingsLook.ONE_UI)

        settings["dialog_style"] = 2
        assertThat(read().dialogs).isEqualTo(SettingsLook.COLOR_OS)
        assertThat(read().look).isEqualTo(SettingsLook.HYPER_OS)
    }

    @Test
    fun applyTo_dialogsWithStockPages() {
        val context = ContextThemeWrapper(stock, ThemeR.style.Theme_SettingsBase_Expressive)

        SettingsLookChoice(SettingsLook.STOCK, false, SettingsLook.HYPER_OS)
            .applyTo(
                context.theme,
                ThemeR.style.ThemeOverlay_SettingsLook_Widgets,
                ThemeR.style.ThemeOverlay_SettingsLook_Dialogs,
            )

        assertThat(SettingsLook.of(context)).isEqualTo(SettingsLook.STOCK)
        assertThat(SettingsLook.ofDialogs(context)).isEqualTo(SettingsLook.HYPER_OS)
    }

    @Test
    fun applyTo_stockHasNoDialogs() {
        val context = ContextThemeWrapper(stock, ThemeR.style.Theme_SettingsBase_Expressive)

        SettingsLookChoice(SettingsLook.STOCK, false)
            .applyTo(
                context.theme,
                ThemeR.style.ThemeOverlay_SettingsLook_Widgets,
                ThemeR.style.ThemeOverlay_SettingsLook_Dialogs,
            )

        assertThat(SettingsLook.ofDialogs(context)).isEqualTo(SettingsLook.STOCK)
    }

    @Test
    fun of_isTheLookOfTheTheme() {
        assertThat(SettingsLook.of(stock)).isEqualTo(SettingsLook.STOCK)
        assertThat(SettingsLook.of(oneUi)).isEqualTo(SettingsLook.ONE_UI)
    }

    @Test
    fun backgroundFor_stockKeepsItsDrawables() {
        for (drawable in STOCK_BACKGROUNDS) {
            assertThat(SettingsLookRows.backgroundFor(stock, drawable)).isEqualTo(drawable)
        }
    }

    @Test
    fun backgroundFor_aLookHasOneForEach() {
        val looks = STOCK_BACKGROUNDS.map { SettingsLookRows.backgroundFor(oneUi, it) }

        assertThat(looks).containsNoDuplicates()
        assertThat(looks).containsNoneIn(STOCK_BACKGROUNDS)
        looks.forEach { assertThat(oneUi.getDrawable(it)).isNotNull() }
    }

    @Test
    fun backgroundFor_theLineStartsAtTheText() {
        val preference = Preference(oneUi).apply { isIconSpaceReserved = true }

        assertThat(
                SettingsLookRows.backgroundFor(
                    oneUi, ThemeR.drawable.settingslib_round_background_top, preference))
            .isEqualTo(ThemeR.drawable.settingslib_look_background_top_icon)
    }

    @Test
    fun adapt_lowersOnlyRowsOfTheStockHeight() {
        val density = oneUi.resources.displayMetrics.density
        val row = LinearLayout(oneUi)
        val own = View(oneUi).apply { minimumHeight = (100 * density).toInt() }
        val stockHeight =
            oneUi.resources.getDimensionPixelSize(ThemeR.dimen.settingslib_expressive_space_large3)
        row.minimumHeight = stockHeight
        row.addView(own)

        SettingsLookRows.adapt(row)

        assertThat(row.minimumHeight).isLessThan(stockHeight)
        assertThat(own.minimumHeight).isEqualTo((100 * density).toInt())
    }

    /** PreferenceViewHolder puts back the background that a row was made with before each bind. */
    @Test
    fun adapter_rowsOfACardHaveNoCornersOfTheStockLookAfterEachBind() {
        for (look in listOf(oneUi, hyperOs)) {
            val screen = PreferenceManager(look).createPreferenceScreen(look)
            repeat(3) { screen.addPreference(Preference(look).apply { title = "Row $it" }) }
            val adapter = SettingsPreferenceGroupAdapter(screen)
            val holder =
                adapter.onCreateViewHolder(FrameLayout(look), adapter.getItemViewType(0))
            val stock = look.getDrawable(ThemeR.drawable.settingslib_round_background_stateful)!!

            for (position in listOf(0, 1, 2, 1)) {
                adapter.onBindViewHolder(holder, position)

                assertThat(holder.itemView.background)
                    .isSameInstanceAs(
                        holder.itemView.getTag(ThemeR.id.settingslib_look_background))
                assertThat(holder.itemView.background.constantState)
                    .isNotEqualTo(stock.constantState)
            }
        }
    }

    private fun row(look: Context, preference: Preference): View {
        val row =
            LayoutInflater.from(look)
                .inflate(ThemeR.layout.settingslib_expressive_preference, FrameLayout(look), false)
        SettingsLookRows.adapt(row)
        row.requireViewById<View>(android.R.id.widget_frame).visibility = View.GONE
        row.requireViewById<TextView>(android.R.id.title).text = preference.title
        row.requireViewById<TextView>(android.R.id.summary).apply {
            text = preference.summary
            visibility = if (preference.summary.isNullOrEmpty()) View.GONE else View.VISIBLE
        }
        SettingsLookRows.bind(row, preference)
        return row
    }

    private fun page(look: Context, summary: String) =
        Preference(look).apply {
            title = "Storage"
            this.summary = summary
            fragment = "a.page"
        }

    @Test
    fun bind_stock_changesNothing() {
        val row = row(stock, page(stock, "40%"))

        assertThat(row.findViewById<View>(ThemeR.id.settingslib_look_row_end)).isNull()
        assertThat(row.requireViewById<View>(android.R.id.summary).visibility)
            .isEqualTo(View.VISIBLE)
    }

    @Test
    fun bind_oneUi_keepsTheSummaryBelowTheTitle() {
        val row = row(oneUi, page(oneUi, "40%"))

        assertThat(row.findViewById<View>(ThemeR.id.settingslib_look_row_end)).isNull()
        assertThat(row.requireViewById<View>(android.R.id.summary).visibility)
            .isEqualTo(View.VISIBLE)
    }

    @Test
    fun bind_hyperOs_showsAShortValueAtTheEnd() {
        val row = row(hyperOs, page(hyperOs, "40%"))

        val end = row.requireViewById<TextView>(ThemeR.id.settingslib_look_row_end)
        assertThat(end.visibility).isEqualTo(View.VISIBLE)
        assertThat(end.text.toString()).isEqualTo("40%")
        assertThat(end.compoundDrawablesRelative[2]).isNotNull()
        assertThat(row.requireViewById<View>(android.R.id.summary).visibility).isEqualTo(View.GONE)
    }

    @Test
    fun bind_rowThatOpensNothing_hasNoArrow() {
        val preference = Preference(hyperOs).apply { title = "Up time" }

        val row = row(hyperOs, preference)

        assertThat(row.requireViewById<View>(ThemeR.id.settingslib_look_row_end).visibility)
            .isEqualTo(View.GONE)
    }

    @Test
    fun bindFirstPage_hidesADescriptionButTellsIt() {
        val row = row(hyperOs, page(hyperOs, "Colors, icons, app grid"))
        row.requireViewById<View>(android.R.id.summary).visibility = View.VISIBLE

        SettingsLookRows.bindFirstPage(row, isDescription = true)

        assertThat(row.tooltipText.toString()).isEqualTo("Colors, icons, app grid")
        assertThat(row.requireViewById<View>(android.R.id.summary).visibility).isEqualTo(View.GONE)
        assertThat(row.requireViewById<TextView>(ThemeR.id.settingslib_look_row_end).text.length)
            .isEqualTo(0)
    }

    @Test
    fun fit_valueThatDoesNotFit_staysBelowTheTitle() {
        assertThat(SettingsLookRows.fit(300f, 100f, 150f, mayWrap = false)).isEqualTo(150)
        assertThat(SettingsLookRows.fit(300f, 100f, 250f, mayWrap = false)).isEqualTo(0)
        // Two lines, then too much for them.
        assertThat(SettingsLookRows.fit(300f, 100f, 250f, mayWrap = true)).isEqualTo(200)
        assertThat(SettingsLookRows.fit(300f, 100f, 800f, mayWrap = true)).isEqualTo(0)
    }

    @Test
    fun kindOf_isWhatTheRowOpens() {
        val kinds = listOf(
            Preference(stock),
            page(stock, ""),
            ListPreference(stock),
            page(stock, "").apply { isSelectable = false },
        ).map { SettingsLookRows.kindOf(it).name }

        assertThat(kinds).containsExactly("PLAIN", "PAGE", "MENU", "PLAIN").inOrder()
    }

    private companion object {
        val STOCK_BACKGROUNDS = listOf(
            ThemeR.drawable.settingslib_round_background,
            ThemeR.drawable.settingslib_round_background_top,
            ThemeR.drawable.settingslib_round_background_center,
            ThemeR.drawable.settingslib_round_background_bottom,
            ThemeR.drawable.settingslib_round_background_selected,
            ThemeR.drawable.settingslib_round_background_top_selected,
            ThemeR.drawable.settingslib_round_background_center_selected,
            ThemeR.drawable.settingslib_round_background_bottom_selected,
            ThemeR.drawable.settingslib_round_background_highlighted,
            ThemeR.drawable.settingslib_round_background_top_highlighted,
            ThemeR.drawable.settingslib_round_background_center_highlighted,
            ThemeR.drawable.settingslib_round_background_bottom_highlighted,
        )
    }

    private fun withLook(look: Int) =
        ContextThemeWrapper(stock, ThemeR.style.Theme_SettingsBase_Expressive).apply {
            theme.applyStyle(ThemeR.style.ThemeOverlay_SettingsLook_Widgets, true)
            theme.applyStyle(look, true)
        }

    @Test
    fun onlyHyperOs_startsAllPagesWithTheLargeTitle() {
        val colorOs = withLook(R.style.ThemeOverlay_SettingsLook_ColorOs)

        assertThat(SettingsLook.has(hyperOs, R.attr.settingsLookHeaderOnAllPages)).isTrue()
        assertThat(SettingsLook.has(oneUi, R.attr.settingsLookHeaderOnAllPages)).isFalse()
        assertThat(SettingsLook.has(colorOs, R.attr.settingsLookHeaderOnAllPages)).isFalse()
    }

    @Test
    fun theSearchField_hasItsPlaceInEachLook() {
        val colorOs = withLook(R.style.ThemeOverlay_SettingsLook_ColorOs)
        val placeOf = { context: ContextThemeWrapper ->
            SettingsLook.numberOf(context, R.attr.settingsLookSearchPlace, -1f).toInt()
        }

        assertThat(placeOf(stock)).isEqualTo(-1)
        assertThat(placeOf(hyperOs)).isEqualTo(0)
        assertThat(placeOf(colorOs)).isEqualTo(1)
        assertThat(placeOf(oneUi)).isEqualTo(2)
    }
}
