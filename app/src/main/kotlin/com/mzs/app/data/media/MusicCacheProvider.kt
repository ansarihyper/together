package com.mzs.app.data.media

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File

/**
 * Process-wide Media3 LRU disk cache so streamed songs replay locally without re-downloading.
 * Songs are keyed by their stable `song.id` via `MediaItem.Builder.setCustomCacheKey`.
 */
@OptIn(UnstableApi::class)
object MusicCacheProvider {

    private const val MAX_CACHE_BYTES = 250L * 1024L * 1024L // 250 MB

    @Volatile
    private var cache: SimpleCache? = null

    @Synchronized
    fun getCache(context: Context): SimpleCache {
        cache?.let { return it }
        val appContext = context.applicationContext
        val dir = File(appContext.cacheDir, "mzs_music_cache").apply { mkdirs() }
        val evictor = LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES)
        val dbProvider = StandaloneDatabaseProvider(appContext)
        return SimpleCache(dir, evictor, dbProvider).also { cache = it }
    }

    fun buildCacheDataSourceFactory(context: Context): CacheDataSource.Factory {
        val upstreamFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("MZS-Android")
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(30_000)
            .setAllowCrossProtocolRedirects(true)

        return CacheDataSource.Factory()
            .setCache(getCache(context))
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }
}
