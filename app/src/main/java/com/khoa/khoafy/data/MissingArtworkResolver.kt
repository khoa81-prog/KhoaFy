package com.khoa.khoafy.data

import android.content.Context
import com.khoa.khoafy.player.AudioCacheManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/**
 * Automatically searches and caches high-resolution album/track artwork (600x600)
 * from iTunes Search API & Deezer API whenever a local HDD track/album has missing cover art.
 */
object MissingArtworkResolver {

    private const val PREF_NAME = "khoafy_auto_artwork_cache"
    private const val NEGATIVE_MARKER = "__NONE__"

    private val memoryCache = ConcurrentHashMap<String, String>()
    private val fetchSemaphore = Semaphore(3)

    private fun cleanQuery(raw: String): String {
        var s = raw.trim()
        s = s.replace(Regex("^\\s*\\[HDD\\]\\s*", RegexOption.IGNORE_CASE), " ")
        s = s.replace(Regex("\\bside\\s*[a-d]\\d*\\s*[-–:]?\\s*", RegexOption.IGNORE_CASE), " ")
        s = s.replace(Regex("\\b(cd|disc|disk|vol|volume)\\s*\\d+\\b", RegexOption.IGNORE_CASE), " ")
        s = s.replace(Regex("\\([^)]*(live|remix|version|single|edit|remaster|flac|ape|wav|hq|hd|vinyl)[^)]*\\)", RegexOption.IGNORE_CASE), " ")
        s = s.replace(Regex("\\[[^\\]]*\\]"), " ")
        s = s.replace(Regex("^\\d{1,3}\\s*[\\.\\-_]\\s*"), " ")
        s = s.replace(Regex("[\\-_/|•]+"), " ")
        s = s.replace(Regex("\\s+"), " ").trim()
        return s.take(80)
    }

    private fun cacheKey(cleaned: String): String = cleaned.lowercase()

    fun peekCached(context: Context, rawQuery: String?): String? {
        if (rawQuery.isNullOrBlank()) return null
        val cleaned = cleanQuery(rawQuery)
        if (cleaned.length < 3) return null
        val key = cacheKey(cleaned)
        memoryCache[key]?.let { return it.takeIf { v -> v != NEGATIVE_MARKER && v.isNotBlank() } }
        val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(key, null) ?: return null
        memoryCache[key] = saved
        return saved.takeIf { it != NEGATIVE_MARKER && it.isNotBlank() }
    }

    suspend fun resolve(context: Context, rawQuery: String?): String? {
        if (rawQuery.isNullOrBlank()) return null
        val cleaned = cleanQuery(rawQuery)
        if (cleaned.length < 3) return null
        val key = cacheKey(cleaned)

        memoryCache[key]?.let { cached ->
            return cached.takeIf { it != NEGATIVE_MARKER && it.isNotBlank() }
        }

        val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.getString(key, null)?.let { saved ->
            memoryCache[key] = saved
            return saved.takeIf { it != NEGATIVE_MARKER && it.isNotBlank() }
        }

        return withContext(Dispatchers.IO) {
            fetchSemaphore.withPermit {
                memoryCache[key]?.let { cached ->
                    return@withPermit cached.takeIf { it != NEGATIVE_MARKER && it.isNotBlank() }
                }

                val foundUrl = queryItunes(cleaned) ?: queryDeezer(cleaned)
                val toStore = foundUrl ?: NEGATIVE_MARKER
                memoryCache[key] = toStore
                runCatching {
                    prefs.edit().putString(key, toStore).apply()
                }
                foundUrl
            }
        }
    }

    private fun queryItunes(query: String): String? = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://itunes.apple.com/search?term=$encoded&media=music&limit=1"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "KhoaFy/1.7.2 (Android)")
            .build()
        AudioCacheManager.sharedOkHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val body = resp.body?.string().orEmpty()
            val results = JSONObject(body).optJSONArray("results") ?: return@runCatching null
            if (results.length() == 0) return@runCatching null
            val art100 = results.optJSONObject(0)?.optString("artworkUrl100").orEmpty()
            if (art100.isBlank()) return@runCatching null
            art100.replace("100x100bb", "600x600bb").replace("100x100", "600x600")
        }
    }.getOrNull()

    private fun queryDeezer(query: String): String? = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://api.deezer.com/search?q=$encoded&limit=1"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "KhoaFy/1.7.2 (Android)")
            .build()
        AudioCacheManager.sharedOkHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val body = resp.body?.string().orEmpty()
            val data = JSONObject(body).optJSONArray("data") ?: return@runCatching null
            if (data.length() == 0) return@runCatching null
            val alb = data.optJSONObject(0)?.optJSONObject("album") ?: return@runCatching null
            alb.optString("cover_big").takeIf { it.isNotBlank() }
                ?: alb.optString("cover_xl").takeIf { it.isNotBlank() }
                ?: alb.optString("cover_medium").takeIf { it.isNotBlank() }
        }
    }.getOrNull()
}
