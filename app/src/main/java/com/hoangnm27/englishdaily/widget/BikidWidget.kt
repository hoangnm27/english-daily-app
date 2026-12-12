package com.hoangnm27.englishdaily.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.hoangnm27.englishdaily.EnglishDailyApp
import com.hoangnm27.englishdaily.MainActivity
import com.hoangnm27.englishdaily.R
import com.hoangnm27.englishdaily.data.ProgressRepository
import com.hoangnm27.englishdaily.data.today
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** What the widget shows. Loaded once per update, off the main thread. */
data class WidgetData(
    val streak: String,
    val todayXp: Int,
    val doneToday: Boolean,
    val en: String,
    val vi: String,
    val level: String,
) {
}

private val Ink = Color(0xFF1F1E1C)
private val Red = Color(0xFF9E4A42)
private val Muted = Color(0xFF5C5955)

/**
 * Home-screen widget in a manga panel style: ink border, screen-tone dots, a speech balloon and the
 * BiKid mascot. Two sizes: a small square (streak + continue) and a wide one that adds the phrase of
 * the day. Every tap opens the app.
 */
class BikidWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(setOf(SMALL, WIDE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = load(context)
        provideContent { Panel(data) }
    }

    private suspend fun load(context: Context): WidgetData = withContext(Dispatchers.IO) {
        val c = (context.applicationContext as EnglishDailyApp).container
        val stats = c.progress.stats.first()
        val profile = c.prefs.profile.first()
        val hidden = c.db.dao().hiddenKeys("phrase").first().toSet()
        val phrase = PhraseOfDay.pick(c.content.phrasebank.phrases, profile.level, today(), hidden)
        WidgetData(
            streak = stats.streakText,
            todayXp = stats.todayXp,
            doneToday = stats.todayCounts,
            en = phrase?.en ?: "Practice a little every day.",
            vi = phrase?.vi ?: "Luyện một chút mỗi ngày.",
            level = phrase?.level ?: profile.level,
        )
    }

    companion object {
        val SMALL = DpSize(110.dp, 110.dp)
        val WIDE = DpSize(250.dp, 110.dp)

        /** Redraws every placed widget; call after progress changes. Safe when none is placed. */
        suspend fun refresh(context: Context) {
            runCatching { BikidWidget().updateAll(context) }
        }
    }
}

class BikidWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BikidWidget()
}

@Composable
private fun Panel(d: WidgetData) {
    val wide = LocalSize.current.width >= BikidWidget.WIDE.width
    Box(
        modifier = GlanceModifier.fillMaxSize()
            .background(ImageProvider(R.drawable.widget_frame))
            .clickable(actionStartActivity<MainActivity>()),
        contentAlignment = Alignment.TopEnd,
    ) {
        // Screen-tone dots sit in the empty corner of each layout: behind the mascot when wide, top-right when small.
        Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = if (wide) Alignment.BottomStart else Alignment.TopEnd) {
            Image(
                provider = ImageProvider(if (wide) R.drawable.widget_halftone_bl else R.drawable.widget_halftone),
                contentDescription = null,
                modifier = GlanceModifier.size(if (wide) 110.dp else 84.dp).padding(3.dp),
                contentScale = ContentScale.Fit,
            )
        }
        if (wide) Wide(d) else Small(d)
    }
}

@Composable
private fun Small(d: WidgetData) {
    Column(modifier = GlanceModifier.fillMaxSize().padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(ImageProvider(R.drawable.bikid_mascot), "BiKid", GlanceModifier.size(46.dp))
            Spacer(GlanceModifier.width(6.dp))
            Column {
                Text("${d.streak}", style = TextStyle(color = ColorProvider(Red), fontSize = 26.sp, fontWeight = FontWeight.Bold))
                Text("ngày liên tiếp", style = TextStyle(color = ColorProvider(Ink), fontSize = 11.sp))
            }
        }
        Spacer(GlanceModifier.defaultWeight())
        ContinueButton(d, GlanceModifier.fillMaxWidth())
    }
}

@Composable
private fun Wide(d: WidgetData) {
    Row(modifier = GlanceModifier.fillMaxSize().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = GlanceModifier.width(72.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(ImageProvider(R.drawable.bikid_mascot), "BiKid", GlanceModifier.size(68.dp))
            Spacer(GlanceModifier.height(4.dp))
            Box(
                modifier = GlanceModifier.background(ImageProvider(R.drawable.widget_tag)).padding(horizontal = 8.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("${d.streak} ngày", style = TextStyle(color = ColorProvider(Ink), fontSize = 12.sp, fontWeight = FontWeight.Bold))
            }
        }
        Column(modifier = GlanceModifier.defaultWeight().fillMaxSize()) {
            Row(modifier = GlanceModifier.defaultWeight().fillMaxWidth()) {
                Column(modifier = GlanceModifier.padding(top = 12.dp)) {
                    Image(ImageProvider(R.drawable.widget_bubble_tail), null, GlanceModifier.width(12.dp).height(16.dp))
                }
                Column(
                    modifier = GlanceModifier.defaultWeight().fillMaxSize()
                        .background(ImageProvider(R.drawable.widget_bubble))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Câu hôm nay - ${d.level}", style = TextStyle(color = ColorProvider(Red), fontSize = 11.sp, fontWeight = FontWeight.Bold))
                    Text(d.en, maxLines = 3, style = TextStyle(color = ColorProvider(Ink), fontSize = 17.sp, fontWeight = FontWeight.Bold))
                    Spacer(GlanceModifier.height(2.dp))
                    Text(d.vi, maxLines = 2, style = TextStyle(color = ColorProvider(Muted), fontSize = 13.sp))
                }
            }
            Spacer(GlanceModifier.height(6.dp))
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val status = if (d.doneToday) "Hôm nay: xong" else "Hôm nay: học 1 bài để giữ chuỗi"
                Text(status, modifier = GlanceModifier.defaultWeight().padding(start = 12.dp),
                    style = TextStyle(color = ColorProvider(Ink), fontSize = 11.sp, fontWeight = FontWeight.Medium))
                ContinueButton(d, GlanceModifier.width(100.dp))
            }
        }
    }
}

@Composable
private fun ContinueButton(d: WidgetData, modifier: GlanceModifier) {
    Box(
        modifier = modifier.height(36.dp)
            .background(ImageProvider(R.drawable.widget_button))
            .padding(end = 3.dp, bottom = 3.dp)
            .clickable(actionStartActivity<MainActivity>()),
        contentAlignment = Alignment.Center,
    ) {
        Text(if (d.doneToday) "Ôn thêm" else "Học tiếp",
            style = TextStyle(color = ColorProvider(Color.White), fontSize = 14.sp, fontWeight = FontWeight.Bold))
    }
}
