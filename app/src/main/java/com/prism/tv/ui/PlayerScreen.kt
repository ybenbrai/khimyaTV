package com.prism.tv.ui

import android.view.KeyEvent as NativeKeyEvent
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C as MC
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import com.prism.tv.data.VideoQuality
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.trackselection.AdaptiveTrackSelection
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Text
import com.prism.tv.AppModel
import com.prism.tv.Playlist
import com.prism.tv.data.Channel
import com.prism.tv.data.Countries
import com.prism.tv.data.ScaleMode
import kotlinx.coroutines.delay

private const val DEFAULT_UA = "Mozilla/5.0 (Linux; Android 12; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36"

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(model: AppModel) {
    val session = model.session ?: return
    val channel = session.channel
    LaunchedEffect(channel.key) { model.loadGuide(channel) }
    val settings = model.settings
    val context = LocalContext.current
    val accent = LocalAccent.current
    val t = LocalStrings.current
    // In right-to-left layouts the channel list sits on the right, so ◀/▶ are mirrored.
    val keyList = if (t.rtl) NativeKeyEvent.KEYCODE_DPAD_RIGHT else NativeKeyEvent.KEYCODE_DPAD_LEFT
    val keyQuality = if (t.rtl) NativeKeyEvent.KEYCODE_DPAD_LEFT else NativeKeyEvent.KEYCODE_DPAD_RIGHT

    val player = remember {
        val load = DefaultLoadControl.Builder()
            .setBufferDurationsMs(settings.buffer.minMs, settings.buffer.maxMs, settings.buffer.playMs, settings.buffer.playMs * 2)
            .build()
        // Quality follows the connection both ways: drops when the network slows, climbs back when it recovers.
        // "Best" starts from the top quality (high initial estimate) instead of ramping up from low.
        val meter = DefaultBandwidthMeter.Builder(context)
            .apply { if (settings.quality == VideoQuality.BEST) setInitialBitrateEstimate(50_000_000L) }
            .build()
        val adaptive = AdaptiveTrackSelection.Factory(
            /* minDurationForQualityIncreaseMs = */ 5_000,
            /* maxDurationForQualityDecreaseMs = */ 25_000,
            /* minDurationToRetainAfterDiscardMs = */ 25_000,
            /* bandwidthFraction = */ 0.75f,
        )
        ExoPlayer.Builder(context, DefaultRenderersFactory(context).setEnableDecoderFallback(true))
            .setLoadControl(load)
            .setBandwidthMeter(meter)
            .setTrackSelector(DefaultTrackSelector(context, adaptive))
            .build().apply {
                playWhenReady = true
                trackSelectionParameters = qualityParams(trackSelectionParameters, settings.quality)
            }
    }
    var qualities by remember { mutableStateOf<List<VideoOption>>(emptyList()) }
    var pickedHeight by remember(channel.key) { mutableIntStateOf(0) } // 0 = automatic
    var playingHeight by remember { mutableIntStateOf(0) }
    var showQuality by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { player.release() } }

    var buffering by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember(channel.key) { mutableIntStateOf(0) }
    var showInfo by remember { mutableStateOf(true) }
    var infoTick by remember { mutableIntStateOf(0) }
    var showList by remember { mutableStateOf(false) }
    val panelOpen = showList || showQuality
    var digits by remember { mutableStateOf("") }
    var lastDir by remember { mutableIntStateOf(1) }
    var skips by remember { mutableIntStateOf(0) }
    var longHandled by remember { mutableStateOf(false) }

    fun poke() { showInfo = true; infoTick++ }
    fun zap(d: Int) { lastDir = d; skips = 0; model.zap(d); poke() }

    // (Re)load media whenever the channel or attempt changes.
    LaunchedEffect(channel.key, attempt) {
        error = null; buffering = true
        val headers = buildMap { channel.referrer?.let { put("Referer", it); put("Origin", it.trimEnd('/')) } }
        val ds = OkHttpDataSource.Factory(model.repo.http.newBuilder().cache(null).build())
            .setUserAgent(channel.userAgent ?: DEFAULT_UA)
            .setDefaultRequestProperties(headers)
        val u = channel.url.lowercase()
        val mime = when {
            attempt >= 1 -> MimeTypes.APPLICATION_M3U8 // second try: force HLS
            ".m3u8" in u || "/hls" in u || "m3u8" in u -> MimeTypes.APPLICATION_M3U8
            ".mpd" in u -> MimeTypes.APPLICATION_MPD
            else -> null
        }
        val item = MediaItem.Builder().setUri(channel.url).apply { if (mime != null) setMimeType(mime) }.build()
        player.setMediaSource(DefaultMediaSourceFactory(ds).createMediaSource(item))
        player.prepare()
        player.play()
    }

    DisposableEffect(channel.key) {
        val l = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) { error = null; skips = 0; model.markWorking(channel) }
            }
            override fun onTracksChanged(tracks: Tracks) { qualities = videoOptions(tracks) }
            override fun onVideoSizeChanged(videoSize: VideoSize) { playingHeight = videoSize.height }
            override fun onPlayerError(e: PlaybackException) {
                val behind = e.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW
                when {
                    behind -> { player.seekToDefaultPosition(); player.prepare() }
                    attempt == 0 && !channel.url.lowercase().contains("m3u8") -> attempt = 1
                    else -> {
                        error = friendlyError(e, t)
                        buffering = false
                        model.markBroken(channel)
                    }
                }
            }
        }
        player.addListener(l)
        onDispose { player.removeListener(l) }
    }

    // Auto-skip dead channels.
    LaunchedEffect(error) {
        if (error != null && settings.autoSkipBroken && session.playlist.channels.size > 1 && skips < 8) {
            delay(2500)
            skips++
            model.zap(lastDir)
            poke()
        }
    }
    // Hide info overlay after a while.
    LaunchedEffect(infoTick, showList) {
        if (!showList) { delay(settings.overlay.ms); showInfo = false }
    }
    // Number entry -> jump.
    LaunchedEffect(digits) {
        if (digits.isEmpty()) return@LaunchedEffect
        delay(1500)
        val n = digits.toIntOrNull()
        val lone0 = digits == "0"
        digits = ""
        if (lone0) { skips = 0; model.playPrevious(); poke(); return@LaunchedEffect }
        val all = model.library.all
        if (n != null && n in 1..all.size) {
            model.play(Playlist(t.allChannels, all), n - 1); poke()
        } else model.toast = t.noChannel(n.toString())
    }

    fun onBack() {
        when {
            showQuality -> showQuality = false
            showList -> showList = false
            showInfo -> showInfo = false
            else -> model.closePlayer()
        }
    }
    // Fallback in case the system routes Back through the dispatcher instead of key events.
    BackHandler { onBack() }

    val rootFocus = remember { FocusRequester() }
    var rootFocused by remember { mutableStateOf(false) }
    LaunchedEffect(panelOpen) {
        if (!panelOpen) repeat(20) {
            if (rootFocused) return@LaunchedEffect
            runCatching { rootFocus.requestFocus() }
            delay(60)
        }
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .focusRequester(rootFocus)
            .onFocusChanged { rootFocused = it.isFocused }
            .onKeyEvent { ev ->
                val code = ev.key.nativeKeyCode
                if (panelOpen) {
                    // a panel is open but didn't get focus: let the remote close it instead of doing nothing
                    // (Back acts on key-up like everywhere else; ◀ ▶ on key-down so the key-up that opened the panel can't close it)
                    val close = if (code == NativeKeyEvent.KEYCODE_BACK) ev.type == KeyEventType.KeyUp
                        else ev.type == KeyEventType.KeyDown && (code == NativeKeyEvent.KEYCODE_DPAD_LEFT || code == NativeKeyEvent.KEYCODE_DPAD_RIGHT)
                    if (close) { showList = false; showQuality = false }
                    // anything else must pass through, so ▲ ▼ can move focus inside the panel
                    return@onKeyEvent close
                }
                if (code == NativeKeyEvent.KEYCODE_BACK) {
                    if (ev.type == KeyEventType.KeyUp) onBack()
                    return@onKeyEvent true
                }
                if (ev.type == KeyEventType.KeyUp) {
                    if (code == NativeKeyEvent.KEYCODE_DPAD_CENTER || code == NativeKeyEvent.KEYCODE_ENTER) {
                        if (!longHandled) { if (showInfo) showList = true else poke() }
                        longHandled = false
                        return@onKeyEvent true
                    }
                    return@onKeyEvent false
                }
                val repeat = ev.nativeKeyEvent.repeatCount
                val up = if (settings.invertZapping) 1 else -1
                when (code) {
                    NativeKeyEvent.KEYCODE_DPAD_UP -> { zap(up); true }
                    NativeKeyEvent.KEYCODE_DPAD_DOWN -> { zap(-up); true }
                    NativeKeyEvent.KEYCODE_CHANNEL_UP -> { zap(1); true }
                    NativeKeyEvent.KEYCODE_CHANNEL_DOWN -> { zap(-1); true }
                    keyList -> { showList = true; true }
                    keyQuality -> { if (qualities.size > 1) showQuality = true else poke(); true }
                    NativeKeyEvent.KEYCODE_DPAD_CENTER, NativeKeyEvent.KEYCODE_ENTER -> {
                        if (repeat > 0 && !longHandled) { longHandled = true; model.toggleFavorite(channel); poke() }
                        true
                    }
                    NativeKeyEvent.KEYCODE_MENU, NativeKeyEvent.KEYCODE_BOOKMARK -> { model.toggleFavorite(channel); poke(); true }
                    NativeKeyEvent.KEYCODE_INFO, NativeKeyEvent.KEYCODE_GUIDE -> { showList = true; true }
                    NativeKeyEvent.KEYCODE_LAST_CHANNEL -> { skips = 0; model.playPrevious(); poke(); true }
                    in NativeKeyEvent.KEYCODE_0..NativeKeyEvent.KEYCODE_9 -> {
                        if (digits.length < 5) digits += (code - NativeKeyEvent.KEYCODE_0).toString(); true
                    }
                    else -> false
                }
            }
            .focusable(),
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    isFocusable = false
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    setKeepContentOnPlayerReset(false)
                    this.player = player
                    keepScreenOn = true
                }
            },
            update = {
                it.resizeMode = when (settings.scale) {
                    ScaleMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    ScaleMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    ScaleMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (buffering && error == null) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Spinner(accent)
                Spacer(Modifier.height(12.dp))
                Text(t.tuning(channel.name), color = Color.White, fontSize = 16.sp)
            }
        }

        error?.let { msg ->
            Column(
                Modifier.align(Alignment.Center).background(Color(0xE6151926), RoundedCornerShape(20.dp)).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("📡", fontSize = 40.sp)
                Spacer(Modifier.height(8.dp))
                Text(t.unavailable(channel.name), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(msg, color = C.dim, fontSize = 14.sp)
                Spacer(Modifier.height(10.dp))
                Text(
                    if (settings.autoSkipBroken && skips < 8) t.skipping else t.useUpDown,
                    color = accent, fontSize = 14.sp,
                )
            }
        }

        if (digits.isNotEmpty()) {
            Text(
                digits, color = Color.White, fontSize = 48.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopEnd).padding(40.dp)
                    .background(Color(0xCC000000), RoundedCornerShape(16.dp)).padding(horizontal = 24.dp, vertical = 8.dp),
            )
        }

        AnimatedVisibility(
            visible = showInfo && !panelOpen, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) { InfoBar(model, channel, session.playlist.title, session.index, session.playlist.channels.size, playingHeight, qualities.size > 1,
                status = when { error != null -> LiveStatus.OFFLINE; buffering -> LiveStatus.CONNECTING; else -> LiveStatus.LIVE }) }

        AnimatedVisibility(
            visible = showQuality, enter = slideInHorizontally { it } + fadeIn(), exit = slideOutHorizontally { it } + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            QualityPanel(qualities, pickedHeight, open = showQuality, onClose = { showQuality = false }) { opt ->
                pickedHeight = opt?.height ?: 0
                player.trackSelectionParameters = if (opt == null) {
                    qualityParams(player.trackSelectionParameters.buildUpon().clearOverridesOfType(MC.TRACK_TYPE_VIDEO).build(), settings.quality)
                } else {
                    player.trackSelectionParameters.buildUpon()
                        .setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
                        .setOverrideForType(TrackSelectionOverride(opt.group, opt.trackIndex))
                        .build()
                }
                showQuality = false; poke()
            }
        }

        AnimatedVisibility(
            visible = showList, enter = slideInHorizontally { -it } + fadeIn(), exit = slideOutHorizontally { -it } + fadeOut(),
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            ChannelListPanel(model, session.playlist, session.index, open = showList, onClose = { showList = false }) { i -> skips = 0; model.jumpTo(i); showList = false; poke() }
        }
    }
}

@Composable
private fun InfoBar(model: AppModel, c: Channel, listTitle: String, index: Int, total: Int, height: Int, canPickQuality: Boolean, status: LiveStatus) {
    val accent = LocalAccent.current
    val t = LocalStrings.current
    Box(
        Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xF0000000))))
            .padding(start = 48.dp, end = 48.dp, top = 60.dp, bottom = 36.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ChannelLogo(c, Modifier.size(width = 160.dp, height = 90.dp).clip(RoundedCornerShape(14.dp)), textSize = 28)
            Spacer(Modifier.width(24.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    model.library.numbers[c.key]?.let {
                        Text("$it", color = accent, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(14.dp))
                    }
                    Text(c.name, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (model.isFavorite(c)) { Spacer(Modifier.width(10.dp)); Text("★", color = C.gold, fontSize = 24.sp) }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pill("${Countries.flag(c.country)}  ${t.country(c.country)}")
                    c.categories.take(3).forEach { Pill(t.category(it)) }
                    if (height > 0) Pill(heightLabel(height), accent.copy(alpha = 0.45f))
                    LiveBadge(status)
                }
                NowNext(model, c)
            }
            Column(horizontalAlignment = Alignment.End) {
                if (model.settings.showClock) Clock(22)
                Text(listTitle, color = C.dim, fontSize = 13.sp, maxLines = 1)
                Text("${index + 1} / $total", color = C.text, fontSize = 15.sp)
                Spacer(Modifier.height(10.dp))
                Text(t.playerHints + "   " + t.prevHint + if (canPickQuality) (if (t.rtl) "   ◀ " else "   ▶ ") + t.qualityMenu else "", color = C.faint, fontSize = 12.sp)
            }
        }
    }
}

@kotlin.OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ChannelListPanel(model: AppModel, playlist: Playlist, current: Int, open: Boolean, onClose: () -> Unit, onPick: (Int) -> Unit) {
    val t = LocalStrings.current
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (current - 4).coerceAtLeast(0))
    val minute = com.prism.tv.ui.rememberMinuteTick()
    val fr = remember { FocusRequester() }
    var inside by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        repeat(25) { delay(60); if (inside) return@LaunchedEffect; runCatching { fr.requestFocus() } }
    }
    Column(
        Modifier.width(420.dp).fillMaxHeight()
            .focusProperties { exit = { if (open) FocusRequester.Cancel else FocusRequester.Default } }
            .onFocusChanged { inside = it.hasFocus }
            .focusGroup()
            .onPreviewKeyEvent {
                val k = it.key.nativeKeyCode
                if (k == NativeKeyEvent.KEYCODE_BACK) {
                    if (it.type == KeyEventType.KeyUp) onClose()
                    true
                } else if (k == NativeKeyEvent.KEYCODE_DPAD_RIGHT || k == NativeKeyEvent.KEYCODE_DPAD_LEFT) {
                    if (it.type == KeyEventType.KeyDown) onClose()
                    true
                } else false
            }
            .background(Brush.horizontalGradient(listOf(Color(0xF50B0D14), Color(0xD90B0D14))))
            .padding(top = 28.dp),
    ) {
        Text(playlist.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 24.dp))
        Text(t.channels(playlist.channels.size), color = C.dim, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
        LazyColumn(state = state, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            itemsIndexed(playlist.channels, key = { _, c -> c.key }) { i, c ->
                FocusRow(
                    onClick = { onPick(i) },
                    onLongClick = { model.toggleFavorite(c) },
                    selected = i == current,
                    modifier = Modifier.fillMaxWidth().then(if (i == current) Modifier.focusRequester(fr) else Modifier),
                ) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}", fontSize = 12.sp, modifier = Modifier.width(36.dp))
                        ChannelLogo(c, Modifier.size(width = 64.dp, height = 36.dp).clip(RoundedCornerShape(6.dp)), textSize = 12)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.name, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val now = remember(model.epgTick, c.key, minute) { model.epg.now(c).first }
                            if (now != null) Text(now.title, fontSize = 11.sp, color = C.dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (model.isFavorite(c)) Text("★", color = C.gold, fontSize = 14.sp)
                        if (c.key in model.broken) Text("  ⚠", color = C.danger, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun Spinner(color: Color) {
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "spin")
    val angle by t.animateFloat(
        0f, 360f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(900, easing = androidx.compose.animation.core.LinearEasing)),
        label = "a",
    )
    androidx.compose.foundation.Canvas(Modifier.size(48.dp)) {
        drawArc(
            color = color, startAngle = angle, sweepAngle = 270f, useCenter = false,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
        )
    }
}

private fun friendlyError(e: PlaybackException, t: Strings): String = when (e.errorCode) {
    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> t.errRefused
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> t.errNetwork
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
    PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED -> t.errFormat
    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED -> t.errDecode
    else -> t.errOther
}

// ---------------------------------------------------------------- Video quality

/** One selectable video rendition of the current stream. */
class VideoOption(val height: Int, val bitrate: Int, val group: TrackGroup, val trackIndex: Int)

private fun videoOptions(tracks: Tracks): List<VideoOption> {
    val out = ArrayList<VideoOption>()
    for (g in tracks.groups) {
        if (g.type != MC.TRACK_TYPE_VIDEO) continue
        for (i in 0 until g.length) {
            if (!g.isTrackSupported(i)) continue
            val f = g.getTrackFormat(i)
            if (f.height > 0) out += VideoOption(f.height, f.bitrate, g.mediaTrackGroup, i)
        }
    }
    // one entry per resolution, best bitrate first
    return out.sortedWith(compareByDescending<VideoOption> { it.height }.thenByDescending { it.bitrate }).distinctBy { it.height }
}

fun heightLabel(h: Int) = when {
    h >= 2000 -> "4K"
    h >= 1400 -> "1440p"
    h >= 1000 -> "1080p HD"
    h >= 700 -> "720p HD"
    else -> "${h}p"
}

@OptIn(UnstableApi::class)
private fun qualityParams(p: TrackSelectionParameters, q: VideoQuality): TrackSelectionParameters = p.buildUpon().apply {
    when (q) {
        VideoQuality.AUTO -> setForceHighestSupportedBitrate(false).setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
        VideoQuality.BEST -> setForceHighestSupportedBitrate(false).setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
        VideoQuality.SAVER -> setForceHighestSupportedBitrate(false).setMaxVideoSize(1280, 720)
    }
}.build()

@kotlin.OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun QualityPanel(options: List<VideoOption>, picked: Int, open: Boolean, onClose: () -> Unit, onPick: (VideoOption?) -> Unit) {
    val t = LocalStrings.current
    val fr = remember { FocusRequester() }
    var inside by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        repeat(25) { delay(60); if (inside) return@LaunchedEffect; runCatching { fr.requestFocus() } }
    }
    val closeKey = if (t.rtl) NativeKeyEvent.KEYCODE_DPAD_RIGHT else NativeKeyEvent.KEYCODE_DPAD_LEFT
    Column(
        Modifier.width(320.dp).fillMaxHeight()
            .focusProperties { exit = { if (open) FocusRequester.Cancel else FocusRequester.Default } }
            .onFocusChanged { inside = it.hasFocus }
            .focusGroup()
            .onPreviewKeyEvent {
                val k = it.key.nativeKeyCode
                when (k) {
                    NativeKeyEvent.KEYCODE_BACK -> { if (it.type == KeyEventType.KeyUp) onClose(); true }
                    NativeKeyEvent.KEYCODE_DPAD_LEFT, NativeKeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (it.type == KeyEventType.KeyDown && k == closeKey) onClose(); true
                    }
                    else -> false
                }
            }
            .background(Brush.horizontalGradient(listOf(Color(0xD9000000), Color(0xF5000000))))
            .padding(top = 40.dp, start = 16.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(t.qualityMenu, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp, bottom = 12.dp))
        val entries: List<VideoOption?> = listOf<VideoOption?>(null) + options
        entries.forEachIndexed { i, o ->
            val selected = (o?.height ?: 0) == picked
            FocusRow(
                onClick = { onPick(o) },
                selected = selected,
                modifier = Modifier.fillMaxWidth().then(if (selected || (i == 0 && entries.none { (it?.height ?: 0) == picked })) Modifier.focusRequester(fr) else Modifier),
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (o == null) t.qualityAuto else heightLabel(o.height), fontSize = 17.sp, modifier = Modifier.weight(1f))
                    if (o != null && o.bitrate > 0) Text("${o.bitrate / 1_000_000.0}".take(4) + " Mb/s", fontSize = 12.sp, color = C.dim)
                    if (selected) Text("  ✓", fontSize = 16.sp)
                }
            }
        }
    }
}

enum class LiveStatus { LIVE, CONNECTING, OFFLINE }

/** Solid red pulsing badge while playing, amber while connecting, grey when the stream is down. */
@Composable
private fun LiveBadge(status: LiveStatus) {
    val t = LocalStrings.current
    val (bg, label) = when (status) {
        LiveStatus.LIVE -> Color(0xFFFF1424) to t.live
        LiveStatus.CONNECTING -> Color(0xFFF59E0B) to t.liveConnecting
        LiveStatus.OFFLINE -> Color(0xFF5B5F6B) to t.liveOffline
    }
    val pulse = androidx.compose.animation.core.rememberInfiniteTransition(label = "live")
    val a by pulse.animateFloat(
        1f, 0.25f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(700), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "dot",
    )
    Row(
        Modifier.background(bg, RoundedCornerShape(6.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.layout.Box(
            Modifier.size(8.dp).background(Color.White.copy(alpha = if (status == LiveStatus.LIVE) a else 0.9f), androidx.compose.foundation.shape.CircleShape),
        )
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = t.spacing(1f))
    }
}


// ---------------------------------------------------------------- TV guide (now / next)

@Composable
fun rememberMinuteTick(): Long {
    var m by remember { mutableStateOf(System.currentTimeMillis() / 60_000) }
    LaunchedEffect(Unit) { while (true) { delay(60_000 - System.currentTimeMillis() % 60_000); m = System.currentTimeMillis() / 60_000 } }
    return m
}

@Composable
private fun NowNext(model: AppModel, c: Channel) {
    if (!model.settings.showGuide) return
    val t = LocalStrings.current
    val accent = LocalAccent.current
    val minute = rememberMinuteTick()
    val (now, next) = remember(model.epgTick, c.key, minute) { model.epg.now(c) }
    if (now == null && next == null) return
    val fmt = remember { java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()) }
    Spacer(Modifier.height(12.dp))
    if (now != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t.epgNow.uppercase(), color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(10.dp))
            Text(now.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.width(10.dp))
            Text("${fmt.format(now.start)} – ${fmt.format(now.stop)}", color = C.dim, fontSize = 13.sp)
        }
        val frac = ((System.currentTimeMillis() - now.start).toFloat() / (now.stop - now.start)).coerceIn(0f, 1f)
        Box(Modifier.padding(top = 6.dp).width(420.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.18f))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(frac).background(accent))
        }
    }
    if (next != null) {
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t.epgNext.uppercase(), color = C.faint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(10.dp))
            Text("${fmt.format(next.start)}  ${next.title}", color = C.dim, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
