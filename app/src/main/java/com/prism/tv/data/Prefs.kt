package com.prism.tv.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class BufferMode(val minMs: Int, val maxMs: Int, val playMs: Int) {
    LOW(2_000, 8_000, 1_000), NORMAL(10_000, 30_000, 2_000), LARGE(30_000, 90_000, 4_000),
}

enum class ScaleMode { FIT, FILL, ZOOM }

/** AUTO: adapt to bandwidth. BEST: always the highest the TV supports (up to 4K). SAVER: cap at 720p. */
enum class VideoQuality { AUTO, BEST, SAVER }

enum class CardSize(val columns: Int) { SMALL(7), MEDIUM(5), LARGE(4) }

enum class RefreshPolicy(val hours: Long) { ALWAYS(0), H6(6), H24(24), WEEK(168), MANUAL(Long.MAX_VALUE) }

enum class Overlay(val ms: Long) { S3(3000), S5(5000), S10(10000) }

/** Colour themes: background, card surface, focused surface, accent. */
enum class Theme(val bg: Long, val surface: Long, val surfaceHi: Long, val accent: Long) {
    KHIMYA(0xFF050506, 0xFF141416, 0xFF26262A, 0xFFE8132F),
    BLOOD(0xFF0A0203, 0xFF1A0A0C, 0xFF331418, 0xFFB3001B),
    MIDNIGHT(0xFF05070D, 0xFF111726, 0xFF1E2740, 0xFF3D8BFF),
    EMERALD(0xFF030806, 0xFF0F1A15, 0xFF1B2E25, 0xFF10B981),
    ROYAL(0xFF07050D, 0xFF16122A, 0xFF261F45, 0xFF8B5CF6),
    SUNSET(0xFF0A0603, 0xFF1C130B, 0xFF33230F, 0xFFF97316),
    ROSE(0xFF0B0507, 0xFF1E1014, 0xFF351A22, 0xFFEC4899),
}

/** Global UI zoom applied on top of the TV's density. */
enum class UiScale(val factor: Float) { COMPACT(0.62f), NORMAL(0.7f), LARGE(0.8f) }

/** CLASSIC: lists stay still until focus reaches an edge. CENTER: the list moves to keep focus near the top third. */
enum class ScrollStyle { CLASSIC, CENTER }

enum class StartScreen { HOME, FAVORITES, ALL, LAST_CHANNEL }

enum class SplashStyle(val ms: Long) { FULL(2400), SHORT(1200), OFF(0) }

enum class AppLang(val rtl: Boolean, val localeTag: String) { EN(false, "en"), FR(false, "fr"), AR(true, "ar"), DARIJA(true, "ar") }

data class Settings(
    val appLang: AppLang = AppLang.EN,
    val preferredCountry: String? = Locale.getDefault().country.takeIf { it.length == 2 },
    val hideAdult: Boolean = true,
    val hideGeoBlocked: Boolean = false,
    val hideNot247: Boolean = false,
    val hideBroken: Boolean = true,
    val buffer: BufferMode = BufferMode.NORMAL,
    val scale: ScaleMode = ScaleMode.FIT,
    val quality: VideoQuality = VideoQuality.BEST,
    val autoSkipBroken: Boolean = true,
    val invertZapping: Boolean = false,
    val overlay: Overlay = Overlay.S5,
    val theme: Theme = Theme.KHIMYA,
    val uiScale: UiScale = UiScale.NORMAL,
    val scrollStyle: ScrollStyle = ScrollStyle.CLASSIC,
    val cardSize: CardSize = CardSize.MEDIUM,
    val showNumbers: Boolean = true,
    val showFlags: Boolean = true,
    val showClock: Boolean = true,
    val showGuide: Boolean = true,
    val rowContinue: Boolean = true,
    val rowFavorites: Boolean = true,
    val rowCountry: Boolean = true,
    val startScreen: StartScreen = StartScreen.HOME,
    val splash: SplashStyle = SplashStyle.FULL,
    val startupSound: Boolean = true,
    val refresh: RefreshPolicy = RefreshPolicy.H24,
    val disabledSources: Set<String> = emptySet(),
    /** Only keep channels in these languages; empty = all languages. */
    val languages: Set<String> = DEFAULT_LANGUAGES,
    val customSources: List<Source> = emptyList(),
)

val DEFAULT_LANGUAGES = setOf("Arabic", "French", "English", "Russian")

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("prism", Context.MODE_PRIVATE)

    fun loadSettings(): Settings {
        val d = Settings()
        return Settings(
            appLang = enumOr(sp.getString("appLang", null), d.appLang),
            preferredCountry = sp.getString("country", d.preferredCountry ?: "")?.ifEmpty { null },
            hideAdult = sp.getBoolean("hideAdult", d.hideAdult),
            hideGeoBlocked = sp.getBoolean("hideGeo", d.hideGeoBlocked),
            hideNot247 = sp.getBoolean("hide247", d.hideNot247),
            hideBroken = sp.getBoolean("hideBroken", d.hideBroken),
            buffer = enumOr(sp.getString("buffer", null), d.buffer),
            scale = enumOr(sp.getString("scale", null), d.scale),
            quality = enumOr(sp.getString("quality", null), d.quality),
            autoSkipBroken = sp.getBoolean("autoSkip", d.autoSkipBroken),
            invertZapping = sp.getBoolean("invertZap", d.invertZapping),
            overlay = enumOr(sp.getString("overlay", null), d.overlay),
            theme = enumOr(sp.getString("theme", null), d.theme),
            uiScale = enumOr(sp.getString("uiScale", null), d.uiScale),
            scrollStyle = enumOr(sp.getString("scrollStyle", null), d.scrollStyle),
            cardSize = enumOr(sp.getString("cardSize", null), d.cardSize),
            showNumbers = sp.getBoolean("numbers", d.showNumbers),
            showFlags = sp.getBoolean("flags", d.showFlags),
            showClock = sp.getBoolean("clock", d.showClock),
            showGuide = sp.getBoolean("guide", d.showGuide),
            rowContinue = sp.getBoolean("rowContinue", d.rowContinue),
            rowFavorites = sp.getBoolean("rowFavorites", d.rowFavorites),
            rowCountry = sp.getBoolean("rowCountry", d.rowCountry),
            startScreen = enumOr(sp.getString("startScreen", null), d.startScreen),
            splash = enumOr(sp.getString("splash", null), d.splash),
            startupSound = sp.getBoolean("startupSound", d.startupSound),
            refresh = enumOr(sp.getString("refresh", null), d.refresh),
            disabledSources = sp.getStringSet("disabledSources", emptySet())!!.toSet(),
            languages = if (sp.contains("languages")) sp.getStringSet("languages", emptySet())!!.toSet() else d.languages,
            customSources = parseCustom(sp.getString("customSources", "[]")!!),
        )
    }

    fun saveSettings(s: Settings) {
        sp.edit()
            .putString("appLang", s.appLang.name)
            .putString("country", s.preferredCountry ?: "")
            .putBoolean("hideAdult", s.hideAdult)
            .putBoolean("hideGeo", s.hideGeoBlocked)
            .putBoolean("hide247", s.hideNot247)
            .putBoolean("hideBroken", s.hideBroken)
            .putString("buffer", s.buffer.name)
            .putString("scale", s.scale.name)
            .putString("quality", s.quality.name)
            .putBoolean("autoSkip", s.autoSkipBroken)
            .putBoolean("invertZap", s.invertZapping)
            .putString("overlay", s.overlay.name)
            .putString("theme", s.theme.name)
            .putString("uiScale", s.uiScale.name)
            .putString("scrollStyle", s.scrollStyle.name)
            .putString("cardSize", s.cardSize.name)
            .putBoolean("numbers", s.showNumbers)
            .putBoolean("flags", s.showFlags)
            .putBoolean("clock", s.showClock)
            .putBoolean("guide", s.showGuide)
            .putBoolean("rowContinue", s.rowContinue)
            .putBoolean("rowFavorites", s.rowFavorites)
            .putBoolean("rowCountry", s.rowCountry)
            .putString("startScreen", s.startScreen.name)
            .putString("splash", s.splash.name)
            .putBoolean("startupSound", s.startupSound)
            .putString("refresh", s.refresh.name)
            .putStringSet("disabledSources", s.disabledSources)
            .putStringSet("languages", s.languages)
            .putString("customSources", JSONArray().apply {
                s.customSources.forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("url", it.url)) }
            }.toString())
            .apply()
    }

    private fun parseCustom(json: String): List<Source> = runCatching {
        val arr = JSONArray(json)
        (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Source(o.getString("id"), o.getString("name"), o.getString("url"), "Custom playlist", builtIn = false)
        }
    }.getOrDefault(emptyList())

    var favorites: List<String>
        get() = sp.getString("favorites", "")!!.split('\n').filter { it.isNotEmpty() }
        set(v) = sp.edit().putString("favorites", v.joinToString("\n")).apply()

    var recents: List<String>
        get() = sp.getString("recents", "")!!.split('\n').filter { it.isNotEmpty() }
        set(v) = sp.edit().putString("recents", v.take(40).joinToString("\n")).apply()

    var broken: Set<String>
        get() = sp.getStringSet("broken", emptySet())!!.toSet()
        set(v) = sp.edit().putStringSet("broken", v).apply()

    var lastChannel: String?
        get() = sp.getString("last", null)
        set(v) = sp.edit().putString("last", v).apply()

    fun lastRefresh(sourceId: String) = sp.getLong("refresh_$sourceId", 0L)
    fun setLastRefresh(sourceId: String, t: Long) = sp.edit().putLong("refresh_$sourceId", t).apply()

    private inline fun <reified E : Enum<E>> enumOr(name: String?, def: E): E =
        name?.let { n -> enumValues<E>().firstOrNull { it.name == n } } ?: def
}
