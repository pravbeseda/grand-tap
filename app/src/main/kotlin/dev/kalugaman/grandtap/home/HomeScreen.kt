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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.config.Tile
import dev.kalugaman.grandtap.ui.palette

private const val HEADER_SHARE = 0.27f

/** On a side screen the way back takes the place of the clock, in the colour that it has on the page with the digits. */
@Composable
fun HomeScreen(
    config: LauncherConfig,
    page: HomePage,
    header: HeaderState,
    images: TileImages,
    actions: HomeActions,
) {
    val palette = config.theme.palette
    val insets = WindowInsets.navigationBars.union(WindowInsets.displayCutout)
    val top = insets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val title = stringResource(page.title)
    // A screen reader says the title of a pane that is new.
    key(page) {
        Column(
            Modifier
                .fillMaxSize()
                .background(palette.background)
                .semantics { paneTitle = title }
                .turnable(config, page, actions.onPage),
        ) {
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
}

/** Nothing changes for somebody without side screens: a tap may then slide as far as the tile reaches. */
@Composable
private fun Modifier.turnable(
    config: LauncherConfig,
    page: HomePage,
    onPage: (HomePage) -> Unit,
): Modifier {
    if (config.sideScreens.isEmpty()) return this
    // For those who cannot swipe. The way back is a button.
    val others =
        config.sideScreens.filter { page == HomePage.MAIN }.map { side ->
            CustomAccessibilityAction(stringResource(side.title)) {
                onPage(side)
                true
            }
        }
    return semantics { customActions = others }
        // At the edges the phone would take a swipe for "Back".
        .systemGestureExclusion()
        .swipeable { swiped -> config.after(page, swiped)?.let(onPage) }
}

class HomeActions(
    val onTapClock: () -> Unit,
    val onHoldClock: () -> Unit,
    val onSetUp: () -> Unit,
    val onMissedCall: () -> Unit,
    val onPage: (HomePage) -> Unit,
    val onTile: (Int) -> Unit,
)
