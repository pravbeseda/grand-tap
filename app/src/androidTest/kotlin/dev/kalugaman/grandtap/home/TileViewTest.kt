package dev.kalugaman.grandtap.home

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.kalugaman.grandtap.config.Tile
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class TileViewTest {
    @get:Rule
    val compose = createComposeRule()

    private val screen =
        object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }

    /** The photo stands in for the icon of an app that was installed again. A screen that is left for a second is not stopped. */
    @Test
    fun looksForThePictureAgainWhenTheScreenComesBack() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val images = TileImages(context)
        val photo = File(context.filesDir, "photo-late.png")
        val anna = Tile.Person("Anna", "555 0100", photo.name)
        moveTo(Lifecycle.State.RESUMED)
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides screen) {
                TileView(anna, Color.White, Color.Black, images, Modifier.size(100.dp))
            }
        }
        compose.waitForIdle()
        assertNull(images.recent(anna))
        moveTo(Lifecycle.State.STARTED)
        try {
            photo.outputStream().use { createBitmap(30, 20).compress(Bitmap.CompressFormat.PNG, 100, it) }

            moveTo(Lifecycle.State.RESUMED)

            compose.waitUntil(5_000) { images.recent(anna) != null }
        } finally {
            photo.delete()
        }
    }

    private fun moveTo(next: Lifecycle.State) = compose.runOnUiThread { screen.lifecycle.currentState = next }
}
