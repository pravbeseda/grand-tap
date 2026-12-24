package io.github.pravbeseda.grandtap.settings

import android.content.ContentResolver
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.core.net.toUri
import io.github.pravbeseda.grandtap.config.Tile
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream

private const val MAX_PHOTO_PIXELS = 1024
private const val JPEG_QUALITY = 90

/** Turns a picked phone number into a tile that no longer depends on the contacts. */
class PickedContacts(
    private val contacts: ContentResolver,
    private val photos: PhotoFiles,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /** Null when the number cannot be read. */
    suspend fun read(picked: Uri): Tile.Person? =
        withContext(io) {
            try {
                contacts.query(picked, arrayOf(Phone.DISPLAY_NAME_PRIMARY, Phone.NUMBER, Phone.PHOTO_URI), null, null, null)?.use(::person)
            } catch (ignored: SecurityException) {
                null
            }
        }

    private fun person(row: Cursor): Tile.Person? {
        val number = if (row.moveToFirst()) row.getString(1) else null
        if (number.isNullOrBlank()) return null
        val name = row.getString(0)
        return Tile.Person(if (name.isNullOrBlank()) number else name, number, row.getString(2)?.toUri()?.let(::copy))
    }

    /** Null without access to the contacts or without space: the tile then shows a silhouette. */
    private fun copy(source: Uri): String? =
        try {
            decode(source)?.let { photo ->
                val file = photos.create()
                val written =
                    file.outputStream().use {
                        photo.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it).also { _ -> it.fd.sync() }
                    }
                if (written) file.name else null
            }
        } catch (ignored: SecurityException) {
            null
        } catch (ignored: IOException) {
            null
        }

    private fun decode(source: Uri): Bitmap? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open(source) { BitmapFactory.decodeStream(it, null, options) }
        options.inSampleSize = maxOf(1, maxOf(options.outWidth, options.outHeight) / MAX_PHOTO_PIXELS)
        options.inJustDecodeBounds = false
        return open(source) { BitmapFactory.decodeStream(it, null, options) }
    }

    private fun <T> open(
        source: Uri,
        read: (InputStream) -> T,
    ): T? = contacts.openInputStream(source)?.use(read)
}
