package com.mzs.app.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ExtractedAudioMetadata(
    val title: String,
    val artist: String,
    val durationMs: Long,
    val coverBytes: ByteArray?,
    val audioBytes: ByteArray,
    val audioExtension: String,
    val audioContentType: String,
)

object AudioMetadataExtractor {

    private const val MAX_AUDIO_BYTES = 50L * 1024L * 1024L // 50 MB matching Supabase bucket limit
    private const val MAX_COVER_DIM_PX = 512

    suspend fun extract(context: Context, uri: Uri): ExtractedAudioMetadata = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val fileName = queryDisplayName(context, uri)
        val mime = resolver.getType(uri).orEmpty().ifBlank { "audio/mpeg" }

        val audioBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Could not read selected audio file.")
        if (audioBytes.isEmpty()) {
            throw IllegalStateException("Selected audio file is empty.")
        }
        if (audioBytes.size.toLong() > MAX_AUDIO_BYTES) {
            throw IllegalStateException("File exceeds the 50 MB limit.")
        }

        val retriever = MediaMetadataRetriever()
        var extractedTitle: String? = null
        var extractedArtist: String? = null
        var extractedDuration = 0L
        var coverBytes: ByteArray? = null

        try {
            retriever.setDataSource(context, uri)
            extractedTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            extractedArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            extractedDuration = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
                ?: 0L
            coverBytes = retriever.embeddedPicture?.let(::compressCoverJpeg)
        } catch (_: Exception) {
            // Fall back to filename if metadata tags are absent/unreadable.
        } finally {
            runCatching { retriever.release() }
        }

        val cleanTitle = extractedTitle?.trim().takeUnless { it.isNullOrBlank() }
            ?: fileName.substringBeforeLast('.').replace('_', ' ').trim().ifBlank { "Untitled Track" }
        val cleanArtist = extractedArtist?.trim().takeUnless { it.isNullOrBlank() }
            ?: "Unknown Artist"

        val ext = resolveExtension(fileName, mime)
        val contentType = resolveContentType(ext, mime)

        ExtractedAudioMetadata(
            title = cleanTitle,
            artist = cleanArtist,
            durationMs = extractedDuration,
            coverBytes = coverBytes,
            audioBytes = audioBytes,
            audioExtension = ext,
            audioContentType = contentType,
        )
    }

    private fun queryDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx).orEmpty()
                }
            }
        return uri.lastPathSegment.orEmpty().substringAfterLast('/')
    }

    private fun compressCoverJpeg(rawBytes: ByteArray): ByteArray? = runCatching {
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return null
        val longest = max(decoded.width, decoded.height)
        val scaled = if (longest > MAX_COVER_DIM_PX) {
            val ratio = MAX_COVER_DIM_PX.toFloat() / longest.toFloat()
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * ratio).toInt().coerceAtLeast(1),
                (decoded.height * ratio).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            decoded
        }
        ByteArrayOutputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()
            out.toByteArray()
        }
    }.getOrNull()

    private fun resolveExtension(fileName: String, mime: String): String {
        val fromName = fileName.substringAfterLast('.', "").lowercase()
        if (fromName in setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "mp4")) return fromName
        return when {
            mime.contains("m4a") || mime.contains("mp4") -> "m4a"
            mime.contains("aac") -> "aac"
            mime.contains("wav") -> "wav"
            mime.contains("flac") -> "flac"
            mime.contains("ogg") -> "ogg"
            else -> "mp3"
        }
    }

    private fun resolveContentType(ext: String, mime: String): String {
        if (mime.startsWith("audio/")) return mime
        return when (ext) {
            "m4a", "mp4" -> "audio/mp4"
            "aac" -> "audio/aac"
            "wav" -> "audio/wav"
            "flac" -> "audio/flac"
            "ogg" -> "audio/ogg"
            else -> "audio/mpeg"
        }
    }
}
