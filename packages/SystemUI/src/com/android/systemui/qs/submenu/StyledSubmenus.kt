/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.submenu

import android.content.Context
import android.graphics.RectF
import android.os.Bundle
import android.util.DisplayMetrics
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
import android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
import android.view.WindowManager
import com.android.systemui.accessibility.hearingaid.HearingDevicesDialogDelegate
import com.android.systemui.animation.Expandable
import com.android.systemui.animation.back.BackAnimationSpec
import com.android.systemui.bluetooth.ui.viewModel.BluetoothDetailsContentViewModel
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.flashlight.ui.viewmodel.FlashlightSliderViewModel
import com.android.systemui.plugins.ActivityStarter
import com.android.systemui.qs.panels.data.repository.AxQsSettingsRepository
import com.android.systemui.qs.shared.style.LiquidGlassShade
import com.android.systemui.qs.tiles.dialog.CastDetailsViewModel
import com.android.systemui.qs.tiles.dialog.InternetSubmenu
import com.android.systemui.qs.tiles.dialog.InternetSubmenuPage
import com.android.systemui.res.R
import com.android.systemui.shade.domain.interactor.ShadeDialogContextInteractor
import com.android.systemui.statusbar.BlurUtils
import com.android.systemui.statusbar.phone.DialogDelegate
import com.android.systemui.statusbar.phone.SystemUIDialog
import com.android.systemui.statusbar.phone.SystemUIDialogFactory
import com.android.systemui.statusbar.phone.create
import com.android.systemui.statusbar.policy.ui.dialog.viewmodel.ModesDialogViewModel
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Shows the submenus of the Quick Settings tiles in the look of the style that the panel has. They
 * take the place of the dialogs of AOSP, where those are about to open, so that everything before
 * that stays the same: the lock screen, the restrictions of an admin and the satellite warning.
 *
 * To be called on the main thread. What is asked for while the style has no submenus of its own is
 * not shown, and the caller opens the dialog of AOSP.
 */
@SysUISingleton
class StyledSubmenus
@Inject
constructor(
    private val settingsRepository: AxQsSettingsRepository,
    private val dialogFactory: SystemUIDialogFactory,
    private val shadeDialogContextInteractor: ShadeDialogContextInteractor,
    private val blurUtils: BlurUtils,
    private val activityStarter: ActivityStarter,
    private val internetFactory: InternetSubmenu.Factory,
    private val bluetoothFactory: BluetoothSubmenu.Factory,
    private val hotspotFactory: HotspotSubmenu.Factory,
    @Application private val applicationScope: CoroutineScope,
    @Main private val mainContext: CoroutineContext,
) {
    private var current: SystemUIDialog? = null
    private var lastUpdates: Job? = null

    /** Whether the panel has a style with submenus, for what has to be known before. */
    val isAvailable: Boolean
        get() = settingsRepository.style.value?.hasSubmenus == true

    /** Returns whether it is shown, as all others do. */
    fun showInternet(
        page: InternetSubmenuPage,
        canConfigMobileData: Boolean,
        canConfigWifi: Boolean,
        expandable: Expandable?,
    ): Boolean =
        show(expandable) { internetFactory.create(it, page, canConfigMobileData, canConfigWifi) } !=
            null

    fun showBluetooth(
        viewModel: BluetoothDetailsContentViewModel,
        expandable: Expandable?,
    ): Boolean = show(expandable) { bluetoothFactory.create(it, viewModel) } != null

    fun showCast(viewModel: () -> CastDetailsViewModel, expandable: Expandable?): Boolean =
        show(expandable) { CastSubmenu(it, viewModel()) } != null

    /** Returns the dialog, as the modes open their settings from it, or null if none is shown. */
    fun showModes(
        viewModel: ModesDialogViewModel,
        expandable: Expandable?,
        onSettings: (SystemUIDialog) -> Unit,
        onStopped: () -> Unit,
    ): SystemUIDialog? =
        show(expandable, onStopped) { ModesSubmenu(it, viewModel) { onSettings(it.dialog) } }

    /** Returns the dialog as [showModes] does. */
    fun showFlashlight(
        sliderFactory: FlashlightSliderViewModel.Factory,
        expandable: Expandable?,
        onStopped: () -> Unit,
    ): SystemUIDialog? =
        show(expandable, onStopped) { FlashlightSubmenu(it, sliderFactory.create()) }

    fun showHotspot(expandable: Expandable?): Boolean =
        show(expandable) { hotspotFactory.create(it) } != null

    fun showHearingDevices(
        controls: () -> HearingDevicesDialogDelegate,
        expandable: Expandable?,
    ): Boolean = show(expandable) { HearingDevicesSubmenu(it, controls()) } != null

    private fun show(
        expandable: Expandable?,
        onStopped: () -> Unit = {},
        build: (SubmenuHost) -> Submenu,
    ): SystemUIDialog? {
        val style = settingsRepository.style.value?.takeIf { it.hasSubmenus } ?: return null
        current?.dismiss()
        val origin = expandable?.boundsOnScreen()
        val shadeContext = shadeDialogContextInteractor.context
        val context: Context =
            if (style.hasDarkSubmenus) LiquidGlassShade.keptDarkContext(shadeContext)
            else shadeContext
        val host = SubmenuHost(activityStarter)
        val submenu = build(host)
        val dialog =
            dialogFactory.create(
                context = context,
                theme = R.style.Theme_SystemUI_Dialog_Submenu,
                refreshBackgroundOnThemeChange = false,
                dialogDelegate = SubmenuDelegate(submenu, onStopped),
            ) {
                SubmenuScreen(
                    submenu = submenu,
                    look = rememberSubmenuLook(style),
                    blurUtils = blurUtils,
                    origin = origin,
                    onClosed = it::dismiss,
                )
            }
        host.dialog = dialog
        current = dialog
        dialog.show()
        return dialog
    }

    private inner class SubmenuDelegate(
        private val submenu: Submenu,
        private val onStopped: () -> Unit,
    ) : DialogDelegate<SystemUIDialog> {
        private var job: Job? = null

        override fun onCreate(dialog: SystemUIDialog, savedInstanceState: Bundle?) {
            dialog.window?.apply {
                setDecorFitsSystemWindows(false)
                attributes =
                    attributes.apply {
                        fitInsetsTypes = 0
                        layoutInDisplayCutoutMode =
                            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    }
                isNavigationBarContrastEnforced = false
                insetsController?.setSystemBarsAppearance(
                    0,
                    APPEARANCE_LIGHT_STATUS_BARS or APPEARANCE_LIGHT_NAVIGATION_BARS,
                )
                // The blur of all dialogs would be a second one on top of the one of the submenu.
                decorView.setTagInternal(com.android.internal.R.id.ax_dialog_blur_owned, true)
            }
        }

        override fun onStart(dialog: SystemUIDialog) {
            // They can share what they listen with, which is only free once the last one ended.
            val last = lastUpdates
            job =
                applicationScope.launch(mainContext) {
                    last?.join()
                    submenu.activate()
                }
            lastUpdates = job
        }

        override fun onStop(dialog: SystemUIDialog) {
            job?.cancel()
            job = null
            if (current === dialog) current = null
            onStopped()
        }

        override fun getWidth(dialog: SystemUIDialog): Int = MATCH_PARENT

        override fun getHeight(dialog: SystemUIDialog): Int = MATCH_PARENT

        override fun shouldDismissOnShadeCollapse(dialog: SystemUIDialog): Boolean = true

        // The screen moves the card itself, and the window is as large as the display.
        override fun getBackAnimationSpec(
            displayMetricsProvider: () -> DisplayMetrics
        ): BackAnimationSpec = BackAnimationSpec { _, _, result ->
            result.translateX = 0f
            result.translateY = 0f
            result.scale = 1f
        }
    }
}

/** Where the tile is on the screen, without hiding it as an animation of AOSP would. */
private fun Expandable.boundsOnScreen(): RectF? =
    dialogTransitionController()?.createTransitionController()?.createAnimatorState()?.let {
        RectF(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat())
    }
