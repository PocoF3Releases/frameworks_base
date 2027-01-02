/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.tiles.dialog

import android.content.Context
import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.qs.submenu.SubmenuRow
import com.android.systemui.qs.submenu.SubmenuSection
import com.android.systemui.qs.submenu.SubmenuTrailing
import com.android.systemui.res.R
import com.android.wifitrackerlib.R as WifiTrackerR

/** What an internet submenu is about, and the settings that it leads to. */
enum class InternetSubmenuPage(@StringRes val title: Int, val settings: String) {
    WIFI(R.string.quick_settings_wifi_label, Settings.ACTION_WIFI_SETTINGS),
    MOBILE_DATA(R.string.mobile_data, Settings.ACTION_NETWORK_PROVIDER_SETTINGS),
    INTERNET(R.string.quick_settings_internet_label, Settings.ACTION_NETWORK_PROVIDER_SETTINGS);

    companion object {
        fun of(canConfigMobileData: Boolean) = if (canConfigMobileData) INTERNET else WIFI
    }
}

internal data class InternetSubmenuState(
    /** Networks are only shown on an unlocked device. */
    val isLocked: Boolean = false,
    val canConfigWifi: Boolean = true,
    val canChangeWifi: Boolean = true,
    val isWifiEnabled: Boolean = false,
    /** Whether apps may look for networks with Wi-Fi off. */
    val canScanWhileOff: Boolean = false,
    val networks: List<WifiNetwork> = emptyList(),
    /** Why there are no networks. */
    val wifiStatus: String? = null,
    val isScanning: Boolean = false,
    /** What the help for Wi-Fi is called, null while there is nothing to help with. */
    val wifiHelp: String? = null,
    val canShareWifi: Boolean = false,
    val hasEthernet: Boolean = false,
    val isAirplaneModeOn: Boolean = false,
    val canConfigMobileData: Boolean = true,
    val isMobileDataEnabled: Boolean = false,
    val mobileNetworks: List<MobileNetwork> = emptyList(),
    /** The same as [wifiHelp] for mobile data. */
    val mobileHelp: String? = null,
    /** Null where there is no 5G. */
    val isFiveGEnabled: Boolean? = null,
    /** Null where there is none. */
    val hotspot: Hotspot? = null,
)

internal data class WifiNetwork(
    val key: String,
    val name: String,
    val summary: String? = null,
    /** From 0 to 4, null for what has [icon] instead. */
    val level: Int? = null,
    val icon: Icon? = null,
    /** Or about to be. */
    val isConnected: Boolean = false,
    val isSaved: Boolean = false,
    val isSecured: Boolean = false,
    val isEnabled: Boolean = true,
    val canShare: Boolean = false,
    /** Whether its settings are known, which the help for it needs. */
    val hasHelp: Boolean = false,
)

internal data class MobileNetwork(
    val name: String,
    val summary: String? = null,
    val icon: Icon? = null,
    val isConnected: Boolean = false,
    val isSatellite: Boolean = false,
)

internal data class Hotspot(
    val name: String,
    val summary: String,
    val isEnabled: Boolean,
    val canChange: Boolean,
)

/** Why there are no networks, null while there are some. No page is left empty without a reason. */
internal fun internetNotice(
    state: InternetSubmenuState,
    page: InternetSubmenuPage,
    context: Context,
): String? =
    when {
        page == InternetSubmenuPage.MOBILE_DATA ->
            when {
                state.mobileNetworks.isNotEmpty() -> null
                state.isAirplaneModeOn -> context.getString(R.string.airplane_mode)
                else -> context.getString(R.string.keyguard_missing_sim_message_short)
            }
        !state.canConfigWifi ->
            context
                .getString(WifiTrackerR.string.wifitrackerlib_admin_restricted_network)
                .takeIf { page == InternetSubmenuPage.WIFI }
        state.networks.isEmpty() -> state.wifiStatus
        else -> null
    }

/** The rows of [page]: what is in use, the networks to change to, then everything around them. */
internal fun internetSections(
    state: InternetSubmenuState,
    page: InternetSubmenuPage,
    context: Context,
): List<SubmenuSection> {
    val hasMobile = page != InternetSubmenuPage.WIFI
    val hasWifi = page != InternetSubmenuPage.MOBILE_DATA && state.canConfigWifi
    return buildList {
            if (hasMobile) add(SubmenuSection("mobile", mobileRows(state, page, context)))
            if (page == InternetSubmenuPage.INTERNET && state.canConfigWifi) {
                add(SubmenuSection("wifi", listOf(wifiSwitchRow(state, context))))
            }
            if (hasWifi) addAll(networkSections(state, context))
            add(SubmenuSection("more", moreRows(state, hasWifi, context)))
        }
        .filter { it.isShown }
}

private fun mobileRows(
    state: InternetSubmenuState,
    page: InternetSubmenuPage,
    context: Context,
): List<SubmenuRow> = buildList {
    state.mobileNetworks.forEachIndexed { index, network ->
        val isOther = index > 0
        add(
            SubmenuRow(
                key = if (isOther) OTHER_MOBILE_KEY else MOBILE_KEY,
                title = network.name,
                summary = network.summary,
                icon = network.icon,
                isActive = network.isConnected,
                isClickable = !network.isSatellite && (!isOther || state.canConfigMobileData),
                trailing =
                    when {
                        !state.canConfigMobileData || network.isSatellite -> null
                        isOther -> settingsButton(context)
                        // The one page has this switch next to its title.
                        page == InternetSubmenuPage.MOBILE_DATA -> null
                        else -> SubmenuTrailing.Toggle(state.isMobileDataEnabled)
                    },
            )
        )
    }
    if (state.mobileHelp != null && state.mobileNetworks.isNotEmpty()) {
        add(helpRow(MOBILE_HELP_KEY, state.mobileHelp))
    }
    if (state.isFiveGEnabled != null && state.mobileNetworks.any { !it.isSatellite }) {
        add(
            SubmenuRow(
                key = FIVE_G_KEY,
                title = context.getString(R.string.enable_fiveg),
                icon = icon(com.android.settingslib.R.drawable.ic_5g_mobiledata),
                isClickable = false,
                trailing =
                    SubmenuTrailing.Toggle(state.isFiveGEnabled).takeIf {
                        state.canConfigMobileData
                    },
            )
        )
    }
}

private fun wifiSwitchRow(state: InternetSubmenuState, context: Context) =
    SubmenuRow(
        key = WIFI_KEY,
        title = context.getString(R.string.quick_settings_wifi_label),
        summary =
            if (state.canChangeWifi) {
                null
            } else {
                context.getString(
                    WifiTrackerR.string.wifitrackerlib_admin_restricted_network
                )
            },
        wifiLevel = if (state.isWifiEnabled) MAX_LEVEL else 0,
        isClickable = false,
        trailing = SubmenuTrailing.Toggle(state.isWifiEnabled, state.canChangeWifi),
    )

private fun networkSections(
    state: InternetSubmenuState,
    context: Context,
): List<SubmenuSection> {
    // The list fails for two rows with the same key.
    val networks = state.networks.distinctBy { it.key }
    val (connected, others) = networks.partition { it.isConnected }
    val (saved, nearby) = others.partition { it.isSaved }
    fun rows(networks: List<WifiNetwork>) = networks.map { it.toRow(context) }
    val help =
        state.wifiHelp?.takeIf { connected.any { it.hasHelp } }?.let { helpRow(WIFI_HELP_KEY, it) }
    return listOf(
        SubmenuSection("connected", rows(connected) + listOfNotNull(help)),
        SubmenuSection("saved", rows(saved), context.getString(R.string.qs_submenu_saved_networks)),
        SubmenuSection(
            "nearby",
            rows(nearby),
            context.getString(R.string.qs_submenu_nearby_networks),
            isLoading = state.isScanning && state.isWifiEnabled && !state.isLocked,
        ),
    )
}

private fun WifiNetwork.toRow(context: Context) =
    SubmenuRow(
        key = key,
        title = name,
        summary = summary,
        icon = icon,
        wifiLevel = level,
        isActive = isConnected,
        isEnabled = isEnabled,
        trailing =
            when {
                isConnected -> settingsButton(context)
                isSecured -> SubmenuTrailing.Lock
                else -> null
            },
    )

private fun moreRows(
    state: InternetSubmenuState,
    hasWifi: Boolean,
    context: Context,
): List<SubmenuRow> = buildList {
    if (state.hasEthernet) {
        add(
            SubmenuRow(
                key = ETHERNET_KEY,
                title = context.getString(R.string.ethernet_label),
                summary = context.getString(R.string.quick_settings_connected),
                icon = icon(R.drawable.stat_sys_ethernet_fully),
                isActive = true,
                isClickable = false,
            )
        )
    }
    if (hasWifi && state.canShareWifi) {
        add(
            SubmenuRow(
                key = SHARE_KEY,
                title = context.getString(R.string.share_wifi_button_text),
                icon = icon(R.drawable.ic_screenshot_share),
            )
        )
    }
    state.hotspot?.let {
        add(
            SubmenuRow(
                key = HOTSPOT_KEY,
                title = it.name,
                summary = it.summary,
                icon =
                    icon(
                        if (it.isEnabled) R.drawable.ic_internet_hotspot
                        else R.drawable.ic_internet_hotspot_disabled
                    ),
                tileSpec = "hotspot",
                trailing = SubmenuTrailing.Toggle(it.isEnabled, it.canChange),
            )
        )
    }
    if (state.isAirplaneModeOn) {
        add(
            SubmenuRow(
                key = AIRPLANE_KEY,
                title = context.getString(R.string.turn_off_airplane_mode),
                icon = icon(R.drawable.qs_airplane_icon_on),
                tileSpec = "airplane",
            )
        )
    }
    if (hasWifi && state.canScanWhileOff) {
        add(
            SubmenuRow(
                key = SCANNING_KEY,
                title = context.getString(R.string.qs_submenu_wifi_scanning),
                icon = icon(R.drawable.ic_info_outline),
            )
        )
    }
}

/** Leads to what the system suggests against a problem with the connection. */
private fun helpRow(key: String, title: String) =
    SubmenuRow(key = key, title = title, icon = icon(R.drawable.ic_info_outline))

private fun settingsButton(context: Context) =
    SubmenuTrailing.Button(
        icon = R.drawable.ic_settings_24dp,
        label = context.getString(R.string.accessibility_long_click_tile),
    )

private fun icon(@DrawableRes id: Int) = Icon.Resource(id, contentDescription = null)

internal const val WIFI_KEY = "wifi"
internal const val MOBILE_KEY = "mobile"
internal const val OTHER_MOBILE_KEY = "other_mobile"
internal const val FIVE_G_KEY = "5g"
internal const val ETHERNET_KEY = "ethernet"
internal const val SHARE_KEY = "share"
internal const val HOTSPOT_KEY = "hotspot"
internal const val AIRPLANE_KEY = "airplane"
internal const val SCANNING_KEY = "scanning"
internal const val WIFI_HELP_KEY = "wifi_help"
internal const val MOBILE_HELP_KEY = "mobile_help"

private const val MAX_LEVEL = 4
