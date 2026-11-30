package com.khoa.khoafy.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheEvictor
import androidx.media3.datasource.cache.CacheSpan
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.khoa.khoafy.data.PrefsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.io.File
import java.util.TreeSet
import java.util.concurrent.TimeUnit

@OptIn(UnstableApi::class)
private class DynamicLruCacheEvictor(initialMaxBytes: Long) : CacheEvictor {

    @Volatile
    var maxBytes: Long = initialMaxBytes

    private val lock = Any()
    private val leastRecentlyUsed = TreeSet<CacheSpan> { lhs, rhs ->
        val d = lhs.lastTouchTimestamp - rhs.lastTouchTimestamp
        if (d == 0L) lhs.compareTo(rhs) else if (d < 0L) -1 else 1
    }
    private var currentSize: Long = 0L

    override fun requiresCacheSpanTouches(): Boolean = true

    override fun onCacheInitialized() {
        // No-op
    }

    override fun onStartFile(cache: Cache, key: String, position: Long, length: Long) {
        if (length != C.LENGTH_UNSET.toLong()) {
            evictCache(cache, length)
        }
    }

    override fun onSpanAdded(cache: Cache, span: CacheSpan) {
        synchronized(lock) {
            leastRecentlyUsed.add(span)
            currentSize += span.length
        }
        evictCache(cache, 0L)
    }

    override fun onSpanRemoved(cache: Cache, span: CacheSpan) {
        synchronized(lock) {
            if (leastRecentlyUsed.remove(span)) {
                currentSize -= span.length
                if (currentSize < 0L) currentSize = 0L
            }
        }
    }

    override fun onSpanTouched(cache: Cache, oldSpan: CacheSpan, newSpan: CacheSpan) {
        onSpanRemoved(cache, oldSpan)
        onSpanAdded(cache, newSpan)
    }

    fun updateLimitAndTrim(cache: Cache, newMaxBytes: Long) {
        maxBytes = newMaxBytes
        evictCache(cache, 0L)
    }

    private fun evictCache(cache: Cache, requiredSpace: Long) {
        var guard = 0
        while (guard < 4096) {
            val oldest: CacheSpan? = synchronized(lock) {
                if (currentSize + requiredSpace > maxBytes && leastRecentlyUsed.isNotEmpty()) {
                    leastRecentlyUsed.first()
                } else {
                    null
                }
            }
            if (oldest == null) break
            val beforeSize = synchronized(lock) { currentSize }
            runCatching { cache.removeSpan(oldest) }
            val afterSize = synchronized(lock) { currentSize }
            if (afterSize >= beforeSize) {
                // Span may be locked by active playback; stop to prevent spinning
                break
            }
            guard++
        }
    }
}

@OptIn(UnstableApi::class)
object AudioCacheManager {

    const val DEFAULT_CACHE_MB = 1536

    @Volatile
    private var simpleCache: SimpleCache? = null

    @Volatile
    private var cacheEvictor: DynamicLruCacheEvictor? = null

    @Volatile
    private var activeWriter: CacheWriter? = null

    // High-concurrency HTTP/2 pool for API calls & cover art (16 parallel requests per host)
    val sharedOkHttpClient: OkHttpClient by lazy {
        val apiDispatcher = Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 16
        }
        OkHttpClient.Builder()
            .dispatcher(apiDispatcher)
            .connectionPool(ConnectionPool(12, 5, TimeUnit.MINUTES))
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    // Dedicated high-priority HTTP/2 pool exclusively for ExoPlayer audio streams & preloading
    // Prevents cover-art / search bursts from ever queueing or delaying audio playback startup
    val audioStreamOkHttpClient: OkHttpClient by lazy {
        val streamDispatcher = Dispatcher().apply {
            maxRequests = 16
            maxRequestsPerHost = 8
        }
        OkHttpClient.Builder()
            .dispatcher(streamDispatcher)
            .connectionPool(ConnectionPool(6, 5, TimeUnit.MINUTES))
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private fun sanitizeLimitMb(mb: Int): Int =
        if (mb in setOf(256, 512, 1024, 1536, 2048, 3072)) mb else DEFAULT_CACHE_MB

    fun getCache(context: Context): SimpleCache {
        return simpleCache ?: synchronized(this) {
            simpleCache ?: run {
                val appCtx = context.applicationContext
                val savedMb = runCatching {
                    sanitizeLimitMb(PrefsStore(appCtx).loadSettings().audioCacheMaxMb)
                }.getOrDefault(DEFAULT_CACHE_MB)
                val cacheDir = File(appCtx.cacheDir, "khoafy_audio_cache")
                val evictor = DynamicLruCacheEvictor(savedMb.toLong() * 1024L * 1024L)
                cacheEvictor = evictor
                val dbProvider = StandaloneDatabaseProvider(appCtx)
                SimpleCache(cacheDir, evictor, dbProvider).also { simpleCache = it }
            }
        }
    }

    fun updateMaxCacheSizeMb(context: Context, maxMb: Int) {
        val validMb = sanitizeLimitMb(maxMb)
        val newLimitBytes = validMb.toLong() * 1024L * 1024L
        runCatching {
            val cache = getCache(context)
            cacheEvictor?.updateLimitAndTrim(cache, newLimitBytes)
        }
    }

    fun buildCacheDataSourceFactory(context: Context): CacheDataSource.Factory {
        val upstreamFactory = OkHttpDataSource.Factory(audioStreamOkHttpClient)
            .setUserAgent("KhoaFy/1.7.10 (Android)")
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
        isLossless: Boolean = false,
        fastHeadOnly: Boolean = false
    ) = withContext(Dispatchers.IO) {
        runCatching {
            // Fast-head sizing caches ~25-45s of audio (~1.2MB M4A / ~3MB FLAC) for instant 0ms track start
            val targetBytes = when {
                fastHeadOnly && isLossless -> 2L * 1024L * 1024L
                fastHeadOnly -> 900L * 1024L
                isLossless -> 3L * 1024L * 1024L
                else -> 1200L * 1024L
            }
            val readyThreshold = targetBytes / 2L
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
