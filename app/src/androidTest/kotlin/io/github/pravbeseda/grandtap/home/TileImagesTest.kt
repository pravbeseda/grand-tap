package io.github.pravbeseda.grandtap.home

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.pravbeseda.grandtap.config.Tile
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
    private val images = TileImages(context)

    @Test
    fun findsTheIconOfEveryAppOnThePhone() {
        // Asked through the shell, which sees all apps, whatever this app is allowed to see.
        val installed =
            shell("cmd package query-activities --brief -a ${Intent.ACTION_MAIN} -c ${Intent.CATEGORY_LAUNCHER}")
                .lines()
                .mapNotNull { ComponentName.unflattenFromString(it.trim()) }

        assertTrue("$installed", installed.size > 1)
        for (app in installed) {
            assertNotNull("$app", load(Tile.App("Any", app.packageName, app.className)))
        }
    }

    @Test
    fun hasNoIconForARemovedApp() {
        assertNull(load(Tile.App("Gone", "com.example.gone", "com.example.gone.Main")))
    }

    @Test
    fun findsTheSavedPhotoOfAPerson() {
        val file = File(context.filesDir, "photo-test.png")
        file.outputStream().use { createBitmap(30, 20).compress(Bitmap.CompressFormat.PNG, 100, it) }
        try {
            assertEquals(30, load(Tile.Person("Anna", "555 0100", file.name))?.width)
        } finally {
            file.delete()
        }
    }

    @Test
    fun hasNoPhotoWhenThePersonHasNoneOrTheFileIsLost() {
        assertNull(load(Tile.Person("Anna", "555 0100")))
        assertNull(load(Tile.Person("Anna", "555 0100", "lost.jpg")))
    }

    private fun shell(command: String): String {
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes().decodeToString() }
    }

    private fun load(tile: Tile) = runBlocking { images.load(tile) }
}
