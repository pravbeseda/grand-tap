package dev.kalugaman.grandtap.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.config.Tile
import dev.kalugaman.grandtap.ui.palette

private const val HEADER_SHARE = 0.27f

/** The open screen, and beside it the one that a finger pulls in. */
@Composable
fun HomeScreen(
    config: LauncherConfig,
    page: HomePage,
    header: HeaderState,
    images: TileImages,
    actions: HomeActions,
) {
    val slide = rememberSlide(page)
    val moving = slide.neighbours?.takeIf { page in it }
    Box(Modifier.fillMaxSize().background(config.theme.palette.background).turnable(config, page, slide, actions.onPage)) {
        for (shown in moving?.run { listOf(from, next) } ?: listOf(page)) {
            // Each keeps its pictures while it moves, and a screen reader says the title of a pane that is new.
            key(shown) {
                val place = Modifier.graphicsLayer { translationX = size.width * (moving?.placeOf(shown) ?: 0f) }
                val access = if (shown == page) Modifier.pane(config, page, actions.onPage) else Modifier.outOfReach()
                Box(place.then(access)) { Page(config, shown, header, images, actions) }
            }
        }
    }
}

/** On a side screen the way back takes the place of the clock, in the colour that it has on the page with the digits. */
@Composable
private fun Page(
    config: LauncherConfig,
    page: HomePage,
    header: HeaderState,
    images: TileImages,
    actions: HomeActions,
) {
    val palette = config.theme.palette
    val insets = WindowInsets.navigationBars.union(WindowInsets.displayCutout)
    val top = insets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    Column(Modifier.fillMaxSize()) {
        if (page == HomePage.MAIN) {
            Header(header, palette, top, actions, Modifier.weight(HEADER_SHARE))
        } else {
            BigButton(
                text = R.string.back_to_home,
                color = palette.tiles.first(),
                onColor = palette.onTile,
                onTap = { actions.onPage(HomePage.MAIN) },
                modifier =
                    Modifier
                        .weight(HEADER_SHARE)
                        .windowInsetsPadding(top)
                        .padding(start = TileGap, top = TileGap, end = TileGap),
            )
        }
        Box(
            Modifier
                .weight(1 - HEADER_SHARE)
                .windowInsetsPadding(insets.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .padding(TileGap),
        ) {
            if (config.allTiles.all { it == Tile.Empty }) {
                // Nobody would guess the hold on the clock.
                BigButton(R.string.set_up, palette.tiles.first(), palette.onTile, actions.onSetUp, Modifier.fillMaxSize())
            } else {
                TileGrid(config, page, images, showsEmpty = false, actions.onTile)
            }
        }
    }
}

/** Nothing changes for somebody without side screens: a tap may then slide as far as the tile reaches. */
@Composable
private fun Modifier.turnable(
    config: LauncherConfig,
    page: HomePage,
    slide: Slide,
    onPage: (HomePage) -> Boolean,
): Modifier {
    if (config.sideScreens.isEmpty()) return this
    // At the edges the phone would take a swipe for "Back".
    return systemGestureExclusion().swipeable(
        onPull = { shift -> slide.pull(page, pulledBy(shift)?.let { config.after(page, it) }, shift) },
        onLift = { swiped ->
            val next = swiped?.let { config.after(page, it) }
            val turned = next != null && onPage(next)
            slide.release(next.takeIf { turned })
        },
    )
}

/** The side screens are offered to those who cannot swipe. The way back is a button. */
@Composable
private fun Modifier.pane(
    config: LauncherConfig,
    page: HomePage,
    onPage: (HomePage) -> Boolean,
): Modifier {
    val title = stringResource(page.title)
    val others =
        config.sideScreens.filter { page == HomePage.MAIN }.map { side ->
            CustomAccessibilityAction(stringResource(side.title)) {
                onPage(side)
                true
            }
        }
    return semantics {
        paneTitle = title
        customActions = others
    }
}

/** For a screen that only passes by: a tap on its edge would call somebody from another screen. */
private fun Modifier.outOfReach() =
    clearAndSetSemantics {}.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }

class HomeActions(
    val onTapClock: () -> Unit,
    val onHoldClock: () -> Unit,
    val onSetUp: () -> Unit,
    val onMissedCall: () -> Unit,
    /** Says whether the page has changed: a turn right after another one does not count. */
    val onPage: (HomePage) -> Boolean,
    val onTile: (Int) -> Unit,
)
