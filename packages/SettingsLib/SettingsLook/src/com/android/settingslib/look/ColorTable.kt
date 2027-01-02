/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.look

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Writes a resource table (see ResourceTypes.h) that gives colors of the package "android" another
 * value. A ResourcesLoader puts it in front of the resources of one activity.
 */
internal object ColorTable {
    private const val PACKAGE = "android"
    private const val PACKAGE_ID = 1

    private const val TYPE_STRINGS = 0x0001
    private const val TYPE_TABLE = 0x0002
    private const val TYPE_PACKAGE = 0x0200
    private const val TYPE_TYPE = 0x0201
    private const val TYPE_SPEC = 0x0202

    private const val STRINGS_HEADER = 28
    private const val TABLE_HEADER = 12
    private const val PACKAGE_HEADER = 288
    private const val SPEC_HEADER = 16
    private const val CONFIG_SIZE = 64
    private const val UI_MODE_OFFSET = 29
    private const val NIGHT_YES: Byte = 0x20
    private const val TYPE_HEADER = 20 + CONFIG_SIZE
    private const val NAME_BYTES = 256
    private const val ENTRY_SIZE = 16

    private const val FLAG_UTF8 = 0x100
    private const val FLAG_PUBLIC = 0x40000000
    private const val FLAG_ENTRY_PUBLIC = 2
    private const val NO_ENTRY = -1
    private const val VALUE_COLOR = 0x1c

    /** The table for [colors], from the id of a resource to its color. All have the same type. */
    fun create(colors: Map<Int, Int>): ByteArray {
        val type = typeOf(colors.keys.first())
        val entries = colors.filterKeys { typeOf(it) == type }.mapKeys { it.key and 0xffff }
        val indexes = entries.keys.sorted()
        val count = indexes.last() + 1

        val types = strings((1 until type).map { "?$it" } + "color")
        val keys = strings(indexes.map { "c$it" })
        val spec =
            chunk(TYPE_SPEC, SPEC_HEADER, 4 * count) {
                putInt(type)
                putInt(count)
                for (i in 0 until count) putInt(if (i in entries) FLAG_PUBLIC else 0)
            }
        // Some colors of the system have another value at night, which only one for the night hides.
        val values = valuesOf(type, count, entries, 0) + valuesOf(type, count, entries, NIGHT_YES)
        val content = types + keys + spec + values
        val packageChunk =
            chunk(TYPE_PACKAGE, PACKAGE_HEADER, content.size) {
                putInt(PACKAGE_ID)
                val name = position()
                put(PACKAGE.toByteArray(Charsets.UTF_16LE))
                position(name + NAME_BYTES)
                putInt(PACKAGE_HEADER)
                putInt(0)
                putInt(PACKAGE_HEADER + types.size)
                putInt(0)
                putInt(0)
                put(content)
            }
        val body = strings(emptyList()) + packageChunk
        return chunk(TYPE_TABLE, TABLE_HEADER, body.size) {
            putInt(1)
            put(body)
        }
    }

    /** The [entries] for a configuration with [uiMode], or for all with 0. */
    private fun valuesOf(type: Int, count: Int, entries: Map<Int, Int>, uiMode: Byte): ByteArray =
        chunk(TYPE_TYPE, TYPE_HEADER, 4 * count + ENTRY_SIZE * entries.size) {
            putInt(type)
            putInt(count)
            putInt(TYPE_HEADER + 4 * count)
            // All of the configuration but its size and the mode is zero.
            val configuration = position()
            putInt(CONFIG_SIZE)
            put(configuration + UI_MODE_OFFSET, uiMode)
            position(TYPE_HEADER)
            var offset = 0
            for (i in 0 until count) {
                putInt(if (i in entries) offset else NO_ENTRY)
                if (i in entries) offset += ENTRY_SIZE
            }
            entries.keys.sorted().forEachIndexed { key, i ->
                putShort(8)
                putShort(FLAG_ENTRY_PUBLIC.toShort())
                putInt(key)
                putShort(8)
                put(0)
                put(VALUE_COLOR.toByte())
                putInt(entries.getValue(i))
            }
        }

    private fun typeOf(id: Int) = id shr 16 and 0xff

    /** A pool of short strings without other characters than those of ASCII. */
    private fun strings(values: List<String>): ByteArray {
        // Two lengths before the text and a zero after it.
        val size = values.sumOf { it.length + 3 }
        val padded = (size + 3) / 4 * 4
        val start = STRINGS_HEADER + 4 * values.size
        return chunk(TYPE_STRINGS, STRINGS_HEADER, 4 * values.size + padded) {
            putInt(values.size)
            putInt(0)
            putInt(FLAG_UTF8)
            putInt(start)
            putInt(0)
            var offset = 0
            for (value in values) {
                putInt(offset)
                offset += value.length + 3
            }
            for (value in values) {
                put(value.length.toByte())
                put(value.length.toByte())
                put(value.toByteArray(Charsets.US_ASCII))
                put(0)
            }
        }
    }

    private fun chunk(
        type: Int, header: Int, content: Int, write: ByteBuffer.() -> Unit,
    ): ByteArray {
        val buffer = ByteBuffer.allocate(header + content).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putShort(type.toShort())
        buffer.putShort(header.toShort())
        buffer.putInt(header + content)
        buffer.write()
        return buffer.array()
    }
}
