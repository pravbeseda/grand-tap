package dev.kalugaman.grandtap.home

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapNotNull

private const val SETTLE_MILLIS = 1_000L

/** Calls [onChange] with true when the charger is connected, not with how it was at the start. A loose plug has to settle first. */
suspend fun Flow<Battery?>.onChargerChange(
    settleMillis: Long = SETTLE_MILLIS,
    onChange: (Boolean) -> Unit,
) {
    var known: Boolean? = null
    mapNotNull { it?.charging }.distinctUntilChanged().collectLatest { charging ->
        if (known != null) delay(settleMillis)
        if (known != null && known != charging) onChange(charging)
        known = charging
    }
}
