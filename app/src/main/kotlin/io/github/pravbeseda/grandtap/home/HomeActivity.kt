package io.github.pravbeseda.grandtap.home

import android.os.Bundle
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.pravbeseda.grandtap.GrandTapApp
import io.github.pravbeseda.grandtap.config.LauncherConfig
import io.github.pravbeseda.grandtap.config.ThemeChoice
import io.github.pravbeseda.grandtap.settings.SettingsActivity
import io.github.pravbeseda.grandtap.ui.palette
import java.time.LocalDateTime

class HomeActivity : ComponentActivity() {
    private val app get() = application as GrandTapApp
    private val taps = TapFilter()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // There is nowhere to go back to from the home screen.
        onBackPressedDispatcher.addCallback(this) {}
        setContent {
            val config by app.configStore.config.collectAsStateWithLifecycle(initialValue = null)
            config?.let { Home(it) }
        }
    }

    override fun onResume() {
        super.onResume()
        taps.restart()
    }

    // Android 8 brings the status bar back whenever another window takes the focus, so hiding it once is not enough.
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideStatusBar()
    }

    private fun hideStatusBar() {
        WindowCompat.getInsetsController(window, window.decorView).run {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.statusBars())
        }
    }

    @Composable
    private fun Home(config: LauncherConfig) {
        val now by app.deviceStatus.time.collectAsStateWithLifecycle(initialValue = LocalDateTime.now())
        val battery by app.deviceStatus.battery.collectAsStateWithLifecycle(initialValue = null)
        LaunchedEffect(config.theme) { enableEdgeToEdge(navigationBarStyle = navigationBarStyle(config.theme)) }
        HomeScreen(
            config = config,
            header = headerState(now, battery, LocalConfiguration.current.locales[0], DateFormat.is24HourFormat(this)),
            images = app.tileImages,
            onHoldClock = { startActivity(SettingsActivity.locked(this)) },
            onEmptyTile = { taps.tap { startActivity(SettingsActivity.forTile(this, it)) } },
        )
    }
}

private fun navigationBarStyle(theme: ThemeChoice): SystemBarStyle {
    val background = theme.palette.background.toArgb()
    return when (theme) {
        ThemeChoice.BLACK -> SystemBarStyle.dark(background)
        ThemeChoice.WHITE -> SystemBarStyle.light(background, darkScrim = background)
    }
}
