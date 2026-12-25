package com.samiiino.gallery.integration

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK
import android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import com.samiiino.gallery.R
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject

class PlatformDeviceUnlock @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appLock: AppLock,
) : DeviceUnlock {
    override fun isDeviceSecure(): Boolean =
        context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true

    override fun prompt(activity: Activity) = UnlockPrompt { onResult ->
        val signal = CancellationSignal()
        BiometricPrompt.Builder(activity)
            .setTitle(activity.getString(R.string.gallery_unlock_title))
            .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
            .build()
            .authenticate(signal, activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    appLock.authenticated()
                    onResult(UnlockResult.SUCCEEDED)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) = onResult(
                    if (errorCode == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.BIOMETRIC_ERROR_CANCELED) UnlockResult.CANCELLED
                    else UnlockResult.FAILED,
                )
            })
        signal::cancel
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DeviceUnlockModule {
    @Binds abstract fun deviceUnlock(platform: PlatformDeviceUnlock): DeviceUnlock
}
