package io.github.pravbeseda.grandtap.settings

private const val CODE_LENGTH = 3

enum class GateState { WAITING, OPEN, CLOSED }

/** All different, so that a finger trembling on one key never gets in. */
fun newCode(): String = ('0'..'9').shuffled().take(CODE_LENGTH).joinToString("")

/** The first wrong digit closes the gate: whoever cannot read the code belongs on the home screen. */
fun gateState(
    code: String,
    typed: String,
): GateState =
    when {
        typed == code -> GateState.OPEN
        code.startsWith(typed) -> GateState.WAITING
        else -> GateState.CLOSED
    }
