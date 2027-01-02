/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.tiles.dialog

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import com.android.systemui.SysuiTestCase
import com.android.systemui.qs.submenu.SubmenuRow
import com.android.systemui.qs.submenu.SubmenuTrailing
import com.android.systemui.res.R
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@SmallTest
@RunWith(AndroidJUnit4::class)
class InternetSubmenuRowsTest : SysuiTestCase() {
    private val home = WifiNetwork("home", "Home", isConnected = true, isSaved = true)
    private val office = WifiNetwork("office", "Office", isSaved = true, isSecured = true)
    private val cafe = WifiNetwork("cafe", "Cafe")
    private val sim = MobileNetwork("SIM", isConnected = true)
    private val state =
        InternetSubmenuState(
            isWifiEnabled = true,
            networks = listOf(home, cafe, office),
            canShareWifi = true,
            isMobileDataEnabled = true,
            mobileNetworks = listOf(sim),
            isFiveGEnabled = true,
            hotspot = Hotspot("Phone", "Off", isEnabled = false, canChange = true),
        )

    @Test
    fun wifiPage_groupsNetworks() {
        assertThat(keys(state, InternetSubmenuPage.WIFI))
            .containsExactly(
                listOf("home"),
                listOf("office"),
                listOf("cafe"),
                listOf(SHARE_KEY, HOTSPOT_KEY),
            )
            .inOrder()
    }

    @Test
    fun wifiPage_networkRows() {
        val rows = rows(state, InternetSubmenuPage.WIFI).associateBy { it.key }

        assertThat(rows.getValue("home").isActive).isTrue()
        assertThat(rows.getValue("home").trailing).isInstanceOf(SubmenuTrailing.Button::class.java)
        assertThat(rows.getValue("office").isActive).isFalse()
        assertThat(rows.getValue("office").trailing).isEqualTo(SubmenuTrailing.Lock)
        assertThat(rows.getValue("cafe").trailing).isNull()
    }

    @Test
    fun sameNetworkTwice_isOneRow() {
        val rows = rows(state.copy(networks = listOf(cafe, cafe)), InternetSubmenuPage.WIFI)

        assertThat(rows.count { it.key == "cafe" }).isEqualTo(1)
    }

    @Test
    fun mobilePage_hasItsSwitchInTheTitle() {
        val rows = rows(state, InternetSubmenuPage.MOBILE_DATA)

        assertThat(rows.map { it.key })
            .containsExactly(MOBILE_KEY, FIVE_G_KEY, HOTSPOT_KEY)
            .inOrder()
        assertThat(rows[0].trailing).isNull()
        assertThat(rows[1].trailing).isEqualTo(SubmenuTrailing.Toggle(isChecked = true))
    }

    @Test
    fun internetPage_hasBothSwitches() {
        val rows = rows(state, InternetSubmenuPage.INTERNET).associateBy { it.key }

        assertThat(rows.getValue(MOBILE_KEY).trailing).isEqualTo(SubmenuTrailing.Toggle(true))
        assertThat(rows.getValue(WIFI_KEY).trailing).isEqualTo(SubmenuTrailing.Toggle(true))
        assertThat(rows).containsKey("home")
    }

    @Test
    fun mobileData_thatCannotBeChanged_hasNoSwitch() {
        val rows = rows(state.copy(canConfigMobileData = false), InternetSubmenuPage.INTERNET)

        assertThat(rows.first { it.key == MOBILE_KEY }.trailing).isNull()
        assertThat(rows.first { it.key == FIVE_G_KEY }.trailing).isNull()
    }

    @Test
    fun secondSim_leadsToItsSettings() {
        val networks =
            listOf(sim.copy(isConnected = false), MobileNetwork("Other", isConnected = true))
        val rows = rows(state.copy(mobileNetworks = networks), InternetSubmenuPage.MOBILE_DATA)

        val other = rows.first { it.key == OTHER_MOBILE_KEY }
        assertThat(other.isActive).isTrue()
        assertThat(other.trailing).isInstanceOf(SubmenuTrailing.Button::class.java)
    }

    @Test
    fun withoutWifiAccess_nothingOfItIsShown() {
        val locked = state.copy(canConfigWifi = false)

        assertThat(keys(locked, InternetSubmenuPage.INTERNET))
            .containsExactly(listOf(MOBILE_KEY, FIVE_G_KEY), listOf(HOTSPOT_KEY))
            .inOrder()
        assertThat(internetNotice(locked, InternetSubmenuPage.INTERNET, context)).isNull()
    }

    @Test
    fun airplaneMode_canBeTurnedOff() {
        val rows = rows(InternetSubmenuState(isAirplaneModeOn = true), InternetSubmenuPage.WIFI)

        assertThat(rows.map { it.key }).containsExactly(AIRPLANE_KEY)
    }

    @Test
    fun notice_onlyWithoutNetworks() {
        val off = InternetSubmenuState(wifiStatus = "Wi-Fi is off")

        assertThat(internetNotice(off, InternetSubmenuPage.WIFI, context))
            .isEqualTo("Wi-Fi is off")
        assertThat(
                internetNotice(
                    state.copy(wifiStatus = "Tap a network to connect"),
                    InternetSubmenuPage.WIFI,
                    context,
                )
            )
            .isNull()
    }

    @Test
    fun notice_tellsWhyThereIsNoMobileData() {
        val page = InternetSubmenuPage.MOBILE_DATA
        assertThat(internetNotice(state, page, context)).isNull()
        assertThat(internetNotice(InternetSubmenuState(), page, context))
            .isEqualTo(context.getString(R.string.keyguard_missing_sim_message_short))
        assertThat(internetNotice(InternetSubmenuState(isAirplaneModeOn = true), page, context))
            .isEqualTo(context.getString(R.string.airplane_mode))
    }

    @Test
    fun notice_wifiThatIsNotAllowed() {
        val restricted = InternetSubmenuState(canConfigWifi = false)
        assertThat(internetNotice(restricted, InternetSubmenuPage.WIFI, context)).isNotEmpty()
    }

    @Test
    fun scanning_isShownBeforeThereAreNetworks() {
        val scanning = InternetSubmenuState(isWifiEnabled = true, isScanning = true)

        val sections = internetSections(scanning, InternetSubmenuPage.WIFI, context)
        assertThat(sections.single().isLoading).isTrue()
        assertThat(sections.single().rows).isEmpty()
        val off = scanning.copy(isWifiEnabled = false)
        val locked = scanning.copy(isLocked = true)
        for (state in listOf(off, locked)) {
            assertThat(internetSections(state, InternetSubmenuPage.WIFI, context)).isEmpty()
        }
    }

    @Test
    fun help_isBelowWhatItIsFor() {
        val troubled =
            state.copy(
                networks = listOf(home.copy(hasHelp = true), office),
                wifiHelp = "Fix it",
                mobileHelp = "Fix that",
            )

        assertThat(keys(troubled, InternetSubmenuPage.WIFI).first())
            .containsExactly("home", WIFI_HELP_KEY)
            .inOrder()
        assertThat(keys(troubled, InternetSubmenuPage.MOBILE_DATA).first())
            .containsExactly(MOBILE_KEY, MOBILE_HELP_KEY, FIVE_G_KEY)
            .inOrder()
        assertThat(keys(troubled.copy(networks = listOf(home)), InternetSubmenuPage.WIFI).first())
            .containsExactly("home")
    }

    @Test
    fun page_followsTheRights() {
        assertThat(InternetSubmenuPage.of(canConfigMobileData = true))
            .isEqualTo(InternetSubmenuPage.INTERNET)
        assertThat(InternetSubmenuPage.of(canConfigMobileData = false))
            .isEqualTo(InternetSubmenuPage.WIFI)
    }

    private fun keys(state: InternetSubmenuState, page: InternetSubmenuPage): List<List<String>> =
        internetSections(state, page, context).map { section -> section.rows.map { it.key } }

    private fun rows(state: InternetSubmenuState, page: InternetSubmenuPage): List<SubmenuRow> =
        internetSections(state, page, context).flatMap { it.rows }
}
