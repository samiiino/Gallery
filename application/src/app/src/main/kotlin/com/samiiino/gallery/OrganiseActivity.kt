package com.samiiino.gallery

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.tools.setToolContent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** One place for the ways to find and sort photos. */
@AndroidEntryPoint
class OrganiseActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tools = listOf(
            Triple(R.string.gallery_smart_title, R.string.gallery_smart_about, SmartAlbumsActivity::class.java),
            Triple(R.string.gallery_swipe_title, R.string.gallery_swipe_about, SwipeSortActivity::class.java),
            Triple(R.string.gallery_similar_title, R.string.gallery_similar_about, SimilarActivity::class.java),
            Triple(R.string.gallery_tags_search, R.string.gallery_tags_about, TagSearchActivity::class.java),
            Triple(R.string.gallery_calendar_title, R.string.gallery_calendar_about, CalendarActivity::class.java),
            Triple(R.string.gallery_map_title, R.string.gallery_map_about, MapActivity::class.java),
            Triple(R.string.gallery_cleaner_title, R.string.gallery_cleaner_biggest_about, CleanerActivity::class.java),
            Triple(R.string.gallery_random_title, R.string.gallery_random_about, RandomPhotoActivity::class.java),
            Triple(R.string.gallery_year_title, R.string.gallery_year_about, YearActivity::class.java),
        )
        setToolContent(preferenceStore, R.string.gallery_organise_title) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tools.forEach { (title, about, screen) ->
                    Card(onClick = { startActivity(Intent(this@OrganiseActivity, screen)) }, Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(about), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
