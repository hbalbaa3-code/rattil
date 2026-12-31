package dev.rattil.model

/**
 * The sizes the Mushaf's words can be read at. The first is the usual one, each page whole on the
 * screen; at the larger ones the same page is taller than the screen and is scrolled down. The
 * words of a page never change with its size, so a Khatma counts the same pages at every one.
 */
object TextSteps {
    /** Each step against the usual size. */
    private val factors = floatArrayOf(1f, 1.2f, 1.4f, 1.65f, 1.9f)

    val COUNT = factors.size

    /** No line may be narrower than the longest words that are never parted, in ems (PageFlow). */
    const val NARROWEST_LINE = 7.2f

    /** How far a letter's stroke may pass its line's end, in ems: it must stay within the page's margin. */
    const val OVERHANG = 0.27f

    /** A page's words may be this much smaller or larger than their step, where its lines then sit better (PageFlow). */
    const val LEAST = 0.92f
    const val MOST = 1.04f

    /** The words' size at [step] where the [usual] size is known, on a line [width] wide with at most [margin] beside it. */
    fun size(usual: Float, step: Int, width: Float, margin: Float): Float =
        minOf(usual * factors[step.coerceIn(0, COUNT - 1)], width / NARROWEST_LINE, margin / (OVERHANG * MOST))
}
