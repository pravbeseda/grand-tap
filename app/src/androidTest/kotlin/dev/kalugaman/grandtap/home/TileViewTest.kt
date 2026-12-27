package dev.kalugaman.grandtap.home

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.kalugaman.grandtap.config.Tile
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.coroutines.CoroutineContext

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
        val images = TileImages(context) { null }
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

    /** A tile that shows the photo of one person and the name of another could lead to a wrong call. */
    @Test
    fun neverShowsThePictureOfTheTileThatWasThereBefore() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val photo = File(context.filesDir, "photo-red.png")
        var diskHangs = false
        val disk =
            object : CoroutineDispatcher() {
                override fun dispatch(
                    context: CoroutineContext,
                    block: Runnable,
                ) = if (diskHangs) Unit else block.run()
            }
        var tile by mutableStateOf(Tile.Person("Anna", "555 0100", photo.name))
        photo.outputStream().use { out ->
            createBitmap(30, 20).apply { eraseColor(android.graphics.Color.RED) }.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        try {
            moveTo(Lifecycle.State.RESUMED)
            compose.setContent {
                CompositionLocalProvider(LocalLifecycleOwner provides screen) {
                    TileView(tile, Color.White, Color.Black, TileImages(context, disk) { null }, Modifier.size(100.dp))
                }
            }
            compose.waitUntil(5_000) { colourOfThePicture() == Color.Red }

            diskHangs = true
            tile = Tile.Person("Boris", "555 0101", "slow.png")

            assertNotEquals(Color.Red, colourOfThePicture())
        } finally {
            photo.delete()
        }
    }

    /** In the colour of the label, which has a contrast of at least 7:1 with every tile. The icon of an app may have none. */
    @Test
    fun drawsTheCallsInTheColourOfTheLabel() {
        val images = TileImages(ApplicationProvider.getApplicationContext<Context>()) { Purpose.CALLS }
        val calls = Tile.App("", "com.example.phone", "Main")
        moveTo(Lifecycle.State.RESUMED)

        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides screen) {
                TileView(calls, Color.Yellow, Color.Blue, images, Modifier.size(100.dp))
            }
        }

        compose.waitUntil(5_000) { Color.Blue in colours() }
        assertTrue(Color.Yellow in colours())
    }

    private fun colours(): Set<Color> {
        val pixels = compose.onRoot().captureToImage().toPixelMap()
        return (0 until pixels.width).flatMap { x -> (0 until pixels.height).map { y -> pixels[x, y] } }.toSet()
    }

    private fun colourOfThePicture(): Color {
        val pixels = compose.onRoot().captureToImage().toPixelMap()
        return pixels[pixels.width / 2, pixels.height / 3]
    }

    private fun moveTo(next: Lifecycle.State) = compose.runOnUiThread { screen.lifecycle.currentState = next }
}
