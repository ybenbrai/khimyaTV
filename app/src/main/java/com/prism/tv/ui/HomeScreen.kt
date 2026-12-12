package com.prism.tv.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.prism.tv.AppModel
import com.prism.tv.Playlist
import com.prism.tv.R
import com.prism.tv.data.Categories
import com.prism.tv.data.Channel
import com.prism.tv.data.Countries
import com.prism.tv.data.StartScreen
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class Section(val icon: ImageVector) {
    HOME(Icons.Rounded.Home), SEARCH(Icons.Rounded.Search), FAVORITES(Icons.Rounded.Star), RECENT(Icons.Rounded.History),
    ALL(Icons.Rounded.LiveTv), CATEGORIES(Icons.Rounded.Category), COUNTRIES(Icons.Rounded.Public),
    SOURCES(Icons.Rounded.Storage), SETTINGS(Icons.Rounded.Settings);

    fun label(t: Strings) = when (this) {
        HOME -> t.home; SEARCH -> t.search; FAVORITES -> t.favorites; RECENT -> t.recent; ALL -> t.allChannels
        CATEGORIES -> t.categories; COUNTRIES -> t.countries; SOURCES -> t.sources; SETTINGS -> t.settings
    }
}

@Composable
fun HomeScreen(model: AppModel) {
    val t = LocalStrings.current
    var section by rememberSaveable {
        mutableStateOf(
            when (model.settings.startScreen) {
                StartScreen.FAVORITES -> Section.FAVORITES
                StartScreen.ALL -> Section.ALL
                else -> Section.HOME
            },
        )
    }
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { firstFocus.requestFocus() } }

    Row(
        Modifier.fillMaxSize().background(
            Brush.radialGradient(
                listOf(LocalAccent.current.copy(alpha = 0.10f), C.bg), radius = 1600f,
                center = androidx.compose.ui.geometry.Offset(if (t.rtl) 0f else 1400f, 0f),
            ),
        ),
    ) {
        Rail(section, firstFocus) { section = it }
        Box(Modifier.fillMaxSize()) {
            when (section) {
                Section.HOME -> HomeFeed(model)
                Section.SEARCH -> SearchSection(model)
                Section.FAVORITES -> GridSection(model, t.favorites, model.favoriteChannels(), "⭐", t.favEmptyTitle, t.favEmptyBody)
                Section.RECENT -> GridSection(model, t.recent, model.recentChannels(), "🕘", t.recentEmptyTitle, t.recentEmptyBody)
                Section.ALL -> GridSection(model, t.allChannels, model.library.all, "📡", t.noChannelsTitle, t.allEmptyBody)
                Section.CATEGORIES -> GroupBrowser(
                    model, "CATEGORIES", model.library.byCategory.map { (cat, list) -> GroupItem(cat, Categories.emoji(cat), t.category(cat), list) },
                )
                Section.COUNTRIES -> GroupBrowser(
                    model, "COUNTRIES", model.library.byCountry.map { (code, list) -> GroupItem(code ?: "intl", Countries.flag(code), t.country(code), list) },
                )
                Section.SOURCES -> GroupBrowser(
                    model, "SOURCES", model.library.bySource.map { (src, list) -> GroupItem(src.id, "📦", src.name, list) },
                )
                Section.SETTINGS -> SettingsScreen(model)
            }
            Row(
                Modifier.align(Alignment.TopEnd).padding(top = 18.dp, end = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (model.loading && model.raw.isNotEmpty()) {
                    Row(
                        Modifier.background(C.surfaceHi, RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) { Dot(LocalAccent.current); Spacer(Modifier.width(8.dp)); Text(model.loadMessage, fontSize = 12.sp, color = C.text) }
                    Spacer(Modifier.width(12.dp))
                }
                if (model.settings.showClock) Clock()
            }
        }
    }
}

/** Minute-accurate clock; recomposes once a minute at most. */
@Composable
fun Clock(fontSize: Int = 16) {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(60_000L - System.currentTimeMillis() % 60_000L)
        }
    }
    Text(
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(now),
        fontSize = fontSize.sp, color = C.text, fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun Rail(current: Section, firstFocus: FocusRequester, onSelect: (Section) -> Unit) {
    val t = LocalStrings.current
    var expanded by remember { mutableStateOf(false) }
    val width by animateDpAsState(if (expanded) 230.dp else 76.dp, label = "rail")
    val shade = Color(0xFF000000)
    Column(
        Modifier.width(width).fillMaxHeight()
            .background(Brush.horizontalGradient(if (t.rtl) listOf(shade.copy(alpha = 0f), shade.copy(alpha = 0.6f)) else listOf(shade.copy(alpha = 0.6f), shade.copy(alpha = 0f))))
            .onFocusChanged { expanded = it.hasFocus }
            .padding(vertical = 24.dp, horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // The brand always reads left-to-right, even in Arabic.
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
        Row(Modifier.padding(start = 6.dp, end = 6.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.ic_mark), null, Modifier.size(34.dp))
            if (expanded) {
                Spacer(Modifier.width(8.dp))
                Text("KHIMYA", fontSize = 18.sp, fontWeight = FontWeight.Black, color = C.text, letterSpacing = 1.sp, maxLines = 1)
                Spacer(Modifier.width(6.dp))
                Text(
                    "TV", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color.White,
                    modifier = Modifier.background(LocalAccent.current, RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
        }
        }
        Section.entries.forEach { s ->
            if (s == Section.SETTINGS) Spacer(Modifier.weight(1f))
            // Sections open only when OK is pressed; moving the focus just highlights.
            FocusRow(
                onClick = { onSelect(s) },
                selected = s == current,
                modifier = Modifier.fillMaxWidth().then(if (s == current) Modifier.focusRequester(firstFocus) else Modifier),
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(s.icon, contentDescription = s.label(t), modifier = Modifier.size(22.dp))
                    if (expanded) {
                        Spacer(Modifier.width(14.dp))
                        Text(s.label(t), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Home feed

@Composable
private fun HomeFeed(model: AppModel) {
    val t = LocalStrings.current
    val lib = model.library
    val s = model.settings
    if (model.loading && model.raw.isEmpty()) { LoadingState(model.loadMessage); return }
    if (lib.all.isEmpty()) { EmptyState("📡", t.noChannelsTitle, t.noChannelsBody); return }

    var hero by remember { mutableStateOf<Channel?>(null) }
    val pref = s.preferredCountry
    val rows = remember(lib, model.favorites, model.recents, s.rowContinue, s.rowFavorites, s.rowCountry, t) {
        buildList {
            if (s.rowContinue) model.recentChannels().takeIf { it.isNotEmpty() }?.let { add(Playlist(t.continueWatching, it)) }
            if (s.rowFavorites) model.favoriteChannels().takeIf { it.isNotEmpty() }?.let { add(Playlist(t.favoritesRow, it)) }
            if (s.rowCountry && pref != null) lib.byCountry.firstOrNull { it.first == pref }?.let { (code, list) ->
                add(Playlist("${Countries.flag(code)}  ${t.popularIn(t.country(code))}", list))
            }
            lib.byCategory.forEach { (cat, list) -> add(Playlist("${Categories.emoji(cat)}  ${t.category(cat)}", list)) }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Hero(hero ?: rows.firstOrNull()?.channels?.firstOrNull(), model)
        LazyColumn(
            contentPadding = PaddingValues(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            items(rows, key = { it.title }) { row ->
                Column {
                    SectionTitle(row.title, "${row.channels.size}", Modifier.padding(start = 24.dp, bottom = 8.dp))
                    val shown = row.channels.take(40)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        itemsIndexed(shown, key = { _, c -> c.key }) { i, c ->
                            ChannelCard(
                                channel = c,
                                number = if (s.showNumbers) lib.numbers[c.key] else null,
                                favorite = model.isFavorite(c),
                                showFlag = s.showFlags,
                                restoreFocus = model.session == null && model.restoreFocusKey == c.key,
                                onClick = { model.play(Playlist(row.title, row.channels), i) },
                                onLongClick = { model.toggleFavorite(c) },
                                onRestored = { model.restoreFocusKey = null },
                                onFocused = { hero = c },
                                modifier = Modifier.width(200.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Hero(c: Channel?, model: AppModel) {
    val t = LocalStrings.current
    Box(Modifier.fillMaxWidth().height(190.dp)) {
        if (c == null) return@Box
        Box(Modifier.fillMaxSize().background(channelBrush(c.name)))
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(if (t.rtl) listOf(C.bg, C.bg.copy(alpha = 0.35f)) else listOf(C.bg.copy(alpha = 0.35f), C.bg))))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, C.bg))))
        Row(Modifier.fillMaxSize().padding(start = 24.dp, top = 28.dp, end = 120.dp), verticalAlignment = Alignment.Top) {
            ChannelLogo(c, Modifier.size(width = 200.dp, height = 112.dp).clip(RoundedCornerShape(16.dp)), textSize = 36)
            Spacer(Modifier.width(24.dp))
            Column(Modifier.animateContentSize()) {
                Text(c.name, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pill("${Countries.flag(c.country)}  ${t.country(c.country)}")
                    c.categories.take(3).forEach { Pill(t.category(it)) }
                    c.quality?.let { Pill(it.uppercase(), LocalAccent.current.copy(alpha = 0.3f)) }
                    if (c.geoBlocked) Pill(t.geoRestricted, C.danger.copy(alpha = 0.25f))
                    if (c.notAlways247) Pill(t.not247)
                }
                Spacer(Modifier.height(10.dp))
                val src = model.allSources.firstOrNull { it.id == c.sourceId }?.name ?: c.sourceId
                Text("${t.source}: $src   ·   ${t.okToWatch}   ·   ${t.holdOkFav}", fontSize = 13.sp, color = C.dim)
            }
        }
    }
}

@Composable
fun LoadingState(msg: String) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Spinner(LocalAccent.current)
        Spacer(Modifier.height(16.dp))
        Text(msg, fontSize = 16.sp, color = C.dim)
    }
}

// ---------------------------------------------------------------- Grids

@Composable
fun ChannelGrid(model: AppModel, title: String, channels: List<Channel>, modifier: Modifier = Modifier) {
    val s = model.settings
    LazyVerticalGrid(
        columns = GridCells.Fixed(s.cardSize.columns),
        modifier = modifier,
        contentPadding = PaddingValues(start = 24.dp, end = 32.dp, top = 12.dp, bottom = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        itemsIndexed(channels, key = { _, c -> c.key }) { i, c ->
            ChannelCard(
                channel = c,
                number = if (s.showNumbers) model.library.numbers[c.key] else null,
                favorite = model.isFavorite(c),
                showFlag = s.showFlags,
                restoreFocus = model.session == null && model.restoreFocusKey == c.key,
                onClick = { model.play(Playlist(title, channels), i) },
                onLongClick = { model.toggleFavorite(c) },
                onRestored = { model.restoreFocusKey = null },
            )
        }
    }
}

@Composable
private fun GridSection(model: AppModel, title: String, channels: List<Channel>, emoji: String, emptyTitle: String, emptyBody: String) {
    val t = LocalStrings.current
    if (model.loading && model.raw.isEmpty()) { LoadingState(model.loadMessage); return }
    Column(Modifier.fillMaxSize().padding(top = 24.dp)) {
        SectionTitle(title, t.channels(channels.size), Modifier.padding(start = 24.dp))
        if (channels.isEmpty()) EmptyState(emoji, emptyTitle, emptyBody)
        else ChannelGrid(model, title, channels)
    }
}

data class GroupItem(val id: String, val icon: String, val name: String, val channels: List<Channel>)

@Composable
private fun GroupBrowser(model: AppModel, browserKey: String, groups: List<GroupItem>) {
    val t = LocalStrings.current
    if (model.loading && model.raw.isEmpty()) { LoadingState(model.loadMessage); return }
    if (groups.isEmpty()) { EmptyState("📭", t.nothingHere, t.noMatch); return }
    val selectedId = model.groupSelection[browserKey]
    val sel = groups.firstOrNull { it.id == selectedId } ?: groups.first()
    val listState = androidx.compose.foundation.lazy.rememberLazyListState(
        initialFirstVisibleItemIndex = (groups.indexOf(sel) - 3).coerceAtLeast(0),
    )
    Row(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.width(270.dp).fillMaxHeight(),
            state = listState,
            contentPadding = PaddingValues(start = 12.dp, end = 8.dp, top = 24.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(groups, key = { it.id }) { g ->
                // Only OK opens a group; scrolling through the list doesn't change the grid.
                FocusRow(
                    onClick = { model.groupSelection[browserKey] = g.id },
                    selected = g.id == sel.id,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(g.icon, fontSize = 18.sp)
                        Spacer(Modifier.width(12.dp))
                        Text(g.name, fontSize = 15.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(g.channels.size.toString(), fontSize = 12.sp, color = C.faint)
                    }
                }
            }
        }
        Column(Modifier.fillMaxSize().padding(top = 24.dp)) {
            SectionTitle("${sel.icon}  ${sel.name}", t.channels(sel.channels.size), Modifier.padding(start = 24.dp))
            androidx.compose.runtime.key(sel.id) { ChannelGrid(model, sel.name, sel.channels) }
        }
    }
}

// ---------------------------------------------------------------- Search

@Composable
private fun SearchSection(model: AppModel) {
    val t = LocalStrings.current
    var query by rememberSaveable { mutableStateOf("") }
    val accent = LocalAccent.current
    val results = remember(query, model.library) {
        val q = query.trim().lowercase()
        if (q.length < 2) emptyList()
        else model.library.all.filter { c ->
            c.name.lowercase().contains(q) ||
                c.categories.any { it.lowercase().contains(q) || t.category(it).lowercase().contains(q) } ||
                t.country(c.country).lowercase().startsWith(q) || Countries.displayName(c.country).lowercase().startsWith(q)
        }.sortedBy { if (it.name.lowercase().startsWith(q)) 0 else 1 }
    }
    Column(Modifier.fillMaxSize().padding(top = 24.dp)) {
        var focused by remember { mutableStateOf(false) }
        BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            textStyle = TextStyle(color = C.text, fontSize = 20.sp),
            cursorBrush = SolidColor(accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { }),
            modifier = Modifier.padding(start = 24.dp, end = 120.dp).fillMaxWidth()
                .onFocusChanged { focused = it.isFocused }
                .background(if (focused) C.surfaceHi else C.surface, RoundedCornerShape(14.dp))
                .padding(horizontal = 20.dp, vertical = 16.dp),
            decorationBox = { inner ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Search, null, tint = if (focused) accent else C.dim)
                    Spacer(Modifier.width(12.dp))
                    Box {
                        if (query.isEmpty()) Text(t.searchHint, color = C.faint, fontSize = 20.sp)
                        inner()
                    }
                }
            },
        )
        Spacer(Modifier.height(8.dp))
        when {
            query.trim().length < 2 -> EmptyState("🔍", t.searchStartTitle, t.searchStartBody)
            results.isEmpty() -> EmptyState("🤷", t.noResultsTitle, t.noResultsBody(query))
            else -> {
                SectionTitle(t.results, t.channels(results.size), Modifier.padding(start = 24.dp, top = 8.dp))
                ChannelGrid(model, "${t.search}: $query", results)
            }
        }
    }
}
