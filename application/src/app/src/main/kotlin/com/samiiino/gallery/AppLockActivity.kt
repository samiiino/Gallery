package com.samiiino.gallery

import android.content.Intent
import android.os.Bundle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.samiiino.gallery.integration.PinResult
import com.samiiino.gallery.integration.PrivacyStore
import com.samiiino.gallery.tools.PinPad
import androidx.activity.compose.setContent
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.samiiino.gallery.design.GalleryTheme
import com.samiiino.gallery.design.GalleryPalette
import com.samiiino.gallery.design.GalleryThemeMode
import com.samiiino.gallery.integration.AppLock
import com.samiiino.gallery.integration.ApplySystemBarAppearance
import com.samiiino.gallery.integration.DeviceUnlock
import com.samiiino.gallery.integration.UnlockResult
import com.samiiino.gallery.integration.toGalleryPalette
import com.samiiino.gallery.integration.toGalleryThemeMode
import com.samiiino.gallery.preferences.PreferenceLoadState
import com.samiiino.gallery.preferences.PreferenceStore
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Covers the app until the phone's fingerprint, face or screen lock confirms the user. */
@AndroidEntryPoint
class AppLockActivity : AppCompatActivity() {
    @Inject lateinit var appLock: AppLock
    @Inject lateinit var deviceUnlock: DeviceUnlock
    @Inject lateinit var preferenceStore: PreferenceStore
    private var cancelPrompt: (() -> Unit)? = null
    private var prompting = false
    private var askOnResume = true
    private val privacy by lazy { PrivacyStore(this) }
    private var message by mutableStateOf<Int?>(null)

    private fun enter(pin: String) {
        when (privacy.check(pin)) {
            PinResult.REAL -> appLock.unlock()
            PinResult.DECOY -> {
                message = null
                startActivity(Intent(this, DecoyActivity::class.java))
            }
            PinResult.WRONG -> message = R.string.gallery_pin_wrong
            PinResult.WAIT -> message = R.string.gallery_pin_wait
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!appLock.locked.value) return finish()
        enableEdgeToEdge()
        onBackPressedDispatcher.addCallback(this) { moveTaskToBack(true) }
        lifecycleScope.launch {
            appLock.locked.first { !it }
            finish()
        }
        setContent {
            val loaded by preferenceStore.state.collectAsStateWithLifecycle(PreferenceLoadState.Loading)
            val preferences = (loaded as? PreferenceLoadState.Ready)?.preferences
            GalleryTheme(preferences?.theme?.toGalleryThemeMode() ?: GalleryThemeMode.SYSTEM,
                preferences?.palette?.toGalleryPalette() ?: GalleryPalette.DYNAMIC) {
                ApplySystemBarAppearance(this)
                LockScreen(if (privacy.hasPin) ::enter else null, message, ::unlock)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // With a PIN set, the fingerprint sheet waits to be asked, so the PIN can be typed straight away.
        if (askOnResume && appLock.locked.value && !privacy.hasPin) {
            askOnResume = false
            unlock()
        }
    }

    override fun onStop() {
        super.onStop()
        if (!prompting) askOnResume = true
    }

    override fun onDestroy() {
        cancelPrompt?.invoke()
        super.onDestroy()
    }

    private fun unlock() {
        if (prompting) return
        // Without a screen lock there is nothing to check against, so never shut the owner out.
        if (!deviceUnlock.isDeviceSecure()) return appLock.unlock()
        prompting = true
        cancelPrompt = try {
            deviceUnlock.prompt(this).show { result ->
                prompting = false
                cancelPrompt = null
                if (result == UnlockResult.SUCCEEDED) appLock.unlock()
            }
        } catch (_: RuntimeException) {
            prompting = false
            null
        }
    }
}

@Composable
private fun LockScreen(onPin: ((String) -> Unit)?, message: Int?, onUnlock: () -> Unit) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(320)) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp).graphicsLayer {
                alpha = appear.value
                val scale = 0.94f + 0.06f * appear.value
                scaleX = scale
                scaleY = scale
            },
            verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (onPin == null) Box(Modifier.size(128.dp).clip(RoundedCornerShape(36.dp))) {
                Image(painterResource(R.drawable.gallery_launcher_background), contentDescription = null,
                    Modifier.fillMaxSize())
                Image(painterResource(R.drawable.gallery_launcher_foreground_base), contentDescription = null,
                    Modifier.fillMaxSize().graphicsLayer { scaleX = 1.35f; scaleY = 1.35f })
            }
            Text(stringResource(R.string.gallery_app_lock_title), style = MaterialTheme.typography.headlineSmall)
            if (onPin != null) PinPad(stringResource(message ?: R.string.gallery_pin_enter), onPin)
            Button(onClick = onUnlock) { Text(stringResource(R.string.gallery_app_lock_button)) }
        }
    }
}
