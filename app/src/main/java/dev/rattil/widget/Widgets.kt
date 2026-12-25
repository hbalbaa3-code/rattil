package dev.rattil.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.appwidget.SizeMode
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.rattil.MainActivity

/** Home-screen widgets: today's card (4×2) and the small sky (2×2). Both show what Home shows. */
object Widgets {
    /**
     * Counts redraws asked for. A widget's session runs on for a while after it is drawn, and a
     * redraw asked for meanwhile only recomposes it, without [GlanceAppWidget.provideGlance]
     * loading the state again; the session watches this and loads it ([latest]).
     */
    private val asked = MutableStateFlow(0)

    /** Redraws every placed widget from the current state. Cheap when none are placed. */
    suspend fun refresh(context: Context) {
        asked.update { it + 1 }
        TodayWidget().updateAll(context)
        RingWidget().updateAll(context)
    }

    /** Where a session begins: the redraws asked for so far. */
    internal val askedSoFar: Int get() = asked.value

    /** The model to draw: [first] (loaded when the session began, at [from]), or a newer one once a redraw is asked for. */
    @Composable
    internal fun latest(context: Context, first: WidgetModel, from: Int): WidgetModel {
        val now by asked.collectAsState()
        var model by remember { mutableStateOf(first) }
        LaunchedEffect(now) {
            if (now != from) runCatching { WidgetModel.load(context) }.onSuccess { model = it }
        }
        return model
    }

    /** Opens the reader at [page], or the app's home when null. */
    fun open(context: Context, page: Int?): Action = actionStartActivity(
        Intent(context, MainActivity::class.java)
            .setAction(if (page != null) ACTION_READ else Intent.ACTION_MAIN)
            .putExtra(MainActivity.EXTRA_PAGE, page ?: 0)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
    )

    private const val ACTION_READ = "dev.rattil.action.READ"
}

private fun Color.provider() = ColorProvider(this)

class TodayWidget : GlanceAppWidget() {
    // Laid out for the size it has on the home screen: what does not fit at the phone's text
    // size is left out, least needed first, rather than cut off at the card's edge.
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val from = Widgets.askedSoFar
        val model = WidgetModel.load(context)
        provideContent { TodayCard(context, Widgets.latest(context, model, from)) }
    }
}

class RingWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val from = Widgets.askedSoFar
        val model = WidgetModel.load(context)
        provideContent { RingCard(context, Widgets.latest(context, model, from)) }
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}

class RingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RingWidget()
}

@Composable
private fun TodayCard(context: Context, m: WidgetModel) {
    val hero = m.hero
    // What fits, from the height the launcher gives and the phone's text size (polish, 13 Dec
    // 2026: the words were 12 and 13 sp and stayed so; at a large text size the card ran over).
    val size = LocalSize.current
    val res = context.resources
    val scale = res.configuration.fontScale.coerceAtLeast(1f)
    fun line(sp: Float) = sp * scale * LINE_HEIGHT
    // The bar and the line under it: a sitting's count, or during a break where reading goes on.
    val reading = m.kind == WidgetModel.Kind.Reading || m.detail.isNotEmpty()
    val threadDp = m.thread?.let { it.height / res.displayMetrics.density + 6f } ?: 0f
    val wordsDp = if (m.words != null) 4f + WORDS_DP else 0f
    val top = 2 * PAD_V + line(TITLE_SP) + (m.surah?.let { it.height / res.displayMetrics.density } ?: line(TEXT_SP))
    val room = if (size.height.value > 0f) size.height.value else Float.MAX_VALUE
    // At a large text size the last line goes before anything is cut (tester, build 218: at 200 %
    // it was sliced in half, in Arabic it went missing under the edge).
    val showDetail = reading && top + 8f + 4f + 4f + line(TEXT_SP) <= room
    val core = top + if (showDetail) 8f + 4f + 4f + line(TEXT_SP) else 0f
    val showThread = m.thread != null && core + threadDp <= room
    val showWords = m.words != null && core + (if (showThread) threadDp else 0f) + wordsDp <= room
    // The launcher lays the card out in the phone's direction; Rattil's language may run the
    // other way (Arabic in Rattil on a phone in English): its words then start from the other side.
    val phoneRtl = android.content.res.Resources.getSystem().configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL
    val across = phoneRtl != m.rtl
    // Each line is laid out the width of the card, on the side Rattil's language starts from, set
    // by the absolute side rather than the phone's start (tester, build 218: Arabic sat on the left
    // of an English phone), its words kept in their own order ([WidgetModel.inOrder]).
    val side = if (m.rtl) androidx.glance.text.TextAlign.Right else androidx.glance.text.TextAlign.Left
    // A line too long for the card at this text size keeps its words whole: the minutes go first
    // (tester, build 218: "about 11 minut…" at 130 %).
    val widthDp = if (size.width.value > 0f) size.width.value - 36f else Float.MAX_VALUE
    val detail = if (m.detail.length * TEXT_SP * scale * CHAR_WIDTH > widthDp) m.detailShort else m.detail
    Column(
        GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(hero.card.provider())
            .padding(horizontal = 18.dp, vertical = PAD_V.dp)
            .clickable(Widgets.open(context, m.openPage)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = if (across) Alignment.End else Alignment.Start,
    ) {
        if (showThread) m.thread?.let {
            Image(ImageProvider(it), null, GlanceModifier.fillMaxWidth().height((it.height / res.displayMetrics.density).dp), contentScale = ContentScale.Fit)
            Spacer(GlanceModifier.height(6.dp))
        }
        Text(
            WidgetModel.inOrder(m.title, m.rtl),
            style = TextStyle(color = hero.gold.provider(), fontSize = TITLE_SP.sp, fontWeight = FontWeight.Medium, textAlign = side),
            maxLines = 1,
            modifier = GlanceModifier.fillMaxWidth(),
        )
        val surah = m.surah
        if (surah != null) {
            // The surah's name as the Mushaf draws it, on the side the lines start from.
            val dp = res.displayMetrics.density
            Image(ImageProvider(surah), m.subtitle, GlanceModifier.width((surah.width / dp).dp).height((surah.height / dp).dp), contentScale = ContentScale.Fit)
        } else {
            Text(
                WidgetModel.inOrder(m.subtitle, m.rtl),
                style = TextStyle(color = hero.muted.provider(), fontSize = TEXT_SP.sp, textAlign = side),
                maxLines = 1,
                modifier = GlanceModifier.fillMaxWidth(),
            )
        }
        if (showWords) m.words?.let {
            Spacer(GlanceModifier.height(4.dp))
            Image(ImageProvider(it), null, GlanceModifier.fillMaxWidth().height(WORDS_DP.dp), contentScale = ContentScale.Fit)
        }
        if (showDetail) {
            Spacer(GlanceModifier.height(8.dp))
            if (across) {
                // A widget's own bar fills from the phone's side: drawn, from the language's own.
                val widthDp = if (size.width.value > 0f) (size.width.value - 36f).coerceAtLeast(40f) else BAR_WIDTH_DP
                val bar = WidgetArt.bar(m.progress, hero, (widthDp * res.displayMetrics.density).toInt(), res.displayMetrics.density, m.rtl)
                Image(ImageProvider(bar), null, GlanceModifier.fillMaxWidth().height(4.dp), contentScale = ContentScale.FillBounds)
            } else {
                LinearProgressIndicator(
                    m.progress,
                    GlanceModifier.fillMaxWidth().height(4.dp),
                    color = hero.gold.provider(),
                    backgroundColor = hero.track.provider(),
                )
            }
            Spacer(GlanceModifier.height(4.dp))
            Text(
                WidgetModel.inOrder(detail, m.rtl),
                style = TextStyle(color = hero.muted.provider(), fontSize = TEXT_SP.sp, textAlign = side),
                maxLines = 1,
                modifier = GlanceModifier.fillMaxWidth(),
            )
        }
    }
}

/** Today's card: its words in sp (they follow the phone's text size), its padding and pictures in dp. */
private const val TITLE_SP = 15f
internal const val TEXT_SP = 14f
private const val PAD_V = 14f
private const val WORDS_DP = 44f

/** A letter's width for its text size, on the generous side, to tell when a line will not fit. */
private const val CHAR_WIDTH = 0.52f

/** The drawn bar's width when the launcher has not said the card's size. */
private const val BAR_WIDTH_DP = 264f

/** A line's height for its text size, with room for Arabic's marks (generous: better left out than cut). */
private const val LINE_HEIGHT = 1.45f

/**
 * The small widget: the sky of the moment as on Home, the sun (or the crescent) on its arc,
 * the next sitting, and the day's five sittings as beads. The sky is cropped to the widget's
 * shape; the face is fitted whole over it.
 */
@Composable
private fun RingCard(context: Context, m: WidgetModel) {
    // Pictures only, so TalkBack is told in words what the face shows (accessibility review,
    // 11 Dec 2026: on the home screen it said nothing).
    val spoken = listOfNotNull(m.title, m.subtitle, m.detail.takeIf { it.isNotEmpty() })
        .filter { it.isNotBlank() }
        .joinToString(". ")
    Box(
        GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .semantics { contentDescription = spoken }
            .clickable(Widgets.open(context, m.openPage)),
        contentAlignment = Alignment.Center,
    ) {
        Image(ImageProvider(m.skyBack), null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Image(ImageProvider(m.skyFront), null, GlanceModifier.fillMaxSize().padding(6.dp), contentScale = ContentScale.Fit)
    }
}
