package com.samiiino.gallery.diagnostics

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.samiiino.gallery.MainActivity
import com.samiiino.gallery.GalleryApplication
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DiagnosticCompositionTest {
    @get:org.junit.Rule
    val mediaManagement = com.samiiino.gallery.MediaManagementGrantRule()

    @Test
    fun activityRecreationKeepsTheSameEagerApplicationRecorderCapability() {
        val application = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
            as GalleryApplication
        val eagerCapability = application.diagnostics
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.recreate()
            scenario.onActivity { assertSame(eagerCapability, application.diagnostics) }
        }
    }
}
