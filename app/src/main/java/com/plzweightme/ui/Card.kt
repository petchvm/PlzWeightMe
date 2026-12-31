package com.plzweightme.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import com.plzweightme.core.Milestone
import com.plzweightme.core.Post
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Draws a post as a picture. It has its own sizes and colors, so it looks the same whatever the
 * screen, theme and text size of the phone are.
 */
object Card {
    /** Pixels for each unit below. */
    private const val SCALE = 3f
    private const val WIDTH = 440f
    private const val LEFT = 24f
    private const val RIGHT = WIDTH - LEFT
    private const val CHART_TOP = 120f
    private const val CHART_HEIGHT = 92f
    private const val BANNER = 44f

    private val PAGE = Color.parseColor("#1d2021")
    private val TEXT = Color.parseColor("#ebdbb2")
    private val MUTED = Color.parseColor("#a89984")
    private val YELLOW = Color.parseColor("#fabd2f")
    private val GREEN = Color.parseColor("#b8bb26")
    private val ORANGE = Color.parseColor("#fe8019")

    private val REGULAR = Typeface.create("sans-serif", Typeface.NORMAL)
    private val BOLD = Typeface.create("sans-serif", Typeface.BOLD)

    fun png(post: Post): ByteArray {
        val picture = draw(post)
        val png = ByteArrayOutputStream()
        picture.compress(Bitmap.CompressFormat.PNG, 100, png)
        picture.recycle()
        return png.toByteArray()
    }

    fun draw(post: Post): Bitmap {
        val hasChart = post.chart.size > 1
        val hasNumbers = post.change != null || post.left != null || post.showsReached
        val numbers = if (hasChart) CHART_TOP + CHART_HEIGHT + 33 else 144f
        val normal = when {
            hasNumbers -> numbers + 24
            hasChart -> CHART_TOP + CHART_HEIGHT + 24
            else -> 132f
        }
        val height = normal + if (post.milestone == null) 0f else BANNER
        val picture = Bitmap.createBitmap(
            (WIDTH * SCALE).toInt(), (height * SCALE).toInt(), Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(picture)
        canvas.scale(SCALE, SCALE)
        canvas.drawRoundRect(0f, 0f, WIDTH, height, 14f, 14f, fill(PAGE))
        if (post.milestone != null) drawBanner(canvas, post.milestone, normal, height)
        drawTop(canvas, post, hasChart)
        if (hasChart) drawChart(canvas, post)
        drawNumbers(canvas, post, numbers)
        return picture
    }

    /** A yellow strip along the bottom, for a week with something to celebrate. */
    private fun drawBanner(canvas: Canvas, words: String, top: Float, bottom: Float) {
        canvas.save()
        canvas.clipRect(0f, top, WIDTH, bottom)
        canvas.drawRoundRect(0f, top - 14, WIDTH, bottom, 14f, 14f, fill(YELLOW))
        canvas.restore()
        val letters = text(PAGE, 19f, BOLD)
        canvas.drawText(words, (WIDTH - letters.measureText(words)) / 2, (top + bottom) / 2 + 6.8f, letters)
    }

    private fun drawTop(canvas: Canvas, post: Post, hasChart: Boolean) {
        val weight = text(TEXT, 62f, BOLD).apply { letterSpacing = -0.02f }
        canvas.drawText(post.weight, LEFT - 2, 78f, weight)
        val unitAt = LEFT + weight.measureText(post.weight) + 6
        val unit = text(MUTED, 26f, BOLD)
        canvas.drawText("kg", unitAt, 78f, unit)

        val face = text(YELLOW, 25f)
        val room = RIGHT - unitAt - unit.measureText("kg") - 16
        face.textSize *= minOf(1f, room / face.measureText(post.face))
        canvas.drawEnd(post.face, 58f, face)

        canvas.drawText(post.date, LEFT, 108f, text(MUTED, 15f))
        if (hasChart) canvas.drawEnd(post.chartName, 108f, text(MUTED, 13f))
    }

    private fun drawChart(canvas: Canvas, post: Post) {
        val low = post.chart.minOf { it.grams }
        // Small differences shouldn't look like mountains.
        val range = maxOf(post.chart.maxOf { it.grams } - low, 1000)
        val length = ChronoUnit.DAYS.between(post.chartStart, post.chartEnd).toFloat()
        val bottom = CHART_TOP + CHART_HEIGHT
        fun x(date: LocalDate) =
            LEFT + 2 + ChronoUnit.DAYS.between(post.chartStart, date) / length * (RIGHT - LEFT - 8)
        fun y(grams: Int) = bottom - 8 - (grams - low).toFloat() / range * (CHART_HEIGHT - 16)

        val line = Path()
        for ((i, day) in post.chart.withIndex()) {
            if (i == 0) line.moveTo(x(day.date), y(day.grams)) else line.lineTo(x(day.date), y(day.grams))
        }
        val first = post.chart.first()
        val last = post.chart.last()
        val area = Path(line).apply {
            lineTo(x(last.date), bottom)
            lineTo(x(first.date), bottom)
            close()
        }
        val fade = fill(YELLOW).apply {
            val strong = Color.argb(56, Color.red(YELLOW), Color.green(YELLOW), Color.blue(YELLOW))
            shader = LinearGradient(
                0f, CHART_TOP, 0f, bottom, strong, strong and 0xFFFFFF, Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(area, fade)
        val stroke = fill(YELLOW).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawPath(line, stroke)
        canvas.drawCircle(x(last.date), y(last.grams), 7.5f, fill(PAGE))
        canvas.drawCircle(x(last.date), y(last.grams), 5f, fill(YELLOW))
    }

    private fun drawNumbers(canvas: Canvas, post: Post, y: Float) {
        val strong = text(TEXT, 16f, BOLD)
        val quiet = text(MUTED, 16f)
        val goal = when {
            post.showsReached -> Milestone.GOAL to ""
            post.left != null -> post.left to " to go"
            else -> null
        }
        if (post.change != null) {
            val color = when (post.good) {
                true -> GREEN
                false -> ORANGE
                null -> TEXT
            }
            val change = text(color, 16f, BOLD)
            canvas.drawText(post.change, LEFT, y, change)
            canvas.drawText(" weekly average", LEFT + change.measureText(post.change), y, quiet)
        }
        if (goal != null) {
            val (number, words) = goal
            val width = strong.measureText(number) + quiet.measureText(words)
            val x = if (post.change == null) LEFT else RIGHT - width
            canvas.drawText(number, x, y, strong)
            canvas.drawText(words, x + strong.measureText(number), y, quiet)
        }
    }

    private fun Canvas.drawEnd(text: String, y: Float, paint: Paint) =
        drawText(text, RIGHT - paint.measureText(text), y, paint)

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).also { it.color = color }

    private fun text(color: Int, size: Float, font: Typeface = REGULAR) = fill(color).apply {
        // Sizes are measured before scaling, so letters need places between whole pixels.
        flags = flags or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG
        textSize = size
        typeface = font
    }
}
