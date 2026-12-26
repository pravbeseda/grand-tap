package dev.kalugaman.grandtap.home

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.ui.Alert
import dev.kalugaman.grandtap.ui.BigText
import dev.kalugaman.grandtap.ui.OnAlert
import dev.kalugaman.grandtap.ui.palette
import dev.kalugaman.grandtap.ui.tile
import kotlinx.coroutines.delay

/** The part of the screen for the button at the bottom, which always leads back. */
const val BOTTOM_SHARE = 0.35f

/** Fills the screen until the time of [cover] is up. */
@Composable
fun CoverScreen(
    cover: Cover,
    config: LauncherConfig,
    images: TileImages,
    onCancel: () -> Unit,
    onTimeUp: (Cover) -> Unit,
) {
    EndInTime(cover, onTimeUp)
    val palette = config.theme.palette
    // The photo stays on the screen when the call is placed; a notice is a new screen, so that a screen reader reads it.
    key(cover.person) {
        Column(
            Modifier
                .fillMaxSize()
                .background(palette.background)
                .keepScreenOn()
                .readAtOnce()
                .then(if (cover is Cover.Countdown) Modifier.cancelButton(cover, onCancel) else Modifier.message(cover))
                .safeDrawingPadding()
                .padding(TileGap),
            Arrangement.spacedBy(TileGap),
        ) {
            cover.person?.let { person ->
                // In the colour of the tile that was tapped.
                val place = config.allTiles.indexOf(person)
                val color = if (place < 0) palette.foreground else palette.tile(place)
                // Somebody without a tile comes with a full name, which gets large letters only with one word on a line.
                val shown = if (place >= 0) person else person.copy(label = person.label.replace(' ', '\n'))
                TileView(shown, color, palette.onTile, images, Modifier.weight(1 - BOTTOM_SHARE).fillMaxWidth())
            }
            when (cover) {
                is Cover.Countdown -> RedText(stringResource(R.string.cancel), Modifier.weight(BOTTOM_SHARE))

                // One word on a line gives the largest letters.
                is Cover.Notice -> RedText(cover.phrase.replace(' ', '\n'), Modifier.weight(BOTTOM_SHARE))

                is Cover.Placed, is Cover.Question -> Unit
            }
        }
    }
}

@Composable
fun EndInTime(
    cover: Cover,
    onTimeUp: (Cover) -> Unit,
) {
    val currentOnTimeUp by rememberUpdatedState(onTimeUp)
    // Never an animation: where the phone has them switched off, it would end at once and call.
    LaunchedEffect(cover) {
        delay(cover.millis)
        currentOnTimeUp(cover)
    }
}

@Composable
private fun RedText(
    text: String,
    modifier: Modifier = Modifier,
) = BigText(
    text,
    OnAlert,
    modifier
        .fillMaxWidth()
        .clip(TileShape)
        .background(Alert)
        .padding(TileGap),
)

/** A screen reader follows the focus; without it, it would first finish what it was saying about the tile. */
@Composable
fun Modifier.readAtOnce(): Modifier {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    return focusRequester(focus).focusable()
}

private fun Modifier.message(cover: Cover) =
    clearAndSetSemantics { contentDescription = cover.phrase.ifEmpty { cover.person?.label.orEmpty() } }

/** The whole screen is one button. It is no click, which waits for the finger to lift: a trembling one may stay until it is too late. */
@Composable
private fun Modifier.cancelButton(
    cover: Cover,
    onCancel: () -> Unit,
): Modifier {
    val currentOnCancel by rememberUpdatedState(onCancel)
    val cancel = stringResource(R.string.cancel)
    return clearAndSetSemantics {
        contentDescription = "${cover.phrase}. $cancel"
        role = Role.Button
        onClick(cancel) {
            currentOnCancel()
            true
        }
    }.pointerInput(Unit) {
        // Any finger counts, also one that lands next to a finger that rests on the screen.
        awaitPointerEventScope {
            while (true) if (awaitPointerEvent().changes.any { it.changedToDown() }) currentOnCancel()
        }
    }
}
