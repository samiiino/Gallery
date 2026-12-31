package com.samiiino.gallery

import android.app.Activity
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.text.format.Formatter
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Finds space that can be freed. Everything goes to the trash through the system's own confirmation. */
@AndroidEntryPoint
class CleanerActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore
    @Inject lateinit var hidden: HiddenMedia

    private enum class Kind(val label: Int, val about: Int) {
        BIGGEST(R.string.gallery_cleaner_biggest, R.string.gallery_cleaner_biggest_about),
        DUPLICATES(R.string.gallery_cleaner_duplicates, R.string.gallery_cleaner_duplicates_about),
        VIDEOS(R.string.gallery_cleaner_videos, R.string.gallery_cleaner_videos_about),
        SCREENSHOTS(R.string.gallery_cleaner_screenshots, R.string.gallery_cleaner_screenshots_about),
    }

    private var kind by mutableStateOf(Kind.BIGGEST)
    private var found by mutableStateOf<List<DeviceItem>?>(null)
    private var checked by mutableIntStateOf(0)
    private var compared by mutableStateOf<Pair<Int, Int>?>(null)
    private var problem by mutableStateOf<Int?>(null)
    private var forever by mutableStateOf(false)
    private var asking by mutableStateOf(false)
    private var chosen by mutableStateOf(emptySet<Uri>())
    private var waiting = emptyList<Uri>()
    private var removing = false
    private var search: Job? = null

    private val confirm = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        if (it.resultCode == Activity.RESULT_OK && waiting.isNotEmpty()) removeNext() else scan()
    }

    private val access = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { scan() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setToolContent(preferenceStore, R.string.gallery_cleaner_title) {
            val context = LocalContext.current
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Kind.entries.forEach { option ->
                    FilterChip(selected = kind == option, onClick = { kind = option; scan() },
                        label = { Text(stringResource(option.label)) })
                }
            }
            val items = found
            Text(stringResource(kind.about), style = MaterialTheme.typography.bodySmall)
            if (items != null && problem == null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.gallery_cleaner_found, items.size,
                        Formatter.formatShortFileSize(context, items.sumOf { it.size }), checked),
                        Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                    if (items.isNotEmpty()) TextButton(onClick = {
                        chosen = if (chosen.size == items.size) emptySet() else items.mapTo(HashSet()) { it.uri }
                    }) {
                        Text(stringResource(if (chosen.size == items.size) R.string.gallery_cleaner_none
                            else R.string.gallery_cleaner_all))
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val wrong = problem
                when {
                    wrong != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(wrong))
                        Button(onClick = {
                            if (wrong == R.string.gallery_cleaner_no_access) {
                                access.launch(arrayOf(Manifest.permission.READ_MEDIA_IMAGES,
                                    Manifest.permission.READ_MEDIA_VIDEO))
                            } else scan()
                        }, modifier = Modifier.padding(top = 8.dp)) {
                            Text(stringResource(if (wrong == R.string.gallery_cleaner_no_access)
                                R.string.gallery_cleaner_allow else R.string.gallery_cleaner_retry))
                        }
                    }
                    items == null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        val progress = compared
                        Text(if (progress == null) stringResource(R.string.gallery_cleaner_reading)
                            else stringResource(R.string.gallery_cleaner_comparing, progress.first, progress.second),
                            Modifier.padding(top = 8.dp))
                    }
                    items.isEmpty() -> Text(stringResource(R.string.gallery_cleaner_empty))
                    else -> LazyVerticalGrid(GridCells.Adaptive(104.dp), Modifier.matchParentSize(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        items(items, key = { it.uri.toString() }) { item ->
                            val picked = item.uri in chosen
                            Box(Modifier.aspectRatio(1f).clickable {
                                chosen = if (picked) chosen - item.uri else chosen + item.uri
                            }) {
                                Thumbnail(item.uri, Modifier.matchParentSize())
                                Checkbox(picked, null, Modifier.align(Alignment.TopEnd).padding(4.dp))
                                Text(Formatter.formatShortFileSize(context, item.size),
                                    Modifier.align(Alignment.BottomStart).background(Color.Black.copy(alpha = 0.6f))
                                        .padding(horizontal = 4.dp),
                                    color = Color.White, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
            val bytes = items.orEmpty().filter { it.uri in chosen }.sumOf { it.size }
            val size = Formatter.formatShortFileSize(context, bytes)
            FilterChip(selected = forever, onClick = { forever = !forever },
                label = { Text(stringResource(R.string.gallery_cleaner_forever)) })
            Button(
                onClick = { if (forever) asking = true else start() },
                enabled = chosen.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            ) {
                Text(stringResource(if (forever) R.string.gallery_cleaner_delete else R.string.gallery_cleaner_trash,
                    chosen.size, size))
            }
            // Asked here as well: with media management granted the system shows no dialog of its own.
            if (asking) AlertDialog(
                onDismissRequest = { asking = false },
                title = { Text(stringResource(R.string.gallery_cleaner_delete, chosen.size, size)) },
                text = { Text(stringResource(R.string.gallery_cleaner_delete_warning)) },
                confirmButton = {
                    TextButton(onClick = { asking = false; start() }) { Text(stringResource(R.string.gallery_cleaner_confirm)) }
                },
                dismissButton = {
                    TextButton(onClick = { asking = false }) { Text(stringResource(R.string.gallery_cleaner_cancel)) }
                },
            )
        }
        scan()
    }

    private fun start() {
        waiting = found.orEmpty().filter { it.uri in chosen }.map { it.uri }
        removing = forever
        removeNext()
    }

    /** The system limits how much one request can carry, so large selections go in batches. */
    private fun removeNext() {
        val batch = waiting.take(500)
        waiting = waiting.drop(500)
        if (batch.isEmpty()) return
        val request = if (removing) MediaStore.createDeleteRequest(contentResolver, batch)
            else MediaStore.createTrashRequest(contentResolver, batch, true)
        confirm.launch(IntentSenderRequest.Builder(request.intentSender).build())
    }

    private fun mayRead(): Boolean = listOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_EXTERNAL_STORAGE)
        .any { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED } ||
        Build.VERSION.SDK_INT >= 34 &&
        checkSelfPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED

    private fun scan() {
        search?.cancel()
        found = null
        compared = null
        problem = null
        chosen = emptySet()
        if (!mayRead()) {
            problem = R.string.gallery_cleaner_no_access
            return
        }
        val wanted = kind
        search = lifecycleScope.launch {
            try {
                if (withContext(Dispatchers.IO) { hidden.observe().first().getOrNull() } == null) {
                    problem = R.string.gallery_cleaner_failed
                    return@launch
                }
                val all = withContext(Dispatchers.IO) { hidden.visible(queryDeviceMedia(this@CleanerActivity)) }
                checked = all.size
                when (wanted) {
                    Kind.BIGGEST -> found = all.sortedByDescending { it.size }.take(BIGGEST_SHOWN)
                    Kind.VIDEOS -> found = all.filter { it.video }.sortedByDescending { it.size }
                    Kind.SCREENSHOTS -> found = all.filter {
                        !it.video && (it.path.contains("Screenshot", ignoreCase = true) ||
                            it.bucketName.contains("Screenshot", ignoreCase = true))
                    }
                    Kind.DUPLICATES -> {
                        val groups = withContext(Dispatchers.IO) { duplicates(applicationContext, all) }
                        found = groups.flatten()
                        // The oldest of each set stays; the copies are ticked.
                        chosen = groups.flatMap { group -> group.sortedBy { it.added }.drop(1) }.mapTo(HashSet()) { it.uri }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: RuntimeException) {
                problem = R.string.gallery_cleaner_failed
            }
        }
    }

    /** Only files of exactly the same size are read, and only identical contents count. */
    private suspend fun duplicates(context: Context, all: List<DeviceItem>): List<List<DeviceItem>> =
        kotlinx.coroutines.coroutineScope {
            val candidates = all.filter { it.size > 0 }.groupBy { it.size }.values.filter { it.size > 1 }
            val total = candidates.sumOf { it.size }
            var done = 0
            candidates.flatMap { sameSize ->
                sameSize.mapNotNull { item ->
                    ensureActive()
                    done++
                    compared = done to total
                    digest(context, item.uri)?.let { it to item }
                }.groupBy({ it.first }, { it.second }).values.filter { it.size > 1 }
            }
        }

    private fun digest(context: Context, uri: Uri): String? = try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val hash = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(1 shl 16)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                hash.update(buffer, 0, read)
            }
            hash.digest().joinToString("") { "%02x".format(it) }
        }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }

    private companion object {
        const val BIGGEST_SHOWN = 200
    }
}
