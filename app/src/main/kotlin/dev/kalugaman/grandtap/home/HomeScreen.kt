package dev.kalugaman.grandtap.home

import androidx.compose.foundation.background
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.config.Tile
import dev.kalugaman.grandtap.ui.palette

private const val HEADER_SHARE = 0.27f

@Composable
fun HomeScreen(
    config: LauncherConfig,
    header: HeaderState,
    images: TileImages,
    actions: HomeActions,
) {
    val palette = config.theme.palette
    val insets = WindowInsets.navigationBars.union(WindowInsets.displayCutout)
    Column(Modifier.fillMaxSize().background(palette.background)) {
        Header(
            state = header,
            palette = palette,
            insets = insets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            actions = actions,
            modifier = Modifier.weight(HEADER_SHARE),
        )
        TileGrid(
            config = config,
            images = images,
            onTile = actions.onTile,
            modifier =
                Modifier
                    .weight(1 - HEADER_SHARE)
                    .windowInsetsPadding(insets.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                    .padding(TileGap),
        )
    }
}

class HomeActions(
    val onTapClock: () -> Unit,
    val onHoldClock: () -> Unit,
    val onMissedCall: (Tile.Person) -> Unit,
    val onTile: (Int) -> Unit,
)
