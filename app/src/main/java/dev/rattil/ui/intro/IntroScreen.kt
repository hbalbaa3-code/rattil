package dev.rattil.ui.intro

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.rattil.R
import dev.rattil.data.MushafData
import dev.rattil.ui.MushafGlyphs
import dev.rattil.ui.PrimaryButton
import dev.rattil.ui.QuranLineView
import dev.rattil.ui.QuranLines
import dev.rattil.ui.paperGrain
import dev.rattil.ui.rememberGrain
import dev.rattil.ui.theme.LocalPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput

/**
 * The first launch, once: the name «وَرَتِّلِ» is written in from the right as a pen would,
 * then its verse appears, then one line on what Rattil is. Both are drawn from page 574 of the
 * Mushaf, which ships inside the app. E-Ink shows it all at once.
 */
@Composable
fun IntroScreen(mushaf: MushafData, onBegin: () -> Unit) {
    val p = LocalPalette.current
    val write = remember { Animatable(if (p.eink) 1f else 0f) }
    val verse = remember { Animatable(if (p.eink) 1f else 0f) }
    val rest = remember { Animatable(if (p.eink) 1f else 0f) }
    // The way in is there from the first stroke: no one waits for the words to finish.
    val button = remember { Animatable(if (p.eink) 1f else 0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        if (p.eink) return@LaunchedEffect
        launch { button.animateTo(1f, tween(700, delayMillis = 450, easing = FastOutSlowInEasing)) }
        delay(450)
        write.animateTo(1f, tween(1700, easing = LinearOutSlowInEasing))
        delay(250)
        verse.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
        delay(350)
        rest.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
    }
    val arabic = LocalConfiguration.current.locales[0]?.language == "ar"
    val grain = if (p.grain) rememberGrain() else null

    Box(
        Modifier
            .fillMaxSize()
            .paperGrain(grain)
            .statusBarsPadding()
            .navigationBarsPadding()
            // A tap anywhere shows it all at once.
            .pointerInput(Unit) {
                detectTapGestures {
                    scope.launch {
                        write.snapTo(1f)
                        verse.snapTo(1f)
                        rest.snapTo(1f)
                        button.snapTo(1f)
                    }
                }
            }
            .testTag("intro"),
    ) {
        Column(
            Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            MushafGlyphs(
                mushaf = mushaf,
                page = QuranLines.wordmark.page,
                glyphs = QuranLines.wordmark.glyphs,
                color = p.ink,
                textSize = 112.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    // Written right to left: the ink appears from the right edge.
                    .drawWithContent {
                        clipRect(left = size.width * (1f - write.value)) { this@drawWithContent.drawContent() }
                    },
            )
            Spacer(Modifier.height(18.dp))
            Column(
                Modifier.graphicsLayer {
                    alpha = verse.value
                    translationY = (1f - verse.value) * 10.dp.toPx()
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                QuranLineView(mushaf, QuranLines.seal, p.ink, Modifier.fillMaxWidth().height(54.dp), textSize = 32.dp)
                Text(
                    stringResource(R.string.quran_ref, if (arabic) QuranLines.seal.surahAr else QuranLines.seal.surahEn, QuranLines.seal.ayah),
                    style = MaterialTheme.typography.bodySmall,
                    color = p.muted,
                )
            }
            Spacer(Modifier.height(40.dp))
            Text(
                stringResource(R.string.intro_line),
                style = MaterialTheme.typography.titleMedium,
                color = p.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer { alpha = rest.value },
            )
        }
        PrimaryButton(
            stringResource(R.string.intro_begin),
            onClick = onBegin,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 24.dp)
                .graphicsLayer { alpha = button.value }
                .testTag("intro-begin"),
        )
    }
}
