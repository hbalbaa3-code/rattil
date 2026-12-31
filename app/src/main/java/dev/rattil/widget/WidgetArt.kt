package dev.rattil.widget

import dev.rattil.model.Slot
import dev.rattil.data.SurahSpan
import dev.rattil.ui.SurahName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.TextPaint
import androidx.compose.ui.graphics.toArgb
import dev.rattil.model.Prayer
import dev.rattil.model.Sitting
import dev.rattil.model.SkyPhase
import dev.rattil.model.WindowSky
import dev.rattil.model.arcAngle
import dev.rattil.ui.home.InkWindow
import dev.rattil.ui.home.glowOf
import dev.rattil.ui.home.skyColors
import dev.rattil.ui.home.skyIsDark
import dev.rattil.ui.theme.Hero
import dev.rattil.ui.theme.Palette
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextUtils
import kotlin.math.cos
import kotlin.math.sin

/**
 * The widgets' pictures, drawn as images because a widget cannot draw shapes or use custom
 * fonts itself: the five-sitting thread for today's card, and the small widget's sky.
 */
object WidgetArt {
    /**
     * Today's progress as a picture (4 dp tall, [widthPx] wide), filled from the side the reader's
     * language begins on: a widget's own bar fills from the phone's side, the wrong one when
     * Rattil's language is not the phone's (owner, 14 Dec 2026).
     */
    fun bar(progress: Float, hero: Hero, widthPx: Int, density: Float, rtl: Boolean): Bitmap {
        val h = kotlin.math.round(4 * density).toInt().coerceAtLeast(2)
        val w = widthPx.coerceAtLeast(h)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = h / 2f
        val whole = RectF(0f, 0f, w.toFloat(), h.toFloat())
        paint.color = hero.track.toArgb()
        canvas.drawRoundRect(whole, r, r, paint)
        val filled = w * progress.coerceIn(0f, 1f)
        if (filled > 0f) {
            canvas.save()
            canvas.clipPath(android.graphics.Path().apply { addRoundRect(whole, r, r, android.graphics.Path.Direction.CW) })
            paint.color = hero.gold.toArgb()
            canvas.drawRect(if (rtl) RectF(w - filled, 0f, w.toFloat(), h.toFloat()) else RectF(0f, 0f, filled, h.toFloat()), paint)
            canvas.restore()
        }
        return bitmap
    }

    /** The day's five sittings: gold when read, a lit ring for now, hollow to come. */
    /** [labels]: one per sitting (the prayer's name or the time); [now]: the slot of this moment. */
    /**
     * [sp]: a text size in sp as pixels at the phone's text size, so the names grow with it as
     * every other word does (polish, 13 Dec 2026: they were 11 px whatever the setting). The
     * picture is as tall as its names need.
     */
    fun thread(sittings: List<Sitting>, now: Slot?, labels: List<String>, hero: Hero, density: Float, sp: (Float) -> Float, widthDp: Int, rtl: Boolean): Bitmap {
        val w = (widthDp * density).toInt()
        val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = sp(LABEL_SP)
            textAlign = Paint.Align.CENTER
        }
        val metrics = text.fontMetrics
        val cy = 10 * density
        // The beads (9 dp from their middle at most), a gap, then one line of names.
        val baseline = cy + 9 * density + 4 * density - metrics.ascent
        val h = kotlin.math.ceil(baseline + metrics.descent + 1 * density).toInt()
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val gold = hero.gold.toArgb()
        val track = hero.track.toArgb()
        val card = hero.card.toArgb()
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        val step = w / sittings.size.toFloat()
        // In reading order, as on Home: Fajr on the right in Arabic, on the left in English.
        fun cx(i: Int) = if (rtl) w - step * (i + 0.5f) else step * (i + 0.5f)
        stroke.color = track
        stroke.strokeWidth = density
        canvas.drawLine(cx(sittings.lastIndex), cy, cx(0), cy, stroke)
        // The names share one size, stepped down until the widest fits its place whole (13 Dec 2026:
        // at 130 % and 200 % text they were cut, «Dh…», «المغر…»; a word is never cut).
        val room = step - 2 * density
        while (labels.any { text.measureText(it) > room } && text.textSize > LABEL_FLOOR_DP * density) text.textSize -= density / 4f
        sittings.forEachIndexed { i, s ->
            val x = cx(i)
            val current = !s.done && s.slot == now
            when {
                s.done -> {
                    fill.color = gold
                    canvas.drawCircle(x, cy, 7 * density, fill)
                }
                current -> {
                    fill.color = card
                    canvas.drawCircle(x, cy, 9 * density, fill)
                    stroke.color = gold
                    stroke.strokeWidth = 2 * density
                    canvas.drawCircle(x, cy, 8 * density, stroke)
                    fill.color = gold
                    canvas.drawCircle(x, cy, 3 * density, fill)
                }
                else -> {
                    fill.color = card
                    canvas.drawCircle(x, cy, 7 * density, fill)
                    stroke.color = track
                    stroke.strokeWidth = 1.5f * density
                    canvas.drawCircle(x, cy, 6.25f * density, stroke)
                }
            }
            text.color = if (current) gold else hero.muted.toArgb()
            canvas.drawText(TextUtils.ellipsize(labels.getOrElse(i) { "" }, text, step - 2 * density, TextUtils.TruncateAt.END).toString(), x, baseline, text)
        }
        return bitmap
    }

    /** The colours words take on the sky: light at night or on a dark look, ink by day. */
    class SkyInk(val ink: Int, val muted: Int, val gold: Int, val line: Int)

    fun skyInk(palette: Palette, phase: SkyPhase): SkyInk = when {
        palette.eink -> SkyInk(palette.ink.toArgb(), palette.ink.toArgb(), palette.ink.toArgb(), palette.muted.toArgb())
        skyIsDark(phase, palette) -> SkyInk(0xFFF5EFE0.toInt(), 0xFFC9CCD2.toInt(), 0xFFD9B86C.toInt(), 0x66F5EFE0)
        else -> SkyInk(0xFF1E1B16.toInt(), 0xFF5E5548.toInt(), 0xFF8C6A33.toInt(), 0x665E5548)
    }

    /**
     * The small widget's back: the sky of the moment as Home draws it (its three colours and
     * its glow, around the sun or the moon where [sun] puts it on the face's arc), plain paper on
     * E-Ink. Nothing on it can be cut when the launcher crops it. The glow, like the sun, is in
     * the east at dawn and the west at dusk in both languages ([arcAngle]; owner, 14 Dec 2026:
     * the dawn's glow stood on the left, the dusk's on the right).
     */
    fun skyBack(palette: Palette, phase: SkyPhase, sun: Float, density: Float): Bitmap {
        val size = (SKY_DP * density).toInt()
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (palette.eink) {
            canvas.drawColor(palette.background.toArgb())
            return bitmap
        }
        val (top, middle, low) = skyColors(phase, palette.dark)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f, 0f, 0f, size.toFloat(),
            intArrayOf(top.toArgb(), middle.toArgb(), low.toArgb()), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        // The glow is drawn on the face, with the sun or the moon it surrounds: the back is cropped
        // to the widget's shape and the face fitted inside it, so on a wide widget a glow drawn here
        // stood away from the moon (tester, build 218).
        return bitmap
    }

    /**
     * The small widget's face, on a clear square laid over the sky: the sun (or the crescent)
     * on its arc where it is now, the next sitting in Amiri, a short line, and the day's five
     * sittings as beads (gold when read, a ring for now), or a thin line without sittings.
     */
    fun skyFront(
        palette: Palette,
        phase: SkyPhase,
        sun: Float,
        title: String,
        line: String,
        sittings: List<Sitting>?,
        now: Slot?,
        progress: Float,
        amiri: Typeface?,
        rtl: Boolean,
        density: Float,
        sp: (Float) -> Float,
        separator: String = "",
        /** Between sunrise and Maghrib: the sun; else the crescent, as on Home (tester, build 218). */
        sunUp: Boolean = phase == SkyPhase.Day,
        /** The surah [line] names in Arabic, as typed there and as the Mushaf draws it. */
        surah: Pair<String, SurahName>? = null,
        /** What the E-Ink window shows, as on Home. */
        window: WindowSky,
    ): Bitmap {
        val size = (SKY_DP * density).toInt()
        val s = size.toFloat()
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val c = skyInk(palette, phase)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        val cx = s * ARC_X
        val horizon = s * ARC_HORIZON
        val radius = s * ARC_R
        val r = 7.5f * density
        // Rising on the right, the east, and setting on the left in both languages ([arcAngle]).
        // The moon stays above the horizon, resting on it at Maghrib and at Fajr: it hung below the
        // line and wiped its end (owner, 30 Dec 2026).
        val low = if (sunUp) 0.0 else kotlin.math.asin(((r + 2 * density) / radius).toDouble())
        val angle = low + (Math.PI - 2 * low) / Math.PI * arcAngle(sun)
        val bx = cx + radius * cos(angle).toFloat()
        val by = horizon - radius * sin(angle).toFloat()
        if (!palette.eink) {
            // The sky's glow around the sun or the moon, fading out before the face's edge.
            val glow = glowOf(if (sunUp) phase else SkyPhase.Night, palette.dark)
            val edge = minOf(bx, s - bx, by, s - by)
            val gr = minOf(s * glow.radius * 1.4f, edge).coerceAtLeast(s * 0.08f)
            val gp = Paint(Paint.ANTI_ALIAS_FLAG)
            gp.shader = RadialGradient(bx, by, gr, glow.color.toArgb(), glow.color.copy(alpha = 0f).toArgb(), Shader.TileMode.CLAMP)
            canvas.drawCircle(bx, by, gr, gp)
        }

        if (palette.eink) {
            // Home's window, over the words.
            val box = RectF(0f, 10 * density, 0f, horizon + r)
            val half = box.height() * InkWindow.WIDTH / 2f
            box.left = cx - half
            box.right = cx + half
            InkWindow.draw(canvas, box, window, c.ink, palette.background.toArgb(), 1.5f * density)
        } else {
            // The arc of the day, a hairline horizon under it, and the sun where it is now.
            stroke.color = c.line
            stroke.strokeWidth = density
            canvas.drawLine(cx - radius * 1.3f, horizon, cx + radius * 1.3f, horizon, stroke)
            canvas.save()
            // No dots through the moon's opening.
            if (!sunUp) canvas.clipOutPath(android.graphics.Path().apply { addCircle(bx, by, r + 2 * density, android.graphics.Path.Direction.CW) })
            stroke.pathEffect = DashPathEffect(floatArrayOf(1.5f * density, 4.5f * density), 0f)
            canvas.drawArc(RectF(cx - radius, horizon - radius, cx + radius, horizon + radius), 180f, 180f, false, stroke)
            stroke.pathEffect = null
            canvas.restore()
            if (sunUp) {
                fill.color = if (phase == SkyPhase.Day) 0xFFFFF6DF.toInt() else 0xFFFFD49C.toInt()
                canvas.drawCircle(bx, by, r, fill)
                stroke.color = c.gold
                stroke.strokeWidth = 1.2f * density
                canvas.drawCircle(bx, by, r, stroke)
            } else {
                fill.color = 0xFFECE8D6.toInt()
                canvas.drawPath(InkWindow.crescent(bx, by, r), fill)
            }
        }
        // The words, in the band between the sun's lowest place and the beads: the title in Amiri,
        // then the line in the system font, both at the phone's text size (polish, 13 Dec 2026:
        // fixed 21 and 12 px before). The line keeps its size; the title steps down to fit.
        val beadY = s * 0.88f
        val bandTop = horizon + r + 4 * density
        val bandBottom = beadY - 4.5f * density - 6 * density
        val small = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = c.muted
            textAlign = Paint.Align.CENTER
            textSize = sp(LINE_SP).coerceAtMost((bandBottom - bandTop) * 0.36f)
        }
        val lineMetrics = small.fontMetrics
        // A drawn surah name, with all its marks, reaches higher than typed words.
        val lineUp = maxOf(-lineMetrics.ascent, (surah?.second?.ascent(false) ?: 0f) * small.textSize)
        val lineH = if (line.isEmpty()) 0f else lineMetrics.descent + lineUp
        val gap = if (line.isEmpty()) 0f else 3 * density
        val head = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = amiri ?: Typeface.DEFAULT_BOLD
            color = c.ink
            textAlign = Paint.Align.CENTER
            textSize = sp(TITLE_SP)
        }
        val ink = android.graphics.Rect()
        fun inkHeight(): Float {
            head.getTextBounds(title, 0, title.length, ink)
            return ink.height().toFloat()
        }
        val room = bandBottom - bandTop - lineH - gap
        while ((head.measureText(title) > s * 0.9f || inkHeight() > room) && head.textSize > 12 * density) head.textSize -= density / 2f
        head.getTextBounds(title, 0, title.length, ink)
        val block = ink.height() + gap + lineH
        val top = bandTop + ((bandBottom - bandTop - block) / 2f).coerceAtLeast(0f)
        val titleBase = top - ink.top
        canvas.drawText(title, cx, titleBase, head)
        if (line.isNotEmpty()) {
            val lineBase = titleBase + ink.bottom + gap + lineUp
            // Whole words only: the line steps down to fit; still too wide, it keeps its first parts
            // (the share before the surah); else it is left out rather than cut (13 Dec 2026).
            // The surah ends the line: its name there takes the drawing's width.
            fun words(text: String) = surah?.let { (typed, _) -> SurahSpan.of(text, typed)?.takeIf { it.end == text.length }?.let { text.substring(0, it.start) } }
            fun widthOf(text: String): Float {
                val before = words(text) ?: return small.measureText(text)
                return small.measureText(before) + surah!!.second.width(false) * small.textSize
            }
            val fitted = fitWhole(line, small, s * 0.9f, LINE_FLOOR_DP * density, separator, ::widthOf)
            val before = fitted?.let(::words)
            if (before != null) {
                // Right to left: the words from the right, then the name.
                val left = cx - widthOf(fitted) / 2f
                val name = surah!!.second
                name.draw(canvas, SurahName.ink(small.color), left, lineBase, small.textSize, false)
                val space = small.measureText(before) - small.measureText(before.trimEnd())
                small.textAlign = Paint.Align.LEFT
                canvas.drawText(WidgetModel.inOrder(before.trimEnd(), true), left + name.width(false) * small.textSize + space, lineBase, small)
            } else if (fitted != null) {
                canvas.drawText(fitted, cx, lineBase, small)
            }
        }

        // The day: five beads in reading order, or a line of today's progress.
        if (sittings != null) {
            val step = 17 * density
            val first = cx - step * (sittings.size - 1) / 2f
            fun bx(i: Int) = if (rtl) s - first - step * i else first + step * i
            stroke.color = c.line
            stroke.strokeWidth = density
            canvas.drawLine(bx(0), beadY, bx(sittings.lastIndex), beadY, stroke)
            val bead = 4.5f * density
            sittings.forEachIndexed { i, sitting ->
                val x = bx(i)
                when {
                    sitting.done -> {
                        fill.color = c.gold
                        canvas.drawCircle(x, beadY, bead, fill)
                    }
                    sitting.slot == now -> {
                        fill.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                        canvas.drawCircle(x, beadY, bead + 1.5f * density, fill)
                        fill.xfermode = null
                        stroke.color = c.gold
                        stroke.strokeWidth = 1.6f * density
                        canvas.drawCircle(x, beadY, bead, stroke)
                        fill.color = c.gold
                        canvas.drawCircle(x, beadY, bead * 0.4f, fill)
                    }
                    else -> {
                        fill.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                        canvas.drawCircle(x, beadY, bead, fill)
                        fill.xfermode = null
                        stroke.color = c.line
                        stroke.strokeWidth = 1.2f * density
                        canvas.drawCircle(x, beadY, bead - 0.6f * density, stroke)
                    }
                }
            }
        } else {
            val half = s * 0.3f
            stroke.strokeCap = Paint.Cap.ROUND
            stroke.strokeWidth = 3 * density
            stroke.color = c.line
            canvas.drawLine(cx - half, beadY, cx + half, beadY, stroke)
            val done = 2 * half * progress.coerceIn(0f, 1f)
            if (done > 0f) {
                stroke.color = c.gold
                if (rtl) canvas.drawLine(cx + half - done, beadY, cx + half, beadY, stroke) else canvas.drawLine(cx - half, beadY, cx - half + done, beadY, stroke)
            }
        }
        return bitmap
    }

    private const val SKY_DP = 160

    // The small widget's arc of the day, in fractions of its square: its centre, horizon and radius.
    private const val ARC_X = 0.5f
    private const val ARC_HORIZON = 0.40f
    private const val ARC_R = 0.26f

    /** Text sizes, in sp: they follow the phone's text size. */
    /**
     * [line] as drawn whole in [width]: [paint] stepped down to [floor] at the most, then the line's
     * last parts (split at [separator]) let go one by one; null when not even its first part fits.
     */
    internal fun fitWhole(line: String, paint: TextPaint, width: Float, floor: Float, separator: String, widthOf: (String) -> Float = paint::measureText): String? {
        val start = paint.textSize
        var parts = if (separator.isEmpty()) listOf(line) else line.split(separator)
        while (parts.isNotEmpty()) {
            val candidate = parts.joinToString(separator)
            paint.textSize = start
            while (widthOf(candidate) > width && paint.textSize > floor) paint.textSize -= 0.5f
            if (widthOf(candidate) <= width) return candidate
            parts = parts.dropLast(1)
        }
        paint.textSize = start
        return null
    }

    private const val LABEL_FLOOR_DP = 9f
    private const val LINE_FLOOR_DP = 10f
    private const val LABEL_SP = 13f
    private const val TITLE_SP = 21f
    private const val LINE_SP = 13f
}
