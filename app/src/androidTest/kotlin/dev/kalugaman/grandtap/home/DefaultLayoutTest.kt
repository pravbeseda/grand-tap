package dev.kalugaman.grandtap.home

import android.content.ComponentName
import android.provider.MediaStore
import android.provider.Telephony
import android.telecom.TelecomManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.TestApp
import dev.kalugaman.grandtap.activities
import dev.kalugaman.grandtap.config.ConfigStore
import dev.kalugaman.grandtap.config.Tile
import dev.kalugaman.grandtap.installedApps
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File

/** Phones and emulators differ in their apps, so a test asks the phone what it has. */
@RunWith(AndroidJUnit4::class)
class DefaultLayoutTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val app = ApplicationProvider.getApplicationContext<TestApp>()

    @Test
    fun aNewPhoneStartsWithTilesThatOpenItsApps() {
        val config = onANewPhone { it.config.first() }

        val apps = config.tiles.filterIsInstance<Tile.App>().map { ComponentName(it.packageName, it.activityName) }
        assertEquals("Not among the apps of the phone", emptyList<ComponentName>(), apps - installedApps().toSet())
        assertEquals(Tile.StockLauncher(app.getString(R.string.regular)), config.tiles[4])
        assertEquals(Tile.AllApps(app.getString(R.string.apps)), config.tiles[5])
        assertEquals(Tile.Settings(app.getString(R.string.settings_tile)), config.rightTiles[5])
    }

    /** The phone is asked by the shell, which sees every app. */
    @Test
    fun callsMessagesAndPhotosOpenTheAppsThatThePhoneHasForThem() {
        val icons = installedApps().map { it.packageName }.toSet()
        val dialer = app.getSystemService(TelecomManager::class.java).defaultDialerPackage
        val cameras = activities("-a ${MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA}").map { it.packageName }

        val tiles = onANewPhone { it.config.first() }.tiles.map { it as? Tile.App }

        assertEquals(dialer.takeIf { it in icons }, tiles[0]?.packageName)
        assertEquals(Telephony.Sms.getDefaultSmsPackage(app).takeIf { it in icons }, tiles[1]?.packageName)
        assertEquals("Among $cameras", cameras.any { it in icons }, tiles[2]?.packageName in cameras)
        for ((tile, name) in tiles.zip(listOf(R.string.calls, R.string.messages, R.string.camera))) {
            assertEquals(tile?.let { app.getString(name) }, tile?.label)
        }
    }

    private fun <T> onANewPhone(action: suspend (ConfigStore) -> T): T =
        runBlocking {
            val disk = Job()
            try {
                action(ConfigStore(File(folder.root, "config.json"), CoroutineScope(disk), app.defaultLayout::fill))
            } finally {
                disk.cancelAndJoin()
            }
        }
}
