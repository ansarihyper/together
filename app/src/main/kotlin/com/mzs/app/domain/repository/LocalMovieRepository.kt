package com.mzs.app.domain.repository

import com.mzs.app.domain.model.RecentMovie
import kotlinx.coroutines.flow.Flow

interface LocalMovieRepository {
    fun observeRecentMovies(): Flow<List<RecentMovie>>
    suspend fun getRecentMovies(): List<RecentMovie>
    suspend fun upsertRecentMovie(movie: RecentMovie)
    suspend fun updateLastPosition(uriString: String, positionMs: Long, durationMs: Long)
    suspend fun removeRecentMovie(uriString: String)
}
