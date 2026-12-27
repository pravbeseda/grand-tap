package dev.kalugaman.grandtap.settings

import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.config.ThemeChoice
import dev.kalugaman.grandtap.home.HomePage
import dev.kalugaman.grandtap.home.TILE_COLUMNS
import dev.kalugaman.grandtap.home.TileGap
import dev.kalugaman.grandtap.home.TileGrid
import dev.kalugaman.grandtap.home.TileImages
import dev.kalugaman.grandtap.ui.BigText
import dev.kalugaman.grandtap.ui.palette

private val RowHeight = 88.dp
private val TabHeight = 48.dp

@Composable
fun MenuPage(
    config: LauncherConfig,
    shown: HomePage,
    images: TileImages,
    onShow: (HomePage) -> Unit,
    actions: MenuActions,
) {
    var resetting by rememberSaveable { mutableStateOf(false) }
    SettingsPage(stringResource(R.string.settings)) {
        if (!config.setupDone) {
            item { Text(stringResource(R.string.way_back), Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
        }
        item { ScreenTabs(shown, onShow) }
        item {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(RowHeight * (shown.tiles.count() / TILE_COLUMNS))
                    .background(config.theme.palette.background)
                    .padding(TileGap),
            ) {
                TileGrid(config, shown, images, showsEmpty = true, actions.onTile)
            }
        }
        if (shown != HomePage.MAIN) {
            item { Text(stringResource(R.string.side_screen_hint), Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
        }
        item {
            SwitchRow(R.string.white_theme, config.theme == ThemeChoice.WHITE) { isWhite ->
                actions.onChange { it.copy(theme = if (isWhite) ThemeChoice.WHITE else ThemeChoice.BLACK) }
            }
        }
        item { SwitchRow(R.string.speech, config.speechEnabled) { isOn -> actions.onChange { it.copy(speechEnabled = isOn) } } }
        if (config.setupDone) {
            item { ListItem(onClick = { actions.onPage(Page.CHECKLIST) }) { Text(stringResource(R.string.check_phone)) } }
        } else {
            item {
                Button(actions.onFinishSetup, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(stringResource(R.string.finish_setup))
                }
            }
        }
        item {
            ListItem(
                onClick = { actions.onOpen(homePages()) },
                supportingContent = { Text(stringResource(R.string.default_launcher_hint)) },
            ) { Text(stringResource(R.string.default_launcher)) }
        }
        item { ListItem(onClick = { actions.onPage(Page.ALL_APPS) }) { Text(stringResource(R.string.all_apps)) } }
        item { ListItem(onClick = { actions.onOpen(androidPages()) }) { Text(stringResource(R.string.android_settings)) } }
        item { ListItem(onClick = { resetting = true }) { Text(stringResource(R.string.reset_tiles)) } }
    }
    if (resetting) ResetDialog(onClose = { resetting = false }, actions.onReset)
}

/** Asks first, because the people on the tiles have to be chosen again afterwards. */
@Composable
private fun ResetDialog(
    onClose: () -> Unit,
    onReset: () -> Unit,
) = AlertDialog(
    onDismissRequest = onClose,
    title = { Text(stringResource(R.string.reset_tiles)) },
    text = { Text(stringResource(R.string.reset_tiles_question)) },
    dismissButton = { TextButton(onClose) { Text(stringResource(android.R.string.cancel)) } },
    confirmButton = {
        TextButton(
            onClick = {
                onReset()
                onClose()
            },
        ) { Text(stringResource(R.string.reset)) }
    },
)

@Composable
private fun ScreenTabs(
    shown: HomePage,
    onShow: (HomePage) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    SecondaryTabRow(shown.ordinal) {
        HomePage.withTiles.forEach { page ->
            Tab(page == shown, { onShow(page) }, selectedContentColor = colors.primary, unselectedContentColor = colors.onSurfaceVariant) {
                // The largest system font would break the words.
                BigText(
                    stringResource(page.title).replace(' ', '\n'),
                    LocalContentColor.current,
                    Modifier.fillMaxWidth().height(TabHeight).padding(4.dp),
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(
    @StringRes text: Int,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    ListItem(
        checked = checked,
        onCheckedChange = onChange,
        // It would be read as a check box.
        modifier = Modifier.semantics { role = Role.Switch },
        trailingContent = { Switch(checked, onCheckedChange = null) },
    ) { Text(stringResource(text)) }
}

class MenuActions(
    val onTile: (Int) -> Unit,
    val onChange: ((LauncherConfig) -> LauncherConfig) -> Unit,
    val onFinishSetup: () -> Unit,
    val onReset: () -> Unit,
    val onPage: (Page) -> Unit,
    /** Takes the pages of Android to try, one after another. */
    val onOpen: (List<Intent>) -> Unit,
)
