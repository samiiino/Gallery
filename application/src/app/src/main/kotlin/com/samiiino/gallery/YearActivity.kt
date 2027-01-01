package com.samiiino.gallery

import android.os.Bundle
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.samiiino.gallery.library.HiddenMedia
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.tools.DeviceItem
import com.samiiino.gallery.tools.Thumbnail
import com.samiiino.gallery.tools.queryDeviceMedia
import com.samiiino.gallery.tools.setToolContent
import com.samiiino.gallery.tools.visible
import dagger.hilt.android.AndroidEntryPoint
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId
import java.time.format.TextStyle
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A year's photos and videos in numbers. */
@AndroidEntryPoint
class YearActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore
    @Inject lateinit var hidden: HiddenMedia

    private var years by mutableStateOf<Map<Int, List<Pair<LocalDate, DeviceItem>>>?>(null)
    private var chosen by mutableStateOf<Int?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setToolContent(preferenceStore, R.string.gallery_year_title) {
            val all = years
            val year = chosen
            when {
                all == null -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                year == null -> Text(stringResource(R.string.gallery_tools_no_photos))
                else -> {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        all.keys.sortedDescending().forEach { option ->
                            FilterChip(selected = option == year, onClick = { chosen = option },
                                label = { Text(option.toString()) })
                        }
                    }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Recap(all.getValue(year))
                    }
                }
            }
        }
        lifecycleScope.launch {
            val found = withContext(Dispatchers.IO) {
                val zone = ZoneId.systemDefault()
                hidden.visible(queryDeviceMedia(this@YearActivity))
                    .map { Instant.ofEpochMilli(it.taken).atZone(zone).toLocalDate() to it }
                    .groupBy { it.first.year }
            }
            chosen = found.keys.maxOrNull()
            years = found
        }
    }

    @Composable
    private fun Recap(items: List<Pair<LocalDate, DeviceItem>>) {
        val locale = resources.configuration.locales[0]
        val days = remember(items) { items.groupBy { it.first } }
        val busiest = days.maxBy { it.value.size }
        val months = remember(items) { items.groupingBy { it.first.month }.eachCount() }
        val top = months.maxBy { it.value }
        val album = remember(items) {
            items.filter { it.second.bucketName.isNotEmpty() }.groupingBy { it.second.bucketName }.eachCount()
                .maxByOrNull { it.value }
        }
        Stat(stringResource(R.string.gallery_year_photos), items.count { !it.second.video }.toString())
        Stat(stringResource(R.string.gallery_year_videos), items.count { it.second.video }.toString())
        Stat(stringResource(R.string.gallery_year_size),
            Formatter.formatShortFileSize(this, items.sumOf { it.second.size }))
        Stat(stringResource(R.string.gallery_year_days), days.size.toString())
        Stat(stringResource(R.string.gallery_year_busiest_day),
            DateUtils.formatDateTime(this, busiest.key.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_NO_YEAR) + " · " + busiest.value.size)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val shown = busiest.value.take(4)
            shown.forEach { Thumbnail(it.second.uri, Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(10.dp))) }
            repeat(4 - shown.size) { Box(Modifier.weight(1f)) }
        }
        Stat(stringResource(R.string.gallery_year_busiest_month),
            top.key.getDisplayName(TextStyle.FULL_STANDALONE, locale) + " · " + top.value)
        album?.let { Stat(stringResource(R.string.gallery_year_album), it.key + " · " + it.value) }
        Month.entries.forEach { month ->
            val count = months[month] ?: 0
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(month.getDisplayName(TextStyle.SHORT_STANDALONE, locale), Modifier.width(48.dp),
                    style = MaterialTheme.typography.labelMedium)
                Box(Modifier.weight(1f)) {
                    Box(Modifier.fillMaxWidth(count.toFloat() / top.value).height(12.dp)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp)))
                }
                Text(count.toString(), Modifier.width(56.dp).padding(start = 8.dp),
                    style = MaterialTheme.typography.labelMedium)
            }
        }
    }

    @Composable
    private fun Stat(label: String, value: String) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text(label, style = MaterialTheme.typography.labelMedium)
                Text(value, style = MaterialTheme.typography.headlineSmall)
            }
        }
    }
}
