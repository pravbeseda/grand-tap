package dev.kalugaman.grandtap.home

import android.content.ComponentName
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.kalugaman.grandtap.config.Tile
import dev.kalugaman.grandtap.installedApps
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InstalledAppsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val apps = InstalledApps(context)

    @Test
    fun listsEveryAppExceptThisOne() {
        val others = installedApps().filter { it.packageName != context.packageName }

        assertEquals(others.toSet(), runBlocking { apps.list() }.map { ComponentName(it.packageName, it.activityName) }.toSet())
    }

    @Test
    fun sortsAppsAsADictionaryDoes() {
        val labels = listOf("Zoom", "Яблоко", "apple", "Жук", "ёлка", "Camera").map { Tile.App(it, "any", "any") }

        val sorted = labels.sortedByLabel().map { it.label }

        // Which alphabet comes first depends on the language of the phone.
        val (latin, cyrillic) = sorted.partition { it.first() <= 'z' }
        assertEquals(listOf("apple", "Camera", "Zoom"), latin)
        assertEquals(listOf("ёлка", "Жук", "Яблоко"), cyrillic)
    }

    /** Phones differ in their apps, so the phone is asked what it has. On some, one app may be both the camera and the gallery. */
    @Test
    fun knowsTheAppsThatAPhoneStartsWith() {
        val first = Purpose.entries.mapNotNull { find(it) }.toSet()
        assertTrue("Nothing to look at", first.isNotEmpty())

        val (known, others) = (first + runBlocking { apps.list() }.map { it.copy(label = ANY) }).partition { it in first }

        for (app in known) {
            assertEquals(app, runBlocking { apps.purposeOf(app) }?.let(::find))
        }
        assertEquals(emptyList<Tile.App>(), others.filter { runBlocking { apps.purposeOf(it) } != null })
    }

    @Test
    fun opensAnAppWhoseActivityWasRenamed() {
        val opened = InstrumentationRegistry.getInstrumentation().addMonitor(HomeActivity::class.java.name, null, false)

        assertEquals(true, apps.open(Tile.App("Grand Tap", context.packageName, "renamed.by.an.Update")))

        requireNotNull(opened.waitForActivityWithTimeout(10_000)) { "Nothing opened" }.finish()
    }

    @Test
    fun saysThatARemovedAppCannotBeOpened() {
        assertEquals(false, apps.open(Tile.App("Gone", "com.example.gone", "com.example.gone.Main")))
    }

    /** The helper may have changed the label. */
    private fun find(purpose: Purpose) = runBlocking { apps.find(purpose) }?.copy(label = ANY)

    private companion object {
        const val ANY = "Any"
    }
}
