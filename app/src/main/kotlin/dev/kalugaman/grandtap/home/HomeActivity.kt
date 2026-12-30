package dev.kalugaman.grandtap.home

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.text.format.DateFormat
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.flowWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dev.kalugaman.grandtap.GrandTapApp
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.call.CallResult
import dev.kalugaman.grandtap.call.Caller
import dev.kalugaman.grandtap.call.MissedCall
import dev.kalugaman.grandtap.call.closing
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.config.ThemeChoice
import dev.kalugaman.grandtap.config.Tile
import dev.kalugaman.grandtap.settings.SettingsActivity
import dev.kalugaman.grandtap.speech.isExploredByTouch
import dev.kalugaman.grandtap.ui.palette
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

class HomeActivity : ComponentActivity() {
    private val app get() = application as GrandTapApp
    private val taps = TapFilter()
    private val isInFront get() = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)

    /** Kept only here: an activity that is created anew must not go on with a call. */
    private val covers: Covers =
        Covers(
            taps = taps,
            say = { app.speaker.say(it) },
            isReadAloud = ::isExploredByTouch,
            onCancel = { covers.tell(backHome(R.string.cancelled, pages)) },
            place = ::place,
        )
    private val pages: Pages = Pages { app.speaker.say(getString(it.title)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // The keys change how loud the app speaks. On Android 8 they would turn down the ringer, and the user would miss calls.
        volumeControlStream = AudioManager.STREAM_MUSIC
        // There is nowhere to go back to from the main screen.
        onBackPressedDispatcher.addCallback(this) {
            covers.cancel()
            if (covers.current == null) pages.turnTo(HomePage.MAIN)
        }
        // Not only while the screen is in front: Android tells of the sleep after onStop, and does not even pause it for a short one.
        lifecycleScope.launch {
            app.deviceStatus.sleep.collect {
                covers.cancel()
                pages.leave()
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                // A cover has phrases of its own, and what happened behind it is old news.
                snapshotFlow { covers.current == null }.collectLatest { isFree ->
                    if (!isFree) return@collectLatest
                    app.deviceStatus.battery.onChargerChange { connected ->
                        val news = if (connected) R.string.charger_connected else R.string.charger_disconnected
                        // The flow hears of a new cover a moment after it has begun to speak.
                        if (covers.current == null) app.speaker.say(getString(news))
                    }
                }
            }
        }
        // One that is created anew gets the last of them again.
        if (savedInstanceState == null) app.stockLauncher.follow(intent)
        addOnNewIntentListener { app.stockLauncher.follow(it) }
        setContent {
            val config by app.configStore.config.collectAsStateWithLifecycle(initialValue = null)
            config?.let { Home(it) }
        }
    }

    override fun onStart() {
        super.onStart()
        // The engine may have been updated or may have died since, and a cold one would answer the first tap too late.
        app.speaker.hush()
    }

    override fun onResume() {
        super.onResume()
        // After the Home button, an app, a call or the settings nobody remembers a swipe. Android also comes back here for a
        // moment before it shows a call, and nothing may be said into that.
        if (covers.current !is Cover.Placed) pages.turnTo(HomePage.MAIN)
        taps.restart()
    }

    // Not onStop: the Home button on the home screen itself only pauses it for a moment.
    override fun onPause() {
        super.onPause()
        covers.cancel()
    }

    // The notification shade takes the focus without a pause. Android 8 brings the status bar back whenever another window
    // takes the focus, so hiding it once is not enough.
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        when {
            hasFocus -> window.hideStatusBar()
            !app.engineWatch.closeCrashDialog() -> covers.cancel()
        }
    }

    @Composable
    private fun Home(config: LauncherConfig) {
        val missed by app.missedCall.collectAsStateWithLifecycle(initialValue = null)
        val header = app.header(missed?.person)
        LaunchedEffect(config.theme) { enableEdgeToEdge(navigationBarStyle = navigationBarStyle(config.theme)) }
        // The helper's settings report their own failures; closing a missed call is all that this screen saves.
        LaunchedEffect(Unit) {
            app.settingsEditor.failures
                .flowWithLifecycle(lifecycle, Lifecycle.State.RESUMED)
                .collect { covers.show(Cover.Notice(getString(R.string.cannot_close))) }
        }
        val locale = LocalConfiguration.current.locales[0]
        val cover = covers.current
        if (cover is Cover.Question) {
            QuestionScreen(
                question = cover,
                config = config,
                onGoOn = { tap { goOn(cover) } },
                onClose = { tap { close(cover) } },
                onTimeUp = { ended ->
                    covers.onTimeUp(ended)
                    pages.turnTo(HomePage.MAIN)
                },
            )
        } else if (cover != null) {
            CoverScreen(cover, config, app.tileImages, onCancel = { tap(covers::cancel) }) { ended ->
                covers.onTimeUp(ended)
                if (ended is Cover.Notice) pages.turnTo(HomePage.MAIN)
                // The phone is slow to show the call, or it is over already. Behind the call the page stays, for onResume to say.
                if (ended is Cover.Placed && isInFront) pages.leave()
            }
        } else {
            // The helper may have cleared the last tile of the side screen.
            val page = pages.current.takeIf { it == HomePage.ALL_APPS || it in config.sideScreens } ?: HomePage.MAIN
            // A finger may still be on its way to the name, the row or the tile that was there before.
            LaunchedEffect(missed, header.needsCharging, page) { taps.restart() }
            if (page == HomePage.ALL_APPS) {
                val apps by produceState(emptyList<Tile.App>()) { value = app.installedApps.list() }
                AllAppsScreen(config, apps, app.tileImages, { tap { pages.turnTo(HomePage.MAIN) } }) { tap { act(it) } }
                return
            }
            HomeScreen(
                config = config,
                page = page,
                header = header,
                images = app.tileImages,
                actions =
                    HomeActions(
                        header =
                            HeaderActions(
                                onTap = { tap { app.speaker.say(spoken(header)) } },
                                onHoldClock = { openSettings() },
                                onAlarm = { tap { app.tellOpening(getString(R.string.alarm), app.installedApps.openAlarms(), covers) } },
                                onMissedCall = { missed?.let { tap { covers.show(cover(it, locale)) } } },
                            ),
                        onSetUp = { tap { openSettings() } },
                        // A slow finger may lift when the second after the turn is over, and tremble.
                        onPage = { next -> taps::restart.takeIf { tap { pages.turnTo(next) } } },
                        onTile = { index -> tap { act(config.allTiles[index]) } },
                    ),
            )
        }
    }

    /** The buzz tells a tap that counts from an ignored one. True when it counted. */
    private fun tap(action: () -> Unit): Boolean {
        // The screen can still be touched until another one has covered it, and a call would then wait for the user to come back.
        if (!isInFront) return false
        return taps.tap {
            buzz()
            action()
        }
    }

    private fun act(tile: Tile) {
        when (tile) {
            Tile.Empty -> {}

            is Tile.Person -> {
                covers.show(countdown(tile, app.caller))
            }

            is Tile.AllApps -> {
                pages.turnTo(HomePage.ALL_APPS)
            }

            is Tile.StockLauncher -> {
                covers.show(leaving())
            }

            is Tile.Flashlight -> {
                lifecycleScope.launch {
                    val isOn = app.flashlight.toggle()
                    // A camera can be slow to answer, and the user may have gone on to call by then.
                    if (!isInFront || covers.current != null) return@launch
                    when (isOn) {
                        true -> covers.tell(backHome(R.string.flashlight_on, pages))
                        false -> covers.tell(backHome(R.string.flashlight_off, pages))
                        null -> covers.show(Cover.Notice(getString(R.string.flashlight_fails)))
                    }
                }
            }

            is Tile.Settings -> {
                app.speaker.say(getString(R.string.opening, tile.label))
                openSettings(needsCode = false)
            }

            is Tile.App -> {
                app.tellOpening(tile.label, app.installedApps.open(tile), covers)
            }
        }
    }

    private fun goOn(question: Cover.Question) {
        when (question) {
            is Cover.Missed -> {
                covers.show(countdown(question.call.person, app.caller))
            }

            is Cover.Leaving -> {
                covers.cancel()
                pages.leave()
                app.tellOpening(getString(R.string.regular_phone), app.stockLauncher.open(), covers)
            }
        }
    }

    private fun close(question: Cover.Question) {
        if (question is Cover.Missed) app.settingsEditor.change { it.closing(question.call, System.currentTimeMillis()) }
        covers.cancel()
        covers.tell(backHome(R.string.closed, pages))
    }

    private fun place(person: Tile.Person): Cover {
        // The dialog of a crashed engine that would not close: the user could not see the call start.
        if (!hasWindowFocus()) return Cover.Notice(getString(R.string.cancelled))
        return when (app.caller.call(person.phoneNumber)) {
            CallResult.PLACED -> Cover.Placed(person)
            CallResult.IN_DIALLER -> Cover.Placed(person, getString(R.string.press_green_button))
            CallResult.BUSY -> Cover.Notice(getString(R.string.phone_busy))
            CallResult.IMPOSSIBLE -> Cover.Notice(getString(R.string.cannot_call))
        }
    }
}

/** What the phone reports at the moment. */
@Composable
private fun GrandTapApp.header(missed: Tile.Person?): HeaderState {
    val now by deviceStatus.time.collectAsStateWithLifecycle(initialValue = LocalDateTime.now())
    val battery by deviceStatus.battery.collectAsStateWithLifecycle(initialValue = null)
    val ringsAt by nextAlarm.collectAsStateWithLifecycle(initialValue = null)
    val locale = LocalConfiguration.current.locales[0]
    val is24Hour = DateFormat.is24HourFormat(this)
    val alarm = ringsAt?.let { LocalDateTime.ofInstant(Instant.ofEpochMilli(it), ZoneId.systemDefault()) }
    return headerState(now, battery, locale, is24Hour, missed).copy(alarm = alarm?.let { alarmTime(it, now, locale, is24Hour) })
}

private fun GrandTapApp.tellOpening(
    label: String,
    isOpen: Boolean,
    covers: Covers,
) = if (isOpen) speaker.say(getString(R.string.opening, label)) else covers.show(Cover.Notice(getString(R.string.app_not_found)))

private fun Context.openSettings(needsCode: Boolean = true) =
    startActivity(Intent(this, SettingsActivity::class.java).putExtra(SettingsActivity.NEEDS_CODE, needsCode))

private fun Window.hideStatusBar() =
    WindowCompat.getInsetsController(this, decorView).run {
        systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        hide(WindowInsetsCompat.Type.statusBars())
    }

private fun Context.cover(
    missed: MissedCall,
    locale: Locale,
): Cover.Missed {
    val came = callTime(missed.date, ZonedDateTime.now(), locale, DateFormat.is24HourFormat(this))
    val day = getString(if (came.isToday) R.string.today else R.string.yesterday)
    return Cover.Missed(missed, "${getString(R.string.missed_call, missed.person.label)}. $day, ${came.time}", day, came.time)
}

private fun Context.countdown(
    person: Tile.Person,
    caller: Caller,
) = Cover.Countdown(person, getString(R.string.calling, person.label), caller.countdownMillis)

private fun Context.leaving() = Cover.Leaving(getString(R.string.open_regular_phone).lines())

/** Leaves a side screen and says so: whoever was lost there would find the same wrong person again. */
private fun Context.backHome(
    @StringRes done: Int,
    pages: Pages,
): String = listOfNotNull(done, HomePage.MAIN.title.takeIf { pages.leave() }).joinToString(". ") { getString(it) }

private fun Context.spoken(header: HeaderState): String =
    listOfNotNull(
        "${header.time}, ${header.weekday}",
        header.battery?.let { getString(it.phrase, it.percent) },
        header.alarm?.let { getString(it.phrase, it.time, it.day) } ?: getString(R.string.no_alarm),
        header.missed?.let { getString(R.string.missed_call, it.label) },
    ).joinToString(". ")

private fun navigationBarStyle(theme: ThemeChoice): SystemBarStyle {
    val background = theme.palette.background.toArgb()
    return when (theme) {
        ThemeChoice.BLACK -> SystemBarStyle.dark(background)
        ThemeChoice.WHITE -> SystemBarStyle.light(background, darkScrim = background)
    }
}
