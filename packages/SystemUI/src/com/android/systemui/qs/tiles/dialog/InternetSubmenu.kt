/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.tiles.dialog

import android.content.Context
import android.content.Intent
import android.net.Network
import android.net.NetworkCapabilities
import android.telephony.ServiceState
import android.telephony.SignalStrength
import android.telephony.SubscriptionManager.INVALID_SUBSCRIPTION_ID
import android.telephony.TelephonyDisplayInfo
import android.text.Html
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.android.internal.logging.UiEventLogger
import com.android.settings.flags.Flags as SettingsFlags
import com.android.settingslib.satellite.SatelliteDialogUtils.TYPE_IS_WIFI
import com.android.settingslib.satellite.SatelliteDialogUtils.mayStartSatelliteWarningDialog
import com.android.settingslib.wifi.WifiEnterpriseRestrictionUtils
import com.android.settingslib.wifi.WifiUtils
import com.android.systemui.Prefs
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.qs.submenu.Submenu
import com.android.systemui.qs.submenu.SubmenuHost
import com.android.systemui.qs.submenu.SubmenuQuestion
import com.android.systemui.qs.submenu.SubmenuRow
import com.android.systemui.qs.submenu.SubmenuSection
import com.android.systemui.qs.submenu.SubmenuTrailing
import com.android.systemui.qs.tiles.dialog.InternetDetailsContentManager.InternetDetailsEvent
import com.android.systemui.qs.tiles.dialog.shared.model.EntryState
import com.android.systemui.qs.tiles.dialog.ui.viewmodel.TroubleshootingViewModel
import com.android.systemui.res.R
import com.android.wifi.flags.Flags as WifiFlags
import com.android.wifitrackerlib.HotspotNetworkEntry
import com.android.wifitrackerlib.WifiEntry
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Wi-Fi, mobile data or both, with the data and the actions of the internet dialog of AOSP. All of
 * it comes from [InternetDetailsContentController], which only listens and scans while this is
 * active.
 */
class InternetSubmenu
@AssistedInject
constructor(
    @Assisted private val host: SubmenuHost,
    @Assisted private val page: InternetSubmenuPage,
    @Assisted(CAN_CONFIG_MOBILE_DATA) private val canConfigMobileData: Boolean,
    @Assisted(CAN_CONFIG_WIFI) private val canConfigWifi: Boolean,
    private val controller: InternetDetailsContentController,
    private val uiEventLogger: UiEventLogger,
    troubleshootingFactory: TroubleshootingViewModel.Factory,
    @Background private val backgroundDispatcher: CoroutineDispatcher,
) : Submenu {
    private var state by mutableStateOf<InternetSubmenuState?>(null)
    private val updates = Channel<Unit>(Channel.CONFLATED)
    private var scope: CoroutineScope? = null
    private var wifiJob: Job? = null
    private var networkJob: Job? = null

    override var question by mutableStateOf<SubmenuQuestion?>(null)
        private set

    @Volatile private var entries: List<WifiEntry> = emptyList()
    @Volatile private var isScanning = false
    private val troubleshooting =
        if (SettingsFlags.receiveTroubleshootingMessageOnInternetDialog()) {
            troubleshootingFactory.create()
        } else {
            null
        }
    private val hasFiveG by lazy { controller.isFivegSupported() }

    private val context: Context
        get() = host.dialog.context

    override val title: String
        get() = context.getString(page.title)

    override val toggle: SubmenuTrailing.Toggle?
        get() =
            state?.let { current ->
                when (page) {
                    InternetSubmenuPage.WIFI ->
                        SubmenuTrailing.Toggle(
                            current.isWifiEnabled,
                            canConfigWifi && current.canChangeWifi,
                        )
                    InternetSubmenuPage.MOBILE_DATA ->
                        SubmenuTrailing.Toggle(current.isMobileDataEnabled).takeIf {
                            canConfigMobileData && current.mobileNetworks.isNotEmpty()
                        }
                    InternetSubmenuPage.INTERNET -> null
                }
            }

    override val sections: List<SubmenuSection>
        get() = state?.let { internetSections(it, page, context) }.orEmpty()

    override val notice: String?
        get() = state?.let { internetNotice(it, page, context) }

    override fun onToggle(isChecked: Boolean) {
        if (page == InternetSubmenuPage.MOBILE_DATA) setMobileDataEnabled(isChecked)
        else setWifiEnabled(isChecked)
    }

    override fun onRowClick(row: SubmenuRow) {
        when (row.key) {
            MOBILE_KEY -> onMobileNetworkClick()
            OTHER_MOBILE_KEY -> controller.launchMobileNetworkSettings(host.view)
            HOTSPOT_KEY -> controller.launchHotspotSetting(host.view)
            SHARE_KEY -> {
                val connected = entries.find { controller.canShare(it) }
                if (controller.mayLaunchShareWifiSettings(connected, host.view)) {
                    uiEventLogger.log(InternetDetailsEvent.SHARE_WIFI_QS_BUTTON_CLICKED)
                }
            }
            AIRPLANE_KEY -> controller.setAirplaneModeDisabled()
            SCANNING_KEY -> controller.launchWifiScanningSetting(host.view)
            WIFI_HELP_KEY -> openWifiHelp()
            MOBILE_HELP_KEY ->
                openHelp(
                    troubleshooting?.getMobileTroubleshootingPageIntent(
                        controller.cachedDefaultDataSubId
                    )
                )
            else -> entries.find { it.key == row.key }?.let(::onNetworkClick)
        }
    }

    override fun onRowTrailingClick(row: SubmenuRow) {
        val current = state ?: return
        when (row.key) {
            WIFI_KEY -> setWifiEnabled(!current.isWifiEnabled)
            MOBILE_KEY -> setMobileDataEnabled(!current.isMobileDataEnabled)
            OTHER_MOBILE_KEY -> controller.launchMobileNetworkSettings(host.view)
            FIVE_G_KEY -> {
                controller.setFivegEnabled(current.isFiveGEnabled != true)
                requestUpdate()
            }
            HOTSPOT_KEY -> controller.setHotspotEnabled(current.hotspot?.isEnabled != true)
            else ->
                entries
                    .find { it.key == row.key }
                    ?.let { controller.launchWifiDetailsSetting(it.key, host.view) }
        }
    }

    override fun onAction() =
        host.startActivity(Intent(page.settings).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    override suspend fun activate(): Unit = coroutineScope {
        scope = this
        controller.setReportsAllWifiEntries(true)
        controller.onStart(callback, canConfigWifi, this)
        troubleshooting?.let {
            launch { it.activate() }
            launch { it.uiState.collect { requestUpdate() } }
        }
        try {
            requestUpdate()
            for (ignored in updates) {
                state = withContext(backgroundDispatcher) { readState() }
                // What is told by a callback can come a moment before the value itself.
                delay(SETTLE_MILLIS)
                state = withContext(backgroundDispatcher) { readState() }
            }
        } finally {
            scope = null
            controller.onStop()
        }
    }

    private fun openWifiHelp() {
        val entry = entries.find { it.hasHelp() } ?: return
        val networkId = entry.wifiConfiguration?.networkId ?: return
        openHelp(troubleshooting?.getWifiTroubleshootingPageIntent(entry.title, networkId))
    }

    private fun openHelp(intent: Intent?) {
        intent?.let { controller.startActivity(it, host.view) }
    }

    private fun WifiEntry.hasHelp(): Boolean =
        connectedState == WifiEntry.CONNECTED_STATE_CONNECTED && wifiConfiguration != null

    private fun requestUpdate() {
        updates.trySend(Unit)
    }

    private fun setWifiEnabled(isEnabled: Boolean) {
        val scope = scope ?: return
        if (wifiJob?.isActive == true) return
        wifiJob =
            mayStartSatelliteWarningDialog(context, scope, TYPE_IS_WIFI) { isAllowed ->
                if (isAllowed && controller.isWifiEnabled != isEnabled) {
                    controller.isWifiEnabled = isEnabled
                }
                requestUpdate()
            }
    }

    private fun onNetworkClick(entry: WifiEntry) {
        when {
            entry.connectedState != WifiEntry.CONNECTED_STATE_DISCONNECTED ->
                if (entry.canSignIn()) {
                    controller.launchSignIn(entry)
                } else if (!controller.isHsuCommercial()) {
                    controller.launchWifiDetailsSetting(entry.key, host.view)
                }
            WifiFlags.androidVWifiApi() &&
                entry.securityTypes.contains(WifiEntry.SECURITY_WEP) -> connectIfWepAllowed(entry)
            else -> connect(entry)
        }
    }

    private fun connectIfWepAllowed(entry: WifiEntry) {
        val scope = scope ?: return
        if (networkJob?.isActive == true) return
        networkJob =
            WifiUtils.checkWepAllowed(
                context,
                scope,
                entry.ssid.orEmpty(),
                WindowManager.LayoutParams.TYPE_KEYGUARD_DIALOG,
                { controller.startActivityForDialog(it) },
                { connect(entry) },
            )
    }

    /** Connects to [entry], and asks for its password if that isn't known. */
    private fun connect(entry: WifiEntry) {
        if (entry.shouldEditBeforeConnect()) {
            controller.startActivityForDialog(
                WifiUtils.getWifiDialogIntent(entry.key, /* connectForCaller= */ true)
                    .addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                    )
            )
        } else if (entry.canConnect()) {
            controller.connect(entry)
        } else if (entry.isSaved) {
            controller.launchWifiDetailsSetting(entry.key, host.view)
        }
    }

    private fun onMobileNetworkClick() {
        val otherSubId = controller.getActiveAutoSwitchNonDdsSubId()
        if (otherSubId != INVALID_SUBSCRIPTION_ID) {
            ask(
                title = context.getString(R.string.auto_data_switch_disable_title, carrierName()),
                message = context.getString(R.string.auto_data_switch_disable_message),
                cancel = R.string.auto_data_switch_dialog_negative_button,
                confirm = R.string.auto_data_switch_dialog_positive_button,
            ) {
                controller.setAutoDataSwitchMobileDataPolicy(otherSubId, /* enable= */ false)
                requestUpdate()
            }
        }
        controller.connectCarrierNetwork()
    }

    private fun setMobileDataEnabled(isEnabled: Boolean) {
        val isFirstTimeOff =
            !isEnabled &&
                !Prefs.getBoolean(context, Prefs.Key.QS_HAS_TURNED_OFF_MOBILE_DATA, false)
        if (!isFirstTimeOff) {
            applyMobileDataEnabled(isEnabled)
            return
        }
        val isInService = controller.isVoiceStateInService(controller.cachedDefaultDataSubId)
        ask(
            title = context.getString(R.string.mobile_data_disable_title),
            message =
                context.getString(
                    R.string.mobile_data_disable_message,
                    if (isInService) carrierName() else defaultCarrierName(),
                ),
            cancel = android.R.string.cancel,
            confirm = com.android.internal.R.string.alert_windows_notification_turn_off_action,
        ) {
            applyMobileDataEnabled(false)
            Prefs.putBoolean(context, Prefs.Key.QS_HAS_TURNED_OFF_MOBILE_DATA, true)
        }
    }

    private fun applyMobileDataEnabled(isEnabled: Boolean) {
        controller.setMobileDataEnabled(
            context,
            controller.cachedDefaultDataSubId,
            isEnabled,
            /* disableOtherSubscriptions= */ false,
        )
        requestUpdate()
    }

    private fun carrierName(): CharSequence =
        controller.getMobileNetworkTitle(controller.cachedDefaultDataSubId).ifEmpty {
            defaultCarrierName()
        }

    private fun defaultCarrierName(): String =
        context.getString(R.string.mobile_data_disable_message_default_carrier)

    private fun ask(
        title: String,
        message: String,
        cancel: Int,
        confirm: Int,
        onConfirm: () -> Unit,
    ) {
        question =
            SubmenuQuestion(
                title = title,
                message = message,
                cancel = context.getString(cancel),
                confirm = context.getString(confirm),
                onCancel = { question = null },
                onConfirm = {
                    question = null
                    onConfirm()
                },
            )
    }

    private fun readState(): InternetSubmenuState {
        val help = troubleshooting?.uiState?.value
        val isLocked = controller.isDeviceLocked || controller.isHeadlessSystemUser
        val isWifiEnabled = controller.isWifiEnabled
        val networks =
            if (canConfigWifi && isWifiEnabled && !isLocked) entries.map { it.toNetwork() }
            else emptyList()
        return InternetSubmenuState(
            isLocked = isLocked,
            canConfigWifi = canConfigWifi,
            canChangeWifi = WifiEnterpriseRestrictionUtils.isChangeWifiStateAllowed(context),
            isWifiEnabled = isWifiEnabled,
            canScanWhileOff = !isLocked && !isWifiEnabled && controller.isWifiScanEnabled(),
            networks = networks,
            wifiStatus = controller.getSubtitleText(isScanning)?.toString(),
            isScanning = isScanning,
            wifiHelp = help?.wifiState?.titleIfVisible(),
            canShareWifi = networks.any { it.canShare },
            hasEthernet = controller.hasEthernet(),
            isAirplaneModeOn = controller.isAirplaneModeEnabled,
            canConfigMobileData = canConfigMobileData,
            isMobileDataEnabled = controller.isMobileDataEnabled,
            mobileNetworks = readMobileNetworks(isWifiEnabled),
            mobileHelp = help?.mobileState?.titleIfVisible(),
            isFiveGEnabled = if (hasFiveG) controller.isFivegEnabled() else null,
            hotspot = if (controller.isHotspotAvailable()) readHotspot() else null,
        )
    }

    private fun WifiEntry.toNetwork() =
        WifiNetwork(
            key = key,
            name = title,
            summary = plainText(getSummary(/* concise= */ false)),
            // The phone or tablet that shares its connection has an icon for what it is.
            level = level.coerceIn(0, 4).takeIf { this !is HotspotNetworkEntry },
            icon = controller.getWifiDrawable(this)?.let { Icon.Loaded(it, null) },
            isConnected = connectedState != WifiEntry.CONNECTED_STATE_DISCONNECTED,
            isSaved = isSaved,
            isSecured =
                security != WifiEntry.SECURITY_NONE && security != WifiEntry.SECURITY_OWE,
            isEnabled = canConnect() || canDisconnect() || isSaved,
            canShare = controller.canShare(this),
            hasHelp = hasHelp(),
        )

    private fun EntryState.titleIfVisible(): String? =
        (this as? EntryState.Data)?.takeIf { it.isVisible }?.title

    private fun InternetDetailsContentController.canShare(entry: WifiEntry): Boolean =
        entry.connectedState == WifiEntry.CONNECTED_STATE_CONNECTED &&
            getConfiguratorQrCodeGeneratorIntentOrNull(entry) != null

    /** The SIM for mobile data, and the other one while that stands in for it. */
    private fun readMobileNetworks(isWifiEnabled: Boolean): List<MobileNetwork> {
        val satellite = controller.currentSatelliteState
        if (satellite != InternetDetailsContentController.SATELLITE_NOT_STARTED) {
            val isConnected = satellite == InternetDetailsContentController.SATELLITE_CONNECTED
            return listOf(
                MobileNetwork(
                    name = context.getString(R.string.satellite_network_title_text),
                    summary =
                        if (isConnected) context.getString(R.string.mobile_data_connection_active)
                        else null,
                    icon =
                        Icon.Resource(
                            if (isConnected) R.drawable.ic_satellite_connected_2
                            else R.drawable.ic_satellite_not_connected,
                            null,
                        ),
                    isConnected = isConnected,
                    isSatellite = true,
                )
            )
        }
        val isCarrierWifi = controller.isCarrierNetworkActive()
        if (!controller.hasActiveSubIdOnDds() && !(isWifiEnabled && isCarrierWifi)) {
            return emptyList()
        }
        val defaultSubId = controller.cachedDefaultDataSubId
        val otherSubId = controller.getActiveAutoSwitchNonDdsSubId()
        val activeSubId = controller.getActiveDataSubId()
        val hasOther = otherSubId != INVALID_SUBSCRIPTION_ID
        val shownSubId =
            if (activeSubId != INVALID_SUBSCRIPTION_ID && !hasOther) activeSubId else defaultSubId
        val isConnected = controller.activeNetworkIsCellular() || isCarrierWifi
        return buildList {
            add(mobileNetwork(defaultSubId, shownSubId, isConnected && !hasOther))
            if (hasOther) add(mobileNetwork(otherSubId, otherSubId, isConnected = true))
        }
    }

    private fun mobileNetwork(nameSubId: Int, subId: Int, isConnected: Boolean) =
        MobileNetwork(
            name = controller.getMobileNetworkTitle(nameSubId).toString(),
            summary = plainText(controller.getMobileNetworkSummary(subId)),
            icon = Icon.Loaded(controller.getSignalStrengthDrawable(subId), null),
            isConnected = isConnected,
        )

    private fun readHotspot(): Hotspot {
        val isEnabled = controller.isHotspotEnabled()
        val isStarting = controller.isHotspotTransient()
        val isDataSaverOn = controller.isDataSaverEnabled()
        val devices = controller.getHotspotNumDevices()
        return Hotspot(
            name =
                controller.wifiManager?.softApConfiguration?.ssid
                    ?: context.getString(R.string.quick_settings_hotspot_label),
            summary =
                when {
                    isDataSaverOn ->
                        context.getString(
                            R.string.quick_settings_hotspot_secondary_label_data_saver_enabled
                        )
                    isStarting ->
                        context.getString(R.string.quick_settings_hotspot_secondary_label_transient)
                    isEnabled && devices > 0 ->
                        context.resources.getQuantityString(
                            R.plurals.quick_settings_internet_hotspot_summary_num_devices,
                            devices,
                            devices,
                        )
                    isEnabled -> context.getString(R.string.switch_bar_on)
                    else -> context.getString(R.string.switch_bar_off)
                },
            isEnabled = isEnabled,
            canChange = !isDataSaverOn && !isStarting,
        )
    }

    private fun plainText(html: String?): String? =
        html
            ?.takeIf { it.isNotEmpty() }
            ?.let { Html.fromHtml(it, Html.FROM_HTML_MODE_LEGACY).toString() }

    private val callback =
        object : InternetDetailsContentController.InternetDialogCallback {
            override fun onRefreshCarrierInfo() = requestUpdate()

            override fun onSimStateChanged() = requestUpdate()

            override fun onCapabilitiesChanged(
                network: Network?,
                networkCapabilities: NetworkCapabilities?,
            ) = requestUpdate()

            override fun onLost(network: Network) = requestUpdate()

            override fun onSubscriptionsChanged(defaultDataSubId: Int) = requestUpdate()

            override fun onServiceStateChanged(serviceState: ServiceState?) = requestUpdate()

            override fun onDataConnectionStateChanged(state: Int, networkType: Int) =
                requestUpdate()

            override fun onSignalStrengthsChanged(signalStrength: SignalStrength?) =
                requestUpdate()

            override fun onUserMobileDataStateChanged(enabled: Boolean) = requestUpdate()

            override fun onDisplayInfoChanged(telephonyDisplayInfo: TelephonyDisplayInfo?) =
                requestUpdate()

            override fun onCarrierNetworkChange(active: Boolean) = requestUpdate()

            override fun dismissDialog() = host.dismiss()

            override fun onAccessPointsChanged(
                wifiEntries: MutableList<WifiEntry>?,
                connectedEntry: WifiEntry?,
                hasMoreWifiEntries: Boolean,
            ) {
                entries = listOfNotNull(connectedEntry) + wifiEntries.orEmpty()
                requestUpdate()
            }

            override fun onWifiScan(isScan: Boolean) {
                isScanning = isScan
                requestUpdate()
            }

            override fun onSatelliteNetworkStateChanged(state: Int) = requestUpdate()

            override fun onHotspotChanged() = requestUpdate()
        }

    @AssistedFactory
    interface Factory {
        fun create(
            host: SubmenuHost,
            page: InternetSubmenuPage,
            @Assisted(CAN_CONFIG_MOBILE_DATA) canConfigMobileData: Boolean,
            @Assisted(CAN_CONFIG_WIFI) canConfigWifi: Boolean,
        ): InternetSubmenu
    }

    private companion object {
        const val CAN_CONFIG_MOBILE_DATA = "can_config_mobile_data"
        const val CAN_CONFIG_WIFI = "can_config_wifi"
        const val SETTLE_MILLIS = 300L
    }
}
