package com.samiiino.gallery

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.samiiino.gallery.integration.DeviceUnlock
import com.samiiino.gallery.integration.PinResult
import com.samiiino.gallery.integration.PrivacyStore
import com.samiiino.gallery.integration.UnlockResult
import com.samiiino.gallery.library.HiddenMedia
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.tools.DeviceItem
import com.samiiino.gallery.tools.PinPad
import com.samiiino.gallery.tools.Thumbnail
import com.samiiino.gallery.tools.queryDeviceMedia
import com.samiiino.gallery.tools.say
import com.samiiino.gallery.tools.setToolContent
import com.samiiino.gallery.tools.visible
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** PIN, decoy gallery and shake to close. Changing them needs the PIN or the phone's own lock. */
@AndroidEntryPoint
class PrivacyActivity : AppCompatActivity() {
    @Inject lateinit var preferenceStore: PreferenceStore
    @Inject lateinit var hidden: HiddenMedia
    @Inject lateinit var deviceUnlock: DeviceUnlock

    private enum class Step { CHECK, HOME, NEW_PIN, NEW_DECOY, ALBUM }

    private val privacy by lazy { PrivacyStore(this) }
    private var step by mutableStateOf(Step.HOME)
    private var first by mutableStateOf<String?>(null)
    private var albums by mutableStateOf(emptyList<List<DeviceItem>>())
    private var version by mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        step = if (privacy.hasPin) Step.CHECK else Step.HOME
        setToolContent(preferenceStore, R.string.gallery_privacy_title) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (step) {
                    Step.CHECK -> {
                        PinPad(stringResource(R.string.gallery_pin_enter)) {
                            when (privacy.check(it)) {
                                PinResult.REAL -> step = Step.HOME
                                PinResult.WAIT -> say(R.string.gallery_pin_wait)
                                else -> say(R.string.gallery_pin_wrong)
                            }
                        }
                        OutlinedButton(onClick = ::useDeviceLock) {
                            Text(stringResource(R.string.gallery_app_lock_button))
                        }
                    }
                    Step.HOME -> Home()
                    Step.NEW_PIN, Step.NEW_DECOY -> {
                        PinPad(stringResource(if (first == null) R.string.gallery_pin_new
                            else R.string.gallery_pin_again), ::entered)
                        OutlinedButton(onClick = { first = null; step = Step.HOME }) {
                            Text(stringResource(android.R.string.cancel))
                        }
                    }
                    Step.ALBUM -> {
                        Text(stringResource(R.string.gallery_privacy_pick_album))
                        albums.forEach { album ->
                            Row(Modifier.fillMaxWidth().clickable {
                                privacy.decoyAlbum = album.first().bucket
                                first = null
                                step = Step.NEW_DECOY
                            }, verticalAlignment = Alignment.CenterVertically) {
                                Thumbnail(album.first().uri, Modifier.size(56.dp))
                                Text(album.first().bucketName, Modifier.padding(start = 12.dp))
                            }
                        }
                    }
                }
            }
        }
        lifecycleScope.launch {
            albums = withContext(Dispatchers.IO) {
                hidden.visible(queryDeviceMedia(this@PrivacyActivity)).groupBy { it.bucket }.values.toList()
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Home() {
        // Read again after each change.
        val hasPin = version.let { privacy.hasPin }
        val hasDecoy = version.let { privacy.hasDecoy }
        Text(stringResource(R.string.gallery_privacy_pin_about), style = MaterialTheme.typography.bodyMedium)
        Button(onClick = { first = null; step = Step.NEW_PIN }, Modifier.fillMaxWidth()) {
            Text(stringResource(if (hasPin) R.string.gallery_privacy_change_pin else R.string.gallery_privacy_set_pin))
        }
        if (hasPin) {
            OutlinedButton(onClick = { privacy.removePin(); version++ }, Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.gallery_privacy_remove_pin))
            }
            Text(stringResource(R.string.gallery_privacy_decoy_about), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { step = Step.ALBUM }, Modifier.fillMaxWidth()) {
                Text(stringResource(if (hasDecoy) R.string.gallery_privacy_change_decoy
                    else R.string.gallery_privacy_set_decoy))
            }
            if (hasDecoy) OutlinedButton(onClick = { privacy.removeDecoy(); version++ }, Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.gallery_privacy_remove_decoy))
            }
        }
        var shake by androidx.compose.runtime.remember { mutableStateOf(privacy.shakeToClose) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.gallery_privacy_shake), Modifier.weight(1f))
            Switch(shake, { shake = it; privacy.shakeToClose = it })
        }
    }

    private fun entered(pin: String) {
        val wanted = first
        if (wanted == null) {
            first = pin
            return
        }
        first = null
        if (pin != wanted) return say(R.string.gallery_privacy_no_match)
        val saved = if (step == Step.NEW_DECOY) privacy.setDecoy(pin) else privacy.setPin(pin)
        if (!saved) return say(R.string.gallery_privacy_same)
        say(R.string.gallery_tool_saved)
        version++
        step = Step.HOME
    }

    private fun useDeviceLock() {
        if (!deviceUnlock.isDeviceSecure()) return
        try {
            deviceUnlock.prompt(this).show { if (it == UnlockResult.SUCCEEDED) step = Step.HOME }
        } catch (_: RuntimeException) {
            // The PIN still works.
        }
    }
}
