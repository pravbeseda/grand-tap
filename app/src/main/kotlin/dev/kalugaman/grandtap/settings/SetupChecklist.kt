package dev.kalugaman.grandtap.settings

import android.content.Intent
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.speech.SpeechState
import dev.kalugaman.grandtap.ui.readOnReturn

/**
 * The last page of the setup: what the phone needs before the user is left alone with it. [onOpen] takes the pages of Android to
 * try, one after another; [speech] is null while the app is not meant to speak.
 */
@Composable
fun SetupChecklist(
    phone: () -> PhoneState,
    speech: (suspend () -> SpeechState)?,
    onOpen: (List<Intent>) -> Unit,
    onRefused: () -> Unit,
    onHome: () -> Unit,
) {
    val phoneNow by readOnReturn<PhoneState?>(null) { phone() }
    // A voice is downloaded in the background. Without an engine that works there is nothing to wait for.
    val speechNow by readOnReturn<SpeechState?>(null, mayChange = { it?.engine != null && !it.hasVoice }) { speech?.invoke() }
    val ask = rememberPermissionQuestion(onRefused)
    SettingsPage(stringResource(R.string.check_phone)) {
        val state = phoneNow ?: return@SettingsPage
        item {
            val text = if (state.isAllowed) R.string.permissions_done else R.string.choose_person_hint
            Point(R.string.permissions, text, state.isAllowed, ask)
        }
        if (state.asksForSim) {
            item { Point(R.string.sim, R.string.sim_open, isDone = false) { onOpen(simPages()) } }
        }
        if (speech != null) {
            item { Point(R.string.voice, speechNow.text, speechNow?.hasVoice == true) { onOpen(voicePages(speechNow?.engine)) } }
        }
        // The last one, because the phone leaves the settings for the home screen as soon as it is chosen.
        item {
            val text = if (state.isHome) R.string.home_screen_done else R.string.home_screen_open
            Point(R.string.home_screen, text, state.isHome) { onOpen(homePages()) }
        }
        item { Text(stringResource(R.string.way_back), Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
        item {
            Button(onHome, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(stringResource(R.string.back_to_home))
            }
        }
    }
}

@Composable
private fun Point(
    @StringRes title: Int,
    @StringRes text: Int,
    isDone: Boolean,
    onClick: () -> Unit,
) = ListItem(
    onClick = onClick,
    leadingContent = { Checkbox(isDone, onCheckedChange = null) },
    supportingContent = { Text(stringResource(text)) },
) { Text(stringResource(title)) }

private val SpeechState?.text: Int
    get() =
        when {
            this == null -> R.string.voice_checking
            hasVoice -> R.string.voice_done
            engine == null -> R.string.voice_no_engine
            else -> R.string.voice_missing
        }

/** After a last "no" the phone answers by itself, without a question, and [onRefused] has to lead the helper on. */
@Composable
private fun rememberPermissionQuestion(onRefused: () -> Unit): () -> Unit {
    val activity = LocalActivity.current
    val ask =
        rememberLauncherForActivityResult(RequestMultiplePermissions()) { answers ->
            val refused = answers.filterValues { isAllowed -> !isAllowed }.keys
            if (refused.any { activity?.shouldShowRequestPermissionRationale(it) == false }) onRefused()
        }
    return { ask.launch(AskedPermissions) }
}
