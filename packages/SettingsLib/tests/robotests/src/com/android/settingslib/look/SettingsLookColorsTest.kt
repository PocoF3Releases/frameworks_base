/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.look

import com.google.common.truth.Truth.assertThat
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SettingsLookColorsTest {

    // The class is internal to its library, so this looks at it as the system does.
    private fun tableOf(colors: Map<Int, Int>): ByteArray {
        val table = Class.forName("com.android.settingslib.look.ColorTable")
        return table
            .getMethod("create", Map::class.java)
            .invoke(table.getField("INSTANCE").get(null), colors) as ByteArray
    }

    @Test
    fun table_hasItsSizeAndOnePackage() {
        val table = tableOf(mapOf(0x01060060 to 0xFF112233.toInt(), 0x0106009e to -1))

        val header = ByteBuffer.wrap(table).order(ByteOrder.LITTLE_ENDIAN)
        assertThat(header.short.toInt()).isEqualTo(2)
        assertThat(header.short.toInt()).isEqualTo(12)
        assertThat(header.int).isEqualTo(table.size)
        assertThat(header.int).isEqualTo(1)
    }

    @Test
    fun table_endsWithTheLastColor() {
        val table = tableOf(mapOf(0x0106009e to 0xFF445566.toInt(), 0x01060060 to -1))

        val last = ByteBuffer.wrap(table).order(ByteOrder.LITTLE_ENDIAN).getInt(table.size - 4)
        assertThat(last).isEqualTo(0xFF445566.toInt())
    }
}
