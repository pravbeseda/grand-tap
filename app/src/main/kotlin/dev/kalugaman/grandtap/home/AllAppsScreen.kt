package dev.kalugaman.grandtap.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.config.Tile
import dev.kalugaman.grandtap.ui.BigText
import dev.kalugaman.grandtap.ui.Palette
import dev.kalugaman.grandtap.ui.palette

/** More of them would be small, and fewer would not be larger: the names are as wide as the screen. */
private const val ROWS = 8
private const val HOME_SHARE = 0.15f

private const val ICON_SHARE = 0.74f
private const val ONE_LINE_SHARE = 0.55f
private const val TWO_LINES_SHARE = 0.86f
private const val LETTERS_IN_ONE_LINE = 12

/** A finger that slides no further still taps, and does not scroll. */
private val TapSlide = 24.dp

/** Every app of the phone in large letters, for one that has no tile. */
@Composable
fun AllAppsScreen(
    config: LauncherConfig,
    apps: List<Tile.App>,
    images: TileImages,
    onHome: () -> Unit,
    onApp: (Tile.App) -> Unit,
) {
    val palette = config.theme.palette
    val title = stringResource(R.string.all_apps)
    Column(
        Modifier
            .fillMaxSize()
            .background(palette.background)
            .semantics { paneTitle = title }
            .safeDrawingPadding(),
    ) {
        BigButton(
            text = R.string.back_to_home,
            color = palette.tiles.first(),
            onColor = palette.onTile,
            onTap = onHome,
            modifier = Modifier.weight(HOME_SHARE).padding(TileGap),
        )
        CompositionLocalProvider(LocalViewConfiguration provides steadyTaps()) {
            LazyColumn(Modifier.weight(1 - HOME_SHARE).fillMaxWidth()) {
                items(apps) { app -> AppRow(app, images, palette) { onApp(app) } }
            }
        }
    }
}

@Composable
private fun LazyItemScope.AppRow(
    app: Tile.App,
    images: TileImages,
    palette: Palette,
    onTap: () -> Unit,
) {
    val name = inTwoLines(app.label)
    Row(
        Modifier
            .fillMaxWidth()
            .fillParentMaxHeight(1f / ROWS)
            .tappable(onTap)
            .drawBehind { drawLine(palette.leave, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }
            .padding(horizontal = TileGap),
        Arrangement.spacedBy(TileGap),
        Alignment.CenterVertically,
    ) {
        AppIcon(app, images, Modifier.fillMaxHeight(ICON_SHARE).aspectRatio(1f))
        BigText(
            name,
            palette.foreground,
            Modifier.weight(1f).fillMaxHeight(if ('\n' in name) TWO_LINES_SHARE else ONE_LINE_SHARE),
            Alignment.CenterStart,
        )
    }
}

/** Breaks a long name where the longer line is shortest: on one line its letters would be small. */
fun inTwoLines(name: String): String {
    val middle = name.indices.filter { name[it] == ' ' }.minByOrNull { maxOf(it, name.lastIndex - it) }
    return if (middle == null || name.length <= LETTERS_IN_ONE_LINE) name else name.replaceRange(middle, middle + 1, "\n")
}

/**
 * A click for the keys of the phone and a screen reader. It never sees a finger, because it would lose the tap of one that slips
 * off the row before the list takes that for a scroll.
 */
@Composable
private fun Modifier.tappable(onTap: () -> Unit): Modifier {
    val currentOnTap by rememberUpdatedState(onTap)
    return clickable(role = Role.Button, onClick = onTap).pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown().consume()
            // The last pass, because the list looks at the finger after the row does. The first of them is still that of the touch.
            awaitPointerEvent(PointerEventPass.Final)
            do {
                val changes = awaitPointerEvent(PointerEventPass.Final).changes
                if (changes.any { it.isConsumed }) return@awaitEachGesture
            } while (changes.any { it.pressed })
            currentOnTap()
        }
    }
}

/** The usual threshold would take the tap of a trembling finger for the start of a scroll. */
@Composable
private fun steadyTaps(): ViewConfiguration {
    val usual = LocalViewConfiguration.current
    val slide = with(LocalDensity.current) { TapSlide.toPx() }
    return remember(usual, slide) {
        object : ViewConfiguration by usual {
            override val touchSlop get() = slide
        }
    }
}
