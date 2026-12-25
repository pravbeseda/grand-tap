package dev.kalugaman.grandtap

import android.app.Application
import dev.kalugaman.grandtap.config.ConfigStore
import dev.kalugaman.grandtap.home.DeviceStatus
import dev.kalugaman.grandtap.home.InstalledApps
import dev.kalugaman.grandtap.home.TileImages
import dev.kalugaman.grandtap.settings.PhotoFiles
import dev.kalugaman.grandtap.settings.PickedContacts
import dev.kalugaman.grandtap.settings.SettingsEditor
import java.io.File

class GrandTapApp : Application() {
    val configStore by lazy { ConfigStore(File(filesDir, "config.json")) }
    val deviceStatus by lazy { DeviceStatus(this) }
    val tileImages by lazy { TileImages(this) }
    val installedApps by lazy { InstalledApps(this) }
    val pickedContacts by lazy { PickedContacts(contentResolver, photoFiles) }
    val settingsEditor by lazy { SettingsEditor(configStore, photoFiles) }

    private val photoFiles by lazy { PhotoFiles(filesDir) }
}
