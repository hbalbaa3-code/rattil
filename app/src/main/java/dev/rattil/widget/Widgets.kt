package dev.rattil.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.rattil.MainActivity

/** Home-screen widgets: today's card (4×2) and the small sky (2×2). Both show what Home shows. */
object Widgets {
    /** Redraws every placed widget from the current state. Cheap when none are placed. */
    suspend fun refresh(context: Context) {
        TodayWidget().updateAll(context)
        RingWidget().updateAll(context)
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
        val model = WidgetModel.load(context)
        provideContent { TodayCard(context, model) }
    }
}

class RingWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val model = WidgetModel.load(context)
        provideContent { RingCard(context, model) }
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
    val reading = m.kind == WidgetModel.Kind.Reading
    val threadDp = m.thread?.let { it.height / res.displayMetrics.density + 6f } ?: 0f
    val wordsDp = if (m.words != null) 4f + WORDS_DP else 0f
    val core = 2 * PAD_V + line(TITLE_SP) + line(TEXT_SP) + if (reading) 8f + 4f + 4f + line(TEXT_SP) else 0f
    val room = if (size.height.value > 0f) size.height.value else Float.MAX_VALUE
    val showThread = m.thread != null && core + threadDp <= room
    val showWords = m.words != null && core + (if (showThread) threadDp else 0f) + wordsDp <= room
    Column(
        GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(hero.card.provider())
            .padding(horizontal = 18.dp, vertical = PAD_V.dp)
            .clickable(Widgets.open(context, m.openPage)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showThread) m.thread?.let {
            Image(ImageProvider(it), null, GlanceModifier.fillMaxWidth().height((it.height / res.displayMetrics.density).dp), contentScale = ContentScale.Fit)
            Spacer(GlanceModifier.height(6.dp))
        }
        Text(
            m.title,
            style = TextStyle(color = hero.gold.provider(), fontSize = TITLE_SP.sp, fontWeight = FontWeight.Medium),
            maxLines = 1,
        )
        Text(
            m.subtitle,
            style = TextStyle(color = hero.muted.provider(), fontSize = TEXT_SP.sp),
            maxLines = 1,
        )
        if (showWords) m.words?.let {
            Spacer(GlanceModifier.height(4.dp))
            Image(ImageProvider(it), null, GlanceModifier.fillMaxWidth().height(WORDS_DP.dp), contentScale = ContentScale.Fit)
        }
        if (reading) {
            Spacer(GlanceModifier.height(8.dp))
            LinearProgressIndicator(
                m.progress,
                GlanceModifier.fillMaxWidth().height(4.dp),
                color = hero.gold.provider(),
                backgroundColor = hero.track.provider(),
            )
            Spacer(GlanceModifier.height(4.dp))
            Text(m.detail, style = TextStyle(color = hero.muted.provider(), fontSize = TEXT_SP.sp), maxLines = 1)
        }
    }
}

/** Today's card: its words in sp (they follow the phone's text size), its padding and pictures in dp. */
private const val TITLE_SP = 15f
private const val TEXT_SP = 14f
private const val PAD_V = 14f
private const val WORDS_DP = 38f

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
    val spoken = listOfNotNull(m.title, m.subtitle, m.detail.takeIf { m.kind == WidgetModel.Kind.Reading })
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
