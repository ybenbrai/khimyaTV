package com.prism.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.Text
import com.prism.tv.AppModel
import com.prism.tv.data.AppLang
import com.prism.tv.data.BufferMode
import com.prism.tv.data.CardSize
import com.prism.tv.data.Countries
import com.prism.tv.data.DEFAULT_LANGUAGES
import com.prism.tv.data.Languages
import com.prism.tv.data.Overlay
import com.prism.tv.data.RefreshPolicy
import com.prism.tv.data.ScaleMode
import com.prism.tv.data.ScrollStyle
import com.prism.tv.data.SplashStyle
import com.prism.tv.data.StartScreen
import com.prism.tv.data.Theme
import com.prism.tv.data.UiScale
import com.prism.tv.data.VideoQuality

private class Choice<T>(val title: String, val options: List<T>, val label: (T) -> String, val current: T, val onPick: (T) -> Unit)

@Composable
fun SettingsScreen(model: AppModel) {
    val s = model.settings
    val t = LocalStrings.current
    var choice by remember { mutableStateOf<Choice<Any?>?>(null) }
    var addDialog by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    @Suppress("UNCHECKED_CAST")
    fun <T> pick(title: String, options: List<T>, label: (T) -> String, current: T, onPick: (T) -> Unit) {
        choice = Choice(title, options, label, current, onPick) as Choice<Any?>
    }

    // Each row has a stable key so that changing its text never drops the focus.
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 48.dp, top = 28.dp, bottom = 64.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item("title") {
            Text(t.settings, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = C.text, modifier = Modifier.padding(bottom = 4.dp))
        }
        item("stats") {
            Text(t.stats(model.library.all.size, model.broken.size), fontSize = 13.sp, color = C.dim, modifier = Modifier.padding(bottom = 8.dp))
        }

        // ---------------------------------------------------- App language
        header(t.secAppLanguage)
        item("appLang") {
            ValueRow("🌐  " + t.secAppLanguage, appLangName(s.appLang)) {
                pick(t.secAppLanguage, AppLang.entries, ::appLangName, s.appLang) { v -> model.update { it.copy(appLang = v) } }
            }
        }

        // ---------------------------------------------------- Channel languages
        header(t.secLanguages)
        item("langSummary") {
            Column {
                Text(
                    if (s.languages.isEmpty()) t.langSummaryAll
                    else t.langSummaryOnly(Languages.all.map { it.first }.filter { it in s.languages }.joinToString(", ") { Languages.display(it, t.locale) }),
                    fontSize = 13.sp, color = C.dim, modifier = Modifier.padding(start = 16.dp),
                )
                Text(t.langChangeNote, fontSize = 12.sp, color = C.faint, modifier = Modifier.padding(start = 16.dp, bottom = 4.dp))
            }
        }
        item("allLangs") {
            ToggleRow(t.allLanguages, t.allLanguagesSub, s.languages.isEmpty()) {
                model.update { it.copy(languages = if (it.languages.isEmpty()) DEFAULT_LANGUAGES else emptySet()) }
            }
        }
        Languages.all.forEach { (lang, _, _) ->
            item("lang-$lang") {
                val on = lang in s.languages
                ToggleRow(Languages.display(lang, t.locale), null, on) {
                    model.update { st -> st.copy(languages = if (on) st.languages - lang else st.languages + lang) }
                }
            }
        }

        // ---------------------------------------------------- Appearance
        header(t.secAppearance)
        item("theme") {
            ValueRow(t.theme, t.themeLabel(s.theme), swatch = Color(s.theme.accent)) {
                pick(t.theme, Theme.entries, t.themeLabel, s.theme) { v -> model.update { it.copy(theme = v) } }
            }
        }
        item("uiScale") {
            ValueRow(t.uiSize, t.uiScaleLabel(s.uiScale)) {
                pick(t.uiSize, UiScale.entries, t.uiScaleLabel, s.uiScale) { v -> model.update { it.copy(uiScale = v) } }
            }
        }
        item("scroll") {
            ValueRow(t.scrolling, t.scrollLabel(s.scrollStyle)) {
                pick(t.scrolling, ScrollStyle.entries, t.scrollLabel, s.scrollStyle) { v -> model.update { it.copy(scrollStyle = v) } }
            }
        }
        item("cardSize") {
            ValueRow(t.cardSize, t.cardLabel(s.cardSize)) {
                pick(t.cardSize, CardSize.entries, t.cardLabel, s.cardSize) { v -> model.update { it.copy(cardSize = v) } }
            }
        }
        item("numbers") { ToggleRow(t.showNumbers, t.showNumbersSub, s.showNumbers) { model.update { it.copy(showNumbers = !it.showNumbers) } } }
        item("flags") { ToggleRow(t.showFlags, t.showFlagsSub, s.showFlags) { model.update { it.copy(showFlags = !it.showFlags) } } }
        item("clock") { ToggleRow(t.showClock, t.showClockSub, s.showClock) { model.update { it.copy(showClock = !it.showClock) } } }
        item("guide") { ToggleRow(t.showGuide, t.showGuideSub, s.showGuide) { model.update { it.copy(showGuide = !it.showGuide) } } }

        // ---------------------------------------------------- Home screen
        header(t.secHome)
        item("rowContinue") { ToggleRow(t.rowContinue, null, s.rowContinue) { model.update { it.copy(rowContinue = !it.rowContinue) } } }
        item("rowFav") { ToggleRow(t.rowFavorites, null, s.rowFavorites) { model.update { it.copy(rowFavorites = !it.rowFavorites) } } }
        item("rowCountry") { ToggleRow(t.rowCountry, null, s.rowCountry) { model.update { it.copy(rowCountry = !it.rowCountry) } } }
        item("country") {
            ValueRow(t.preferredCountry, s.preferredCountry?.let { "${Countries.flag(it)}  ${t.country(it)}" } ?: t.noPreference) {
                val codes: List<String?> = listOf<String?>(null) + model.library.byCountry.mapNotNull { it.first }.sortedBy { t.country(it) }
                pick(t.preferredCountry, codes, { c -> if (c == null) "🌐  ${t.noPreference}" else "${Countries.flag(c)}  ${t.country(c)}" }, s.preferredCountry) { v ->
                    model.update { it.copy(preferredCountry = v) }
                }
            }
        }

        // ---------------------------------------------------- Startup
        header(t.secStartup)
        item("start") {
            ValueRow(t.startScreen, t.startLabel(s.startScreen)) {
                pick(t.startScreen, StartScreen.entries, t.startLabel, s.startScreen) { v -> model.update { it.copy(startScreen = v) } }
            }
        }
        item("splash") {
            ValueRow(t.splashStyle, t.splashLabel(s.splash)) {
                pick(t.splashStyle, SplashStyle.entries, t.splashLabel, s.splash) { v -> model.update { it.copy(splash = v) } }
            }
        }
        item("sound") { ToggleRow(t.startupSound, t.startupSoundSub, s.startupSound) { model.update { it.copy(startupSound = !it.startupSound) } } }

        // ---------------------------------------------------- Playback
        header(t.secPlayback)
        item("quality") {
            ValueRow(t.videoQuality, t.qualityLabel(s.quality)) {
                pick(t.videoQuality, VideoQuality.entries, t.qualityLabel, s.quality) { v -> model.update { it.copy(quality = v) } }
            }
        }
        item("buffer") {
            ValueRow(t.buffer, t.bufferLabel(s.buffer)) {
                pick(t.buffer, BufferMode.entries, t.bufferLabel, s.buffer) { v -> model.update { it.copy(buffer = v) } }
            }
        }
        item("scale") {
            ValueRow(t.videoScaling, t.scaleLabel(s.scale)) {
                pick(t.videoScaling, ScaleMode.entries, t.scaleLabel, s.scale) { v -> model.update { it.copy(scale = v) } }
            }
        }
        item("sleep") { ValueRow("🌙  " + t.sleepTimer, t.sleepLabel(model.sleepMinutes)) { model.cycleSleepTimer() } }
        item("autoSkip") { ToggleRow(t.autoSkip, t.autoSkipSub, s.autoSkipBroken) { model.update { it.copy(autoSkipBroken = !it.autoSkipBroken) } } }
        item("invert") { ToggleRow(t.invertZap, t.invertZapSub, s.invertZapping) { model.update { it.copy(invertZapping = !it.invertZapping) } } }
        item("overlay") {
            ValueRow(t.infoTime, t.overlayLabel(s.overlay)) {
                pick(t.infoTime, Overlay.entries, t.overlayLabel, s.overlay) { v -> model.update { it.copy(overlay = v) } }
            }
        }

        // ---------------------------------------------------- Content
        header(t.secContent)
        item("adult") { ToggleRow(t.hideAdult, t.hideAdultSub, s.hideAdult) { model.update { it.copy(hideAdult = !it.hideAdult) } } }
        item("geo") { ToggleRow(t.hideGeo, t.hideGeoSub, s.hideGeoBlocked) { model.update { it.copy(hideGeoBlocked = !it.hideGeoBlocked) } } }
        item("247") { ToggleRow(t.hide247, t.hide247Sub, s.hideNot247) { model.update { it.copy(hideNot247 = !it.hideNot247) } } }
        item("broken") { ToggleRow(t.hideBroken, t.hideBrokenSub, s.hideBroken) { model.update { it.copy(hideBroken = !it.hideBroken) } } }
        item("scan") {
            val p = model.scanProgress
            ActionRow(
                if (p == null) t.scan else t.scanStop(p.first, p.second, p.third),
                if (p == null) t.scanSub else t.cancelHint,
            ) { if (p == null) model.startScan() else model.cancelScan() }
        }
        item("restore") { ActionRow(t.restore, t.restoreSub(model.broken.size)) { model.resetBroken() } }

        // ---------------------------------------------------- Sources
        header(t.secPlaylists)
        model.allSources.forEach { src ->
            item("src-" + src.id) {
                val res = model.sourceResults.firstOrNull { it.source.id == src.id }
                val enabled = src.id !in s.disabledSources
                val status = when {
                    !enabled -> t.srcDisabled
                    res == null -> t.srcNotLoaded
                    res.error == "offline" -> "${t.channels(res.count)} · ${t.srcOffline}"
                    res.error != null && res.count == 0 -> "⚠ ${res.error}"
                    else -> t.channels(res.count)
                }
                ToggleRow(
                    title = src.name,
                    subtitle = status,
                    checked = enabled,
                    onLongClick = if (!src.builtIn) ({ confirm = t.confirmRemovePlaylist(src.name) to { model.removeCustomSource(src) } }) else null,
                ) {
                    model.update { st -> st.copy(disabledSources = if (enabled) st.disabledSources + src.id else st.disabledSources - src.id) }
                }
            }
        }
        item("addSrc") { ActionRow(t.addPlaylist, t.addPlaylistSub) { addDialog = true } }
        item("refreshNow") { ActionRow(t.refreshNow, t.refreshNowSub) { model.reload(force = true) } }
        item("autoRefresh") {
            ValueRow(t.autoRefresh, t.refreshLabel(s.refresh)) {
                pick(t.autoRefresh, RefreshPolicy.entries, t.refreshLabel, s.refresh) { v -> model.update { it.copy(refresh = v) } }
            }
        }

        // ---------------------------------------------------- Data
        header(t.secData)
        item("clearHistory") { ActionRow(t.clearHistory, t.clearHistorySub(model.recents.size)) { confirm = t.confirmClearHistory to { model.clearHistory() } } }
        item("clearFavs") { ActionRow(t.clearFavs, t.clearFavsSub(model.favorites.size)) { confirm = t.confirmClearFavs to { model.clearFavorites() } } }

        header(t.secAbout)
        item("about") { Text(t.about, color = C.faint, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
    }

    choice?.let { c -> ChoiceDialog(c) { choice = null } }
    if (addDialog) AddSourceDialog(onDismiss = { addDialog = false }) { name, url -> model.addCustomSource(name, url); addDialog = false }
    confirm?.let { (msg, action) ->
        @Suppress("UNCHECKED_CAST")
        ChoiceDialog(Choice(msg, listOf(t.yes, t.cancel), { it }, t.cancel, { if (it == t.yes) action() }) as Choice<Any?>) { confirm = null }
    }
}

private fun LazyListScope.header(text: String) {
    item("h-$text") {
        val t = LocalStrings.current
        Text(
            if (t.rtl) text else text.uppercase(), fontSize = 12.sp, letterSpacing = t.spacing(2f), fontWeight = FontWeight.SemiBold,
            color = LocalAccent.current, modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 6.dp),
        )
    }
}

@Composable
private fun RowShell(title: String, subtitle: String?, onClick: () -> Unit, onLongClick: (() -> Unit)? = null, trailing: @Composable () -> Unit) {
    FocusRow(onClick = onClick, onLongClick = onLongClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                if (subtitle != null) Text(subtitle, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(16.dp))
            trailing()
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onLongClick: (() -> Unit)? = null, onToggle: () -> Unit) {
    val accent = LocalAccent.current
    RowShell(title, subtitle, onToggle, onLongClick) {
        Box(
            Modifier.size(width = 46.dp, height = 26.dp)
                .background(if (checked) accent.copy(alpha = 0.9f) else C.surfaceHi, RoundedCornerShape(50))
                .padding(3.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) { Box(Modifier.size(20.dp).background(Color.White, CircleShape)) }
    }
}

@Composable
private fun ValueRow(title: String, value: String, swatch: Color? = null, onClick: () -> Unit) {
    val t = LocalStrings.current
    RowShell(title, null, onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (swatch != null) { Box(Modifier.size(16.dp).background(swatch, CircleShape)); Spacer(Modifier.width(8.dp)) }
            Text(value, fontSize = 15.sp)
            Text(if (t.rtl) "  ‹" else "  ›", fontSize = 18.sp)
        }
    }
}

@Composable
private fun ActionRow(title: String, subtitle: String?, onClick: () -> Unit) = RowShell(title, subtitle, onClick) {}

@Composable
private fun ChoiceDialog(c: Choice<Any?>, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        val fr = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
        Column(
            Modifier.width(480.dp).heightIn(max = 520.dp).background(C.surface, RoundedCornerShape(20.dp)).padding(20.dp),
        ) {
            Text(c.title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = C.text, modifier = Modifier.padding(start = 8.dp, bottom = 12.dp))
            val start = c.options.indexOf(c.current).coerceAtLeast(0)
            LazyColumn(
                state = rememberLazyListState((start - 3).coerceAtLeast(0)),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                itemsIndexed(c.options) { i, o ->
                    FocusRow(
                        onClick = { c.onPick(o); onDismiss() },
                        selected = o == c.current,
                        modifier = Modifier.fillMaxWidth().then(if (i == start) Modifier.focusRequester(fr) else Modifier),
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(c.label(o), fontSize = 16.sp, modifier = Modifier.weight(1f))
                            if (o == c.current) Text("✓", fontSize = 16.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddSourceDialog(onDismiss: () -> Unit, onAdd: (String, String) -> Unit) {
    val t = LocalStrings.current
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.width(560.dp).background(C.surface, RoundedCornerShape(20.dp)).padding(24.dp)) {
            Text(t.addTitle, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = C.text)
            Spacer(Modifier.height(4.dp))
            Text(t.addWarn, fontSize = 12.sp, color = C.dim)
            Spacer(Modifier.height(16.dp))
            Field(t.nameField, name, Modifier.focusRequester(fr)) { name = it }
            Spacer(Modifier.height(10.dp))
            Field(t.urlField, url, keyboard = KeyboardType.Uri) { url = it }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FocusRow(onClick = {
                    if (url.startsWith("http") && url.length > 10) onAdd(name.trim(), url.trim())
                }, selected = true) { Text(t.add, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) }
                FocusRow(onClick = onDismiss) { Text(t.cancel, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) }
            }
        }
    }
}

@Composable
private fun Field(label: String, value: String, modifier: Modifier = Modifier, keyboard: KeyboardType = KeyboardType.Text, onChange: (String) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val accent = LocalAccent.current
    Column {
        Text(label, fontSize = 12.sp, color = C.dim, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = TextStyle(color = C.text, fontSize = 16.sp),
            cursorBrush = SolidColor(accent),
            keyboardOptions = KeyboardOptions(keyboardType = keyboard),
            modifier = modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
                .background(if (focused) C.surfaceHi else C.bg, RoundedCornerShape(10.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}
