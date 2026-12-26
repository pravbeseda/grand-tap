package dev.kalugaman.grandtap.settings

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.kalugaman.grandtap.GrandTapApp
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.config.withTile
import dev.kalugaman.grandtap.home.HomeActivity
import dev.kalugaman.grandtap.home.HomePage
import dev.kalugaman.grandtap.home.TileView
import dev.kalugaman.grandtap.home.tryToStart
import dev.kalugaman.grandtap.ui.palette
import dev.kalugaman.grandtap.ui.tile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The helper's screens. The gate comes first unless the helper is still filling empty tiles from the home screen. */
class SettingsActivity : ComponentActivity() {
    private val app get() = application as GrandTapApp

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        lifecycleScope.launch { goHomeWhenThePhoneFallsAsleep() }
        setContent {
            val config by app.configStore.config.collectAsStateWithLifecycle(initialValue = null)
            LaunchedEffect(Unit) { app.settingsEditor.failures.collect { say(R.string.not_saved) } }
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) { config?.let { Pages(it) } }
        }
    }

    /** The user would be lost here, and also in the contact list on top of it, which going home closes too. */
    private suspend fun goHomeWhenThePhoneFallsAsleep() {
        app.deviceStatus.sleep.first()
        startActivity(Intent(this, HomeActivity::class.java))
        finish()
    }

    @Composable
    private fun Pages(config: LauncherConfig) {
        var page by rememberSaveable { mutableStateOf(if (intent.hasExtra(TILE)) Page.TILE else Page.GATE) }
        var index by rememberSaveable { mutableIntStateOf(intent.getIntExtra(TILE, 0)) }
        BackHandler(enabled = page.back != null) { page.back?.let { page = it } }
        when (page) {
            Page.GATE -> {
                GatePage(config.theme.palette, onOpen = { page = Page.MENU }, onClose = ::finish)
            }

            Page.MENU -> {
                MenuPage(
                    config,
                    HomePage.of(index),
                    app.tileImages,
                    // Kept with the tile, so that every way back to the menu finds the same screen.
                    onShow = { index = it.tiles.first },
                    MenuActions(
                        onTile = {
                            index = it
                            page = Page.TILE
                        },
                        onTheme = { theme -> app.settingsEditor.change { it.copy(theme = theme) } },
                        onSpeech = { enabled -> app.settingsEditor.change { it.copy(speechEnabled = enabled) } },
                        onFinishSetup = {
                            app.settingsEditor.change { it.copy(setupDone = true) }
                            page = Page.CHECKLIST
                        },
                        onPage = { page = it },
                        onAndroidSettings = { if (!app.installedApps.openAndroidSettings()) say(R.string.cannot_open) },
                    ),
                )
            }

            Page.TILE -> {
                EditedTile(config, index) { page = Page.TILE_APP }
            }

            Page.TILE_APP -> {
                AppList(stringResource(R.string.choose_app), app.installedApps, app.tileImages) { chosen ->
                    app.settingsEditor.change { it.withTile(index) { chosen } }
                    page = Page.TILE
                }
            }

            Page.CHECKLIST -> {
                Checklist(config)
            }

            Page.ALL_APPS -> {
                // Leaves settings behind, so that Back from the app leads to the home screen.
                AppList(stringResource(R.string.all_apps), app.installedApps, app.tileImages) {
                    if (app.installedApps.open(it)) finish() else say(R.string.cannot_open)
                }
            }
        }
    }

    @Composable
    private fun EditedTile(
        config: LauncherConfig,
        index: Int,
        onChooseApp: () -> Unit,
    ) {
        val tile = config.allTiles[index]
        val palette = config.theme.palette
        TilePage(
            tile = tile,
            preview = { TileView(tile, palette.tile(index), palette.onTile, app.tileImages, it) },
            onPerson = { picked ->
                if (picked == null) say(R.string.cannot_open) else app.settingsEditor.fill(index) { app.pickedContacts.read(picked) }
            },
            onChooseApp = onChooseApp,
            onChange = { change -> app.settingsEditor.change { it.withTile(index, change) } },
        )
    }

    @Composable
    private fun Checklist(config: LauncherConfig) =
        SetupChecklist(
            phone = ::phoneState,
            speech = if (config.speechEnabled) app.speaker::state else null,
            onOpen = { pages -> if (pages.none(::tryToStart)) say(R.string.cannot_open) },
            onRefused = { say(if (tryToStart(permissionPage())) R.string.allow_there else R.string.cannot_open) },
            onHome = ::finish,
        )

    private fun say(
        @StringRes text: Int,
    ) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    companion object {
        private const val TILE = "tile"

        fun locked(context: Context) = Intent(context, SettingsActivity::class.java)

        /** Without the gate: only for an empty tile, before the setup is finished. */
        fun forTile(
            context: Context,
            index: Int,
        ): Intent = locked(context).putExtra(TILE, index)
    }
}
