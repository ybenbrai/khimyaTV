package com.prism.tv.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.prism.tv.R
import kotlinx.coroutines.launch

/** Animated launch screen: the K mark springs in over a pulsing red glow, the name tracks in. */
@Composable
fun SplashScreen(message: String) {
    val red = LocalAccent.current
    val t = LocalStrings.current
    val logoScale = remember { Animatable(0.55f) }
    val logoAlpha = remember { Animatable(0f) }
    val textIn = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { logoAlpha.animateTo(1f, tween(450)) }
        launch { logoScale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 220f)) }
        launch { kotlinx.coroutines.delay(350); textIn.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    }
    val inf = rememberInfiniteTransition(label = "splash")
    val glow by inf.animateFloat(0.35f, 0.75f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "glow")
    val sweep by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "sweep")
    val ripple by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "ripple")

    Box(Modifier.fillMaxSize().background(C.bg), contentAlignment = Alignment.Center) {
        // pulsing red glow
        Box(
            Modifier.size(620.dp).alpha(glow)
                .background(Brush.radialGradient(listOf(red.copy(alpha = 0.55f), red.copy(alpha = 0.12f), Color.Transparent))),
        )
        // expanding red rings behind the logo
        Canvas(Modifier.size(520.dp).padding(bottom = 130.dp)) {
            for (k in 0..1) {
                val p = (ripple + k * 0.5f) % 1f
                drawCircle(
                    red.copy(alpha = (1f - p) * 0.45f), radius = size.minDimension * (0.12f + 0.38f * p),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = (2f + 6f * (1f - p)) * density),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painterResource(R.drawable.ic_mark), contentDescription = null,
                modifier = Modifier.size(190.dp).scale(logoScale.value).alpha(logoAlpha.value),
            )
            Spacer(Modifier.height(6.dp))
            // brand name stays Latin and left-to-right in every language
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.alpha(textIn.value)) {
                Text(
                    "KHIMYA", color = Color.White, fontSize = 56.sp, fontWeight = FontWeight.Black,
                    letterSpacing = (4 + 22 * (1 - textIn.value)).sp,
                )
                Spacer(Modifier.width(14.dp))
                Text(
                    "TV", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black,
                    modifier = Modifier.background(red, RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 2.dp),
                )
            }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                t.tagline, color = C.dim, fontSize = 15.sp, letterSpacing = t.spacing(4f),
                modifier = Modifier.alpha(textIn.value),
            )
            Spacer(Modifier.height(56.dp))
            // indeterminate red loading line
            Canvas(Modifier.size(width = 280.dp, height = 4.dp).alpha(textIn.value)) {
                val r = CornerRadius(size.height / 2)
                drawRoundRect(Color.White.copy(alpha = 0.10f), cornerRadius = r)
                val segW = size.width * 0.32f
                val x = -segW + (size.width + segW) * sweep
                drawRoundRect(
                    Brush.horizontalGradient(listOf(Color.Transparent, red, Color.Transparent), startX = x, endX = x + segW),
                    topLeft = Offset(x.coerceAtLeast(0f), 0f),
                    size = Size((segW - (0f - x).coerceAtLeast(0f)).coerceAtMost(size.width - x.coerceAtLeast(0f)).coerceAtLeast(0f), size.height),
                    cornerRadius = r,
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(message, color = C.faint, fontSize = 13.sp, modifier = Modifier.alpha(textIn.value))
        }
    }
}
