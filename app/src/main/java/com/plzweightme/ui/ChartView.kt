package com.plzweightme.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.plzweightme.R
import com.plzweightme.core.Day
import com.plzweightme.core.Kg
import com.plzweightme.core.text
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

/** Weight over time. Touch it to read the weight of a day. */
class ChartView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    private var days = emptyList<Day>()
    private var picked: Day? = null

    private val dp = resources.displayMetrics.density
    private val cardColor = context.getColor(R.color.card)
    private val line = paint(R.color.accent).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2 * dp
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val dot = paint(R.color.accent)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardColor }
    private val grid = paint(R.color.outline).apply { strokeWidth = dp; alpha = 110 }
    private val cross = paint(R.color.muted).apply { strokeWidth = dp }
    private val label = paint(R.color.muted).apply { textSize = 12.sp() }
    private val tip = paint(R.color.text).apply {
        textSize = 14.sp()
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
    }
    private val tipBox = paint(R.color.page)
    private val path = Path()

    // Where the plot is, and which weights fit in it.
    private var left = 0f
    private var right = 0f
    private var top = 0f
    private var bottom = 0f
    private var step = 1000
    private var low = 0
    private var high = 1

    private var downX = 0f
    private val slop = ViewConfiguration.get(context).scaledTouchSlop

    fun show(days: List<Day>) {
        this.days = days
        picked = null
        if (days.isNotEmpty()) {
            val least = days.minBy { it.grams }
            val most = days.maxBy { it.grams }
            step = STEPS.first { (most.grams - least.grams) / it < 4 || it == STEPS.last() }
            low = Math.floorDiv(least.grams, step) * step
            high = -Math.floorDiv(-most.grams, step) * step
            if (high == low) high += step
            contentDescription = context.getString(
                R.string.chart_spoken, days.first().date.text(), days.last().date.text(),
                Kg.text(least.grams), Kg.text(most.grams),
            )
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (days.isEmpty()) return
        // Room at the top for the tip, at the left for the weights, and at the bottom for the dates.
        left = label.measureText(axis(high)) + 10 * dp
        right = width - 8 * dp
        top = tip.textSize + 18 * dp
        bottom = height - label.textSize - 10 * dp

        drawWeights(canvas)
        drawDates(canvas)

        path.rewind()
        days.forEachIndexed { i, day ->
            if (i == 0) path.moveTo(x(day), y(day)) else path.lineTo(x(day), y(day))
        }
        canvas.drawPath(path, line)
        drawDot(canvas, picked ?: days.last())
        picked?.let { drawTip(canvas, it) }
    }

    private fun drawWeights(canvas: Canvas) {
        label.textAlign = Paint.Align.RIGHT
        for (grams in low..high step step) {
            val y = y(grams)
            canvas.drawLine(left, y, right, y, grid)
            canvas.drawText(axis(grams), left - 8 * dp, y + label.textSize * 0.35f, label)
        }
    }

    private fun drawDates(canvas: Canvas) {
        val first = days.first().date
        val last = days.last().date
        val y = height - 3 * dp
        // The year only matters when the chart covers more than one.
        val format = if (span() > 330) MONTH_YEAR else DAY_MONTH
        label.textAlign = Paint.Align.LEFT
        canvas.drawText(first.format(format), left, y, label)
        if (span() == 0L) return
        label.textAlign = Paint.Align.RIGHT
        canvas.drawText(last.format(format), right, y, label)
        if (span() >= 4) {
            label.textAlign = Paint.Align.CENTER
            val middle = first.plusDays(span() / 2)
            canvas.drawText(middle.format(format), x(middle), y, label)
        }
    }

    private fun drawDot(canvas: Canvas, day: Day) {
        canvas.drawCircle(x(day), y(day), 7 * dp, ring)
        canvas.drawCircle(x(day), y(day), 5 * dp, dot)
    }

    private fun drawTip(canvas: Canvas, day: Day) {
        val text = "${day.date.text()}   ${Kg.text(day.grams)}"
        val half = tip.measureText(text) / 2 + 12 * dp
        val x = x(day)
        val middle = x.coerceIn(half, maxOf(half, width - half))
        val boxBottom = tip.textSize + 12 * dp
        canvas.drawLine(x, boxBottom, x, y(day) - 7 * dp, cross)
        canvas.drawRoundRect(middle - half, 0f, middle + half, boxBottom, 10 * dp, 10 * dp, tipBox)
        canvas.drawText(text, middle, boxBottom / 2 + tip.textSize * 0.35f, tip)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> downX = event.x
            // Sideways reads the chart. Up and down still scrolls the page.
            MotionEvent.ACTION_MOVE -> if (abs(event.x - downX) > slop) {
                parent.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_UP -> performClick()
            else -> return true
        }
        val nearest = days.minByOrNull { abs(x(it) - event.x) }
        if (nearest != picked) {
            picked = nearest
            invalidate()
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()

    private fun span() = ChronoUnit.DAYS.between(days.first().date, days.last().date)

    private fun x(day: Day) = x(day.date)

    private fun x(date: LocalDate): Float {
        val span = span()
        if (span == 0L) return (left + right) / 2
        // Leaves room for half a dot at both ends.
        val from = left + 6 * dp
        return from + (right - 6 * dp - from) * ChronoUnit.DAYS.between(days.first().date, date) / span
    }

    private fun y(day: Day) = y(day.grams)

    private fun y(grams: Int) = bottom - (bottom - top) * (grams - low) / (high - low)

    private fun axis(grams: Int) = if (step % 1000 == 0) "${grams / 1000}" else Kg.number(grams)

    private fun paint(color: Int) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = context.getColor(color) }

    private fun Int.sp() = this * dp * resources.configuration.fontScale

    private companion object {
        val STEPS = listOf(500, 1_000, 2_000, 5_000, 10_000, 20_000, 50_000, 100_000)
        val DAY_MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
        val MONTH_YEAR: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)
    }
}
