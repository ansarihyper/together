package com.mzs.app.domain.repository

import com.mzs.app.domain.model.MovieSyncEvent
import com.mzs.app.domain.model.WatchSession
import kotlinx.coroutines.flow.Flow

interface MovieRepository {
    suspend fun getLatestActiveSession(roomId: String): Result<WatchSession?>
    suspend fun startWatchSession(
        roomId: String,
        startedBy: String,
        fileName: String,
        fileSize: Long,
        durationMs: Long,
    ): Result<WatchSession>

    suspend fun endWatchSession(sessionId: String): Result<Unit>
    suspend fun fetchServerClockOffsetMs(): Long

    fun observeSessionUpdates(roomId: String): Flow<WatchSession?>
    fun observeSyncEvents(roomId: String, currentUserId: String): Flow<MovieSyncEvent>
    suspend fun broadcastSyncEvent(roomId: String, event: MovieSyncEvent)
}
