package dev.rattil

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.style.ResolvedTextDirection
import java.io.File

/**
 * The words on a screen, checked as the bot shoots it, at any text size: a line cut short
 * (ellipsis or lines dropped) or clipped by its box, and words lying over other words. Written
 * to text.txt beside the screenshots, one line each: screen, what, the words, where.
 * A line laid out against its own words is a fault too ("reads right to left"): Compose lays a
 * Text out in the direction around it, so an English line inside a block that is right to left in
 * both languages put its number at the wrong end (owner, build 216: "pages · the Isha sitting is
 * next 7"). Only lines whose order can show it are looked at ([misread]).
 * A word broken over two lines is a fault as well ([splitWord]).
 * Every word drawn under 14 sp goes to small.txt as well, to look at, never as a fault.
 * The Mushaf's own glyphs are drawn, not Text, so they are not looked at here.
 */
object TextAudit {
    fun check(compose: SemanticsNodeInteractionsProvider, screen: String, dir: File) {
        val nodes = runCatching {
            compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
                .fetchSemanticsNodes(atLeastOneRootRequired = false)
        }.getOrDefault(emptyList())
        val texts = nodes.filter { layoutOf(it) != null }.mapNotNull { n ->
            val words = n.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }?.trim().orEmpty()
            // Only words actually on screen: a page kept ready beside the one shown, a list row
            // composed ahead but not placed, or anything mostly out of sight is not looked at.
            // Words only TalkBack hears (no laid-out text of their own) are not words on screen.
            val seen = n.boundsInRoot
            val whole = n.layoutInfo.isPlaced && seen.width >= n.size.width * 0.9f && seen.height >= n.size.height * 0.9f
            if (words.isEmpty() || n.size.width == 0 || n.size.height == 0 || !whole) null else n to words
        }
        val found = mutableListOf<String>()
        for ((node, words) in texts) {
            val layout = layoutOf(node) ?: continue
            val lines = 0 until layout.lineCount
            when {
                // Lines dropped (a word broken off with them) or an ellipsis.
                layout.multiParagraph.didExceedMaxLines || lines.any { layout.isLineEllipsized(it) } ->
                    found += line(screen, "cut short", words, node.boundsInRoot)
                // Taller than the box it was given: its bottom (or top) is not drawn.
                // The meaning card's words scroll in their box, so running past it is not clipping.
                layout.size.height > node.size.height + 2 && !scrolls(node) -> found += line(screen, "clipped", words, node.boundsInRoot)
                // Wider than its box (a fitted label at its smallest): its ends run over what is
                // beside it. Text sized by Compose is never wider than its box, so only these.
                layout.size.width > node.size.width + 2 -> found += line(screen, "too wide", words, node.boundsInRoot)
            }
            splitWord(layout.layoutInput.text.text, (0 until layout.lineCount - 1).map { layout.getLineEnd(it) })?.let {
                found += line(screen, "word split", it, node.boundsInRoot)
            }
            misread(words, (drawn(node) ?: layout).getParagraphDirection(0) == ResolvedTextDirection.Rtl)?.let { found += line(screen, it, words, node.boundsInRoot) }
        }
        for (i in texts.indices) {
            for (j in i + 1 until texts.size) {
                val (a, wa) = texts[i]
                val (b, wb) = texts[j]
                if (a.root != b.root || related(a, b) || layered(a) != layered(b)) continue
                val both = a.boundsInRoot.intersect(b.boundsInRoot)
                // A few pixels of touching line boxes are not words over words.
                if (both.width > 6f && both.height > 6f) found += line(screen, "over", "$wa | $wb", both)
            }
        }
        if (found.isNotEmpty()) File(dir.apply { mkdirs() }, "text.txt").appendText(found.joinToString("") { "$it\n" })

        // Every word drawn under 14 sp as it looks at the usual text size (polish, 13 Dec 2026):
        // listed in small.txt to look at (screen, "small", the words, the size drawn), never a fault.
        val small = texts.mapNotNull { (node, words) ->
            val layout = layoutOf(node) ?: return@mapNotNull null
            val input = layout.layoutInput
            if (!input.style.fontSize.isSp) return@mapNotNull null
            val drawn = with(input.density) { input.style.fontSize.toPx() / density }
            if (drawn >= 13.95f) null else "$screen\tsmall\t${words.replace('\n', ' ').take(60)}\t${"%.1f".format(java.util.Locale.ROOT, drawn)} sp"
        }
        if (small.isNotEmpty()) File(dir.apply { mkdirs() }, "small.txt").appendText(small.joinToString("") { "$it\n" })
    }

    /**
     * The first word of [text] broken over two lines, its lines ending at [ends], or null: letters or
     * figures on both sides of a line's end ("Septembe / r", the letter at 200 %, 31 Dec 2026).
     */
    internal fun splitWord(text: String, ends: List<Int>): String? {
        fun word(i: Int) = text.getOrNull(i)?.let { it.isLetterOrDigit() || Character.getType(it) == Character.NON_SPACING_MARK.toInt() } == true
        val at = ends.firstOrNull { word(it - 1) && word(it) } ?: return null
        val from = (at - 1 downTo 0).takeWhile { word(it) }.last()
        val to = (at until text.length).takeWhile { word(it) }.last() + 1
        return text.substring(from, at) + " / " + text.substring(at, to)
    }

    /**
     * What is wrong with a line of [words] laid out right to left ([rtl]) or left to right, or null.
     * Words in a Unicode isolate keep their own direction and are left out (a name, an intention:
     * ui/Direction.kt). A line all in one script with nothing but letters and spaces reads the same
     * either way; one with letters of both scripts is the author's to set. Otherwise English
     * letters must be laid out left to right and Arabic ones right to left, as a figure or a full
     * stop goes to the line's other end when they are not.
     */
    internal fun misread(words: String, rtl: Boolean): String? {
        val own = words.replace(Regex("\u2068[^\u2069]*\u2069"), "")
        val arabic = own.any { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.ARABIC && Character.isLetter(it) }
        val latin = own.any { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.LATIN && Character.isLetter(it) }
        if (arabic == latin) return null
        val shows = own.any { c ->
            when (Character.getType(c).toByte()) {
                Character.NON_SPACING_MARK, Character.FORMAT, Character.SPACE_SEPARATOR, Character.LINE_SEPARATOR,
                Character.PARAGRAPH_SEPARATOR, Character.CONTROL -> false
                else -> !Character.isLetter(c)
            }
        }
        return when {
            !shows -> null
            latin && rtl -> "reads right to left"
            arabic && !rtl -> "reads left to right"
            else -> null
        }
    }

    /**
     * The words of [node] laid out as they are drawn. A Text's layout as TalkBack and tests get it
     * is laid out again without the layout's direction (a Text with no direction of its own came
     * back left to right while drawn right to left: the build 216 greeting passed), so it is laid
     * out here once more from the same input, in the direction it was drawn in.
     */
    fun drawn(node: SemanticsNode): TextLayoutResult? {
        val input = layoutOf(node)?.layoutInput ?: return null
        return runCatching {
            TextMeasurer(input.fontFamilyResolver, input.density, input.layoutDirection, 1).measure(
                text = input.text,
                style = input.style,
                overflow = input.overflow,
                softWrap = input.softWrap,
                maxLines = input.maxLines,
                placeholders = input.placeholders,
                constraints = input.constraints,
                layoutDirection = input.layoutDirection,
                density = input.density,
                fontFamilyResolver = input.fontFamilyResolver,
            )
        }.getOrNull()
    }

    fun layoutOf(node: SemanticsNode): TextLayoutResult? {
        val results = mutableListOf<TextLayoutResult>()
        runCatching { node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results) }
        return results.firstOrNull()
    }

    /**
     * Words laid over others on purpose: Home's greeting over the tagline (one fades as the other
     * comes), a reader card over its veiled page, the reader's bar over the page's foot, and the
 * welcome from a reminder over the page number it fades, and the meaning card over the page's foot.
     * Compared only with their own layer.
     */
    private fun layered(n: SemanticsNode): String? {
        var p: SemanticsNode? = n
        while (p != null) {
            val tag = p.config.getOrNull(SemanticsProperties.TestTag)
            // The reader's bar lies over the foot of the page (its number is under the bar).
            // The reader's welcome lies over the page's foot while its number fades under it.
            if (tag == "greeting" || tag == "closing-card" || tag == "reader-bar" || tag == "reader-greeting" || tag == "reader-hint" || tag == "meaning-hint" || tag == "meaning-sheet") return tag
            p = p.parent
        }
        return null
    }

    // The meaning card's words scroll inside it on purpose: at large text they run past its box.
    private fun scrolls(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.TestTag) == "meaning-text"

    private fun related(a: SemanticsNode, b: SemanticsNode): Boolean {
        fun SemanticsNode.above(other: SemanticsNode): Boolean {
            var p = other.parent
            while (p != null) {
                if (p.id == id) return true
                p = p.parent
            }
            return false
        }
        return a.above(b) || b.above(a)
    }

    private fun line(screen: String, what: String, words: String, at: Rect) =
        "$screen\t$what\t${words.replace('\n', ' ').take(90)}\t${at.left.toInt()},${at.top.toInt()} ${at.width.toInt()}x${at.height.toInt()}"
}
