package dev.kalugaman.grandtap.home

import android.content.Context
import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.config.Tile
import dev.kalugaman.grandtap.installedApps
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class TileImagesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val images = TileImages(context) { null }

    @Test
    fun findsTheIconOfEveryAppOnThePhone() {
        val installed = installedApps()

        assertTrue("$installed", installed.size > 1)
        for (app in installed) {
            assertNotNull("$app", load(Tile.App("Any", app.packageName, app.className)))
        }
    }

    @Test
    fun keepsAnIconWhenAnUpdateRenamedTheActivity() {
        assertNotNull(load(Tile.App("Any", context.packageName, "renamed.by.an.Update")))
    }

    @Test
    fun hasNoIconForARemovedApp() {
        assertNull(load(Tile.App("Gone", "com.example.gone", "com.example.gone.Main")))
    }

    @Test
    fun drawsTheAppsThatAPhoneStartsWithItself() {
        val expected =
            mapOf(
                Purpose.CALLS to R.drawable.ic_calls,
                Purpose.MESSAGES to R.drawable.ic_messages,
                Purpose.CAMERA to R.drawable.ic_camera,
                Purpose.MAGNIFIER to R.drawable.ic_magnifier,
                Purpose.GALLERY to R.drawable.ic_gallery,
            )
        val app = Tile.App("Any", context.packageName, HomeActivity::class.java.name)

        val drawn = Purpose.entries.associateWith { runBlocking { TileImages(context) { _ -> it }.load(app) } }

        assertEquals(expected.mapValues { Picture.Symbol(it.value) }, drawn)
    }

    @Test
    fun findsTheSavedPhotoOfAPerson() = withPhoto { anna -> assertEquals(30, widthOf(load(anna))) }

    /** The countdown shows the tile once more, and a silhouette would flash there while the photo is read again. */
    @Test
    fun hasAPictureThatWasLoadedBeforeAtOnce() {
        withPhoto { anna ->
            assertNull(images.recent(anna))
            load(anna)

            assertEquals(30, widthOf(images.recent(anna)))
        }
        val anna = Tile.Person("Anna", "555 0100", PHOTO)
        load(anna)
        assertNull("The photo is gone", images.recent(anna))
    }

    @Test
    fun remembersThePicturesOfAllThreeScreens() =
        withPhoto { anna ->
            val people = List(18) { anna.copy(label = "Anna $it") }

            people.forEach(::load)

            assertEquals(emptyList<Tile>(), people.filter { images.recent(it) == null })
        }

    @Test
    fun hasNoPhotoWhenThePersonHasNoneOrTheFileIsLost() {
        assertNull(load(Tile.Person("Anna", "555 0100")))
        assertNull(load(Tile.Person("Anna", "555 0100", "lost.jpg")))
    }

    @Test
    fun aListOfAppsDoesNotPushOutThePicturesOfTheTiles() =
        withPhoto { anna ->
            load(anna)

            runBlocking { repeat(20) { images.icon(Tile.App("App $it", context.packageName, HomeActivity::class.java.name), 48) } }

            assertEquals(30, widthOf(images.recent(anna)))
        }

    private fun withPhoto(action: (Tile.Person) -> Unit) {
        val file = File(context.filesDir, PHOTO)
        file.outputStream().use { createBitmap(30, 20).compress(Bitmap.CompressFormat.PNG, 100, it) }
        try {
            action(Tile.Person("Anna", "555 0100", PHOTO))
        } finally {
            file.delete()
        }
    }

    private fun widthOf(picture: Picture?) = (picture as? Picture.Photo)?.image?.width

    private fun load(tile: Tile) = runBlocking { images.load(tile) }

    private companion object {
        const val PHOTO = "photo-test.png"
    }
}
