/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.submenu

import android.companion.virtualdevice.flags.Flags
import android.content.Context
import android.content.Intent
import android.database.DataSetObserver
import android.media.MediaRouter
import android.provider.Settings
import android.view.LayoutInflater
import android.widget.ListView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.android.internal.R as InternalR
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.qs.tiles.dialog.CastDetailsViewModel
import com.android.systemui.res.R
import kotlin.math.roundToInt
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.collectLatest

/**
 * The devices to cast to, or the one in use. What finds the devices is the list of the cast dialog,
 * which is never shown here: only its adapter is read.
 */
internal class CastSubmenu(
    private val host: SubmenuHost,
    private val details: CastDetailsViewModel,
) : Submenu {
    private var devices by mutableStateOf(emptyList<CastDeviceRow>())
    private var list: ListView? = null
    /** Set while something is cast. */
    private var connection by mutableStateOf<CastConnection?>(null)
    private var connectedRoute: MediaRouter.RouteInfo? = null
    /** Goes up when a device was picked or is gone. */
    private var changes by mutableIntStateOf(0)

    private val context: Context
        get() = host.dialog.context

    override val title: String
        get() = context.getString(R.string.quick_settings_cast_title)

    override val sections: List<SubmenuSection>
        get() =
            connection?.let { castConnectionSections(it, context) }
                ?: castDeviceSections(devices, context)

    override val notice: String?
        get() =
            context.getString(R.string.quick_settings_cast_detail_subtitle).takeIf {
                connection == null && devices.isEmpty()
            }

    override val footer: String?
        get() =
            context.getString(InternalR.string.media_route_chooser_consent_description).takeIf {
                connection == null && Flags.supportSingleAppMirroring()
            }

    override fun onRowClick(row: SubmenuRow) {
        if (row.key == DISCONNECT_KEY) {
            details.createControllerContentManager().onDisconnectButtonClick()
            changes++
            return
        }
        val list = list ?: return
        val index = devices.indexOfFirst { it.key == row.key }
        if (index in 0 until list.adapter.count) {
            list.performItemClick(/* view= */ null, index, list.adapter.getItemId(index))
            changes++
        }
    }

    override fun onRowSlide(row: SubmenuRow, value: Float, isFinished: Boolean) {
        val volume = value.roundToInt()
        if (connection?.volume == volume) return
        connection = connection?.copy(volume = volume)
        connectedRoute?.requestSetVolume(volume)
    }

    override fun onAction() = host.startActivity(Intent(Settings.ACTION_CAST_SETTINGS))

    override suspend fun activate() {
        // The key of the details only flips, and is the same again after two reports of a change.
        snapshotFlow { details.viewUpdateKey to changes }
            .collectLatest {
                if (details.shouldShowChooserDialog()) {
                    connection = null
                    watchDevices()
                } else {
                    watchConnection()
                }
            }
    }

    /** Looks for devices until it is cancelled. */
    private suspend fun watchDevices() {
        val view =
            LayoutInflater.from(context)
                .inflate(InternalR.layout.media_route_chooser_dialog, /* root= */ null)
        val finder = details.createChooserContentManager()
        finder.bindViews(view)
        val list = view.requireViewById<ListView>(InternalR.id.media_route_list)
        // It tells each step of a change, all of them before the next frame.
        val observer =
            object : DataSetObserver() {
                override fun onChanged() {
                    devices = list.readDevices()
                }
            }
        list.adapter.registerDataSetObserver(observer)
        this.list = list
        finder.onAttachedToWindow()
        try {
            awaitCancellation()
        } finally {
            finder.onDetachedFromWindow()
            list.adapter.unregisterDataSetObserver(observer)
            this.list = null
            devices = emptyList()
        }
    }

    /** Follows the name and the volume of the device in use until it is cancelled. */
    private suspend fun watchConnection() {
        // The same one that the cast dialog has, there is only one for the whole process.
        val router = context.getSystemService(MediaRouter::class.java) ?: return
        val route = router.selectedRoute
        fun update() {
            // Then the list of devices takes its place.
            if (!route.isSelected || route.isDefault) changes++
            else connection = route.toConnection()
        }
        val callback =
            object : MediaRouter.SimpleCallback() {
                override fun onRouteUnselected(
                    router: MediaRouter,
                    type: Int,
                    info: MediaRouter.RouteInfo,
                ) = update()

                override fun onRouteChanged(router: MediaRouter, info: MediaRouter.RouteInfo) =
                    update()

                override fun onRouteVolumeChanged(
                    router: MediaRouter,
                    info: MediaRouter.RouteInfo,
                ) {
                    if (info == route) update()
                }
            }
        connectedRoute = route
        router.addCallback(0, callback, MediaRouter.CALLBACK_FLAG_UNFILTERED_EVENTS)
        try {
            update()
            awaitCancellation()
        } finally {
            router.removeCallback(callback)
            connectedRoute = null
        }
    }

    private fun MediaRouter.RouteInfo.toConnection() =
        CastConnection(
            name = name?.toString().orEmpty(),
            isConnecting = isConnecting,
            volume =
                volume.takeIf {
                    volumeMax > 0 &&
                        volumeHandling == MediaRouter.RouteInfo.PLAYBACK_VOLUME_VARIABLE
                },
            maxVolume = volumeMax,
        )

    private fun ListView.readDevices(): List<CastDeviceRow> =
        List(adapter.count) { index ->
            val route = adapter.getItem(index) as MediaRouter.RouteInfo
            CastDeviceRow(
                // Two devices can have the same name.
                key = "$index/${route.name}",
                name = route.name?.toString().orEmpty(),
                description = route.description?.toString(),
                isEnabled = route.isEnabled,
            )
        }
}

internal data class CastConnection(
    val name: String,
    val isConnecting: Boolean = false,
    /** Null where the device doesn't let others change it. */
    val volume: Int? = null,
    val maxVolume: Int = 0,
)

internal data class CastDeviceRow(
    val key: String,
    val name: String,
    val description: String? = null,
    val isEnabled: Boolean = true,
)

internal fun castDeviceSections(
    devices: List<CastDeviceRow>,
    context: Context,
): List<SubmenuSection> =
    listOf(
        SubmenuSection(
            key = "devices",
            rows =
                devices.map {
                    SubmenuRow(
                        key = it.key,
                        title = it.name.ifEmpty { unnamedDevice(context) },
                        summary = it.description,
                        icon = Icon.Resource(R.drawable.ic_cast, contentDescription = null),
                        tileSpec = CAST_TILE,
                        isEnabled = it.isEnabled,
                    )
                },
            title = context.getString(R.string.qs_submenu_nearby_devices),
            // The search goes on for as long as the list is open.
            isLoading = true,
        )
    )

internal fun castConnectionSections(
    connection: CastConnection,
    context: Context,
): List<SubmenuSection> {
    val device =
        SubmenuRow(
            key = "device",
            title = connection.name.ifEmpty { unnamedDevice(context) },
            summary =
                context.getString(
                    if (connection.isConnecting) R.string.quick_settings_connecting
                    else R.string.quick_settings_casting
                ),
            icon = Icon.Resource(R.drawable.ic_cast_connected, contentDescription = null),
            tileSpec = CAST_TILE,
            isActive = true,
            isClickable = false,
        )
    val disconnect =
        SubmenuRow(
            key = DISCONNECT_KEY,
            title = context.getString(R.string.quick_settings_cast_disconnect),
            icon = Icon.Resource(R.drawable.ic_close, contentDescription = null),
        )
    val volume =
        connection.volume?.let {
            SubmenuRow(
                key = "volume",
                title = "",
                slider =
                    SubmenuSlider(
                        value = it.toFloat(),
                        range = 0f..connection.maxVolume.toFloat(),
                        label = context.getString(R.string.qs_submenu_device_volume),
                        icon = Icon.Resource(R.drawable.ic_volume_media, contentDescription = null),
                    ),
            )
        }
    return listOf(SubmenuSection("connection", listOfNotNull(device, volume, disconnect)))
}

private fun unnamedDevice(context: Context) =
    context.getString(R.string.quick_settings_cast_device_default_name)

internal const val DISCONNECT_KEY = "disconnect"
private const val CAST_TILE = "cast"
