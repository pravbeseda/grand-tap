package dev.kalugaman.grandtap.settings

/** The pages of the settings; [back] is null where the way back leads out of them. */
enum class Page(
    val back: Page?,
) {
    GATE(null),
    MENU(null),
    TILE(MENU),
    TILE_APP(TILE),
    ALL_APPS(MENU),
    CHECKLIST(MENU),
}
