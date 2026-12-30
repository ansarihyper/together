package com.mzs.app.data.remote

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.mzs.app.domain.model.MovieFileInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Extracts local video file metadata via SAF without reading or uploading video contents.
 */
object MovieFileExtractor {

    suspend fun extractAndPersistPermission(
        context: Context,
        uri: Uri,
    ): MovieFileInfo = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }

        var fileName = "Selected Movie"
        var fileSize = 0L

        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                    fileName = cursor.getString(nameIndex).orEmpty().ifBlank { fileName }
                }
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    fileSize = cursor.getLong(sizeIndex).coerceAtLeast(0L)
                }
            }
        }

        var durationMs = 0L
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
                ?: 0L
        } catch (_: Exception) {
            // Some containers report duration only after ExoPlayer prepares the stream.
        } finally {
            runCatching { retriever.release() }
        }

        MovieFileInfo(
            uriString = uri.toString(),
            fileName = fileName,
            fileSize = fileSize,
            durationMs = durationMs,
        )
    }

    fun resolveDisplayName(context: Context, uri: Uri, fallback: String = "Subtitles"): String {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && !cursor.isNull(idx)) {
                        return@runCatching cursor.getString(idx).orEmpty().ifBlank { fallback }
                    }
                }
                fallback
            } ?: fallback
        }.getOrDefault(fallback)
    }
}
