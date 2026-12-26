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
                    Tile.StockLauncher(label = "Обычный"),
                    Tile.AllApps(label = "Приложения"),
                    Tile.Empty,
                ),
            leftTiles = List(6) { Tile.Person(label = "Left $it", phoneNumber = "555 011$it") },
            rightTiles =
                List(4) { Tile.Person(label = "Right $it", phoneNumber = "555 012$it") } +
                    listOf(Tile.Flashlight(label = "Фонарик"), Tile.Settings(label = "Настройка")),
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
    fun `starts with six empty tiles on every screen, the black theme, speech and setup still to do`() {
        val config = afterRestart { it.config.first() }

        for (tiles in listOf(config.tiles, config.leftTiles, config.rightTiles)) assertEquals(List(6) { Tile.Empty }, tiles)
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
    fun `fills a new phone once, and also one whose file is damaged`() {
        for (content in listOf(null, "not json")) {
            file.delete()
            content?.let(file::writeText)

            val filled = afterRestart(::withAnna) { it.config.first() }

            assertEquals("File: '$content'", withAnna(LauncherConfig()), filled)
            assertEquals(filled, afterRestart({ error("Filled again") }) { it.config.first() })
        }
    }

    @Test
    fun `never fills a phone that was set up, even one without a tile`() {
        for (saved in listOf(configured, LauncherConfig(setupDone = true), LauncherConfig(theme = ThemeChoice.WHITE))) {
            afterRestart { store -> store.update { saved } }

            assertEquals(saved, afterRestart(::withAnna) { it.config.first() })
        }
    }

    @Test
    fun `starts over instead of crashing when the file is damaged`() {
        for (damaged in listOf(
            "",
            "{",
            "not json",
            """{"theme":"PURPLE"}""",
            """{"tiles":[]}""",
            """{"leftTiles":[]}""",
            """{"rightTiles":[]}""",
        )) {
            file.writeText(damaged)

            assertEquals("File: '$damaged'", LauncherConfig(), afterRestart { it.config.first() })
        }
    }

    @Test
    fun `keeps the settings after an update adds and drops a field`() {
        file.writeText("""{"theme":"WHITE","setupDone":true,"droppedField":42}""")

        assertEquals(LauncherConfig(theme = ThemeChoice.WHITE, setupDone = true), afterRestart { it.config.first() })
    }

    /** As version 0.1.0 wrote it. */
    @Test
    fun `keeps the settings of a phone that had no side screens`() {
        file.writeText(
            """{"tiles":[{"type":"person","label":"Anna","phoneNumber":"555 0100","photoFile":"photo-1.jpg"},""" +
                """{"type":"app","label":"Radio","packageName":"a.b","activityName":"a.b.C"},""" +
                """{"type":"empty"},{"type":"empty"},{"type":"empty"},{"type":"empty"}],""" +
                """"theme":"WHITE","speechEnabled":false,"setupDone":true,"closedCalls":[1800000000000]}""",
        )
        val old = listOf(Tile.Person("Anna", "555 0100", "photo-1.jpg"), Tile.App("Radio", "a.b", "a.b.C")) + List(4) { Tile.Empty }
        val expected =
            LauncherConfig(old, theme = ThemeChoice.WHITE, speechEnabled = false, setupDone = true, closedCalls = setOf(1_800_000_000_000))
        val boris = Tile.Person("Boris", "555 0101")

        assertEquals(expected, afterRestart { it.config.first() })
        afterRestart { store -> store.update { config -> config.withTile(12) { boris } } }

        assertEquals(expected.copy(rightTiles = listOf(boris) + List(5) { Tile.Empty }), afterRestart { it.config.first() })
    }

    @Test
    fun `shows the defaults instead of crashing when the file cannot be read`() {
        file.mkdir()

        assertEquals(LauncherConfig(), afterRestart { it.config.first() })
    }

    /** Every call opens the file anew, as a fresh start of the app does. */
    private fun <T> afterRestart(
        fill: suspend (LauncherConfig) -> LauncherConfig = { it },
        action: suspend (ConfigStore) -> T,
    ): T =
        runBlocking {
            val job = Job()
            try {
                action(ConfigStore(file, CoroutineScope(job), fill))
            } finally {
                job.cancelAndJoin()
            }
        }

    private fun withAnna(config: LauncherConfig) = config.withTile(0) { Tile.Person("Anna", "555 0100") }
}
