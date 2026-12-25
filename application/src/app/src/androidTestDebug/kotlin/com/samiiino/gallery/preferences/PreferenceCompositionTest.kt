package com.samiiino.gallery.preferences

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.samiiino.gallery.MainActivity
import com.samiiino.gallery.GalleryApplication
import arrow.core.Either
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PreferenceCompositionTest {
    @get:org.junit.Rule
    val mediaManagement = com.samiiino.gallery.MediaManagementGrantRule()

    @Test
    fun activityRecreationRetainsOneProcessStoreAdapterAndExactFile() {
        val application = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
            as GalleryApplication
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var preferenceStore: PreferenceStore
            lateinit var appLocaleAdapter: AppLocaleAdapter
            scenario.onActivity { activity ->
                preferenceStore = activity.preferenceStore
                appLocaleAdapter = activity.appLocaleAdapter
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertSame(preferenceStore, activity.preferenceStore)
                assertSame(appLocaleAdapter, activity.appLocaleAdapter)
            }
            runBlocking {
                val loaded = preferenceStore.state.first { it !is PreferenceLoadState.Loading }
                assertTrue(loaded is PreferenceLoadState.Ready)
                loaded as PreferenceLoadState.Ready
                val updatedTheme = if (loaded.preferences.theme == AppTheme.DARK) AppTheme.LIGHT else AppTheme.DARK
                assertTrue(preferenceStore.updateTheme(updatedTheme) is Either.Right)
                val updated = preferenceStore.state.first { it !is PreferenceLoadState.Loading }
                assertTrue(updated is PreferenceLoadState.Ready)
                updated as PreferenceLoadState.Ready
                assertEquals(updatedTheme, updated.preferences.theme)
            }
            runBlocking(Dispatchers.Default) {
                val current = appLocaleAdapter.currentLocale()
                appLocaleAdapter.applyLocale(current)
            }
        }

        val dataStoreDirectory = File(application.filesDir, "datastore")
        val preferenceFiles = dataStoreDirectory.listFiles().orEmpty()
            .filter { it.name.endsWith(".preferences_pb") }
        assertEquals(listOf("gallery_preferences.preferences_pb"), preferenceFiles.map { it.name })
        assertTrue(preferenceFiles.single().isFile)
    }
}
