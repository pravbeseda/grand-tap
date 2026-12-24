package io.github.pravbeseda.grandtap

import android.app.Application
import io.github.pravbeseda.grandtap.config.ConfigStore
import io.github.pravbeseda.grandtap.home.DeviceStatus
import io.github.pravbeseda.grandtap.home.TileImages
import java.io.File

class GrandTapApp : Application() {
    val configStore by lazy { ConfigStore(File(filesDir, "config.json")) }
    val deviceStatus by lazy { DeviceStatus(this) }
    val tileImages by lazy { TileImages(this) }
}
