package io.github.pravbeseda.grandtap.settings

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.test.mock.MockContentResolver
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.pravbeseda.grandtap.config.Tile
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PickedContactsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val folder = File(context.cacheDir, "picked").apply { mkdirs() }
    private val phone = FakeContacts()

    @After
    fun cleanUp() {
        folder.deleteRecursively()
    }

    @Test
    fun takesTheNameTheNumberAndASmallCopyOfThePhoto() {
        val source = File(folder, "source.jpg")
        source.outputStream().use { createBitmap(3000, 2000).compress(Bitmap.CompressFormat.JPEG, 90, it) }
        phone.photo = source

        val anna = requireNotNull(read()) { "nothing was read" }

        assertEquals(Tile.Person("Anna", "555 0100", anna.photoFile), anna)
        val copy = BitmapFactory.decodeFile(File(folder, requireNotNull(anna.photoFile) { "no photo" }).path)
        assertNotNull(copy)
        assertTrue("${copy.width}", copy.width in 1000..2047)
    }

    @Test
    fun takesThePersonWithoutAPhotoWhenAccessToContactsIsDenied() {
        phone.photo = null

        assertEquals(Tile.Person("Anna", "555 0100"), read())
        assertEquals(emptyList<String>(), folder.list().orEmpty().toList())
    }

    @Test
    fun usesTheNumberWhenThereIsNoName() {
        phone.row = arrayOf(null, "555 0100", null)

        assertEquals(Tile.Person("555 0100", "555 0100"), read())
    }

    @Test
    fun readsNothingWithoutANumberARowOrAccess() {
        phone.row = arrayOf("Anna", " ", null)
        assertEquals(null, read())
        phone.row = null
        assertEquals(null, read())
        phone.locked = true
        assertEquals(null, read())
    }

    private fun read(): Tile.Person? {
        val resolver = MockContentResolver(context).apply { addProvider(AUTHORITY, phone) }
        return runBlocking { PickedContacts(resolver, PhotoFiles(folder)).read("content://$AUTHORITY/data/1".toUri()) }
    }

    private inner class FakeContacts : ContentProvider() {
        var row: Array<String?>? = arrayOf("Anna", "555 0100", "content://$AUTHORITY/photo/1")
        var photo: File? = null
        var locked = false

        init {
            attachInfo(this@PickedContactsTest.context, ProviderInfo().apply { authority = AUTHORITY })
        }

        override fun onCreate() = true

        override fun query(
            uri: Uri,
            projection: Array<String>?,
            selection: String?,
            selectionArgs: Array<String>?,
            sortOrder: String?,
        ): Cursor {
            if (locked) throw SecurityException("denied")
            return MatrixCursor(projection).apply { row?.let(::addRow) }
        }

        override fun openFile(
            uri: Uri,
            mode: String,
        ): ParcelFileDescriptor {
            val file = photo ?: throw SecurityException("denied")
            return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        }

        override fun getType(uri: Uri): String? = null

        override fun insert(
            uri: Uri,
            values: ContentValues?,
        ): Uri? = null

        override fun delete(
            uri: Uri,
            selection: String?,
            selectionArgs: Array<String>?,
        ) = 0

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<String>?,
        ) = 0
    }

    private companion object {
        const val AUTHORITY = "fake.contacts"
    }
}
