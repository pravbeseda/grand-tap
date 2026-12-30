package dev.kalugaman.grandtap.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.ui.Alert
import dev.kalugaman.grandtap.ui.BigText
import dev.kalugaman.grandtap.ui.OnAlert
import dev.kalugaman.grandtap.ui.Palette

private const val ROW_SHARE = 0.3f

/** With news below it. The clock gives way to them, so that the tiles stay in their places. */
private const val NARROW_ROW_SHARE = 0.25f
private const val NEWS_SHARE = 0.285f
private const val ALARM_SHARE = 0.63f
private const val BATTERY_ICON_SHARE = 0.75f
private const val PERCENT_MAX = 100f
private val RowGap = 4.dp

@Composable
fun Header(
    state: HeaderState,
    palette: Palette,
    insets: WindowInsets,
    actions: HeaderActions,
    modifier: Modifier = Modifier,
) {
    val color = if (state.needsCharging) OnAlert else palette.foreground
    val background = if (state.needsCharging) Alert else palette.background
    val hasNews = state.missed != null || state.needsCharging
    val rowShare = if (hasNews) NARROW_ROW_SHARE else ROW_SHARE
    val newsShare = if (hasNews) NEWS_SHARE else 0f
    Column(
        modifier
            .fillMaxWidth()
            .background(background)
            .windowInsetsPadding(insets)
            .padding(horizontal = TileGap),
    ) {
        BigText(
            state.time,
            color,
            Modifier
                .weight(1 - rowShare - newsShare)
                .fillMaxWidth()
                .semantics { stateDescription = state.weekday }
                .holdable(stringResource(R.string.open_settings), actions.onTap, actions.onHoldClock),
        )
        Row(
            Modifier.weight(rowShare).fillMaxWidth().touchable(actions.onTap),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            val alarm = state.alarm
            val description = alarm?.let { stringResource(it.phrase, it.time, it.day) } ?: stringResource(R.string.no_alarm)
            // In reversed colours it looks like a button, also on the red header.
            val button = Modifier.weight(ALARM_SHARE).background(color, TileShape).button(description, actions.onAlarm)
            SymbolAndText(R.drawable.ic_alarm, alarm?.shown ?: stringResource(R.string.set_alarm), background, button)
            state.battery?.let { BatteryLevel(it, color, Modifier.weight(1 - ALARM_SHARE).fillMaxHeight()) }
        }
        if (!hasNews) return@Column
        val news = Modifier.weight(newsShare).fillMaxWidth().padding(top = RowGap)
        if (state.missed != null) {
            // The name on the screen may be only a part of it.
            val description = stringResource(R.string.missed_call, state.missed.label)
            // On the red header a white edge sets it off.
            val edge = if (state.needsCharging) Modifier.border(3.dp, OnAlert, TileShape) else Modifier
            val button = news.background(Alert, TileShape).then(edge).button(description, actions.onMissedCall)
            SymbolAndText(R.drawable.ic_missed_call, shortName(state.missed.label), OnAlert, button)
        } else {
            BigText(stringResource(R.string.charge_phone), color, news.touchable(actions.onTap))
        }
    }
}

private fun Modifier.button(
    description: String,
    onTap: () -> Unit,
) = clip(TileShape)
    .clickable(role = Role.Button, onClick = onTap)
    .clearAndSetSemantics { contentDescription = description }
    .padding(horizontal = 8.dp, vertical = 3.dp)

@Composable
private fun SymbolAndText(
    @DrawableRes symbol: Int,
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Row(modifier, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Symbol(symbol, color, Modifier.fillMaxHeight().aspectRatio(1f))
        BigText(text, color, Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun BatteryLevel(
    battery: Battery,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(battery.phrase, battery.percent)
    Row(
        modifier.clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BatteryIcon(battery.percent, color, Modifier.width(20.dp).fillMaxHeight(BATTERY_ICON_SHARE))
        if (battery.charging) Symbol(R.drawable.ic_charging, color, Modifier.width(16.dp).fillMaxHeight(BATTERY_ICON_SHARE))
        BigText("${battery.percent}%", color, Modifier.weight(1f).fillMaxHeight(), Alignment.CenterEnd)
    }
}

/** An upright battery: a lying one takes the width that the alarm needs. */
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

class HeaderActions(
    /** Of everything that is no button. */
    val onTap: () -> Unit,
    val onHoldClock: () -> Unit,
    val onAlarm: () -> Unit,
    val onMissedCall: () -> Unit,
)
