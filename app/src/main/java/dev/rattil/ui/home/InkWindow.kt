package dev.rattil.ui.home

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import dev.rattil.model.WindowSky
import dev.rattil.model.arcAngle
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The E-Ink look's sky (owner, 30 Dec 2026): an arched window in ink only, light by day with the
 * sun crossing it, black by night with the moon and its stars. Drawn the same on Home and in the
 * small widget. The sun and the moon rise on the right, the east, in both languages.
 */
internal object InkWindow {
    /** The window's width, of its height (owner, 1 Jan 2027: 0.56 before looked narrow beside the name). */
    const val WIDTH = 0.78f

    /** The narrowest it gets, where the words leave it less room. */
    const val NARROW = 0.56f

    // What the sun, the moon, the stars and the lines are measured by, of the window's height: they
    // keep their sizes whatever its width.
    private const val UNIT = 0.28f

    // The sun, from its middle to its points.
    private const val SUN = 0.54f

    // How steep the arch's two sides are: their circles' radius, in half widths.
    private const val ARCH = 1.45f

    /**
     * The stars, the brightest first, as they come out: across from the middle in half widths, down
     * from the top and the size in units ([UNIT]), and whether it shines in four points.
     */
    private class Star(val x: Float, val y: Float, val size: Float, val shines: Boolean = false)

    private val stars = listOf(
        Star(0.42f, 0.86f, 0.13f, true), Star(-0.50f, 1.62f, 0.11f, true), Star(-0.36f, 0.80f, 0.036f),
        Star(0.55f, 2.02f, 0.10f, true), Star(0.62f, 1.38f, 0.034f), Star(-0.14f, 2.20f, 0.034f),
        Star(0.04f, 0.46f, 0.030f), Star(-0.68f, 1.16f, 0.028f), Star(0.16f, 1.66f, 0.028f),
        Star(-0.62f, 2.46f, 0.030f), Star(0.30f, 2.52f, 0.028f), Star(-0.10f, 1.22f, 0.024f),
    )

    /** Draws the window filling [box]; [line] is the frame's thickness. */
    fun draw(canvas: Canvas, box: RectF, sky: WindowSky, ink: Int, paper: Int, line: Float) {
        val w = box.width() / 2f
        val u = box.height() * UNIT
        val cx = box.centerX()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        fun x(half: Float) = cx + half * w
        fun y(units: Float) = box.top + units * u

        paint.color = ink
        canvas.drawPath(arch(box, 0f), paint)
        val pane = arch(box, line)
        if (sky.sunUp) {
            paint.color = paper
            canvas.drawPath(pane, paint)
        }
        val r = (if (sky.sunUp) SUN else 0.40f) * u
        val foot = box.bottom - line
        val angle = arcAngle(sky.position)
        val across = cx + (w - line - r - 0.13f * u) * cos(angle).toFloat()
        // At the top of its way, clear of the arch: lower in a wide window, whose arch comes lower.
        val high = box.top + maxOf(1.05f * u, 0.62f * w + r)
        val horizon = foot - 0.42f * u
        val gap = 0.12f * u
        val thin = 0.05f * u

        canvas.save()
        canvas.clipPath(pane)
        if (sky.sunUp) {
            // It rises from the horizon and sets behind it; the lines are there while it touches them.
            paint.color = ink
            val at = horizon - (horizon - high) * sin(angle).toFloat()
            canvas.save()
            canvas.clipRect(box.left, box.top, box.right, horizon)
            canvas.drawPath(sun(across, at, r), paint)
            canvas.restore()
            if (at + r > horizon) lines(canvas, paint, box, horizon + 0.045f * u, foot, gap, thin, Int.MAX_VALUE)
        } else {
            paint.color = paper
            // The last light of the day, or the first of the next, low at the window's foot.
            val lit = (sky.light * 4).roundToInt()
            val top = foot - 0.09f * u - gap * (lit - 1)
            if (lit > 0) lines(canvas, paint, box, top, foot, gap, thin, lit)
            // Whole at every hour, above the light.
            val low = foot - 0.09f * u - gap * 3 - 0.12f * u - r
            val at = low - (low - high) * sin(angle).toFloat()
            for (star in stars.take((sky.stars * stars.size).roundToInt())) {
                val sx = x(star.x)
                val sy = y(star.y)
                val size = star.size * u
                if (hypot(sx - across, sy - at) < r + size + 0.06f * u || sy + size > foot - 0.12f * u - gap * lit) continue
                if (star.shines) canvas.drawPath(shine(sx, sy, size), paint) else canvas.drawCircle(sx, sy, size, paint)
            }
            canvas.drawPath(crescent(across, at, r), paint)
        }
        canvas.restore()
    }

    private fun lines(canvas: Canvas, paint: Paint, box: RectF, from: Float, foot: Float, gap: Float, thin: Float, most: Int) {
        var y = from
        var n = 0
        while (y + thin / 2f <= foot && n++ < most) {
            canvas.drawRect(box.left, y - thin / 2f, box.right, y + thin / 2f, paint)
            y += gap
        }
    }

    /** The arch [inset] px inside [box]: straight sides, two circles meeting in a point. */
    private fun arch(box: RectF, inset: Float): Path {
        val w = box.width() / 2f
        val cx = box.centerX()
        val radius = ARCH * w - inset
        val off = (ARCH - 1f) * w
        // Where the sides turn into the arch, and the arch's point for this inset.
        val spring = box.top + w * sqrt(ARCH * ARCH - (ARCH - 1f) * (ARCH - 1f))
        val point = Math.toDegrees(kotlin.math.acos((off / radius).toDouble())).toFloat()
        return Path().apply {
            moveTo(box.left + inset, box.bottom - inset)
            lineTo(box.left + inset, spring)
            // The left side's circle stands on the right of the middle, and the right side's on the left.
            arcTo(RectF(cx + off - radius, spring - radius, cx + off + radius, spring + radius), 180f, point)
            arcTo(RectF(cx - off - radius, spring - radius, cx - off + radius, spring + radius), -point, point)
            lineTo(box.right - inset, box.bottom - inset)
            close()
        }
    }

    /**
     * The sun (owner, 1 Jan 2027: a plain disc before looked too simple): the eight-pointed star,
     * two squares crossed, [r] from its middle to each point, with an open ring around its disc.
     */
    private fun sun(x: Float, y: Float, r: Float): Path = Path().apply {
        // Where two neighbouring points' sides meet, between them.
        val inner = r * cos(Math.PI / 4).toFloat() / cos(Math.PI / 8).toFloat()
        for (i in 0 until 16) {
            val a = Math.PI * i / 8
            val d = if (i % 2 == 0) r else inner
            val px = x + d * cos(a).toFloat()
            val py = y + d * sin(a).toFloat()
            if (i == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
        op(Path().apply { addCircle(x, y, r * 0.575f, Path.Direction.CW) }, Path.Op.DIFFERENCE)
        addCircle(x, y, r * 0.435f, Path.Direction.CW)
    }

    /** A star of four points, [size] from its middle to each. */
    private fun shine(x: Float, y: Float, size: Float): Path = Path().apply {
        moveTo(x, y - size)
        quadTo(x, y, x + size, y)
        quadTo(x, y, x, y + size)
        quadTo(x, y, x - size, y)
        quadTo(x, y, x, y - size)
        close()
    }

    /** A crescent opening to the right in both languages (owner, 1 Dec 2026), with nothing painted in its opening. */
    fun crescent(x: Float, y: Float, r: Float): Path = Path().apply {
        addCircle(x, y, r, Path.Direction.CW)
        op(Path().apply { addCircle(x + r * 0.42f, y - r * 0.18f, r * 0.86f, Path.Direction.CW) }, Path.Op.DIFFERENCE)
    }
}