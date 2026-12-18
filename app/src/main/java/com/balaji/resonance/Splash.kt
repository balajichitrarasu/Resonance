package com.balaji.resonance

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

object Boot {
    var splashDone = false
}

@Composable
fun SplashOverlay(onFinished: () -> Unit) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        p.animateTo(1f, tween(1150, easing = FastOutSlowInEasing))
        delay(320)
        onFinished()
    }
    val heights = remember { floatArrayOf(0.38f, 0.72f, 1f, 0.72f, 0.38f) }
    Box(
        Modifier.fillMaxSize().background(Pal.Bg).pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(120.dp)) {
                val n = heights.size
                val bw = size.width * 0.12f
                val gap = (size.width - n * bw) / (n - 1)
                for (i in 0 until n) {
                    val local = (p.value * 1.7f - i * 0.15f).coerceIn(0f, 1f)
                    val eased = 1f - (1f - local) * (1f - local) * (1f - local)
                    val h = size.height * heights[i] * eased
                    drawRoundRect(
                        brush = Brush.verticalGradient(Pal.Grad),
                        topLeft = Offset(i * (bw + gap), (size.height - h) / 2f),
                        size = Size(bw, h),
                        cornerRadius = CornerRadius(bw / 2f)
                    )
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(
                "Resonance",
                style = TextStyle(
                    brush = Brush.linearGradient(listOf(Pal.Text, Pal.Accent, Pal.Accent2)),
                    fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp
                ),
                modifier = Modifier.graphicsLayer {
                    val a = ((p.value - 0.45f) * 2f).coerceIn(0f, 1f)
                    alpha = a
                    translationY = (1f - a) * 24f
                }
            )
            Text(
                "Your Music. Your Videos. Your Experience.", color = Pal.Muted, fontSize = 12.sp,
                modifier = Modifier.graphicsLayer { alpha = ((p.value - 0.65f) * 3f).coerceIn(0f, 1f) }
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Developed by Lawlite \uD83E\uDD0D", color = Pal.Muted, fontSize = 12.sp, letterSpacing = 2.sp,
                modifier = Modifier.graphicsLayer { alpha = ((p.value - 0.7f) * 3f).coerceIn(0f, 1f) }
            )
        }
    }
}
