package com.samiiino.gallery.library

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex

@Singleton
internal class MediaOperationAdmission @Inject constructor() {
    val mutex = Mutex()
}
