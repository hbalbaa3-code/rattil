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
    Column(
        GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(hero.card.provider())
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .clickable(Widgets.open(context, m.openPage)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        m.thread?.let {
            Image(ImageProvider(it), null, GlanceModifier.fillMaxWidth().height(34.dp), contentScale = ContentScale.Fit)
            Spacer(GlanceModifier.height(6.dp))
        }
        Text(
            m.title,
            style = TextStyle(color = hero.gold.provider(), fontSize = 13.sp, fontWeight = FontWeight.Medium),
            maxLines = 1,
        )
        Text(
            m.subtitle,
            style = TextStyle(color = hero.muted.provider(), fontSize = 12.sp),
            maxLines = 1,
        )
        m.words?.let {
            Spacer(GlanceModifier.height(4.dp))
            Image(ImageProvider(it), null, GlanceModifier.fillMaxWidth().height(38.dp), contentScale = ContentScale.Fit)
        }
        if (m.kind == WidgetModel.Kind.Reading) {
            Spacer(GlanceModifier.height(8.dp))
            LinearProgressIndicator(
                m.progress,
                GlanceModifier.fillMaxWidth().height(4.dp),
                color = hero.gold.provider(),
                backgroundColor = hero.track.provider(),
            )
            Spacer(GlanceModifier.height(4.dp))
            Text(m.detail, style = TextStyle(color = hero.muted.provider(), fontSize = 12.sp), maxLines = 1)
        }
    }
}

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
