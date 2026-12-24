package io.github.pravbeseda.grandtap

import android.app.Application
import io.github.pravbeseda.grandtap.config.ConfigStore
import io.github.pravbeseda.grandtap.home.DeviceStatus
import io.github.pravbeseda.grandtap.home.InstalledApps
import io.github.pravbeseda.grandtap.home.TileImages
import io.github.pravbeseda.grandtap.settings.PhotoFiles
import io.github.pravbeseda.grandtap.settings.PickedContacts
import io.github.pravbeseda.grandtap.settings.SettingsEditor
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
