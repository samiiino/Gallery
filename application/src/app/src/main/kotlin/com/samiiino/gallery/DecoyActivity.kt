package com.samiiino.gallery

import android.graphics.Bitmap
import android.os.Bundle
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import com.samiiino.gallery.integration.PrivacyStore
import com.samiiino.gallery.library.HiddenMedia
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.tools.DeviceItem
import com.samiiino.gallery.tools.Thumbnail
import com.samiiino.gallery.tools.loadSmall
import com.samiiino.gallery.tools.queryDeviceMedia
import com.samiiino.gallery.tools.setToolContent
import com.samiiino.gallery.tools.visible
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * What the decoy PIN opens: one harmless album and nothing else. It is self-contained, so nothing here
 * leads into the real app, which stays locked behind it.
 */
@AndroidEntryPoint
class DecoyActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore
    @Inject lateinit var hidden: HiddenMedia

    private var items by mutableStateOf(emptyList<DeviceItem>())
    private var viewing by mutableStateOf<Int?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val privacy = PrivacyStore(this)
        if (!privacy.hasDecoy) return finish()
        setToolContent(preferenceStore, R.string.gallery_app_name_short) {
            val open = viewing
            BackHandler { if (viewing != null) viewing = null else moveTaskToBack(true) }
            if (open == null) {
                LazyVerticalGrid(GridCells.Adaptive(96.dp), Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    items(items.size) { index ->
                        Thumbnail(items[index].uri, Modifier.aspectRatio(1f).clickable { viewing = index })
                    }
                }
            } else {
                val pager = rememberPagerState(open) { items.size }
                HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page ->
                    val item = items[page]
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (item.video && page == pager.settledPage) {
                            AndroidView({ context ->
                                VideoView(context).apply {
                                    setVideoURI(item.uri)
                                    setMediaController(MediaController(context).also { it.setAnchorView(this) })
                                    start()
                                }
                            })
                        } else {
                            val bitmap by produceState<Bitmap?>(null, item.uri) {
                                value = withContext(Dispatchers.IO) { loadSmall(this@DecoyActivity, item.uri, 1600) }
                            }
                            bitmap?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit) }
                        }
                    }
                }
            }
        }
        lifecycleScope.launch {
            val album = privacy.decoyAlbum
            items = withContext(Dispatchers.IO) {
                hidden.visible(queryDeviceMedia(this@DecoyActivity).filter { it.bucket == album })
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Coming back always starts at the lock screen again.
        if (!isChangingConfigurations) finish()
    }
}
