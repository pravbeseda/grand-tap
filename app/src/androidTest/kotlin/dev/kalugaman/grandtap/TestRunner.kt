package dev.kalugaman.grandtap

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner
import dev.kalugaman.grandtap.call.MissedCall
import dev.kalugaman.grandtap.home.Flashlight
import dev.kalugaman.grandtap.home.StockLauncher
import dev.kalugaman.grandtap.speech.EngineWatch
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

class TestRunner : AndroidJUnitRunner() {
    override fun newApplication(
        loader: ClassLoader,
        name: String,
        context: Context,
    ): Application = super.newApplication(loader, TestApp::class.java.name, context)
}

/** Never looks into the call log and the alarms of the phone: a test says who was missed, and when the next alarm rings. */
class TestApp : GrandTapApp() {
    override val missedCall = MutableStateFlow<MissedCall?>(null)
    override val nextAlarm = MutableStateFlow<Long?>(null)

    var hasStockLauncher = true
    override val stockLauncher by lazy { StockLauncher { hasStockLauncher && installedApps.openStockLauncher() } }

    /** Whether the light is on, or null when it cannot be switched. Not every emulator has one. */
    var light: Boolean? = false

    /** The light answers once this is completed. */
    var lightIsReady = CompletableDeferred(Unit)
    var lightIsAsked = false
    override val flashlight: Flashlight by lazy {
        object : Flashlight(this) {
            override suspend fun toggle(): Boolean? {
                lightIsAsked = true
                lightIsReady.await()
                return light?.not().also { light = it }
            }
        }
    }

    /** Long enough for the next call of a test, and short enough to wait for at its end. */
    override val engineWatch by lazy { EngineWatch(this, restMillis = 20_000) }
}
