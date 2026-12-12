package com.prism.tv.data

import java.util.Locale

/** Parses extended M3U playlists into [Channel]s with normalized categories and countries. */
object M3uParser {

    private val attrRe = Regex("""([A-Za-z0-9_-]+)="([^"]*)"""")
    private val qualityRe = Regex("""\((\d{3,4}[pi])\)""", RegexOption.IGNORE_CASE)
    private val bracketTagRe = Regex("""\[[^\]]*\]""")
    private val parenCountryRe = Regex("""\(([A-Z]{2})\)""")
    private val placeholderRe = Regex("""\[[A-Za-z0-9_]+\]|\{[A-Za-z0-9_]+\}|%7[bB][A-Za-z0-9_]+%7[dD]""")
    private val tvgIdCountryRe = Regex("""\.([a-z]{2})(@|$)""")
    private val geoWordRe = Regex("""\bGeo\b""")
    private val circledRe = Regex("""[ⓈⒼⓎⒸⓂ]""")
    private val tclRe = Regex("""\s*-\s*TCL\b""")
    private val geoTagRe = Regex("""\(Geo\)|\bGeo\b""")
    private val spacesRe = Regex("""\s{2,}""")

    fun parse(text: String, source: Source): List<Channel> {
        val out = ArrayList<Channel>(4096)
        var attrs: Map<String, String> = emptyMap()
        var title: String? = null
        var ua: String? = null
        var ref: String? = null
        var extGroup: String? = null

        text.lineSequence().forEach { raw ->
            val line = raw.trim()
            when {
                line.isEmpty() -> Unit
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    val (a, t) = splitExtinf(line)
                    attrs = a; title = t; ua = a["http-user-agent"]; ref = a["http-referrer"]; extGroup = null
                }
                line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                    val opt = line.substringAfter(':')
                    when {
                        opt.startsWith("http-user-agent=", true) ->
                            ua = opt.substringAfter('=').removePrefix("#EXTVLCOPT:http-user-agent=")
                        opt.startsWith("http-referrer=", true) || opt.startsWith("http-referer=", true) ->
                            ref = opt.substringAfter('=')
                    }
                }
                line.startsWith("#EXTGRP:", ignoreCase = true) -> extGroup = line.substringAfter(':').trim()
                line.startsWith("#") -> Unit
                else -> {
                    val t = title
                    if (t != null) build(line, t, attrs, extGroup, ua, ref, source)?.let(out::add)
                    title = null; attrs = emptyMap(); ua = null; ref = null; extGroup = null
                }
            }
        }
        return out
    }

    /** Splits `#EXTINF:-1 a="b" c="d",Title` honoring commas inside quotes. */
    private fun splitExtinf(line: String): Pair<Map<String, String>, String> {
        var inQuote = false
        var cut = -1
        for (i in line.indices) {
            val c = line[i]
            if (c == '"') inQuote = !inQuote
            else if (c == ',' && !inQuote) { cut = i; break }
        }
        val head = if (cut >= 0) line.substring(0, cut) else line
        val name = if (cut >= 0) line.substring(cut + 1).trim() else ""
        val attrs = HashMap<String, String>()
        attrRe.findAll(head).forEach { attrs[it.groupValues[1].lowercase()] = it.groupValues[2] }
        return attrs to name
    }

    private fun build(
        rawUrl: String, rawTitle: String, attrs: Map<String, String>, extGroup: String?,
        ua: String?, ref: String?, source: Source,
    ): Channel? {
        if (!rawUrl.startsWith("http", ignoreCase = true)) return null
        val lowerUrl = rawUrl.lowercase()
        if ("youtube.com" in lowerUrl || "youtu.be" in lowerUrl || "twitch.tv" in lowerUrl) return null
        val url = cleanUrl(rawUrl)

        val geo = rawTitle.contains("Geo-blocked", true) || rawTitle.contains("Ⓖ") ||
            geoWordRe.containsMatchIn(rawTitle)
        val not247 = rawTitle.contains("Not 24/7", true)
        val quality = qualityRe.find(rawTitle)?.groupValues?.get(1)?.lowercase()

        var name = rawTitle
            .replace(qualityRe, "")
            .replace(bracketTagRe, "")
            .replace(circledRe, "")
            .replace(tclRe, "")
            .replace(geoTagRe, "")
            .replace(spacesRe, " ")
            .trim()
        if (name.isEmpty()) name = attrs["tvg-name"]?.takeIf { it.isNotBlank() } ?: return null

        var group = attrs["group-title"] ?: extGroup ?: ""
        // "XUMO🇺🇸: News" -> "News"
        if (':' in group) group = group.substringAfterLast(':').trim()

        var country: String? = attrs["tvg-country"]?.split(';', ',', ' ')
            ?.firstOrNull { it.length == 2 }?.uppercase()
        if (country == null) {
            attrs["tvg-id"]?.let { id -> tvgIdCountryRe.find(id)?.groupValues?.get(1)?.uppercase() }
                ?.takeIf { Countries.isValid(it) }?.let { country = it }
        }
        val groupCountry = Countries.fromName(group.removePrefix("VOD ").trim())
        if (country == null && groupCountry != null) country = groupCountry
        if (country == null) {
            parenCountryRe.find(rawTitle)?.groupValues?.get(1)?.takeIf { Countries.isValid(it) }?.let { country = it }
        }
        if (country == null) country = source.defaultCountry
        name = name.replace(parenCountryRe, "").trim().ifEmpty { name }

        val adult = Categories.isAdult(group) || Categories.isAdult(name)
        val cats = when {
            groupCountry != null && group.startsWith("VOD", true) -> listOf(Categories.MOVIES)
            groupCountry != null -> Categories.guessFromName(name)
            else -> Categories.normalize(group, name)
        }

        val logo = attrs["tvg-logo"]?.takeIf { it.startsWith("http") }
        return Channel(
            key = (name.lowercase() + "|" + (country ?: "")),
            name = name,
            url = url,
            logo = logo,
            categories = cats,
            country = country,
            sourceId = source.id,
            userAgent = ua?.takeIf { it.isNotBlank() },
            referrer = ref?.takeIf { it.isNotBlank() },
            quality = quality,
            geoBlocked = geo,
            notAlways247 = not247,
            adult = adult,
            languages = listOfNotNull(source.language),
        )
    }

    /** Free ad-supported streams often carry unfilled macros like `[deviceID]` or `{ADID}`; drop them. */
    fun cleanUrl(url: String): String = url.trim().replace(placeholderRe, "")
}

object Categories {
    const val NEWS = "News"
    const val SPORTS = "Sports"
    const val MOVIES = "Movies"
    const val SERIES = "Series"
    const val KIDS = "Kids"
    const val MUSIC = "Music"
    const val DOCS = "Documentary"
    const val ENTERTAINMENT = "Entertainment"
    const val COMEDY = "Comedy"
    const val LIFESTYLE = "Lifestyle"
    const val FOOD = "Food & Cooking"
    const val TRAVEL = "Travel & Outdoor"
    const val SCIENCE = "Science & Tech"
    const val RELIGIOUS = "Religious"
    const val BUSINESS = "Business"
    const val EDUCATION = "Education & Culture"
    const val LOCAL = "Local"
    const val WEATHER = "Weather"
    const val SHOP = "Shopping"
    const val CLASSIC = "Classic TV"
    const val PUBLIC = "Public & Government"
    const val GAMING = "Gaming"
    const val ANIME = "Anime & Animation"
    const val CRIME = "Crime & Mystery"
    const val GENERAL = "General"
    const val ADULT = "Adult"

    /** Display order on the home screen. */
    val order = listOf(
        NEWS, SPORTS, MOVIES, SERIES, ENTERTAINMENT, KIDS, ANIME, MUSIC, DOCS, COMEDY, CRIME,
        SCIENCE, LIFESTYLE, FOOD, TRAVEL, CLASSIC, GAMING, BUSINESS, WEATHER, LOCAL,
        EDUCATION, PUBLIC, RELIGIOUS, SHOP, GENERAL, ADULT,
    )

    private val rules: List<Pair<String, List<String>>> = listOf(
        ADULT to listOf("xxx", "adult", "erotic"),
        NEWS to listOf("news", "noticia", "nachricht", "actualit", "info", "journal", "politic"),
        WEATHER to listOf("weather", "meteo", "wetter"),
        SPORTS to listOf("sport", "deport", "football", "soccer", "racing", "fight", "golf", "tennis", "fútbol", "futbol", "nba", "nfl", "wrestl"),
        GAMING to listOf("gaming", "esport", "video games"),
        ANIME to listOf("anime", "animation", "cartoon"),
        KIDS to listOf("kid", "child", "infant", "family", "teen", "junior"),
        MOVIES to listOf("movie", "film", "cinema", "cine", "vod"),
        SERIES to listOf("series", "drama", "novela", "sitcom", "tv shows", "shows"),
        CRIME to listOf("crime", "mystery", "true crime", "thriller", "horror"),
        COMEDY to listOf("comedy", "humor", "funny"),
        MUSIC to listOf("music", "música", "musique", "musik", "radio", "hits", "concert"),
        DOCS to listOf("docu", "history", "nature", "wildlife", "animal"),
        SCIENCE to listOf("science", "tech", "space"),
        FOOD to listOf("cooking", "food", "cuisine", "kitchen", "chef"),
        TRAVEL to listOf("travel", "outdoor", "adventure"),
        LIFESTYLE to listOf("lifestyle", "home", "fashion", "auto", "car", "design", "health", "fitness", "wellness"),
        CLASSIC to listOf("classic", "retro", "vintage", "throwback"),
        BUSINESS to listOf("business", "finance", "money", "economy"),
        LOCAL to listOf("local", "regional"),
        EDUCATION to listOf("educat", "culture", "learning", "arts"),
        PUBLIC to listOf("legislat", "public", "government", "parliament"),
        RELIGIOUS to listOf("relig", "faith", "church", "christian", "islam", "gospel", "catholic", "spiritual", "bible", "quran"),
        SHOP to listOf("shop", "shopping", "teleshop"),
        ENTERTAINMENT to listOf("entertain", "reality", "celebrity", "talk", "variety", "featured", "tv", "general entertainment"),
    )

    fun isAdult(s: String): Boolean {
        val l = s.lowercase()
        return "xxx" in l || l == "adult" || l.startsWith("adult ")
    }

    fun normalize(group: String, name: String): List<String> {
        val parts = group.split(';', '/', '|', ',').map { it.trim() }.filter { it.isNotEmpty() }
        val result = LinkedHashSet<String>()
        for (p in parts) {
            val l = p.lowercase()
            if (l == "undefined" || l == "general" || l == "other" || l == "uncategorized") continue
            match(l)?.let(result::add)
        }
        if (result.isEmpty()) result += guessFromName(name)
        return result.toList()
    }

    private val nameRules: List<Pair<Regex, String>> = listOf(
        Regex("""\bnews\b|noticias|nachrichten|\binfo\b|24/7 news|\bcnn\b|\bbbc news\b|euronews|journal""") to NEWS,
        Regex("""sport|\bespn\b|football|soccer|racing|\bufc\b|golf|tennis""") to SPORTS,
        Regex("""kids|junior|cartoon|toon|baby|nick""") to KIDS,
        Regex("""movie|film|cine|cinema""") to MOVIES,
        Regex("""music|hits|\bmtv\b|radio|\bfm\b""") to MUSIC,
        Regex("""docu|history|nature|wild""") to DOCS,
        Regex("""weather|meteo""") to WEATHER,
        Regex("""comedy""") to COMEDY,
        Regex("""cook|food|kitchen""") to FOOD,
    )

    fun guessFromName(name: String): List<String> {
        val l = name.lowercase()
        for ((re, cat) in nameRules) if (re.containsMatchIn(l)) return listOf(cat)
        return listOf(GENERAL)
    }

    private fun match(l: String): String? {
        for ((cat, keys) in rules) if (keys.any { it in l }) return cat
        return null
    }

    fun emoji(cat: String): String = when (cat) {
        NEWS -> "📰"; SPORTS -> "⚽"; MOVIES -> "🎬"; SERIES -> "📺"; KIDS -> "🧸"; MUSIC -> "🎵"
        DOCS -> "🌍"; ENTERTAINMENT -> "✨"; COMEDY -> "😂"; LIFESTYLE -> "🏡"; FOOD -> "🍳"
        TRAVEL -> "🏔️"; SCIENCE -> "🔬"; RELIGIOUS -> "🙏"; BUSINESS -> "💼"; EDUCATION -> "🎓"
        LOCAL -> "📍"; WEATHER -> "⛅"; SHOP -> "🛍️"; CLASSIC -> "📼"; PUBLIC -> "🏛️"
        GAMING -> "🎮"; ANIME -> "🐉"; CRIME -> "🔎"; ADULT -> "🔞"; else -> "📡"
    }
}

object Countries {
    private val iso = Locale.getISOCountries().toHashSet()
    private val byName: Map<String, String> by lazy {
        val m = HashMap<String, String>()
        for (c in iso) {
            m[Locale("", c).getDisplayCountry(Locale.ENGLISH).lowercase()] = c
        }
        // common aliases used by playlists
        m["uk"] = "GB"; m["usa"] = "US"; m["united states"] = "US"; m["england"] = "GB"
        m["russia"] = "RU"; m["south korea"] = "KR"; m["korea"] = "KR"; m["north korea"] = "KP"
        m["czech republic"] = "CZ"; m["czechia"] = "CZ"; m["iran"] = "IR"; m["syria"] = "SY"
        m["vietnam"] = "VN"; m["taiwan"] = "TW"; m["bosnia"] = "BA"; m["bosnia and herzegovina"] = "BA"
        m["macedonia"] = "MK"; m["north macedonia"] = "MK"; m["moldova"] = "MD"; m["venezuela"] = "VE"
        m["bolivia"] = "BO"; m["tanzania"] = "TZ"; m["laos"] = "LA"; m["kosovo"] = "XK"
        m["ivory coast"] = "CI"; m["turkey"] = "TR"; m["türkiye"] = "TR"; m["hong kong"] = "HK"
        m["dominican republic"] = "DO"; m["uae"] = "AE"; m["united arab emirates"] = "AE"
        m
    }

    fun isValid(code: String) = code.uppercase() in iso || code.uppercase() == "XK"

    private val langByCountry: Map<String, List<String>> = buildMap {
        fun put(lang: String, vararg cs: String) = cs.forEach { c -> this[c] = (this[c] ?: emptyList()) + lang }
        put("Arabic", "AE", "BH", "DZ", "EG", "IQ", "JO", "KW", "LB", "LY", "MA", "OM", "PS", "QA", "SA", "SD", "SY", "TN", "YE", "MR", "DJ", "KM", "TD", "EH")
        put("French", "FR", "BE", "CH", "LU", "MC", "CA", "MA", "DZ", "TN", "LB", "SN", "CI", "CM", "CD", "CG", "GA", "ML", "BF",
            "NE", "TG", "BJ", "HT", "MG", "RE", "GP", "MQ", "GF", "PF", "NC", "DJ", "KM", "TD", "GN", "BI", "RW", "CF", "YT")
        put("English", "US", "GB", "CA", "AU", "NZ", "IE", "ZA", "NG", "GH", "KE", "JM", "TT", "SG", "MT", "BS", "BB", "UG", "ZW")
        put("Russian", "RU", "BY", "KZ", "KG")
        put("Spanish", "ES", "MX", "AR", "CO", "CL", "PE", "VE", "EC", "GT", "CU", "BO", "DO", "HN", "PY", "SV", "NI", "CR", "PA", "UY", "PR")
        put("Portuguese", "PT", "BR", "AO", "MZ")
        put("German", "DE", "AT", "CH")
        put("Italian", "IT", "SM")
        put("Turkish", "TR")
        put("Persian", "IR", "AF")
        put("Hindi", "IN")
        put("Chinese", "CN", "TW", "HK")
        put("Dutch", "NL", "BE")
        put("Ukrainian", "UA")
    }

    /** Best-effort languages for a country when the playlist doesn't say. */
    fun languagesOf(code: String?): List<String> = code?.let { langByCountry[it] } ?: emptyList()

    fun fromName(name: String): String? = byName[name.trim().lowercase()]

    fun displayName(code: String?, ui: Locale = Locale.ENGLISH, international: String = "International"): String =
        if (code == null) international else Locale("", code).getDisplayCountry(ui).ifEmpty { code }

    fun flag(code: String?): String {
        if (code == null || code.length != 2) return "🌐"
        val c = code.uppercase()
        val first = Character.codePointAt(c, 0) - 0x41 + 0x1F1E6
        val second = Character.codePointAt(c, 1) - 0x41 + 0x1F1E6
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }
}

object Languages {
    /** Languages offered in Settings, as English names, with ISO 639-1 / 639-3 codes. */
    val all: List<Triple<String, String, String>> = listOf(
        Triple("Arabic", "ar", "ara"), Triple("French", "fr", "fra"), Triple("English", "en", "eng"),
        Triple("Russian", "ru", "rus"), Triple("Spanish", "es", "spa"), Triple("Portuguese", "pt", "por"),
        Triple("German", "de", "deu"), Triple("Italian", "it", "ita"), Triple("Turkish", "tr", "tur"),
        Triple("Persian", "fa", "fas"), Triple("Hindi", "hi", "hin"), Triple("Chinese", "zh", "zho"),
        Triple("Dutch", "nl", "nld"), Triple("Ukrainian", "uk", "ukr"),
    )

    fun iso3(name: String) = all.firstOrNull { it.first == name }?.third

    /** Localized display name, e.g. "Arabic" -> "Arabe" for a French UI. */
    fun display(name: String, ui: Locale): String =
        all.firstOrNull { it.first == name }?.let { Locale(it.second).getDisplayLanguage(ui).replaceFirstChar { c -> c.titlecase(ui) } } ?: name

    private val spanishHint = Regex("""español|espanol|en vivo|latino|latina|telemundo|univision|canela|novelas|\bcine\b""", RegexOption.IGNORE_CASE)

    /** Best guess for playlists without language tags: Spanish-titled channels, otherwise the country's languages. */
    fun guess(c: Channel): List<String> =
        if (spanishHint.containsMatchIn(c.name)) listOf("Spanish") else Countries.languagesOf(c.country)
}
