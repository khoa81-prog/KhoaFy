package com.khoa.khoafy.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

@OptIn(UnstableApi::class)
object AudioCacheManager {

    private const val MAX_CACHE_BYTES = 512L * 1024L * 1024L // 512 MB LRU disk cache

    @Volatile
    private var simpleCache: SimpleCache? = null

    @Volatile
    private var activeWriter: CacheWriter? = null

    // Shared HTTP/2 connection pool between API calls & ExoPlayer audio streams
    // Eliminates cold TCP+TLS handshake delay on uncached first-track playback
    val sharedOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun getCache(context: Context): SimpleCache {
        return simpleCache ?: synchronized(this) {
            simpleCache ?: run {
                val cacheDir = File(context.applicationContext.cacheDir, "khoafy_audio_cache")
                val evictor = LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES)
                val dbProvider = StandaloneDatabaseProvider(context.applicationContext)
                SimpleCache(cacheDir, evictor, dbProvider).also { simpleCache = it }
            }
        }
    }

    fun buildCacheDataSourceFactory(context: Context): CacheDataSource.Factory {
        val upstreamFactory = OkHttpDataSource.Factory(sharedOkHttpClient)
            .setUserAgent("KhoaFy/1.3.5 (Android)")
        return CacheDataSource.Factory()
            .setCache(getCache(context))
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    fun cacheKey(songId: String, maxBitRateKbps: Int): String {
        return "khoafy_v1_${songId}_${maxBitRateKbps}"
    }

    fun getCacheSizeBytes(context: Context): Long {
        return runCatching { getCache(context).cacheSpace }.getOrDefault(0L)
    }

    fun clearAudioCache(context: Context) {
        cancelActivePreload()
        runCatching {
            val cache = getCache(context)
            cache.keys.toList().forEach { key ->
                cache.removeResource(key)
            }
        }
    }

    fun cancelActivePreload() {
        runCatching { activeWriter?.cancel() }
        activeWriter = null
    }

    /**
     * Preloads ~1 minute of the next track into SimpleCache (Tempus-style):
     * ~2 MB for M4A/OPUS/MP3 or ~6 MB for Lossless FLAC/WAV.
     * When the track begins, playback starts in 0ms from disk cache and streams the remainder seamlessly.
     */
    suspend fun preloadTrack(
        context: Context,
        streamUrl: String,
        key: String,
        isLossless: Boolean = false
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val targetBytes = if (isLossless) 6L * 1024L * 1024L else 2L * 1024L * 1024L
            val readyThreshold = if (isLossless) 3L * 1024L * 1024L else 1L * 1024L * 1024L
            val cache = getCache(context)
            val alreadyCached = cache.getCachedBytes(key, 0L, targetBytes)
            if (alreadyCached >= readyThreshold) {
                return@withContext
            }

            cancelActivePreload()

            val dataSource = buildCacheDataSourceFactory(context).createDataSourceForDownloading()
            val dataSpec = DataSpec.Builder()
                .setUri(Uri.parse(streamUrl))
                .setKey(key)
                .setPosition(0L)
                .setLength(targetBytes)
                .build()

            val writer = CacheWriter(dataSource, dataSpec, null, null)
            activeWriter = writer
            try {
                writer.cache()
            } finally {
                if (activeWriter === writer) {
                    activeWriter = null
                }
            }
        }
    }

    /**
     * Downloads 100% of a song into SimpleCache for guaranteed offline playback.
     */
    suspend fun downloadFullTrack(
        context: Context,
        streamUrl: String,
        key: String
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val dataSource = buildCacheDataSourceFactory(context).createDataSourceForDownloading()
            val dataSpec = DataSpec.Builder()
                .setUri(Uri.parse(streamUrl))
                .setKey(key)
                .setPosition(0L)
                .setLength(C.LENGTH_UNSET.toLong())
                .build()
            val writer = CacheWriter(dataSource, dataSpec, null, null)
            writer.cache()
            true
        }.getOrDefault(false)
    }
}
