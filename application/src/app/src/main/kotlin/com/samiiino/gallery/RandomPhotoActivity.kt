package com.samiiino.gallery

import android.content.Intent
import android.os.Bundle
import android.text.format.DateUtils
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.samiiino.gallery.library.HiddenMedia
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.tools.DeviceItem
import com.samiiino.gallery.tools.loadSmall
import com.samiiino.gallery.tools.queryDeviceMedia
import com.samiiino.gallery.tools.setToolContent
import com.samiiino.gallery.tools.visible
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Shows one photo or video picked by chance. */
@AndroidEntryPoint
class RandomPhotoActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore
    @Inject lateinit var hidden: HiddenMedia

    private var all by mutableStateOf<List<DeviceItem>?>(null)
    private var current by mutableStateOf<DeviceItem?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setToolContent(preferenceStore, R.string.gallery_random_title) {
            val item = current
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when {
                    all == null -> CircularProgressIndicator()
                    item == null -> Text(stringResource(R.string.gallery_tools_no_photos))
                    else -> {
                        val bitmap by produceState<android.graphics.Bitmap?>(null, item.uri) {
                            value = null
                            value = withContext(Dispatchers.IO) { loadSmall(this@RandomPhotoActivity, item.uri, 1600) }
                        }
                        bitmap?.let {
                            Image(it.asImageBitmap(), null, Modifier.fillMaxSize().clickable { open(item) },
                                contentScale = ContentScale.Fit)
                        } ?: CircularProgressIndicator()
                    }
                }
            }
            if (item != null) {
                Text(DateUtils.formatDateTime(this@RandomPhotoActivity, item.taken,
                    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR), Modifier.padding(top = 8.dp))
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { open(item) }, Modifier.weight(1f)) {
                        Text(stringResource(R.string.gallery_random_open))
                    }
                    Button(onClick = ::shuffle, Modifier.weight(1f)) { Text(stringResource(R.string.gallery_random_another)) }
                }
            }
        }
        lifecycleScope.launch {
            all = withContext(Dispatchers.IO) { hidden.visible(queryDeviceMedia(this@RandomPhotoActivity)) }
            shuffle()
        }
    }

    private fun shuffle() {
        val items = all.orEmpty()
        current = (if (items.size > 1) items.filter { it.uri != current?.uri } else items).randomOrNull()
    }

    private fun open(item: DeviceItem) {
        startActivity(Intent(Intent.ACTION_VIEW).setClass(this, OpenIntentActivity::class.java)
            .setDataAndType(item.uri, if (item.video) "video/*" else "image/*")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
}
