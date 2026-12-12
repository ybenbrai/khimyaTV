package com.prism.tv.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import android.util.Log
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

data class SourceResult(val source: Source, val count: Int, val error: String?, val fromCache: Boolean)

class Repository(private val context: Context, private val prefs: Prefs) {

    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .cache(Cache(File(context.cacheDir, "http"), 100L * 1024 * 1024))
        .build()

    private val scanClient: OkHttpClient = http.newBuilder()
        .cache(null)
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .build()

    private fun fileKey(src: Source) = src.id + "_" + src.url.hashCode().toUInt().toString(16)
    private fun cacheFile(src: Source) = File(context.filesDir, "playlist_${fileKey(src)}.m3u")

    private val libraryFile get() = File(context.filesDir, "library.bin")

    /**
     * When a language filter is active, iptv-org is fetched as one small playlist per wanted
     * language instead of the full worldwide list, so unwanted channels are never downloaded.
     */
    private fun expand(sources: List<Source>, languages: Set<String>): List<Source> = sources.flatMap { src ->
        when {
            src.id != "iptv-org" -> listOf(src)
            languages.isEmpty() -> listOf(src, LANG_META)
            else -> languages.mapNotNull { lang ->
                Languages.iso3(lang)?.let { code ->
                    src.copy(url = "https://iptv-org.github.io/iptv/languages/$code.m3u", language = lang)
                }
            }
        }
    }

    /**
     * Loads every enabled source. Playlists are downloaded in parallel when stale (per
     * [Settings.refresh]) or when [force] is set. Channels outside [Settings.languages] are
     * dropped here, before anything else sees them. Parsing is the slow part on TV CPUs, so the
     * result is stored in a compact binary file and reused until a playlist or the filter changes.
     */
    suspend fun loadAll(
        sources: List<Source>, settings: Settings, force: Boolean,
    ): Pair<List<Channel>, List<SourceResult>> = withContext(Dispatchers.IO) {
        coroutineScope {
            val t0 = System.currentTimeMillis()
            val wanted = settings.languages
            val parts = expand(sources, wanted)
            val errors = parts.map { src -> async { src to refresh(src, settings, force) } }.awaitAll().toMap()
            val signature = parts.joinToString("|") { src ->
                val f = cacheFile(src)
                "${fileKey(src)}:${f.length()}:${f.lastModified()}"
            } + "|langs=" + wanted.sorted().joinToString(",") + "|v4"

            fun results(counts: Map<String, Int>, cached: Boolean) = sources.map { src ->
                val err = parts.filter { it.id == src.id }.firstNotNullOfOrNull { errors[it] }
                SourceResult(src, counts[src.id] ?: 0, err, cached)
            }

            readLibrary(signature)?.let { (channels, counts) ->
                Log.i("PrismPerf", "library cache hit: ${channels.size} ch in ${System.currentTimeMillis() - t0}ms")
                return@coroutineScope channels to results(counts, true)
            }

            val playlists = parts.filter { it !== LANG_META }
            val parsed = playlists.map { src ->
                async(Dispatchers.Default) {
                    val f = cacheFile(src)
                    if (f.exists()) M3uParser.parse(f.readText(), src) else emptyList()
                }
            }.awaitAll()
            val langByUrl = if (LANG_META in parts) loadLanguageMap(cacheFile(LANG_META)) else emptyMap()

            val byUrl = HashMap<String, Int>(8000)
            val seenKeys = HashMap<String, Int>()
            val merged = ArrayList<Channel>(8000)
            val counts = HashMap<String, Int>()
            for (channels in parsed) {
                for (raw in channels) {
                    val langs = when {
                        raw.languages.isNotEmpty() -> raw.languages
                        else -> langByUrl[raw.url] ?: Languages.guess(raw)
                    }
                    val existing = byUrl[raw.url]
                    if (existing != null) {
                        // same stream listed under several languages: merge them
                        val e = merged[existing]
                        if (langs.any { it !in e.languages }) merged[existing] = e.copy(languages = (e.languages + langs).distinct())
                        continue
                    }
                    if (wanted.isNotEmpty()) {
                        if (langs.none { it in wanted }) continue
                        // also drop channels from countries that don't speak a wanted language
                        // (e.g. English-language channels from India or Pakistan)
                        val c = raw.country
                        if (c != null && Countries.languagesOf(c).none { it in wanted }) continue
                    }
                    // keep alternates of the same channel reachable by giving them a distinct key
                    val n = seenKeys.merge(raw.key, 1, Int::plus)!!
                    byUrl[raw.url] = merged.size
                    merged += raw.copy(key = if (n == 1) raw.key else raw.key + "#" + n, languages = langs)
                    counts.merge(raw.sourceId, 1, Int::plus)
                }
            }
            merged.sortWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            runCatching { writeLibrary(signature, merged, counts) }
            Log.i("PrismPerf", "parsed ${merged.size} ch in ${System.currentTimeMillis() - t0}ms")
            merged to results(counts, false)
        }
    }

    /** Downloads a playlist if needed. Returns a user-facing problem description, or null. */
    private fun refresh(src: Source, settings: Settings, force: Boolean): String? {
        val file = cacheFile(src)
        val ageH = (System.currentTimeMillis() - prefs.lastRefresh(fileKey(src))) / 3_600_000.0
        if (file.exists() && !force && ageH < settings.refresh.hours) return null
        return try {
            val req = Request.Builder().url(src.url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 12; TV) KhimyaTV/1.0")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body!!.string()
                if (!body.contains("#EXTINF")) error("Not an M3U playlist")
                // only touch the file when the content changed, so the library cache stays valid
                if (!file.exists() || file.readText() != body) file.writeText(body)
                prefs.setLastRefresh(fileKey(src), System.currentTimeMillis())
            }
            null
        } catch (e: Exception) {
            if (file.exists()) "offline" else (e.message ?: "Network error")
        }
    }

    private fun writeLibrary(signature: String, channels: List<Channel>, counts: Map<String, Int>) {
        val tmp = File(context.filesDir, "library.tmp")
        DataOutputStream(BufferedOutputStream(FileOutputStream(tmp), 1 shl 16)).use { o ->
            o.writeUTF(signature)
            o.writeInt(counts.size)
            counts.forEach { (k, v) -> o.writeUTF(k); o.writeInt(v) }
            o.writeInt(channels.size)
            for (c in channels) {
                o.writeUTF(c.key); o.writeUTF(c.name); o.writeUTF(c.url)
                o.writeUTF(c.logo ?: ""); o.writeUTF(c.categories.joinToString("\u0001"))
                o.writeUTF(c.country ?: ""); o.writeUTF(c.sourceId)
                o.writeUTF(c.userAgent ?: ""); o.writeUTF(c.referrer ?: ""); o.writeUTF(c.quality ?: "")
                o.writeByte((if (c.geoBlocked) 1 else 0) or (if (c.notAlways247) 2 else 0) or (if (c.adult) 4 else 0))
                o.writeUTF(c.languages.joinToString(","))
            }
        }
        tmp.renameTo(libraryFile)
    }

    private fun readLibrary(signature: String): Pair<List<Channel>, Map<String, Int>>? = try {
        val f = libraryFile
        if (!f.exists()) null
        else DataInputStream(BufferedInputStream(FileInputStream(f), 1 shl 16)).use { i ->
            if (i.readUTF() != signature) return null
            val counts = HashMap<String, Int>()
            repeat(i.readInt()) { counts[i.readUTF()] = i.readInt() }
            val n = i.readInt()
            val list = ArrayList<Channel>(n)
            fun opt(s: String) = s.ifEmpty { null }
            repeat(n) {
                val key = i.readUTF(); val name = i.readUTF(); val url = i.readUTF()
                val logo = opt(i.readUTF()); val cats = i.readUTF().split('\u0001').filter { it.isNotEmpty() }
                val country = opt(i.readUTF()); val sourceId = i.readUTF()
                val ua = opt(i.readUTF()); val ref = opt(i.readUTF()); val q = opt(i.readUTF())
                val flags = i.readByte().toInt()
                val langs = i.readUTF().split(',').filter { it.isNotEmpty() }
                list += Channel(key, name, url, logo, cats, country, sourceId, ua, ref, q,
                    flags and 1 != 0, flags and 2 != 0, flags and 4 != 0, langs)
            }
            list to counts
        }
    } catch (e: Exception) {
        Log.w("PrismPerf", "library cache unreadable", e); null
    }

    /** iptv-org's language-grouped playlist, used only as url -> languages metadata. */
    private fun loadLanguageMap(file: File): Map<String, List<String>> {
        if (!file.exists()) return emptyMap()
        val map = HashMap<String, MutableList<String>>(16000)
        var lang: String? = null
        file.forEachLine { line ->
            if (line.startsWith("#EXTINF")) {
                lang = line.substringAfter("group-title=\"", "").substringBefore('"').takeIf { it.isNotEmpty() && it != "Undefined" }
            } else if (line.startsWith("http")) {
                lang?.let { l -> map.getOrPut(M3uParser.cleanUrl(line)) { ArrayList(2) }.let { if (l !in it) it += l } }
                lang = null
            }
        }
        return map
    }

    companion object {
        val LANG_META = Source("iptv-org-languages", "iptv-org languages", "https://iptv-org.github.io/iptv/index.language.m3u", "metadata")
    }

    fun deleteCache(src: Source) { cacheFile(src).delete() }

    /** Probes each stream with a lightweight request and returns the keys that failed. */
    suspend fun scan(
        channels: List<Channel>,
        onProgress: (done: Int, total: Int, broken: Int) -> Unit,
    ): Set<String> = withContext(Dispatchers.IO) {
        val broken = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        val done = AtomicInteger()
        val sem = Semaphore(32)
        coroutineScope {
            channels.map { c ->
                async {
                    sem.withPermit {
                        ensureActive()
                        if (!probe(c)) broken += c.key
                        val d = done.incrementAndGet()
                        if (d % 20 == 0 || d == channels.size) onProgress(d, channels.size, broken.size)
                    }
                }
            }.awaitAll()
        }
        broken
    }

    private fun probe(c: Channel): Boolean = try {
        val b = Request.Builder().url(c.url).header("Range", "bytes=0-2047")
        b.header("User-Agent", c.userAgent ?: "Mozilla/5.0 (Linux; Android 12; TV) KhimyaTV/1.0")
        c.referrer?.let { b.header("Referer", it) }
        scanClient.newCall(b.build()).execute().use { it.isSuccessful || it.code == 206 }
    } catch (_: Exception) {
        false
    }
}
