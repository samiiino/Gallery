package com.samiiino.gallery.integration

import com.samiiino.gallery.R
import com.samiiino.gallery.domain.media.ShareLock
import com.samiiino.gallery.library.ShareLockStore
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ShareLocking @Inject constructor(
    private val store: ShareLockStore,
    private val unlock: DeviceUnlock,
    private val hidden: HiddenAccess,
) {
    suspend fun lock(lock: ShareLock): Int? {
        if (!unlock.isDeviceSecure()) return R.string.gallery_lock_needs_screen_lock
        hidden.close()
        return if (store.lock(lock)) null else R.string.gallery_lock_failed
    }
}
