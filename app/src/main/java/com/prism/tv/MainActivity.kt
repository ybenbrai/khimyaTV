package com.prism.tv

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme
import coil.Coil
import coil.ImageLoader
import coil.decode.SvgDecoder
import com.prism.tv.ui.C
import com.prism.tv.ui.HomeScreen
import com.prism.tv.ui.LocalAccent
import com.prism.tv.ui.PlayerScreen
import com.prism.tv.ui.SplashScreen
import kotlinx.coroutines.delay

@kotlin.OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
class MainActivity : ComponentActivity() {
    private val model: AppModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        Coil.setImageLoader(
            ImageLoader.Builder(this)
                .okHttpClient(model.repo.http)
                .components { add(SvgDecoder.Factory()) }
                .crossfade(true)
                .respectCacheHeaders(false)
                .build(),
        )

        if (model.settings.startupSound && model.settings.splash != com.prism.tv.data.SplashStyle.OFF && savedInstanceState == null) {
            runCatching {
                android.media.MediaPlayer.create(this, R.raw.khimya_intro)?.apply {
                    setVolume(0.7f, 0.7f)
                    setOnCompletionListener { it.release() }
                    start()
                }
            }
        }

        setContent {
            val st = model.settings
            C.apply(st.theme)
            val accent = Color(st.theme.accent)
            val strings = com.prism.tv.ui.stringsFor(st.appLang)
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = accent, background = C.bg, surface = C.surface, onSurface = C.text, onBackground = C.text,
                ),
            ) {
                // TVs report ~960x540dp; scale the UI so the layout gets a bigger canvas (Interface size setting).
                val d = LocalDensity.current
                val scaled = Density(d.density * st.uiScale.factor, d.fontScale)
                CompositionLocalProvider(
                    LocalAccent provides accent,
                    LocalDensity provides scaled,
                    com.prism.tv.ui.LocalStrings provides strings,
                    androidx.compose.ui.platform.LocalLayoutDirection provides
                        if (strings.rtl) androidx.compose.ui.unit.LayoutDirection.Rtl else androidx.compose.ui.unit.LayoutDirection.Ltr,
                    androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides com.prism.tv.ui.scrollSpec(st.scrollStyle),
                ) {
                    Box(Modifier.fillMaxSize().background(C.bg)) {
                        HomeScreen(model)
                        if (model.session != null) PlayerScreen(model)
                        // Splash stays up for its minimum time and until the first channel list is ready.
                        var minTimeDone by remember { mutableStateOf(st.splash.ms == 0L) }
                        LaunchedEffect(Unit) { delay(st.splash.ms); minTimeDone = true }
                        // Sleep timer
                        LaunchedEffect(model.sleepAt) {
                            val at = model.sleepAt ?: return@LaunchedEffect
                            delay((at - System.currentTimeMillis()).coerceAtLeast(0))
                            model.onSleepTimerFired()
                        }
                        AnimatedVisibility(
                            visible = !minTimeDone || (st.splash.ms > 0 && model.loading && model.raw.isEmpty()),
                            enter = fadeIn(), exit = fadeOut(androidx.compose.animation.core.tween(600)),
                        ) { SplashScreen(model.loadMessage) }
                        Toast(model)
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Stop streaming when the user leaves the app (Home button etc.).
        model.closePlayer()
    }
}

@androidx.compose.runtime.Composable
private fun Toast(model: AppModel) {
    var shown by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(model.toast) {
        val t = model.toast ?: return@LaunchedEffect
        shown = t
        delay(2600)
        shown = null
        if (model.toast == t) model.toast = null
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(shown != null, enter = fadeIn() + slideInVertically { it }, exit = fadeOut() + slideOutVertically { it }) {
            Text(
                shown ?: "", color = Color.White, fontSize = 15.sp,
                modifier = Modifier.padding(bottom = 40.dp)
                    .background(Color(0xEE222842), RoundedCornerShape(50))
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            )
        }
    }
}
