package io.github.pravbeseda.grandtap.settings

import io.github.pravbeseda.grandtap.config.LauncherConfig
import io.github.pravbeseda.grandtap.config.Tile
import java.io.File
import java.util.UUID

private const val PREFIX = "photo-"

/** Copies of contact photos, one file per copy: a tile that kept its file name would keep showing the old picture. */
class PhotoFiles(
    private val directory: File,
) {
    fun create() = File(directory, "$PREFIX${UUID.randomUUID()}.jpg")

    /** Takes the configuration that has just been saved, never one that may be a fallback. */
    fun deleteUnused(saved: LauncherConfig) {
        val used = saved.tiles.mapNotNull { (it as? Tile.Person)?.photoFile }
        directory.listFiles { file -> file.name.startsWith(PREFIX) && file.name !in used }?.forEach(File::delete)
    }
}
