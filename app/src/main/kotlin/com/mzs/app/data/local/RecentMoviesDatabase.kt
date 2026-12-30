package com.mzs.app.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.mzs.app.domain.model.RecentMovie
import com.mzs.app.domain.repository.LocalMovieRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Local SQLite database remembering recently watched movies and resume positions
 * for the "Continue watching" carousel on Home and the Movies hub.
 */
@Singleton
class RecentMoviesDatabase @Inject constructor(
    @ApplicationContext context: Context,
) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION), LocalMovieRepository {

    private val _recentMovies = MutableStateFlow<List<RecentMovie>>(emptyList())

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_RECENT_MOVIES (
                $COL_URI TEXT PRIMARY KEY,
                $COL_FILE_NAME TEXT NOT NULL,
                $COL_FILE_SIZE INTEGER NOT NULL DEFAULT 0,
                $COL_DURATION_MS INTEGER NOT NULL DEFAULT 0,
                $COL_LAST_POSITION_MS INTEGER NOT NULL DEFAULT 0,
                $COL_LAST_PLAYED_AT_MS INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
    }

    override fun observeRecentMovies(): Flow<List<RecentMovie>> = _recentMovies.asStateFlow()

    override suspend fun getRecentMovies(): List<RecentMovie> = withContext(Dispatchers.IO) {
        val list = synchronized(this@RecentMoviesDatabase) { queryAllLocked() }
        _recentMovies.value = list
        list
    }

    override suspend fun upsertRecentMovie(movie: RecentMovie) = withContext(Dispatchers.IO) {
        synchronized(this@RecentMoviesDatabase) {
            val values = ContentValues().apply {
                put(COL_URI, movie.uriString)
                put(COL_FILE_NAME, movie.fileName)
                put(COL_FILE_SIZE, movie.fileSize.coerceAtLeast(0L))
                put(COL_DURATION_MS, movie.durationMs.coerceAtLeast(0L))
                put(COL_LAST_POSITION_MS, movie.lastPositionMs.coerceAtLeast(0L))
                put(COL_LAST_PLAYED_AT_MS, movie.lastPlayedAtMs)
            }
            writableDatabase.insertWithOnConflict(
                TABLE_RECENT_MOVIES,
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE,
            )
            _recentMovies.value = queryAllLocked()
        }
    }

    override suspend fun updateLastPosition(
        uriString: String,
        positionMs: Long,
        durationMs: Long,
    ) = withContext(Dispatchers.IO) {
        synchronized(this@RecentMoviesDatabase) {
            val values = ContentValues().apply {
                put(COL_LAST_POSITION_MS, positionMs.coerceAtLeast(0L))
                if (durationMs > 0L) {
                    put(COL_DURATION_MS, durationMs)
                }
                put(COL_LAST_PLAYED_AT_MS, System.currentTimeMillis())
            }
            val updated = writableDatabase.update(
                TABLE_RECENT_MOVIES,
                values,
                "$COL_URI = ?",
                arrayOf(uriString),
            )
            if (updated > 0) {
                _recentMovies.value = queryAllLocked()
            }
        }
    }

    override suspend fun removeRecentMovie(uriString: String) = withContext(Dispatchers.IO) {
        synchronized(this@RecentMoviesDatabase) {
            writableDatabase.delete(
                TABLE_RECENT_MOVIES,
                "$COL_URI = ?",
                arrayOf(uriString),
            )
            _recentMovies.value = queryAllLocked()
        }
    }

    private fun queryAllLocked(): List<RecentMovie> {
        val result = mutableListOf<RecentMovie>()
        readableDatabase.query(
            TABLE_RECENT_MOVIES,
            arrayOf(
                COL_URI,
                COL_FILE_NAME,
                COL_FILE_SIZE,
                COL_DURATION_MS,
                COL_LAST_POSITION_MS,
                COL_LAST_PLAYED_AT_MS,
            ),
            null,
            null,
            null,
            null,
            "$COL_LAST_PLAYED_AT_MS DESC",
            MAX_RECENT_COUNT.toString(),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += RecentMovie(
                    uriString = cursor.getString(0),
                    fileName = cursor.getString(1),
                    fileSize = cursor.getLong(2),
                    durationMs = cursor.getLong(3),
                    lastPositionMs = cursor.getLong(4),
                    lastPlayedAtMs = cursor.getLong(5),
                )
            }
        }
        return result
    }

    private companion object {
        const val DB_NAME = "mzs_recent_movies.db"
        const val DB_VERSION = 1
        const val TABLE_RECENT_MOVIES = "recent_movies"
        const val MAX_RECENT_COUNT = 15

        const val COL_URI = "uri"
        const val COL_FILE_NAME = "file_name"
        const val COL_FILE_SIZE = "file_size"
        const val COL_DURATION_MS = "duration_ms"
        const val COL_LAST_POSITION_MS = "last_position_ms"
        const val COL_LAST_PLAYED_AT_MS = "last_played_at_ms"
    }
}
