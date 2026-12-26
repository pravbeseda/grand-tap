package dev.kalugaman.grandtap.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.config.Tile
import dev.kalugaman.grandtap.config.labelled

/** Everything chosen here is saved at once, so there is nothing to lose when the phone falls asleep. */
@Composable
fun TilePage(
    tile: Tile,
    preview: @Composable (Modifier) -> Unit,
    onPerson: (Uri?) -> Unit,
    onChooseApp: () -> Unit,
    onChange: ((Tile) -> Tile) -> Unit,
) {
    var renaming by rememberSaveable { mutableStateOf(false) }
    val choosePerson = rememberPersonPicker(onPerson)
    SettingsPage(stringResource(R.string.tile)) {
        item {
            // About the size it has on the home screen, so that a name that became too small is seen here.
            Box(Modifier.fillMaxWidth().padding(16.dp), Alignment.Center) { preview(Modifier.size(184.dp, 200.dp)) }
        }
        item {
            ListItem(
                onClick = choosePerson,
                supportingContent = { Text(stringResource(R.string.choose_person_hint)) },
            ) { Text(stringResource(R.string.choose_person)) }
        }
        item { ListItem(onClick = onChooseApp) { Text(stringResource(R.string.choose_app)) } }
        item {
            val label = stringResource(R.string.apps)
            ListItem(
                onClick = { onChange { Tile.AllApps(label) } },
                supportingContent = { Text(stringResource(R.string.all_apps_hint)) },
            ) { Text(stringResource(R.string.all_apps)) }
        }
        item {
            val label = stringResource(R.string.regular)
            ListItem(
                onClick = { onChange { Tile.StockLauncher(label) } },
                supportingContent = { Text(stringResource(R.string.regular_phone_hint)) },
            ) { Text(stringResource(R.string.regular_phone)) }
        }
        item {
            val label = stringResource(R.string.flashlight)
            ListItem(onClick = { onChange { Tile.Flashlight(label) } }) { Text(label) }
        }
        item {
            val label = stringResource(R.string.settings_tile)
            ListItem(
                onClick = { onChange { Tile.Settings(label) } },
                supportingContent = { Text(stringResource(R.string.settings_tile_hint)) },
            ) { Text(stringResource(R.string.settings)) }
        }
        if (tile != Tile.Empty) {
            item {
                ListItem(onClick = { renaming = true }, supportingContent = { Text(tile.label) }) { Text(stringResource(R.string.label)) }
            }
            item { ListItem(onClick = { onChange { Tile.Empty } }) { Text(stringResource(R.string.clear_tile)) } }
        }
    }
    if (renaming) {
        LabelDialog(tile.label, onClose = { renaming = false }, onSave = { label -> onChange { it.labelled(label) } })
    }
}

/** A tile works without the permissions, so the choice goes on whatever the answers are. Null: no app to choose a number in. */
@Composable
private fun rememberPersonPicker(onPicked: (Uri?) -> Unit): () -> Unit {
    val pick = rememberLauncherForActivityResult(StartActivityForResult()) { result -> result.data?.data?.let(onPicked) }
    val ask =
        rememberLauncherForActivityResult(RequestMultiplePermissions()) {
            try {
                pick.launch(Intent(Intent.ACTION_PICK).setType(Phone.CONTENT_TYPE))
            } catch (ignored: ActivityNotFoundException) {
                onPicked(null)
            }
        }
    return { ask.launch(AskedPermissions) }
}
