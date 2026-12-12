package com.prism.tv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.prism.tv.data.Channel
import com.prism.tv.data.Countries

/** Current palette; switched at runtime by the Theme setting. */
object C {
    var bg by mutableStateOf(Color(0xFF050506))
    var surface by mutableStateOf(Color(0xFF141416))
    var surfaceHi by mutableStateOf(Color(0xFF26262A))
    var accentHue = 352f
    fun apply(t: com.prism.tv.data.Theme) {
        bg = Color(t.bg); surface = Color(t.surface); surfaceHi = Color(t.surfaceHi)
        val hsv = FloatArray(3); android.graphics.Color.colorToHSV(t.accent.toInt(), hsv); accentHue = hsv[0]
    }
    val text = Color(0xFFF5F5F7)
    val dim = Color(0xFFA1A1AA)
    val faint = Color(0xFF63636B)
    val danger = Color(0xFFFF5C6C)
    val gold = Color(0xFFFFC94D)
}

val LocalAccent = compositionLocalOf { Color(0xFFE8132F) }

/** Deterministic, pleasant dark gradient per channel so cards without logos still look distinct. */
fun channelBrush(name: String): Brush {
    val r = (name.hashCode().toUInt() % 1000u).toFloat() / 1000f
    val a = Color.hsv((C.accentHue - 8f + r * 16f + 360f) % 360f, 0.35f + r * 0.35f, 0.16f + r * 0.14f)
    val b = Color.hsv(0f, 0f, 0.06f + r * 0.04f)
    return Brush.linearGradient(listOf(a, b))
}

fun initials(name: String): String =
    name.split(' ', '-', '_').filter { it.isNotEmpty() && it[0].isLetterOrDigit() }
        .take(2).joinToString("") { it.take(1).uppercase() }.ifEmpty { "TV" }

@Composable
fun ChannelLogo(channel: Channel, modifier: Modifier = Modifier, textSize: Int = 26) {
    var loaded by remember(channel.logo) { mutableStateOf(false) }
    BoxWithConstraints(modifier.background(channelBrush(channel.name)), contentAlignment = Alignment.Center) {
        val pad = (maxHeight * 0.12f).coerceIn(2.dp, 14.dp)
        if (!loaded) {
            Text(initials(channel.name), color = Color.White.copy(alpha = 0.85f), fontSize = textSize.sp, fontWeight = FontWeight.Bold)
        }
        if (channel.logo != null) {
            AsyncImage(
                model = channel.logo,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                onSuccess = { loaded = true },
                modifier = Modifier.fillMaxSize().padding(pad),
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun ChannelCard(
    channel: Channel,
    number: Int?,
    favorite: Boolean,
    showFlag: Boolean,
    restoreFocus: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onFocused: () -> Unit = {},
    onRestored: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccent.current
    val fr = remember { FocusRequester() }
    if (restoreFocus) LaunchedEffect(Unit) {
        withFrameNanos { }
        if (runCatching { fr.requestFocus() }.isSuccess) onRestored()
    }
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.focusRequester(fr).onFocusChanged { if (it.isFocused) onFocused() },
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(14.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = C.surface, focusedContainerColor = C.surfaceHi,
            contentColor = C.text, focusedContentColor = Color.White,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.07f),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(BorderStroke(3.dp, accent), shape = RoundedCornerShape(14.dp)),
        ),
    ) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
                ChannelLogo(channel, Modifier.fillMaxSize())
                if (number != null) {
                    Text(
                        number.toString(), fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
                if (favorite) {
                    Text("★", color = C.gold, fontSize = 16.sp, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp))
                }
                if (channel.quality != null) {
                    Text(
                        channel.quality.uppercase(), fontSize = 9.sp, color = Color.White,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp),
                    )
                }
            }
            Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (showFlag) { Text(Countries.flag(channel.country), fontSize = 13.sp); Spacer(Modifier.width(6.dp)) }
                Text(channel.name, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            }
        }
    }
}

/** A generic focusable row/pill. */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun FocusRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onFocused: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    radius: Dp = 12.dp,
    content: @Composable () -> Unit,
) {
    val accent = LocalAccent.current
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.onFocusChanged { if (it.isFocused) onFocused() },
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(radius)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) accent.copy(alpha = 0.18f) else Color.Transparent,
            focusedContainerColor = accent,
            contentColor = if (selected) Color.White else C.dim,
            focusedContentColor = Color.White,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
    ) { content() }
}

@Composable
fun SectionTitle(text: String, sub: String? = null, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        Text(text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = C.text)
        if (sub != null) {
            Spacer(Modifier.width(10.dp))
            Text(sub, fontSize = 13.sp, color = C.faint, modifier = Modifier.padding(bottom = 2.dp))
        }
    }
}

@Composable
fun Pill(text: String, color: Color = C.surfaceHi, textColor: Color = C.text) {
    Text(
        text, fontSize = 12.sp, color = textColor,
        modifier = Modifier.background(color, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

@Composable
fun EmptyState(emoji: String, title: String, body: String) {
    Column(
        Modifier.fillMaxSize().padding(48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(emoji, fontSize = 48.sp)
        Spacer(Modifier.height(12.dp))
        Text(title, fontSize = 20.sp, color = C.text, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(body, fontSize = 14.sp, color = C.dim, textAlign = TextAlign.Center)
    }
}

@Composable
fun Dot(color: Color, size: Dp = 8.dp) = Box(Modifier.size(size).background(color, CircleShape))

/**
 * How lazy lists scroll to the focused item. CLASSIC keeps the list still until the focus
 * reaches an edge (with a small margin so the next item peeks in); CENTER keeps the focused
 * item about a third of the way down, like Android TV's default.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun scrollSpec(style: com.prism.tv.data.ScrollStyle): androidx.compose.foundation.gestures.BringIntoViewSpec =
    object : androidx.compose.foundation.gestures.BringIntoViewSpec {
        override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
            if (style == com.prism.tv.data.ScrollStyle.CENTER) {
                val target = containerSize * 0.3f - size / 2f
                return offset - target.coerceAtLeast(0f)
            }
            val margin = (containerSize * 0.06f).coerceAtMost(size * 0.5f)
            val leading = offset - margin
            val trailing = offset + size + margin
            return when {
                leading >= 0f && trailing <= containerSize -> 0f
                size + 2 * margin > containerSize -> offset
                leading < 0f -> leading
                else -> trailing - containerSize
            }
        }
    }
