package com.mzs.app.domain.repository

import com.mzs.app.domain.model.MusicDataEvent
import com.mzs.app.domain.model.MusicSyncEvent
import com.mzs.app.domain.model.QueueItem
import com.mzs.app.domain.model.Song
import kotlinx.coroutines.flow.Flow

interface MusicRepository {
    suspend fun getSongs(roomId: String): Result<List<Song>>
    suspend fun getQueue(roomId: String): Result<List<QueueItem>>

    suspend fun uploadSong(
        roomId: String,
        uploaderId: String,
        title: String,
        artist: String,
        audioBytes: ByteArray,
        audioExtension: String,
        audioContentType: String,
        coverBytes: ByteArray?,
        durationMs: Long,
        onProgress: (Float) -> Unit,
    ): Result<Song>

    suspend fun deleteSong(song: Song): Result<Unit>
    suspend fun addToQueue(roomId: String, songId: String, addedBy: String, position: Int): Result<QueueItem>
    suspend fun removeFromQueue(queueItemId: String): Result<Unit>
    suspend fun reorderQueue(roomId: String, orderedQueueIds: List<String>): Result<Unit>
    suspend fun fetchServerClockOffsetMs(): Long
    suspend fun resolveMediaUrl(path: String): String?

    fun observeMusicDataEvents(roomId: String): Flow<MusicDataEvent>
    fun observeSyncEvents(roomId: String, currentUserId: String): Flow<MusicSyncEvent>
    suspend fun broadcastSyncEvent(roomId: String, event: MusicSyncEvent)
}
