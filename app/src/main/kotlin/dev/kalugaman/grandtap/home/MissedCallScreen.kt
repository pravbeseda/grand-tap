package dev.kalugaman.grandtap.home

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.ui.BigText
import dev.kalugaman.grandtap.ui.palette

/** Who was missed and when. The way out is where the countdown has its "Cancel". */
@Composable
fun MissedCallScreen(
    cover: Cover.Missed,
    config: LauncherConfig,
    onCallBack: () -> Unit,
    onClose: () -> Unit,
    onTimeUp: (Cover) -> Unit,
) {
    EndInTime(cover, onTimeUp)
    val palette = config.theme.palette
    // Who has learned to swipe may try to get away with it, which must neither call nor close.
    val noSwipes = if (config.sideScreens.isEmpty()) Modifier else Modifier.swipeable {}
    Column(
        Modifier
            .fillMaxSize()
            .background(palette.background)
            .keepScreenOn()
            .then(noSwipes)
            .safeDrawingPadding()
            .padding(TileGap),
        Arrangement.spacedBy(TileGap),
    ) {
        Column(
            Modifier
                .weight(1 - 2 * BOTTOM_SHARE)
                .fillMaxWidth()
                .readAtOnce()
                .clearAndSetSemantics { contentDescription = cover.phrase },
        ) {
            for (text in listOf(shortName(cover.call.person.label), cover.day, cover.time)) {
                BigText(text, palette.foreground, Modifier.weight(1f).fillMaxWidth())
            }
        }
        BigButton(R.string.call_back, palette.go, palette.onTile, onCallBack, Modifier.weight(BOTTOM_SHARE))
        BigButton(R.string.close, palette.leave, palette.onTile, onClose, Modifier.weight(BOTTOM_SHARE))
    }
}

@Composable
fun BigButton(
    @StringRes text: Int,
    color: Color,
    onColor: Color,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) = BigText(
    stringResource(text),
    onColor,
    modifier
        .fillMaxWidth()
        .clip(TileShape)
        .background(color)
        .clickable(role = Role.Button, onClick = onTap)
        .padding(TileGap),
)
