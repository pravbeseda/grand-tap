package dev.kalugaman.grandtap.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.ui.Alert
import dev.kalugaman.grandtap.ui.BigText
import dev.kalugaman.grandtap.ui.OnAlert
import dev.kalugaman.grandtap.ui.Palette

private const val CLOCK_SHARE = 0.7f
private const val WEEKDAY_SHARE = 0.65f
private const val BATTERY_ICON_SHARE = 0.75f
private const val PERCENT_MAX = 100f

@Composable
fun Header(
    state: HeaderState,
    palette: Palette,
    insets: WindowInsets,
    actions: HomeActions,
    modifier: Modifier = Modifier,
) {
    val color = if (state.needsCharging) OnAlert else palette.foreground
    Column(
        modifier
            .fillMaxWidth()
            .background(if (state.needsCharging) Alert else palette.background)
            .windowInsetsPadding(insets)
            .padding(horizontal = 12.dp),
    ) {
        BigText(
            state.time,
            color,
            Modifier
                .weight(CLOCK_SHARE)
                .fillMaxWidth()
                .holdable(stringResource(R.string.open_settings), actions.onTapClock, actions.onHoldClock),
        )
        Row(
            Modifier.weight(1 - CLOCK_SHARE).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.needsCharging) {
                BigText(stringResource(R.string.charge_phone), color, Modifier.weight(1f).fillMaxHeight())
            } else {
                BigText(state.weekday, color, Modifier.weight(WEEKDAY_SHARE).fillMaxHeight(), Alignment.CenterStart)
                state.battery?.let { BatteryLevel(it, color, Modifier.weight(1 - WEEKDAY_SHARE).fillMaxHeight()) }
            }
        }
    }
}

@Composable
private fun BatteryLevel(
    battery: Battery,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.battery_level, battery.percent)
    Row(
        modifier.semantics(mergeDescendants = true) { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BatteryIcon(battery.percent, color, Modifier.width(20.dp).fillMaxHeight(BATTERY_ICON_SHARE))
        BigText("${battery.percent}%", color, Modifier.weight(1f).fillMaxHeight(), Alignment.CenterEnd)
    }
}

/** An upright battery: a lying one takes the width that the weekday needs. */
@Composable
private fun BatteryIcon(
    percent: Int,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val line = 3.dp.toPx()
        val tip = 4.dp.toPx()
        val body = Size(size.width - line, size.height - tip - line)
        drawRect(color, Offset(size.width / 2 - tip, 0f), Size(tip * 2, tip))
        drawRoundRect(color, Offset(line / 2, tip + line / 2), body, CornerRadius(line), Stroke(line))

        val room = Size(body.width - line * 3, body.height - line * 3)
        val charge = room.height * percent / PERCENT_MAX
        drawRect(color, Offset(line * 2, tip + line * 2 + room.height - charge), Size(room.width, charge))
    }
}
