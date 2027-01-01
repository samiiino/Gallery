package com.samiiino.gallery

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.samiiino.gallery.library.HiddenMedia
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.tools.DeviceItem
import com.samiiino.gallery.tools.MediaGrid
import com.samiiino.gallery.tools.Thumbnail
import com.samiiino.gallery.tools.queryDeviceMedia
import com.samiiino.gallery.tools.setToolContent
import com.samiiino.gallery.tools.visible
import dagger.hilt.android.AndroidEntryPoint
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A month at a glance; tap a date to see that day. */
@AndroidEntryPoint
class CalendarActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore
    @Inject lateinit var hidden: HiddenMedia

    private var days by mutableStateOf<Map<LocalDate, List<DeviceItem>>>(emptyMap())
    private var month by mutableStateOf(YearMonth.now())
    private var day by mutableStateOf<LocalDate?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setToolContent(preferenceStore, R.string.gallery_calendar_title) {
            val locale = resources.configuration.locales[0]
            val open = day
            BackHandler(open != null) { day = null }
            if (open != null) {
                Text(open.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)),
                    style = MaterialTheme.typography.titleMedium)
                MediaGrid(this@CalendarActivity, days[open].orEmpty(), Modifier.weight(1f).padding(top = 8.dp))
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { step(-1) }) { Text("‹", style = MaterialTheme.typography.headlineMedium) }
                    Text(month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale) + " " + month.year,
                        Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { step(1) }) { Text("›", style = MaterialTheme.typography.headlineMedium) }
                }
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val first = WeekFields.of(locale).firstDayOfWeek
                    Row {
                        repeat(7) {
                            Text(first.plus(it.toLong()).getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                                Modifier.weight(1f), textAlign = TextAlign.Center)
                        }
                    }
                    val blank = (month.atDay(1).dayOfWeek.value - first.value + 7) % 7
                    val cells = List(blank) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
                    cells.chunked(7).forEach { week ->
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            week.forEach { Day(it, Modifier.weight(1f)) }
                            repeat(7 - week.size) { Box(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
        lifecycleScope.launch {
            days = withContext(Dispatchers.IO) {
                val zone = ZoneId.systemDefault()
                hidden.visible(queryDeviceMedia(this@CalendarActivity))
                    .groupBy { Instant.ofEpochMilli(it.taken).atZone(zone).toLocalDate() }
            }
            days.keys.maxOrNull()?.let { month = YearMonth.from(it) }
        }
    }

    /** Moves to the next month that way which has something, so empty years are not paged through. */
    private fun step(direction: Int) {
        val months = days.keys.map { YearMonth.from(it) }
        val next = if (direction < 0) months.filter { it < month }.maxOrNull() else months.filter { it > month }.minOrNull()
        month = next ?: month.plusMonths(direction.toLong())
    }

    @androidx.compose.runtime.Composable
    private fun Day(date: LocalDate?, modifier: Modifier) {
        val items = date?.let { days[it] }
        Box(modifier.aspectRatio(1f).clip(RoundedCornerShape(8.dp))
            .background(if (date == null) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer)
            .then(if (items == null) Modifier else Modifier.clickable { day = date })) {
            if (date == null) return@Box
            if (items != null) Thumbnail(items.first().uri, Modifier.matchParentSize())
            Text(date.dayOfMonth.toString(),
                Modifier.align(Alignment.TopStart)
                    .background(if (items == null) Color.Transparent else Color.Black.copy(alpha = 0.5f))
                    .padding(horizontal = 4.dp),
                color = if (items == null) MaterialTheme.colorScheme.onSurface else Color.White,
                style = MaterialTheme.typography.labelMedium)
            items?.let {
                Text(it.size.toString(), Modifier.align(Alignment.BottomEnd).background(Color.Black.copy(alpha = 0.5f))
                    .padding(horizontal = 4.dp), color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
