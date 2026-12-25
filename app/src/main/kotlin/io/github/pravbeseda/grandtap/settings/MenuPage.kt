package io.github.pravbeseda.grandtap.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.pravbeseda.grandtap.R
import io.github.pravbeseda.grandtap.config.LauncherConfig
import io.github.pravbeseda.grandtap.config.ThemeChoice
import io.github.pravbeseda.grandtap.home.TileGap
import io.github.pravbeseda.grandtap.home.TileGrid
import io.github.pravbeseda.grandtap.home.TileImages
import io.github.pravbeseda.grandtap.ui.palette

private val GridHeight = 264.dp

@Composable
fun MenuPage(
    config: LauncherConfig,
    images: TileImages,
    actions: MenuActions,
) {
    SettingsPage(stringResource(R.string.settings)) {
        if (!config.setupDone) {
            item { Text(stringResource(R.string.way_back), Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
        }
        item {
            // Here an empty tile can always be filled, also after the setup.
            TileGrid(
                config = config.copy(setupDone = false),
                images = images,
                onEmptyTile = actions.onTile,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(GridHeight)
                        .background(config.theme.palette.background)
                        .padding(TileGap),
                onFilledTile = actions.onTile,
            )
        }
        item {
            val white = config.theme == ThemeChoice.WHITE
            ListItem(
                checked = white,
                onCheckedChange = { actions.onTheme(if (it) ThemeChoice.WHITE else ThemeChoice.BLACK) },
                trailingContent = { Switch(white, onCheckedChange = null) },
            ) { Text(stringResource(R.string.white_theme)) }
        }
        if (!config.setupDone) {
            item {
                Button(actions.onFinishSetup, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(stringResource(R.string.finish_setup))
                }
            }
        }
        item { ListItem(onClick = actions.onAllApps) { Text(stringResource(R.string.all_apps)) } }
        item { ListItem(onClick = actions.onAndroidSettings) { Text(stringResource(R.string.android_settings)) } }
    }
}

class MenuActions(
    val onTile: (Int) -> Unit,
    val onTheme: (ThemeChoice) -> Unit,
    val onFinishSetup: () -> Unit,
    val onAllApps: () -> Unit,
    val onAndroidSettings: () -> Unit,
)
