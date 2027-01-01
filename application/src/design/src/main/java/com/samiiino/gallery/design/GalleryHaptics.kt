package com.samiiino.gallery.design

import android.annotation.SuppressLint
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback

/** Touch feedback at the strength the user chose. The app declares the vibrate permission. */
@Composable
internal fun rememberGalleryHaptics(): HapticFeedback {
    val system = LocalHapticFeedback.current
    val context = LocalContext.current
    val strength = GalleryDisplayOptions.vibration
    return remember(system, context, strength) {
        when (strength) {
            "SYSTEM" -> system
            else -> object : HapticFeedback {
                private val vibrator = context.getSystemService(Vibrator::class.java)

                @SuppressLint("MissingPermission")
                override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                    val (millis, amplitude) = when (strength) {
                        "LIGHT" -> 10L to 60
                        "MEDIUM" -> 18L to 140
                        "STRONG" -> 35L to 255
                        else -> return
                    }
                    vibrator?.vibrate(VibrationEffect.createOneShot(millis, amplitude))
                }
            }
        }
    }
}
