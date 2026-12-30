package com.samiiino.gallery.feature.viewer

import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.samiiino.gallery.domain.media.MediaKind
import com.samiiino.gallery.domain.media.MediaViewingRequest
import com.samiiino.gallery.media.PreviewLoader
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ViewerLaunch(val request: MediaViewingRequest, val handoffId: String?)

data class ViewerOpeningState(
    val request: MediaViewingRequest? = null,
    val width: Int = 1,
    val height: Int = 1,
    val ready: Boolean = false,
    val failed: Boolean = false,
)

private const val HANDOFF_WAIT_MS = 200L

@HiltViewModel
class ViewerOpeningViewModel @Inject constructor(private val images: PreviewLoader) : ViewModel() {
    private val mutableState = MutableStateFlow(ViewerOpeningState())
    val state = mutableState.asStateFlow()
    private var foreground = false
    private var launched = false
    private var handoffId: String? = null
    private var work: Job? = null
    private var deadline: Job? = null
    private var epoch = 0L

    fun open(request: MediaViewingRequest, width: Int, height: Int): ViewerLaunch? {
        if (!foreground || launched) return null
        cancelPending()
        val generation = epoch
        val pending = ViewerOpeningState(request, width, height)
        mutableState.value = pending
        if (request.item.key.kind != MediaKind.VIDEO && (width <= 0 || height <= 0)) {
            mutableState.value = pending.copy(failed = true)
            return null
        }
        val cached = images.cached(request.item, width.coerceAtLeast(1), height.coerceAtLeast(1))
            ?.takeIf { it.matches(request.item) }
        if (request.item.key.kind == MediaKind.VIDEO || cached != null) {
            handoffId = cached?.let(images::offerOpening)
            mutableState.value = pending.copy(ready = true)
            return takePrepared()
        }
        work = viewModelScope.launch(start = CoroutineStart.LAZY) {
            val frame = images.prepare(request.item, width, height).getOrNull()
            ensureActive()
            if (epoch != generation || !foreground) return@launch
            if (frame == null || !frame.matches(request.item)) {
                fail(generation, pending)
            } else {
                deadline?.cancel()
                handoffId = images.offerOpening(frame)
                mutableState.value = pending.copy(ready = true)
            }
        }
        // A quick decode is handed to the viewer. A slow one must not hold up the tap: open now
        // and let the viewer load the photo itself.
        deadline = viewModelScope.launch { delay(HANDOFF_WAIT_MS); openWithoutHandoff(generation, pending) }
        work?.start()
        return null
    }

    private fun openWithoutHandoff(generation: Long, pending: ViewerOpeningState) {
        if (generation != epoch || !foreground || launched || state.value.ready) return
        work?.cancel()
        mutableState.value = pending.copy(ready = true)
    }

    fun takePrepared(): ViewerLaunch? {
        val pending = state.value
        if (!foreground || launched || !pending.ready) return null
        val request = pending.request ?: return null
        launched = true
        mutableState.value = ViewerOpeningState()
        return ViewerLaunch(request, handoffId)
    }

    fun retry(): ViewerLaunch? = state.value.let { pending ->
        pending.request?.let { open(it, pending.width, pending.height) }
    }

    fun setForeground(active: Boolean) {
        foreground = active
        if (!active) cancelPending()
    }

    fun cancelPending() {
        if (launched) return
        epoch++
        work?.cancel()
        deadline?.cancel()
        work = null
        deadline = null
        images.discardOpening(handoffId)
        handoffId = null
        mutableState.value = ViewerOpeningState()
    }

    private fun fail(generation: Long, pending: ViewerOpeningState) {
        if (generation != epoch || !foreground || launched) return
        cancelPending()
        mutableState.value = pending.copy(failed = true)
    }

    fun cancel() { launched = false; cancelPending() }
    override fun onCleared() { cancel() }
}

@Composable
fun ViewerOpening(model: ViewerOpeningViewModel, onLaunch: (ViewerLaunch) -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    BackHandler(state.request != null) { model.cancelPending() }
    LaunchedEffect(state.ready) {
        if (state.ready) model.takePrepared()?.let(onLaunch)
    }
    if (state.failed) {
        AlertDialog(
            onDismissRequest = model::cancelPending,
            title = { Text(stringResource(R.string.viewer_load_failed_title), style = MaterialTheme.typography.headlineSmallEmphasized) },
            text = { Text(stringResource(R.string.viewer_load_failed)) },
            confirmButton = {
                TextButton(onClick = { model.retry()?.let(onLaunch) }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(R.string.viewer_retry))
                }
            },
            dismissButton = {
                TextButton(onClick = model::cancelPending, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(R.string.viewer_cancel))
                }
            },
        )
    }
}
