package dev.rattil.model

import kotlinx.serialization.Serializable

/** The five prayers, in the order of the day. */
@Serializable
enum class Prayer { Fajr, Dhuhr, Asr, Maghrib, Isha }

/** The light outside, for the home screen's sky. */
enum class SkyPhase { Dawn, Day, Dusk, Night }

/** The moment of the day a Quran line is chosen for. */
enum class Moment { Fajr, Day, Dusk, Night }

/** When a sitting is read: after one of the prayers, or at a time of day the reader chose. */
sealed interface Slot {
    data class After(val prayer: Prayer) : Slot

    /** [minute] after midnight, on the city's clock. */
    data class At(val minute: Int) : Slot
}

/** One of the day's sittings: a share of today's portion, after a prayer or at a set time. */
data class Sitting(
    val slot: Slot,
    val firstPage: Int,
    val lastPage: Int,
    val read: Int,
    /** Read in quarters: how many it holds, ending where the last of them ends (0: in pages). */
    val quarters: Int = 0,
) {
    constructor(prayer: Prayer, firstPage: Int, lastPage: Int, read: Int) : this(Slot.After(prayer), firstPage, lastPage, read)

    /** The prayer it follows; null for a sitting at a set time. */
    val prayer: Prayer? get() = (slot as? Slot.After)?.prayer
    val pages: Int get() = lastPage - firstPage + 1
    val done: Boolean get() = read >= pages
}

private const val SUNRISE_GLOW = 60
private const val DUSK_LEAD = 40

/** The prayer whose time it is at [minute] (minutes after midnight). Before Fajr is still Isha. */
fun DayTimes.prayerAt(minute: Int): Prayer = when {
    minute < fajr -> Prayer.Isha
    minute < dhuhr -> Prayer.Fajr
    minute < asr -> Prayer.Dhuhr
    minute < maghrib -> Prayer.Asr
    minute < isha -> Prayer.Maghrib
    else -> Prayer.Isha
}

fun DayTimes.skyAt(minute: Int): SkyPhase = when {
    minute < fajr || minute >= isha -> SkyPhase.Night
    minute < sunrise + SUNRISE_GLOW -> SkyPhase.Dawn
    minute < maghrib - DUSK_LEAD -> SkyPhase.Day
    else -> SkyPhase.Dusk
}

/**
 * The moment Home's Quran line is chosen for, on the prayer times themselves and not on the sky:
 * the sky keeps dawn's glow for an hour after sunrise, but the Fajr line (Al-Isra 17:78) is for
 * Fajr's own time, which ends at sunrise (owner, 22 Dec 2026: it still showed after shurooq).
 * From sunrise the day's line; the dusk line from [DUSK_LEAD] before Maghrib until Isha, and the
 * night's from Isha until Fajr, as the sky.
 */
fun DayTimes.momentAt(minute: Int): Moment = when {
    minute < fajr || minute >= isha -> Moment.Night
    minute < sunrise -> Moment.Fajr
    minute < maghrib - DUSK_LEAD -> Moment.Day
    else -> Moment.Dusk
}

/**
 * The sky between two of its looks: [from] melting into [to] by [t] (0 to 1, already eased),
 * with [deep] (0 to 1) for how far the night has deepened in the hours before Fajr. The sky
 * moves through the day without steps: dawn from Fajr to sunrise, day after it, warmer towards
 * Maghrib, night after it until Isha, and deeper until the next Fajr.
 */
data class SkyBlend(val from: SkyPhase, val to: SkyPhase, val t: Float, val deep: Float = 0f) {
    /** How much of the night is in the sky, 0 to 1. */
    val night: Float
        get() = (if (from == SkyPhase.Night) 1f - t else 0f) + (if (to == SkyPhase.Night) t else 0f)

    /** Whether words on the sky are drawn light: once the night is the larger part of it. */
    val dark: Boolean get() = night >= 0.5f

    /** How much of [phase] is in the sky, 0 to 1. */
    fun weight(phase: SkyPhase): Float =
        (if (from == phase) 1f - t else 0f) + (if (to == phase) t else 0f)
}

/** How long before Maghrib the day starts to warm, in minutes. */
private const val WARMING = 100

fun DayTimes.skyBlendAt(minute: Int): SkyBlend {
    fun eased(a: Int, b: Int): Float {
        val x = ((minute - a).toFloat() / (b - a).coerceAtLeast(1)).coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }
    val day = 24 * 60
    val warm = (maghrib - WARMING).coerceAtLeast(sunrise + SUNRISE_GLOW)
    return when {
        minute in fajr until sunrise -> SkyBlend(SkyPhase.Night, SkyPhase.Dawn, eased(fajr, sunrise), deep = 1f)
        minute in sunrise until sunrise + SUNRISE_GLOW -> SkyBlend(SkyPhase.Dawn, SkyPhase.Day, eased(sunrise, sunrise + SUNRISE_GLOW))
        minute in sunrise + SUNRISE_GLOW until warm -> SkyBlend(SkyPhase.Day, SkyPhase.Day, 0f)
        minute in warm until maghrib -> SkyBlend(SkyPhase.Day, SkyPhase.Dusk, eased(warm, maghrib))
        minute in maghrib until isha -> SkyBlend(SkyPhase.Dusk, SkyPhase.Night, eased(maghrib, isha))
        else -> {
            // From Isha to Fajr, across midnight: the night deepens over its second half.
            val since = if (minute >= isha) minute - isha else minute + day - isha
            val length = (fajr + day - isha).coerceAtLeast(1)
            val x = ((since - length / 2f) / (length / 2f)).coerceIn(0f, 1f)
            SkyBlend(SkyPhase.Night, SkyPhase.Night, 0f, deep = x * x * (3f - 2f * x))
        }
    }
}

/**
 * Where the sun (or by night the moon) is along its arc: 0 rising, 1 setting. By day from
 * sunrise to Maghrib; by night from Maghrib to the next Fajr.
 */
fun DayTimes.sunAt(minute: Int): Float {
    val day = maghrib - sunrise
    val night = 24 * 60 - day - (sunrise - fajr)
    return when {
        minute in sunrise until maghrib -> (minute - sunrise) / day.toFloat()
        minute >= maghrib -> (minute - maghrib) / night.toFloat()
        minute < fajr -> (minute + 24 * 60 - maghrib) / night.toFloat()
        else -> 0f // between Fajr and sunrise: still at the horizon
    }.coerceIn(0f, 1f)
}

/**
 * What stands in the E-Ink window: the sun while it is up, else the moon, at [position] along its
 * way (0 rising in the east, 1 setting in the west); how many of the [stars] are out, 0 to 1; and
 * how much of the day's [light] is left, or already come, at the horizon.
 */
data class WindowSky(val sunUp: Boolean, val position: Float, val stars: Float, val light: Float)

/**
 * The window follows the sky outside (owner, 30 Dec 2026): the stars come out one by one from
 * Maghrib, all are out from Isha until Fajr, and they go as the light comes until sunrise. The moon
 * crosses from Maghrib to Fajr and stays low in the west until the sun is up.
 */
fun DayTimes.windowAt(minute: Int): WindowSky = when {
    minute in sunrise until maghrib -> WindowSky(true, sunAt(minute), 0f, 0f)
    minute in maghrib until isha -> ((minute - maghrib) / (isha - maghrib).coerceAtLeast(1).toFloat()).let { WindowSky(false, sunAt(minute), it, 1f - it) }
    minute in fajr until sunrise -> ((minute - fajr) / (sunrise - fajr).coerceAtLeast(1).toFloat()).let { WindowSky(false, 1f, 1f - it, it) }
    else -> WindowSky(false, sunAt(minute), 1f, 0f)
}

/**
 * Where the sun (or the moon) at [position] stands on a drawn arc, as an angle: 0 at the arc's
 * right end, the east, where it rises; PI at its left end, the west, where it sets. The same in
 * every language, never mirrored with the layout (owner, 14 Dec 2026: "the sun must always rise
 * from east"; it rose on the left in the English widget). East is on the right as on a map, and as
 * Home has always drawn it.
 */
fun arcAngle(position: Float): Double = Math.PI * position.coerceIn(0f, 1f)

/** Splits [pages] over [count] sittings as evenly as possible, the larger shares first. */
fun splitIntoSittings(pages: Int, count: Int = 5): IntArray {
    val base = pages / count
    val extra = pages % count
    return IntArray(count) { i -> base + if (i < extra) 1 else 0 }
}

/**
 * Today's portion as sittings, one after each of [prayers] (the five by default), each with
 * how much of it is read. Null when the portion is too small to share out (fewer pages than
 * sittings), or while the plan has not begun. Read in quarters, each sitting takes whole
 * quarters, the earlier ones the extra; with fewer quarters than sittings the last sittings
 * are free that day and left out.
 */
fun DayPortion.sittings(prayers: List<Prayer> = Prayer.entries): List<Sitting>? =
    shared(prayers.map { Slot.After(it) })

/** Today's portion as sittings at the times of day the reader chose ([minutes] after midnight). */
fun DayPortion.sittingsAt(minutes: List<Int>): List<Sitting>? =
    shared(minutes.distinct().sorted().map { Slot.At(it) })

private fun DayPortion.shared(slots: List<Slot>): List<Sitting>? {
    if (waiting || slots.isEmpty()) return null
    if (quarters > 0) return sharedInQuarters(slots)
    if (goal < slots.size) return null
    val shares = splitIntoSittings(goal, slots.size)
    var first = firstPage
    var readLeft = read
    return slots.mapIndexed { i, slot ->
        val pages = shares[i]
        val sitting = Sitting(slot, first, first + pages - 1, readLeft.coerceIn(0, pages))
        readLeft -= pages
        first += pages
        sitting
    }
}

/** Quarters for each of [count] sittings: as even as can be, the earlier ones the extra; 0 is a free one. */
fun splitQuarters(quarters: Int, count: Int): IntArray =
    if (quarters >= count) splitIntoSittings(quarters, count) else IntArray(count) { if (it < quarters) 1 else 0 }

private fun DayPortion.sharedInQuarters(slots: List<Slot>): List<Sitting> {
    val counts = splitQuarters(quarters, slots.size)
    var q = firstQuarter - 1
    var first = firstPage
    var readLeft = read
    return slots.indices.filter { counts[it] > 0 }.map { i ->
        q += counts[i]
        val last = maxOf(first, minOf(Quarters.endPage(q), lastPage))
        val pages = last - first + 1
        val sitting = Sitting(slots[i], first, last, readLeft.coerceIn(0, pages), counts[i])
        readLeft -= pages
        first = last + 1
        sitting
    }
}

/** The share to read next, and the slot (prayer or time) to name it after. */
data class NextShare(val sitting: Sitting, val nameAfter: Slot)

/**
 * The slot of this moment: after prayers, the prayer whose time it is ([now]); at set times,
 * the latest one already reached by [minute] (null before the first).
 */
fun List<Sitting>.slotNow(now: Prayer, minute: Int): Slot? = when (firstOrNull()?.slot) {
    is Slot.At -> lastOrNull { s -> (s.slot as? Slot.At)?.let { it.minute <= minute } == true }?.slot
    else -> Slot.After(now)
}

/**
 * The first unread sitting. When reading has fallen behind the day it is named after the
 * slot of this moment ("Isha sitting" at night, even if it is the Fajr share; the 9 pm sitting
 * at night, even if it is the morning's), and after its own slot when reading is ahead.
 * Behind, every share due by now is read together as this moment's one sitting (tester, build
 * 218: three shares read late each said "Isha sitting ends here", and "Next: Isha sitting" came
 * after the Isha sitting itself).
 */
fun List<Sitting>.nextShare(now: Prayer, minute: Int = 0): NextShare? {
    val i = indexOfFirst { !it.done }
    if (i < 0) return null
    val next = this[i]
    val name = when (val own = next.slot) {
        is Slot.After -> Slot.After(if (own.prayer.ordinal < now.ordinal) now else own.prayer)
        is Slot.At -> (slotNow(now, minute) as? Slot.At)?.takeIf { it.minute > own.minute } ?: own
    }
    if (name == next.slot) return NextShare(next, name)
    val due = drop(i).takeWhile { it.dueBy(name) }
    val last = due.last()
    val together = next.copy(lastPage = last.lastPage, read = due.sumOf { it.read }, quarters = due.sumOf { it.quarters })
    return NextShare(together, name)
}

/** Whether this sitting's own time has come by [slot]'s. */
private fun Sitting.dueBy(slot: Slot): Boolean = when (val own = this.slot) {
    is Slot.After -> (slot as? Slot.After)?.let { own.prayer.ordinal <= it.prayer.ordinal } ?: true
    is Slot.At -> (slot as? Slot.At)?.let { own.minute <= it.minute } ?: true
}

/** Whether the next share is behind the day (named after this moment, not its own slot). */
val NextShare.behind: Boolean get() = nameAfter != sitting.slot
