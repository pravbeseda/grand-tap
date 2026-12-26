package dev.kalugaman.grandtap.home

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FlashlightTest {
    private val flashlight = Flashlight(ApplicationProvider.getApplicationContext<Context>())

    /** The phone itself is asked for the state before every switch, so the second answer tells that the first switch worked. */
    @Test
    fun turnsTheLightOnAndOffWithoutAPermission() =
        runBlocking {
            assumeTrue("This phone has no light", flashlight.isThere())

            assertEquals(listOf(true, false), List(2) { flashlight.toggle() })
        }

    @Test
    fun saysWhenThereIsNoLight() =
        runBlocking {
            assumeTrue("This phone has a light", !flashlight.isThere())

            assertEquals(null, flashlight.toggle())
        }
}
