package dev.kalugaman.grandtap.home

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import dev.kalugaman.grandtap.config.TILE_COUNT
import dev.kalugaman.grandtap.config.Tile
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val ICON_PIXELS = 432

/** Loads the pictures of tiles; null when there is none, so the tile draws its own. */
class TileImages(
    private val context: Context,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val recent = LruCache<Pair<Tile, Int>, ImageBitmap>(TILE_COUNT)

    /** The picture as it was last loaded, so that a tile that comes back to the screen does not flash. */
    fun recent(tile: Tile): ImageBitmap? = recent[tile to ICON_PIXELS]

    suspend fun load(
        tile: Tile,
        iconPixels: Int = ICON_PIXELS,
    ): ImageBitmap? =
        withContext(io) {
            val picture =
                when (tile) {
                    is Tile.Person -> tile.photoFile?.let(::photo)
                    is Tile.App -> icon(ComponentName(tile.packageName, tile.activityName), iconPixels)
                    Tile.Empty -> null
                }
            if (picture == null) recent.remove(tile to iconPixels) else recent.put(tile to iconPixels, picture)
            picture
        }

    private fun photo(name: String): ImageBitmap? = BitmapFactory.decodeFile(File(context.filesDir, name).path)?.asImageBitmap()

    private fun icon(
        activity: ComponentName,
        pixels: Int,
    ): ImageBitmap? =
        try {
            context.packageManager
                .getActivityIcon(activity)
                .toBitmap(pixels, pixels)
                .asImageBitmap()
        } catch (ignored: PackageManager.NameNotFoundException) {
            null
        }
}
