package io.github.pravbeseda.grandtap.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.pravbeseda.grandtap.R
import io.github.pravbeseda.grandtap.home.TileShape
import io.github.pravbeseda.grandtap.ui.BigText
import io.github.pravbeseda.grandtap.ui.Palette
import io.github.pravbeseda.grandtap.ui.palette

private const val EXIT_SHARE = 2f
private val Gap = 4.dp
private val Keys = listOf("123", "456", "789", " 0 ")

/** The only settings page the user can reach by accident, so its way out is huge and stands where the clock was. */
@Composable
fun GatePage(
    palette: Palette,
    onOpen: () -> Unit,
    onClose: () -> Unit,
) {
    val code = rememberSaveable { newCode() }
    var typed by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier
            .fillMaxSize()
            .background(palette.background)
            .safeDrawingPadding()
            .padding(Gap),
        Arrangement.spacedBy(Gap),
    ) {
        Key(
            stringResource(R.string.back_to_home),
            palette.tiles.first(),
            palette.onTile,
            Modifier.weight(EXIT_SHARE).fillMaxWidth(),
            onClose,
        )
        BigText(stringResource(R.string.type_code, code.toList().joinToString(" ")), palette.foreground, Modifier.weight(1f).fillMaxWidth())
        Keys.forEach { row ->
            Row(Modifier.weight(1f), Arrangement.spacedBy(Gap)) {
                row.forEach { digit ->
                    val cell = Modifier.weight(1f).fillMaxHeight()
                    if (digit == ' ') {
                        Spacer(cell)
                    } else {
                        Key(digit.toString(), palette.tiles.last(), palette.onTile, cell) {
                            typed += digit
                            when (gateState(code, typed)) {
                                GateState.WAITING -> Unit
                                GateState.OPEN -> onOpen()
                                GateState.CLOSED -> onClose()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Key(
    text: String,
    color: Color,
    onColor: Color,
    modifier: Modifier = Modifier,
    onTap: () -> Unit,
) {
    BigText(
        text,
        onColor,
        modifier
            .clip(TileShape)
            .background(color)
            .clickable(role = Role.Button, onClick = onTap)
            .padding(Gap),
    )
}
