package com.prism.tv.data

import androidx.compose.runtime.Immutable

@Immutable
data class Channel(
    /** Stable key used for favorites / history / broken marks. */
    val key: String,
    val name: String,
    val url: String,
    val logo: String?,
    val categories: List<String>,
    /** ISO-3166 alpha-2, upper case, or null when unknown. */
    val country: String?,
    val sourceId: String,
    val userAgent: String?,
    val referrer: String?,
    val quality: String?,
    val geoBlocked: Boolean,
    val notAlways247: Boolean,
    val adult: Boolean,
    /** English language names, e.g. "French". Empty when unknown. */
    val languages: List<String> = emptyList(),
)

data class Source(
    val id: String,
    val name: String,
    val url: String,
    val description: String,
    /** Country to assume when a playlist entry doesn't say. */
    val defaultCountry: String? = null,
    val builtIn: Boolean = true,
    /** Language every channel of this playlist is in (English name), when known. */
    val language: String? = null,
)

object DefaultSources {
    val all = listOf(
        Source(
            "iptv-org", "iptv-org", "https://iptv-org.github.io/iptv/index.m3u",
            "Community list of publicly available channels from all over the world",
        ),
        Source(
            "freetv", "Free-TV", "https://raw.githubusercontent.com/Free-TV/IPTV/master/playlist.m3u8",
            "Curated free-to-air channels, organised by country",
        ),
        Source(
            "xumo", "Xumo Play", "https://www.apsattv.com/xumo.m3u",
            "Free ad-supported channels from Xumo", defaultCountry = "US",
        ),
        Source(
            "lg", "LG Channels", "https://www.apsattv.com/lg.m3u",
            "Free ad-supported channels from LG Channels",
        ),
        Source(
            "vizio", "Vizio WatchFree+", "https://www.apsattv.com/vizio.m3u",
            "Free ad-supported channels from Vizio", defaultCountry = "US",
        ),
        Source(
            "tcl", "TCL tv+", "https://www.apsattv.com/tcl.m3u",
            "Free ad-supported channels from TCL", defaultCountry = "US",
        ),
        Source(
            "distro", "DistroTV", "https://www.apsattv.com/distro.m3u",
            "Free ad-supported channels from DistroTV",
        ),
    )
}
