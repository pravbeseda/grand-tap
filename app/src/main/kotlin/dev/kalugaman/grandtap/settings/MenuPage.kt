package dev.kalugaman.grandtap.settings

import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import dev.kalugaman.grandtap.home.TileGap
import dev.kalugaman.grandtap.home.TileGrid
import dev.kalugaman.grandtap.home.TileImages
import dev.kalugaman.grandtap.ui.BigText
import dev.kalugaman.grandtap.ui.palette

private val GridHeight = 264.dp
private val TabHeight = 48.dp

@Composable
fun MenuPage(
    config: LauncherConfig,
    shown: HomePage,
    images: TileImages,
    onShow: (HomePage) -> Unit,
    actions: MenuActions,
) {
    SettingsPage(stringResource(R.string.settings)) {
        if (!config.setupDone) {
            item { Text(stringResource(R.string.way_back), Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
        }
        item { ScreenTabs(shown, onShow) }
        item {
            // Here an empty tile can always be filled, also after the setup.
            TileGrid(
                config = config.copy(setupDone = false),
                page = shown,
                images = images,
                onTile = actions.onTile,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(GridHeight)
                        .background(config.theme.palette.background)
                        .padding(TileGap),
            )
        }
        if (shown != HomePage.MAIN) {
            item { Text(stringResource(R.string.side_screen_hint), Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
        }
        item {
            SwitchRow(R.string.white_theme, config.theme == ThemeChoice.WHITE) {
                actions.onTheme(if (it) ThemeChoice.WHITE else ThemeChoice.BLACK)
            }
        }
        item { SwitchRow(R.string.speech, config.speechEnabled, actions.onSpeech) }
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
    }
}

@Composable
private fun ScreenTabs(
    shown: HomePage,
    onShow: (HomePage) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    SecondaryTabRow(shown.ordinal) {
        HomePage.entries.forEach { page ->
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
    val onTheme: (ThemeChoice) -> Unit,
    val onSpeech: (Boolean) -> Unit,
    val onFinishSetup: () -> Unit,
    val onPage: (Page) -> Unit,
    /** Takes the pages of Android to try, one after another. */
    val onOpen: (List<Intent>) -> Unit,
)
