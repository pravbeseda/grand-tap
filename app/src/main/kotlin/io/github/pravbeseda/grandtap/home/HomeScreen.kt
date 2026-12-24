package io.github.pravbeseda.grandtap.home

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
import io.github.pravbeseda.grandtap.config.LauncherConfig
import io.github.pravbeseda.grandtap.ui.palette

private const val HEADER_SHARE = 0.27f

@Composable
fun HomeScreen(
    config: LauncherConfig,
    header: HeaderState,
    images: TileImages,
    onHoldClock: () -> Unit,
    onEmptyTile: (Int) -> Unit,
) {
    val palette = config.theme.palette
    val insets = WindowInsets.navigationBars.union(WindowInsets.displayCutout)
    Column(Modifier.fillMaxSize().background(palette.background)) {
        Header(
            state = header,
            palette = palette,
            insets = insets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            onHoldClock = onHoldClock,
            modifier = Modifier.weight(HEADER_SHARE),
        )
        TileGrid(
            config = config,
            images = images,
            onEmptyTile = onEmptyTile,
            modifier =
                Modifier
                    .weight(1 - HEADER_SHARE)
                    .windowInsetsPadding(insets.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                    .padding(TileGap),
        )
    }
}
