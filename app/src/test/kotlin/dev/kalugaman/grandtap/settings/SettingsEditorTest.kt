package dev.kalugaman.grandtap.settings

import dev.kalugaman.grandtap.config.ConfigStore
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.config.ThemeChoice
import dev.kalugaman.grandtap.config.Tile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SettingsEditorTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val edits = SupervisorJob()
    private val disk = Job()
    private val store by lazy { ConfigStore(File(folder.root, "config.json"), CoroutineScope(disk)) }
    private val photos by lazy { PhotoFiles(folder.root) }
    private val editor by lazy { SettingsEditor(store, photos, CoroutineScope(edits)) }

    @After
    fun close() = runBlocking { disk.cancelAndJoin() }

    @Test
    fun `replaces only the chosen tile`() {
        val saved = after { editor.fill(3) { anna() } }

        assertEquals(List(6) { if (it == 3) anna() else Tile.Empty }, saved.tiles)
    }

    @Test
    fun `applies quick changes in the order they were made`() {
        val order = mutableListOf<Int>()

        after { repeat(300) { n -> editor.change { config -> config.also { order += n } } } }

        assertEquals(List(300) { it }, order)
    }

    @Test
    fun `keeps a photo that is still being copied when something else changes`() {
        val copied = CompletableDeferred<Unit>()
        val photo = photos.create()

        val saved =
            after {
                editor.fill(0) {
                    photo.writeText("picture")
                    copied.await()
                    anna(photo.name)
                }
                editor.change { it.copy(theme = ThemeChoice.WHITE) }
                Thread.sleep(200)
                copied.complete(Unit)
            }

        assertEquals(anna(photo.name), saved.tiles[0])
        assertEquals(ThemeChoice.WHITE, saved.theme)
        assertEquals(true, photo.exists())
    }

    @Test
    fun `keeps the photos of all three screens when something else changes`() {
        val copies =
            listOf(0, 6, 17).map { index ->
                photos.create().also { copy -> after { editor.fill(index) { anna(copy.apply { writeText("picture") }.name) } } }
            }

        after { editor.change { it.copy(theme = ThemeChoice.WHITE) } }

        assertEquals(listOf(true, true, true), copies.map { it.exists() })
    }

    @Test
    fun `deletes the old photo once the tile shows a new one`() {
        val old = photos.create().apply { writeText("old") }
        after { editor.fill(0) { anna(old.name) } }
        assertEquals(true, old.exists())
        val new = photos.create().apply { writeText("new") }

        after { editor.fill(0) { anna(new.name) } }

        assertEquals(
            setOf("config.json", new.name),
            folder.root
                .list()
                .orEmpty()
                .toSet(),
        )
    }

    @Test
    fun `reads a contact away from the thread that asked for it`() {
        var reader: Thread? = null

        after {
            editor.fill(0) {
                reader = Thread.currentThread()
                anna()
            }
        }

        assertNotEquals(Thread.currentThread(), reader)
    }

    @Test
    fun `reports a contact that cannot be read and keeps the tile`() {
        after { editor.fill(0) { anna() } }

        val saved = afterFailure { editor.fill(0) { null } }

        assertEquals(anna(), saved.tiles[0])
    }

    @Test
    fun `reports settings that cannot be saved, keeps the photos and goes on working`() {
        val photo = photos.create().apply { writeText("picture") }
        File(folder.root, "config.json").mkdir()

        afterFailure { editor.change { it.copy(setupDone = true) } }

        assertEquals(true, photo.exists())
        File(folder.root, "config.json").delete()
        assertEquals(true, after { editor.change { it.copy(setupDone = true) } }.setupDone)
    }

    private fun anna(photo: String? = null) = Tile.Person("Anna", "555 0100", photo)

    private fun after(action: () -> Unit): LauncherConfig =
        runBlocking {
            action()
            edits.children.toList().joinAll()
            store.config.first()
        }

    private fun afterFailure(action: () -> Unit): LauncherConfig =
        runBlocking {
            val failure = async(start = CoroutineStart.UNDISPATCHED) { withTimeout(2_000) { editor.failures.first() } }
            val saved = after(action)
            failure.await()
            saved
        }
}
