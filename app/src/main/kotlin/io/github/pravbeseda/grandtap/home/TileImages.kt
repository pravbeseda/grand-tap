package io.github.pravbeseda.grandtap.home

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import io.github.pravbeseda.grandtap.config.Tile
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
    suspend fun load(tile: Tile): ImageBitmap? =
        withContext(io) {
            when (tile) {
                is Tile.Person -> tile.photoFile?.let(::photo)
                is Tile.App -> icon(ComponentName(tile.packageName, tile.activityName))
                Tile.Empty -> null
            }
        }

    private fun photo(name: String): ImageBitmap? = BitmapFactory.decodeFile(File(context.filesDir, name).path)?.asImageBitmap()

    private fun icon(activity: ComponentName): ImageBitmap? =
        try {
            context.packageManager
                .getActivityIcon(activity)
                .toBitmap(ICON_PIXELS, ICON_PIXELS)
                .asImageBitmap()
        } catch (ignored: PackageManager.NameNotFoundException) {
            null
        }
}
