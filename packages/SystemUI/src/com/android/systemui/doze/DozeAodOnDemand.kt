/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.doze

import android.app.AlarmManager
import android.hardware.display.AmbientDisplayConfiguration
import android.os.Handler
import android.text.format.DateUtils
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.doze.DozeMachine.State
import com.android.systemui.doze.dagger.DozeScope
import com.android.systemui.settings.UserTracker
import com.android.systemui.statusbar.policy.BatteryController
import com.android.systemui.util.AlarmTimeout
import com.android.systemui.util.settings.SecureSettings
import java.io.PrintWriter
import javax.inject.Inject

/** When the always-on display is there. The stored value is the setting for it. */
enum class AodShowMode(val value: Int) {
    ALWAYS(0),
    /** For a moment after a tap, a lift or a notification. */
    TAP(1),
    /** For a moment after a notification only. */
    NOTIFICATIONS(2);

    companion object {
        const val SETTING = "doze_always_on_show_mode"

        fun of(value: Int): AodShowMode = entries.firstOrNull { it.value == value } ?: ALWAYS
    }
}

/**
 * Turns the always-on display off after a moment, and on again when it is asked for.
 *
 * It only moves between [State.DOZE_AOD] and [State.DOZE], as [DozeSuppressor] does too, and the
 * machine still has the last word. The sensors keep listening in [State.DOZE], so nothing that wakes
 * the phone gets lost. A notification pulses as before, and [State.DOZE_PULSE_DONE] leads to
 * [State.DOZE_AOD], where the time starts.
 */
@DozeScope
class DozeAodOnDemand
@Inject
constructor(
    @Main handler: Handler,
    alarmManager: AlarmManager,
    private val dozeHost: DozeHost,
    private val config: AmbientDisplayConfiguration,
    private val userTracker: UserTracker,
    private val secureSettings: SecureSettings,
    private val dozeLog: DozeLog,
    private val batteryController: BatteryController,
) : DozeMachine.Part {
    // An alarm, as the processor can sleep while the always-on display is there.
    private val timeout = AlarmTimeout(alarmManager, ::onTimeout, TAG, handler)
    private lateinit var machine: DozeMachine
    private var isPluggedIn = false

    private val batteryCallback =
        object : BatteryController.BatteryStateChangeCallback {
            override fun onBatteryLevelChanged(level: Int, pluggedIn: Boolean, charging: Boolean) {
                if (isPluggedIn == pluggedIn) return
                isPluggedIn = pluggedIn
                onPluggedInChanged()
            }
        }

    override fun setDozeMachine(dozeMachine: DozeMachine) {
        machine = dozeMachine
    }

    override fun transitionTo(oldState: State, newState: State) {
        when (newState) {
            State.INITIALIZED -> {
                timeout.cancel()
                isPluggedIn = batteryController.isPluggedIn
                batteryController.addCallback(batteryCallback)
            }
            State.DOZE_AOD ->
                if (mode() == AodShowMode.ALWAYS || staysForCharger()) {
                    timeout.cancel()
                } else {
                    // Being covered for a moment does not make it stay longer.
                    val wasShown =
                        oldState == State.DOZE_AOD_PAUSING || oldState == State.DOZE_AOD_PAUSED
                    timeout.schedule(
                        showMillis(),
                        if (wasShown) AlarmTimeout.MODE_IGNORE_IF_SCHEDULED
                        else AlarmTimeout.MODE_RESCHEDULE_IF_SCHEDULED,
                    )
                }
            State.FINISH -> release()
            State.DOZE_AOD_PAUSING,
            State.DOZE_AOD_PAUSED -> {}
            else -> timeout.cancel()
        }
    }

    override fun destroy() = release()

    private fun release() {
        timeout.cancel()
        batteryController.removeCallback(batteryCallback)
    }

    /** Whether the always-on display is enabled, but not there all the time. */
    fun isEnabled(): Boolean =
        mode() != AodShowMode.ALWAYS && config.alwaysOnEnabled(userTracker.userId)

    /**
     * Shows the always-on display for a tap or a lift, instead of the lock screen.
     *
     * @return false if it does not, and the phone should wake up as usual: in another mode, when it
     *   is there already, or while something keeps it off
     */
    fun show(): Boolean {
        if (mode() != AodShowMode.TAP || !isEnabled()) return false
        if (isKeptOff()) return false
        if (machine.state != State.DOZE) return false
        dozeLog.d("Showing AOD on demand")
        machine.requestState(State.DOZE_AOD)
        return true
    }

    private fun isKeptOff() = dozeHost.isPowerSaveActive || dozeHost.isAlwaysOnSuppressed

    /** Comes on with the charger, and starts the usual time without it. */
    private fun onPluggedInChanged() {
        if (!isEnabled() || !isShownWhileCharging()) return
        when (machine.state) {
            State.DOZE ->
                if (isPluggedIn && !isKeptOff()) {
                    dozeLog.d("Showing AOD for the charger")
                    machine.requestState(State.DOZE_AOD)
                }
            State.DOZE_AOD,
            State.DOZE_AOD_PAUSING,
            State.DOZE_AOD_PAUSED ->
                if (isPluggedIn) {
                    timeout.cancel()
                } else {
                    timeout.schedule(showMillis(), AlarmTimeout.MODE_RESCHEDULE_IF_SCHEDULED)
                }
            else -> {}
        }
    }

    private fun staysForCharger() = isPluggedIn && isShownWhileCharging()

    private fun isShownWhileCharging(): Boolean =
        secureSettings.getIntForUser(SHOW_CHARGING, 0, userTracker.userId) != 0

    private fun onTimeout() {
        when (machine.state) {
            State.DOZE_AOD,
            State.DOZE_AOD_PAUSING,
            State.DOZE_AOD_PAUSED -> {
                dozeLog.d("AOD on demand timed out")
                machine.requestState(State.DOZE)
            }
            else -> {}
        }
    }

    private fun showMillis(): Long =
        secureSettings
            .getIntForUser(SHOW_TIME, DEFAULT_SHOW_SECONDS, userTracker.userId)
            .coerceIn(SHOW_SECONDS) * DateUtils.SECOND_IN_MILLIS

    private fun mode(): AodShowMode =
        AodShowMode.of(
            secureSettings.getIntForUser(
                AodShowMode.SETTING,
                AodShowMode.ALWAYS.value,
                userTracker.userId,
            )
        )

    override fun dump(pw: PrintWriter) {
        pw.println("DozeAodOnDemand mode=${mode()} isScheduled=${timeout.isScheduled}")
    }

    companion object {
        private const val TAG = "DozeAodOnDemand"

        /** The setting that shows it all the time while the phone is on the charger. */
        const val SHOW_CHARGING = "doze_always_on_show_charging"

        /** The setting for how long it stays, in seconds. */
        const val SHOW_TIME = "doze_always_on_show_time"
        private const val DEFAULT_SHOW_SECONDS = 10
        private val SHOW_SECONDS = 5..60
    }
}
