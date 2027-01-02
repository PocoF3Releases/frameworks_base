/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.clocks

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import android.widget.TextClock
import com.android.systemui.res.R

/**
 * A clock whose digits are as tall as they are asked to be and keep the same line everywhere, which
 * no font does. It draws them itself, and only digits and a colon. AeonLab has a copy of this and of
 * [TallDigits] for its previews, keep both the same.
 */
class TallTextClock
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) : TextClock(context, attrs) {
    private val digitWidth: Float
    private val digitHeight: Float
    private val line: Float
    private val gap: Float
    private val isRound: Boolean

    private val shape = Path()
    private var shapeText: String? = null
    private var shapeScale = 0f
    private var scale = 1f

    init {
        val a = context.obtainStyledAttributes(attrs, R.styleable.TallTextClock)
        digitWidth = a.getDimension(R.styleable.TallTextClock_tallDigitWidth, 0f)
        digitHeight = a.getDimension(R.styleable.TallTextClock_tallDigitHeight, 0f)
        line = a.getDimension(R.styleable.TallTextClock_tallDigitLine, 0f)
        gap = a.getDimension(R.styleable.TallTextClock_tallDigitGap, 0f)
        isRound = a.getBoolean(R.styleable.TallTextClock_tallDigitRound, false)
        a.recycle()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // The text has to have a layout, as ClockStyle asks for it.
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        val wanted = TallDigits.width(text, digitWidth, line, gap)
        val room =
            if (View.MeasureSpec.getMode(widthMeasureSpec) == View.MeasureSpec.UNSPECIFIED) {
                Float.MAX_VALUE
            } else {
                View.MeasureSpec.getSize(widthMeasureSpec).toFloat()
            }
        scale = if (wanted > room) room / wanted else 1f
        setMeasuredDimension((wanted * scale).toInt(), shownHeight().toInt())
    }

    /** Less on a screen that is too low for it, like one on its side. */
    private fun shownHeight(): Float =
        minOf(digitHeight, resources.displayMetrics.heightPixels * MAX_SCREEN_PART)

    override fun onDraw(canvas: Canvas) {
        val current = text.toString()
        if (current != shapeText || scale != shapeScale) {
            shapeText = current
            shapeScale = scale
            shape.set(
                TallDigits.shape(
                    current,
                    digitWidth * scale,
                    shownHeight(),
                    line * scale,
                    gap * scale,
                    isRound,
                )
            )
        }
        paint.color = currentTextColor
        canvas.drawPath(shape, paint)
    }

    override fun onTextChanged(text: CharSequence?, start: Int, before: Int, after: Int) {
        super.onTextChanged(text, start, before, after)
        // Another time can be as wide as the last one in the font, but not in these digits.
        requestLayout()
    }

    private companion object {
        const val MAX_SCREEN_PART = .4f
    }
}

/** The digits of [TallTextClock], as lines through their middle. */
internal object TallDigits {
    private const val ONE_WIDTH = .76f
    /** Of a control point, for a curve that is a quarter of an ellipse. */
    private const val CURVE = .5523f

    /** The width of a [char], of which the digits have [width] and the colon that of its [line]. */
    private fun widthOf(char: Char, width: Float, line: Float): Float =
        when (Character.digit(char, 10)) {
            1 -> width * ONE_WIDTH
            -1 -> line
            else -> width
        }

    fun width(text: CharSequence, width: Float, line: Float, gap: Float): Float {
        if (text.isEmpty()) return 0f
        var sum = gap * (text.length - 1)
        for (char in text) sum += widthOf(char, width, line)
        return sum
    }

    /** What [text] fills. All is in pixels, with its upper left corner at 0. */
    fun shape(
        text: CharSequence,
        width: Float,
        height: Float,
        line: Float,
        gap: Float,
        isRound: Boolean,
    ): Path {
        val pen =
            Paint().apply {
                style = Paint.Style.STROKE
                strokeWidth = line
                strokeCap = if (isRound) Paint.Cap.ROUND else Paint.Cap.SQUARE
                strokeJoin = if (isRound) Paint.Join.ROUND else Paint.Join.MITER
                strokeMiter = 3f
            }
        val shape = Path()
        val filled = Path()
        var x = 0f
        for (char in text) {
            val own = widthOf(char, width, line)
            val digit = Character.digit(char, 10)
            filled.rewind()
            if (digit < 0) {
                addColon(filled, height, line, isRound)
            } else {
                val lines = Path()
                Lines(lines, own - line, height - line).add(digit)
                pen.getFillPath(lines, filled)
                // Lines that cross would show when only the outline is drawn.
                filled.op(filled, Path(), Path.Op.UNION)
            }
            val inset = if (digit < 0) 0f else line / 2
            shape.addPath(filled, x + inset, inset)
            x += own + gap
        }
        return shape
    }

    private fun addColon(path: Path, height: Float, line: Float, isRound: Boolean) {
        if (isRound) {
            val long = height * .35f
            for (top in floatArrayOf(.13f, .57f)) {
                val y = height * top
                path.addRoundRect(0f, y, line, y + long, line / 2, line / 2, Path.Direction.CW)
            }
        } else {
            for (middle in floatArrayOf(.28f, .72f)) {
                path.addCircle(line / 2, height * middle, line / 2, Path.Direction.CW)
            }
        }
    }

    /** Draws into a box of [w] x [h]. */
    private class Lines(private val path: Path, private val w: Float, private val h: Float) {
        private val middle = w / 2
        private val round = minOf(w * .56f, h * .2f)
        private var x = 0f
        private var y = 0f

        fun add(digit: Int) {
            when (digit) {
                0 -> ring(0f, h, 0f, round)
                1 -> {
                    move(0f, w * .5f)
                    line(w, 0f)
                    line(w, h)
                }
                2 -> {
                    hookFromLeft(maxOf(h * .33f, round), round)
                    line(w, h * .3f)
                    curve(w, h * .52f, 0f, h * .78f, 0f, h)
                    line(w, h)
                }
                3 -> {
                    val waist = h * .47f
                    val upper = minOf(round, waist / 2)
                    hookFromLeft(maxOf(h * .24f, upper), upper)
                    line(w, waist - upper)
                    fromUpright(w * .4f, waist)
                    fromLevel(w, waist + upper)
                    bowlToLeft(h * .74f)
                }
                4 -> {
                    move(w * .76f, h)
                    line(w * .76f, 0f)
                    line(0f, h * .74f)
                    line(w, h * .74f)
                }
                5 -> {
                    val waist = h * .44f
                    move(w, 0f)
                    line(w * .08f, 0f)
                    line(0f, waist + round * .5f)
                    curve(w * .05f, waist + round * .1f, w * .3f, waist, middle, waist)
                    fromLevel(w, waist + round)
                    bowlToLeft(h * .7f)
                }
                6 -> sixOrNine()
                7 -> {
                    move(0f, 0f)
                    line(w, 0f)
                    curve(w, h * .3f, w * .3f, h * .6f, w * .28f, h)
                }
                8 -> {
                    val waist = h * .47f
                    ring(0f, waist, w * .04f, minOf(round, waist / 2))
                    ring(waist, h, 0f, round)
                }
                9 -> {
                    sixOrNine()
                    val turned = android.graphics.Matrix()
                    turned.setRotate(180f, w / 2, h / 2)
                    path.transform(turned)
                }
            }
        }

        private fun sixOrNine() {
            val waist = h * .43f
            move(w, maxOf(h * .26f, round))
            line(w, round)
            fromUpright(middle, 0f)
            fromLevel(0f, round)
            line(0f, h - round)
            fromUpright(middle, h)
            fromLevel(w, h - round)
            line(w, waist + round)
            fromUpright(middle, waist)
            fromLevel(0f, waist + round)
        }

        /** From [start] at the left up, and over the top to the right side. */
        private fun hookFromLeft(start: Float, corner: Float) {
            move(0f, start)
            line(0f, corner)
            fromUpright(middle, 0f)
            fromLevel(w, corner)
        }

        /** From the right side down, and around the lower end up to [end] at the left. */
        private fun bowlToLeft(end: Float) {
            line(w, h - round)
            fromUpright(middle, h)
            fromLevel(0f, h - round)
            line(0f, minOf(end, h - round))
        }

        private fun ring(top: Float, bottom: Float, inset: Float, corner: Float) {
            move(inset, top + corner)
            fromUpright(middle, top)
            fromLevel(w - inset, top + corner)
            line(w - inset, bottom - corner)
            fromUpright(middle, bottom)
            fromLevel(inset, bottom - corner)
            path.close()
        }

        private fun move(x: Float, y: Float) {
            path.moveTo(x, y)
            at(x, y)
        }

        private fun line(x: Float, y: Float) {
            path.lineTo(x, y)
            at(x, y)
        }

        private fun curve(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) {
            path.cubicTo(x1, y1, x2, y2, x, y)
            at(x, y)
        }

        /** A quarter of an ellipse that begins upright and ends level. */
        private fun fromUpright(toX: Float, toY: Float) =
            curve(x, y + (toY - y) * CURVE, toX - (toX - x) * CURVE, toY, toX, toY)

        /** A quarter of an ellipse that begins level and ends upright. */
        private fun fromLevel(toX: Float, toY: Float) =
            curve(x + (toX - x) * CURVE, y, toX, toY - (toY - y) * CURVE, toX, toY)

        private fun at(x: Float, y: Float) {
            this.x = x
            this.y = y
        }
    }
}
