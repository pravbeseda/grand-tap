package dev.kalugaman.grandtap

import android.app.Application
import dev.kalugaman.grandtap.call.Caller
import dev.kalugaman.grandtap.call.MissedCall
import dev.kalugaman.grandtap.call.MissedCalls
import dev.kalugaman.grandtap.config.ConfigStore
import dev.kalugaman.grandtap.home.DefaultLayout
import dev.kalugaman.grandtap.home.DeviceStatus
import dev.kalugaman.grandtap.home.Flashlight
import dev.kalugaman.grandtap.home.InstalledApps
import dev.kalugaman.grandtap.home.StockLauncher
import dev.kalugaman.grandtap.home.TileImages
import dev.kalugaman.grandtap.settings.PhotoFiles
import dev.kalugaman.grandtap.settings.PickedContacts
import dev.kalugaman.grandtap.settings.SettingsEditor
import dev.kalugaman.grandtap.speech.EngineWatch
import dev.kalugaman.grandtap.speech.Speaker
import dev.kalugaman.grandtap.speech.SpeechFailures
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.io.File

/** Open, so that a test can say who was missed and when the next alarm rings, and how long a crashed engine rests. */
open class GrandTapApp : Application() {
    val configStore by lazy { ConfigStore(File(filesDir, "config.json"), fill = defaultLayout::fill) }
    val deviceStatus by lazy { DeviceStatus(this) }
    val tileImages by lazy { TileImages(this, purposeOf = installedApps::purposeOf) }
    val installedApps by lazy { InstalledApps(this) }
    val defaultLayout by lazy { DefaultLayout(::getString, flashlight::isThere, installedApps::find) }
    val caller by lazy { Caller(this) }
    open val flashlight by lazy { Flashlight(this) }
    open val stockLauncher by lazy { StockLauncher(installedApps::openStockLauncher) }
    open val missedCall: Flow<MissedCall?> by lazy {
        val installed = packageManager.getPackageInfo(packageName, 0).firstInstallTime
        MissedCalls(contentResolver, installed, configStore.config, deviceStatus.time).call
    }
    open val nextAlarm: Flow<Long?> by lazy { deviceStatus.nextAlarm }
    open val engineWatch by lazy { EngineWatch(this) }
    val speaker by lazy { Speaker(this, engineWatch) { configStore.config.first().speechEnabled } }
    val pickedContacts by lazy { PickedContacts(contentResolver, photoFiles) }
    val settingsEditor by lazy { SettingsEditor(configStore, photoFiles) }

    private val photoFiles by lazy { PhotoFiles(filesDir) }

    override fun onCreate() {
        super.onCreate()
        Thread.setDefaultUncaughtExceptionHandler(SpeechFailures(mainLooper.thread, Thread.getDefaultUncaughtExceptionHandler()))
    }
}
