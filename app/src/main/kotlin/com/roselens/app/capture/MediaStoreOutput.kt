package com.roselens.app.capture

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import com.roselens.core.CaptureNaming
import com.roselens.core.MediaKind
import com.roselens.core.ViewState

/**
 * Creates and finalizes entries in the shared gallery (Pictures/RoseLens and
 * Movies/RoseLens). No storage permission is needed for files the app creates.
 */
class MediaStoreOutput(private val context: Context) {
    private val resolver: ContentResolver get() = context.contentResolver

    /** A pending gallery entry. Call [publish] when fully written, or [discard] on failure. */
    inner class Entry(val uri: Uri, val displayName: String) {
        fun publish() {
            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
        }

        fun discard() {
            runCatching { resolver.delete(uri, null, null) }
        }
    }

    fun create(kind: MediaKind, state: ViewState, nowMillis: Long = System.currentTimeMillis()): Entry {
        val name = CaptureNaming.fileName(kind, nowMillis, state)
        val (collection, folder) = when (kind) {
            MediaKind.PHOTO ->
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to
                    "${Environment.DIRECTORY_PICTURES}/RoseLens"
            MediaKind.VIDEO ->
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to
                    "${Environment.DIRECTORY_MOVIES}/RoseLens"
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, kind.mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values)
            ?: error("Could not create $name in the gallery")
        return Entry(uri, name)
    }

    fun openForWrite(entry: Entry) =
        resolver.openFileDescriptor(entry.uri, "w") ?: error("Could not open ${entry.displayName}")

    fun openOutputStream(entry: Entry) =
        resolver.openOutputStream(entry.uri) ?: error("Could not open ${entry.displayName}")
}
