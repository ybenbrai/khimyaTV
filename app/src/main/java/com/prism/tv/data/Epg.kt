package com.prism.tv.data

import android.content.Context
import android.util.Log
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.GZIPInputStream

data class Programme(val start: Long, val stop: Long, val title: String)

/**
 * Free XMLTV programme guides (now / next), matched to our channels by name.
 *
 * Guides are big (up to ~75 MB of XML), so each one is streamed and only the programmes of
 * channels we actually have, in a ~1 day window, are kept. The result is cached on disk.
 */
class EpgRepo(context: Context, private val http: OkHttpClient) {
    private val dir = File(context.filesDir, "epg").apply {
        mkdirs()
        listFiles()?.filter { !it.name.endsWith(".v3.bin") }?.forEach { it.delete() } // older formats
    }
    /** channel key -> programmes, sorted by start. */
    private val guide = ConcurrentHashMap<String, List<Programme>>()
    private val loaded = ConcurrentHashMap<String, Long>()
    private val lock = Mutex()

    fun now(c: Channel, at: Long = System.currentTimeMillis()): Pair<Programme?, Programme?> {
        val list = guide[c.key] ?: return null to null
        val i = list.indexOfFirst { at < it.stop }
        if (i < 0) return null to null
        val cur = list[i].takeIf { it.start <= at }
        val next = if (cur != null) list.getOrNull(i + 1) else list[i]
        return cur to next
    }

    /** Make sure the guide(s) covering [c] are loaded. Returns true if anything new was loaded. */
    suspend fun ensure(c: Channel, library: List<Channel>): Boolean = withContext(Dispatchers.IO) {
        val urls = urlsFor(c)
        if (urls.isEmpty()) return@withContext false
        var changed = false
        lock.withLock {
            for (url in urls) {
                val fresh = loaded[url]?.let { System.currentTimeMillis() - it < TTL } == true
                if (fresh) continue
                changed = runCatching { load(url, library) }
                    .onFailure { Log.w("KhimyaEpg", "guide $url failed: $it") }
                    .getOrDefault(false) || changed
            }
        }
        changed
    }

    private fun cacheFile(url: String) = File(dir, url.hashCode().toUInt().toString(16) + ".v3.bin")

    private fun load(url: String, library: List<Channel>): Boolean {
        val f = cacheFile(url)
        val now = System.currentTimeMillis()
        if (f.exists() && now - f.lastModified() < TTL && readCache(f)) {
            loaded[url] = f.lastModified(); return true
        }
        // Index our channels by normalised name; a guide may serve any of them.
        val byName = HashMap<String, MutableList<String>>()
        library.forEach { ch -> norm(ch.name).takeIf { it.length >= 2 }?.let { byName.getOrPut(it) { ArrayList(2) } += ch.key } }

        val t0 = now
        val req = Request.Builder().url(url).header("User-Agent", "KhimyaTV/1.0").build()
        // key -> guide channel id -> programmes. Guides often list one channel twice (e.g. two
        // "France 2" feeds with different time zones), so feeds are never mixed: the fullest wins.
        val perFeed = HashMap<String, HashMap<String, MutableList<Programme>>>()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) { loaded[url] = now; return false }
            val raw = resp.body!!.byteStream().buffered(64 * 1024)
            val input = if (url.endsWith(".gz")) GZIPInputStream(raw, 64 * 1024) else raw
            val p = Xml.newPullParser()
            p.setInput(input, "UTF-8")
            val idToKeys = HashMap<String, List<String>>()
            val fmt = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US)
            // epg.pw writes China time (UTC+8) but labels it +0000
            val shift = if (url.startsWith(PW)) -8 * 3600_000L else 0L
            val from = now - 3 * 3600_000L
            val until = now + 30 * 3600_000L
            var curId: String? = null
            var names = ArrayList<String>()
            var progKeys: List<String>? = null
            var progId = ""
            var pStart = 0L; var pStop = 0L
            var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG) when (p.name) {
                    "channel" -> { curId = p.getAttributeValue(null, "id"); names = ArrayList() }
                    "display-name" -> if (curId != null) names += p.nextText()
                    "programme" -> {
                        progId = p.getAttributeValue(null, "channel") ?: ""
                        progKeys = idToKeys[progId]
                        if (progKeys != null) {
                            val rs = p.getAttributeValue(null, "start")
                            val fix = if (shift != 0L && rs?.trim()?.endsWith("+0000") == true) shift else 0L
                            pStart = parseTime(fmt, rs) + fix
                            pStop = parseTime(fmt, p.getAttributeValue(null, "stop")) + fix
                            if (pStop < from || pStart > until || pStop <= pStart) progKeys = null
                        }
                    }
                    "title" -> progKeys?.let { keys ->
                        val title = p.nextText().trim()
                        if (title.isNotEmpty()) keys.forEach {
                            perFeed.getOrPut(it) { HashMap(2) }.getOrPut(progId) { ArrayList() } += Programme(pStart, pStop, title)
                        }
                        progKeys = null // first title only
                    }
                } else if (ev == XmlPullParser.END_TAG && p.name == "channel") {
                    val id = curId
                    if (id != null) {
                        val cands = names + id.substringBeforeLast('.').replace('.', ' ')
                        val keys = cands.asSequence().mapNotNull { byName[norm(it)] }.flatten().distinct().toList()
                        if (keys.isNotEmpty()) idToKeys[id] = keys
                    }
                    curId = null
                }
                ev = p.next()
            }
        }
        val out = HashMap<String, List<Programme>>(perFeed.size * 2)
        // epgshare01's secondary copies have ".." in the id and are often an hour off: use them last
        perFeed.forEach { (k, feeds) ->
            out[k] = feeds.entries.maxWith(compareBy<Map.Entry<String, MutableList<Programme>>> { !it.key.contains("..") }.thenBy { it.value.size })
                .value.sortedBy { it.start }
        }
        out.forEach { (k, v) -> keepBest(k, v) }
        writeCache(f, out)
        loaded[url] = now
        Log.i("KhimyaEpg", "guide $url: ${out.size} channels in ${System.currentTimeMillis() - t0}ms")
        return out.isNotEmpty()
    }

    /** Two guides may cover the same channel: keep the richer one. */
    private fun keepBest(k: String, v: List<Programme>) {
        if ((guide[k]?.size ?: 0) < v.size) guide[k] = v
    }

    private fun parseTime(fmt: SimpleDateFormat, s: String?): Long =
        s?.let { runCatching { fmt.parse(it.trim())!!.time }.getOrNull() } ?: 0L

    private fun writeCache(f: File, data: Map<String, List<Programme>>) = runCatching {
        DataOutputStream(f.outputStream().buffered()).use { o ->
            o.writeInt(data.size)
            data.forEach { (k, list) ->
                o.writeUTF(k); o.writeInt(list.size)
                list.forEach { o.writeLong(it.start); o.writeLong(it.stop); o.writeUTF(it.title.take(200)) }
            }
        }
    }

    private fun readCache(f: File): Boolean = runCatching {
        DataInputStream(f.inputStream().buffered()).use { i ->
            repeat(i.readInt()) {
                val k = i.readUTF()
                keepBest(k, List(i.readInt()) { Programme(i.readLong(), i.readLong(), i.readUTF()) })
            }
        }
        true
    }.getOrDefault(false)

    companion object {
        private const val TTL = 8 * 3600_000L
        private const val SHARE = "https://epgshare01.online/epgshare01/epg_ripper_"
        private const val PW = "https://epg.pw/xmltv/epg_"
        private val ARAB = setOf("MA", "DZ", "TN", "LY", "EG", "SD", "SA", "AE", "QA", "KW", "BH", "OM", "YE", "IQ", "SY", "LB", "JO", "PS", "MR")

        fun urlsFor(c: Channel): List<String> = buildList {
            when (c.country) {
                "FR" -> add("${SHARE}FR1.xml.gz")
                "BE" -> add("${SHARE}BE2.xml.gz")
                "CH" -> add("${SHARE}CH1.xml.gz")
                "GB", "UK" -> add("${SHARE}UK1.xml.gz")
                "IE" -> add("${SHARE}IE1.xml.gz")
                "US" -> add("${PW}US.xml.gz")
                "CA" -> add("${PW}CA.xml.gz")
                "AU" -> add("${SHARE}AU1.xml.gz")
                "NZ" -> add("${SHARE}NZ1.xml.gz")
                "ZA" -> add("${SHARE}ZA1.xml.gz")
                "RU" -> add("${PW}RU.xml.gz")
                in ARAB -> { add("${SHARE}ALJAZEERA1.xml.gz"); add("${SHARE}BEIN1.xml.gz") }
            }
            if (c.sourceId == "distro") add("${SHARE}DISTROTV1.xml.gz")
            if (c.name.contains("jazeera", ignoreCase = true)) add("${SHARE}ALJAZEERA1.xml.gz")
        }.distinct()

        private val noise = Regex("""\b(hd|sd|fhd|uhd|4k|hevc|tv)\b""")
        private val marks = Regex("""\p{M}+""")

        /** Lower-case, accent-free letters and digits only (keeps Arabic / Cyrillic). */
        fun norm(s: String): String {
            val base = marks.replace(Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD), "")
            val cleaned = noise.replace(base.replace(Regex("""\(.*?\)|\[.*?]"""), " "), " ")
            return buildString(cleaned.length) { cleaned.forEach { if (it.isLetterOrDigit()) append(it) } }
        }
    }
}
