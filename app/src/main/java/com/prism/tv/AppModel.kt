package com.prism.tv

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.prism.tv.data.Categories
import com.prism.tv.data.Channel
import com.prism.tv.data.DefaultSources
import com.prism.tv.data.Prefs
import com.prism.tv.data.Repository
import com.prism.tv.data.Settings
import com.prism.tv.data.Source
import com.prism.tv.data.SourceResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A list of channels the player can zap through. */
data class Playlist(val title: String, val channels: List<Channel>)

data class PlaySession(val playlist: Playlist, val index: Int) {
    val channel get() = playlist.channels[index]
}

/** Pre-computed groupings of the visible channels. */
data class Library(
    val all: List<Channel> = emptyList(),
    val byCategory: List<Pair<String, List<Channel>>> = emptyList(),
    val byCountry: List<Pair<String?, List<Channel>>> = emptyList(),
    val bySource: List<Pair<Source, List<Channel>>> = emptyList(),
    val numbers: Map<String, Int> = emptyMap(),
    val byKey: Map<String, Channel> = emptyMap(),
)

class AppModel(app: Application) : AndroidViewModel(app) {
    val prefs = Prefs(app)
    val repo = Repository(app, prefs)

    var settings by mutableStateOf(prefs.loadSettings()); private set
    var raw by mutableStateOf<List<Channel>>(emptyList()); private set
    var library by mutableStateOf(Library()); private set
    var loading by mutableStateOf(true); private set
    /** UI text in the chosen app language. */
    val t: com.prism.tv.ui.Strings get() = com.prism.tv.ui.stringsFor(settings.appLang)
    var loadMessage by mutableStateOf(com.prism.tv.ui.stringsFor(settings.appLang).loading); private set
    var sourceResults by mutableStateOf<List<SourceResult>>(emptyList()); private set

    var favorites by mutableStateOf(prefs.favorites); private set
    var recents by mutableStateOf(prefs.recents); private set
    var broken by mutableStateOf(prefs.broken); private set

    var session by mutableStateOf<PlaySession?>(null)
    var scanProgress by mutableStateOf<Triple<Int, Int, Int>?>(null); private set
    var toast by mutableStateOf<String?>(null)

    /** Selected group (category / country / source id) per browser, kept while the app runs. */
    val groupSelection = androidx.compose.runtime.mutableStateMapOf<String, String>()

    /** Key of the card that should regain focus when returning from the player. */
    var restoreFocusKey by mutableStateOf<String?>(null)

    /** When set, playback stops at this time (System.currentTimeMillis). */
    var sleepAt by mutableStateOf<Long?>(null); private set
    var sleepMinutes by mutableStateOf(0); private set

    val epg = com.prism.tv.data.EpgRepo(app, repo.http)
    /** Bumped whenever new guide data arrives, so now/next text recomposes. */
    var epgTick by mutableStateOf(0); private set

    fun loadGuide(c: Channel) {
        if (!settings.showGuide) return
        viewModelScope.launch { if (epg.ensure(c, library.all)) epgTick++ }
    }

    /** The channel watched before the current one, if any. */
    fun previousChannel(): Channel? {
        val cur = session?.channel?.key
        return recents.firstOrNull { it != cur }?.let { library.byKey[it] }
    }

    fun playPrevious() {
        val prev = previousChannel() ?: run { toast = t.noPrevious; return }
        val s = session
        val i = s?.playlist?.channels?.indexOfFirst { it.key == prev.key } ?: -1
        if (s != null && i >= 0) jumpTo(i) else play(Playlist(t.recent, listOf(prev)), 0)
    }

    private var scanJob: Job? = null
    private var didAutoplay = false

    val allSources: List<Source> get() = DefaultSources.all + settings.customSources
    val enabledSources: List<Source> get() = allSources.filter { it.id !in settings.disabledSources }

    init { reload(force = false) }

    fun reload(force: Boolean) {
        viewModelScope.launch {
            loading = true
            loadMessage = if (force) t.refreshing else t.loading
            val t0 = System.currentTimeMillis()
            val (channels, results) = repo.loadAll(enabledSources, settings, force)
            val t1 = System.currentTimeMillis()
            raw = channels
            sourceResults = results
            rebuild()
            android.util.Log.i("PrismPerf", "loadAll ${t1 - t0}ms, rebuild ${System.currentTimeMillis() - t1}ms, total ${System.currentTimeMillis() - t0}ms")
            loading = false
            if (channels.isEmpty()) toast = t.noChannelsLoaded
            else if (force) toast = t.loadedN(library.all.size)
            maybeAutoplay()
        }
    }

    private fun maybeAutoplay() {
        if (didAutoplay || settings.startScreen != com.prism.tv.data.StartScreen.LAST_CHANNEL) return
        didAutoplay = true
        val last = prefs.lastChannel ?: return
        val ch = library.byKey[last] ?: return
        play(Playlist(t.recent, listOf(ch)), 0)
    }

    fun cycleSleepTimer() {
        val steps = listOf(0, 15, 30, 60, 90, 120)
        sleepMinutes = steps[(steps.indexOf(sleepMinutes) + 1) % steps.size]
        sleepAt = if (sleepMinutes == 0) null else System.currentTimeMillis() + sleepMinutes * 60_000L
        toast = if (sleepMinutes == 0) t.sleepOff else t.sleepSet(sleepMinutes)
    }

    fun onSleepTimerFired() {
        sleepAt = null; sleepMinutes = 0
        if (session != null) { closePlayer(); toast = t.sleepEnded }
    }

    private suspend fun rebuild() {
        val s = settings
        val b = broken
        val src = raw
        library = withContext(Dispatchers.Default) {
            val visible = src.filter { c ->
                !(s.hideAdult && c.adult) &&
                    !(s.hideGeoBlocked && c.geoBlocked) &&
                    !(s.hideNot247 && c.notAlways247) &&
                    !(s.hideBroken && c.key in b)
            }
            val pref = s.preferredCountry
            val prefFirst = compareBy<Channel> { if (pref != null && it.country == pref) 0 else 1 }

            val catMap = HashMap<String, MutableList<Channel>>()
            visible.forEach { c -> c.categories.forEach { catMap.getOrPut(it) { ArrayList() } += c } }
            val byCategory = Categories.order.mapNotNull { cat ->
                catMap[cat]?.let { cat to it.sortedWith(prefFirst) }
            }
            val byCountry = visible.groupBy { it.country }.toList()
                .sortedWith(compareBy<Pair<String?, List<Channel>>> { if (it.first == pref) 0 else 1 }
                    .thenBy { com.prism.tv.data.Countries.displayName(it.first) })
            val srcMap = visible.groupBy { it.sourceId }
            val bySource = allSources.mapNotNull { so -> srcMap[so.id]?.let { so to it } }
            val numbers = HashMap<String, Int>(visible.size * 2)
            visible.forEachIndexed { i, c -> numbers[c.key] = i + 1 }
            Library(visible, byCategory, byCountry, bySource, numbers, visible.associateBy { it.key })
        }
    }

    fun update(f: (Settings) -> Settings) {
        val old = settings
        val new = f(old)
        settings = new
        prefs.saveSettings(new)
        val sourcesChanged = old.disabledSources != new.disabledSources || old.customSources != new.customSources ||
            old.languages != new.languages
        when {
            sourcesChanged -> reload(force = false)
            old.hideAdult != new.hideAdult || old.hideGeoBlocked != new.hideGeoBlocked ||
                old.hideNot247 != new.hideNot247 || old.hideBroken != new.hideBroken ||
                old.preferredCountry != new.preferredCountry -> viewModelScope.launch { rebuild() }
        }
    }

    fun addCustomSource(name: String, url: String) {
        val id = "custom-" + url.hashCode().toUInt().toString(16)
        if (allSources.any { it.url == url }) { toast = t.playlistExists; return }
        update { it.copy(customSources = it.customSources + Source(id, name.ifBlank { "My playlist" }, url, "Custom playlist", builtIn = false)) }
        toast = t.playlistAdded
    }

    fun removeCustomSource(src: Source) {
        repo.deleteCache(src)
        update { it.copy(customSources = it.customSources.filter { s -> s.id != src.id }) }
    }

    fun isFavorite(c: Channel) = c.key in favorites

    fun toggleFavorite(c: Channel) {
        favorites = if (c.key in favorites) favorites - c.key else listOf(c.key) + favorites
        prefs.favorites = favorites
        toast = if (c.key in favorites) t.favAdded(c.name) else t.favRemoved(c.name)
    }

    fun favoriteChannels(): List<Channel> = favorites.mapNotNull { library.byKey[it] }
    fun recentChannels(): List<Channel> = recents.mapNotNull { library.byKey[it] }

    fun play(playlist: Playlist, index: Int) {
        if (playlist.channels.isEmpty()) return
        session = PlaySession(playlist, index.coerceIn(0, playlist.channels.lastIndex))
        onStartedWatching(session!!.channel)
    }

    fun zap(delta: Int) {
        val s = session ?: return
        val n = s.playlist.channels.size
        session = s.copy(index = ((s.index + delta) % n + n) % n)
        onStartedWatching(session!!.channel)
    }

    fun jumpTo(index: Int) {
        val s = session ?: return
        session = s.copy(index = index.coerceIn(0, s.playlist.channels.lastIndex))
        onStartedWatching(session!!.channel)
    }

    private fun onStartedWatching(c: Channel) {
        recents = (listOf(c.key) + recents.filter { it != c.key }).take(40)
        prefs.recents = recents
        prefs.lastChannel = c.key
        restoreFocusKey = c.key
    }

    fun closePlayer() { session = null }

    fun markBroken(c: Channel) {
        if (c.key in broken) return
        broken = broken + c.key
        prefs.broken = broken
    }

    fun markWorking(c: Channel) {
        if (c.key !in broken) return
        broken = broken - c.key
        prefs.broken = broken
    }

    fun resetBroken() {
        broken = emptySet(); prefs.broken = broken
        viewModelScope.launch { rebuild() }
        toast = t.restored
    }

    fun clearHistory() { recents = emptyList(); prefs.recents = recents; toast = t.historyCleared }
    fun clearFavorites() { favorites = emptyList(); prefs.favorites = favorites; toast = t.favoritesCleared }

    fun startScan() {
        if (scanJob?.isActive == true) return
        val targets = raw.filter { !(settings.hideAdult && it.adult) }
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        scanJob = viewModelScope.launch {
            scanProgress = Triple(0, targets.size, 0)
            // progress arrives on worker threads; hop to the main thread before touching UI state
            val bad = repo.scan(targets) { d, total, b -> main.post { if (scanJob?.isActive == true) scanProgress = Triple(d, total, b) } }
            broken = bad
            prefs.broken = bad
            scanProgress = null
            rebuild()
            toast = t.scanDone(bad.size)
        }
    }

    fun cancelScan() { scanJob?.cancel(); scanProgress = null; toast = t.scanCancelled }
}
