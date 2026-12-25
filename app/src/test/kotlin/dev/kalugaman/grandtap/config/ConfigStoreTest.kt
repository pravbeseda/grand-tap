package dev.kalugaman.grandtap.config

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ConfigStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var file: File

    private val configured =
        LauncherConfig(
            tiles =
                listOf(
                    Tile.Person(label = "Анна", phoneNumber = "+1 555 0100", photoFile = "tile-0.jpg"),
                    Tile.Person(label = "Doctor", phoneNumber = "555 0101"),
                    Tile.App(label = "Radio", packageName = "com.example.radio", activityName = "com.example.radio.Main"),
                    Tile.Empty,
                    Tile.Empty,
                    Tile.Empty,
                ),
            theme = ThemeChoice.WHITE,
            speechEnabled = false,
            setupDone = true,
            closedCalls = setOf(1_800_000_000_000),
        )

    @Before
    fun chooseFile() {
        file = File(folder.root, "config.json")
    }

    @Test
    fun `starts with six empty tiles, the black theme, speech and setup still to do`() {
        val config = afterRestart { it.config.first() }

        assertEquals(List(6) { Tile.Empty }, config.tiles)
        assertEquals(ThemeChoice.BLACK, config.theme)
        assertEquals(true, config.speechEnabled)
        assertEquals(false, config.setupDone)
    }

    @Test
    fun `keeps the settings after a restart`() {
        afterRestart { store -> store.update { configured } }

        assertEquals(configured, afterRestart { it.config.first() })
    }

    @Test
    fun `starts over instead of crashing when the file is damaged`() {
        for (damaged in listOf("", "{", "not json", """{"theme":"PURPLE"}""", """{"tiles":[]}""")) {
            file.writeText(damaged)

            assertEquals("File: '$damaged'", LauncherConfig(), afterRestart { it.config.first() })
        }
    }

    @Test
    fun `keeps the settings after an update adds and drops a field`() {
        file.writeText("""{"theme":"WHITE","setupDone":true,"droppedField":42}""")

        assertEquals(LauncherConfig(theme = ThemeChoice.WHITE, setupDone = true), afterRestart { it.config.first() })
    }

    @Test
    fun `shows the defaults instead of crashing when the file cannot be read`() {
        file.mkdir()

        assertEquals(LauncherConfig(), afterRestart { it.config.first() })
    }

    /** Every call opens the file anew, as a fresh start of the app does. */
    private fun <T> afterRestart(action: suspend (ConfigStore) -> T): T =
        runBlocking {
            val job = Job()
            try {
                action(ConfigStore(file, CoroutineScope(job)))
            } finally {
                job.cancelAndJoin()
            }
        }
}
