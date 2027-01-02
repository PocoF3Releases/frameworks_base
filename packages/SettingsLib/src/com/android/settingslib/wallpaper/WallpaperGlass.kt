/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.wallpaper

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.HardwareRenderer
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.hardware.HardwareBuffer
import android.media.ImageReader
import android.util.Size
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Draws a picture as it looks behind patterned glass. SystemUI and the previews of it use this. */
object WallpaperGlass {

    /**
     * A copy of [picture] behind [pattern]. It is not larger than it has to be to fill [screen], so
     * a large photo does not need its size twice. Not for the main thread.
     *
     * @param strength from 0 to 100
     * @throws IllegalStateException if the GPU gives no picture
     */
    @JvmStatic
    fun draw(picture: Bitmap, pattern: GlassPattern, strength: Int, screen: Size): Bitmap {
        val source = SOURCES[pattern] ?: return picture
        val size = sizeFor(picture.width, picture.height, screen)
        val scale = size.width / picture.width.toFloat()
        val image =
            BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                filterMode = BitmapShader.FILTER_MODE_LINEAR
                setLocalMatrix(
                    Matrix().apply { setScale(scale, size.height / picture.height.toFloat()) })
            }
        val shader =
            RuntimeShader(COMMON_START + source.bend + COMMON_END).apply {
                setInputShader("picture", image)
                setFloatUniform("size", size.width.toFloat(), size.height.toFloat())
                setFloatUniform("cell", shownWidth(size, screen) / source.cells)
                setFloatUniform("strength", strength.coerceIn(0, 100) / 100f)
            }
        return render(size, Paint().apply { this.shader = shader })
    }

    /** The size that fills [screen], or the one of the picture if that is smaller. */
    fun sizeFor(width: Int, height: Int, screen: Size): Size {
        if (screen.width <= 0 || screen.height <= 0) return Size(width, height)
        val fill = max(screen.width / width.toFloat(), screen.height / height.toFloat())
        val scale = min(1f, fill)
        return Size(
            (width * scale).roundToInt().coerceAtLeast(1),
            (height * scale).roundToInt().coerceAtLeast(1),
        )
    }

    /** How much of the width is on an upright screen. The home screen may move over the rest. */
    private fun shownWidth(size: Size, screen: Size): Float {
        val short = min(screen.width, screen.height)
        val long = max(screen.width, screen.height)
        if (short <= 0) return size.width.toFloat()
        return min(size.width.toFloat(), size.height * (short / long.toFloat()))
    }

    private fun render(size: Size, paint: Paint): Bitmap {
        val reader =
            ImageReader.newInstance(
                size.width,
                size.height,
                PixelFormat.RGBA_8888,
                1,
                HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or HardwareBuffer.USAGE_GPU_COLOR_OUTPUT,
            )
        val renderer = HardwareRenderer()
        val node = RenderNode("WallpaperGlass")
        try {
            renderer.setSurface(reader.surface)
            renderer.setContentRoot(node)
            node.setPosition(0, 0, size.width, size.height)
            val canvas = node.beginRecording()
            try {
                canvas.drawRect(0f, 0f, size.width.toFloat(), size.height.toFloat(), paint)
            } finally {
                node.endRecording()
            }
            renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
            val image = reader.acquireNextImage() ?: throw IllegalStateException("No image")
            return image.use {
                val buffer = it.hardwareBuffer ?: throw IllegalStateException("No buffer")
                buffer.use {
                    // The one on the GPU goes with the reader
                    Bitmap.wrapHardwareBuffer(buffer, null)?.copy(Bitmap.Config.ARGB_8888, false)
                        ?: throw IllegalStateException("No bitmap")
                }
            }
        } finally {
            node.discardDisplayList()
            renderer.destroy()
            reader.close()
        }
    }

    /** @param cells how many ribs, waves, tiles or drops stand side by side on the screen */
    private class Source(val cells: Float, val bend: String)

    private const val COMMON_START =
        """
        uniform shader picture;
        uniform float2 size;
        uniform float cell;
        uniform float strength;

        // Where the light at a point comes from, over how many pixels, and how bright it is:
        // above 0 the glass shines, below 0 it is in its own shade.
        struct Ray {
            float2 from;
            float2 spread;
            float light;
        };
        """

    private const val COMMON_END =
        """
        half3 look(float2 p) {
            return picture.eval(clamp(p, float2(0.5), size - 0.5)).rgb;
        }

        half4 main(float2 p) {
            Ray ray = bend(p);
            half3 color =
                (look(ray.from - ray.spread) + look(ray.from) + look(ray.from + ray.spread)) / 3.0;
            half light = half(ray.light * mix(0.6, 1.0, strength));
            color = light > 0.0 ? mix(color, half3(1.0), light) : color * (1.0 + light);
            return half4(color, 1.0);
        }
        """

    /** Each rib is a round rod: behind it the picture is turned around, and wider with strength. */
    private const val RIBS =
        """
        Ray bend(float2 p) {
            float x = fract(p.x / cell) * 2.0 - 1.0;
            float reach = mix(0.15, 1.5, strength);
            float middle = p.x - x * cell * 0.5;
            float t = x * 0.5 + 0.5;
            Ray ray;
            ray.from = float2(middle - x * (0.75 + 0.25 * x * x) * reach * cell * 0.5, p.y);
            ray.spread = float2(reach / 3.0, 0.0);
            ray.light = t < 0.45
                ? mix(0.34, 0.03, t / 0.45)
                : mix(0.03, -0.18, (t - 0.45) / 0.55);
            return ray;
        }
        """

    private const val WAVES =
        """
        Ray bend(float2 p) {
            float y = p.y / cell * 1.1;
            float angle = (p.x / cell + sin(y) * 0.45) * 6.2831853;
            float push = mix(0.06, 0.4, strength);
            Ray ray;
            ray.from = p + sin(angle) * push * cell * float2(1.0, cos(y) * 0.5);
            ray.spread = float2(abs(1.0 + cos(angle) * push * 6.2831853) / 3.0, 0.0);
            ray.light = 0.03 + 0.19 * sin(angle);
            return ray;
        }
        """

    private const val TILES =
        """
        Ray bend(float2 p) {
            float2 q = fract(p / cell) * 2.0 - 1.0;
            float reach = mix(0.15, 1.5, strength);
            float2 middle = p - q * cell * 0.5;
            float2 side = abs(q);
            Ray ray;
            ray.from = middle - q * (0.75 + 0.25 * q * q) * reach * cell * 0.5;
            ray.spread = float2(reach / 3.0);
            ray.light = 0.04 - (q.x + q.y) * 0.13
                - 0.12 * smoothstep(0.93, 1.0, max(side.x, side.y));
            return ray;
        }
        """

    /** Drops in rows that are half a drop apart. They enlarge what is behind their middle. */
    private const val DROPS =
        """
        Ray bend(float2 p) {
            float high = cell * 0.866;
            float row = floor(p.y / high);
            float shift = mod(row, 2.0) * 0.5 * cell;
            float2 middle = float2(
                (floor((p.x - shift) / cell) + 0.5) * cell + shift, (row + 0.5) * high);
            float radius = cell * 0.42;
            float2 q = (p - middle) / radius;
            float r = length(q);
            float inside = 1.0 - smoothstep(0.97, 1.0, r);
            float lift = mix(0.25, 0.9, strength) * max(0.0, 1.0 - r * r);
            float slant = (q.x + q.y) * 0.707;
            Ray ray;
            ray.from = mix(p, middle + q * radius * (1.0 - lift), inside);
            ray.spread = float2(0.33, 0.0);
            ray.light = inside
                * (0.34 * smoothstep(0.35, 1.0, -slant) - 0.24 * smoothstep(0.35, 1.0, slant));
            return ray;
        }
        """

    private val SOURCES =
        mapOf(
            GlassPattern.REEDED to Source(18f, RIBS),
            GlassPattern.WIDE to Source(8f, RIBS),
            GlassPattern.WAVES to Source(9f, WAVES),
            GlassPattern.GRID to Source(8f, TILES),
            GlassPattern.LENS to Source(5f, DROPS),
        )
}
