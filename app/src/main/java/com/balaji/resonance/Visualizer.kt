package com.balaji.resonance

import android.Manifest
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Shared audio-analysis state. Real data from android.media.audiofx.Visualizer, or a simulation. */
object VisFx {
    const val N = 64
    val bands = FloatArray(N)
    val peaks = FloatArray(N)
    val wave = FloatArray(128)
    var frame by mutableIntStateOf(0)
    var time = 0f
    var live by mutableStateOf(false)
        private set

    @Volatile var sens = 1f
    @Volatile var smooth = 0.5f
    private var viz: Visualizer? = null

    fun start(session: Int): Boolean {
        stop()
        if (session <= 0) return false
        return try {
            val v = Visualizer(session)
            v.setCaptureSize(min(1024, Visualizer.getCaptureSizeRange()[1]))
            v.setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                override fun onWaveFormDataCapture(visualizer: Visualizer?, waveform: ByteArray?, samplingRate: Int) {
                    if (waveform != null) processWave(waveform)
                }

                override fun onFftDataCapture(visualizer: Visualizer?, fft: ByteArray?, samplingRate: Int) {
                    if (fft != null) processFft(fft)
                }
            }, Visualizer.getMaxCaptureRate() / 2, true, true)
            v.setEnabled(true)
            viz = v
            live = true
            true
        } catch (e: Exception) {
            viz = null
            live = false
            false
        }
    }

    fun stop() {
        try {
            viz?.setEnabled(false)
            viz?.release()
        } catch (_: Exception) {
        }
        viz = null
        live = false
    }

    private fun processFft(fft: ByteArray) {
        val n = fft.size / 2
        if (n < 4) return
        val decay = 0.5f + 0.45f * smooth
        for (b in 0 until N) {
            val lo = Math.pow((n - 1).toDouble(), b.toDouble() / N).toInt().coerceAtLeast(1)
            val hi = Math.pow((n - 1).toDouble(), (b + 1).toDouble() / N).toInt().coerceAtLeast(lo + 1).coerceAtMost(n)
            var m = 0f
            for (k in lo until hi) {
                val re = fft[2 * k].toInt()
                val im = fft[2 * k + 1].toInt()
                m = max(m, sqrt((re * re + im * im).toFloat()))
            }
            val v = (ln(1f + m * sens * 0.35f) / ln(1f + 181f * 0.35f)).coerceIn(0f, 1f)
            bands[b] = if (v > bands[b]) v else bands[b] * decay
        }
    }

    private fun processWave(w: ByteArray) {
        for (i in wave.indices) {
            val idx = i * w.size / wave.size
            wave[i] = (((w[idx].toInt() and 0xFF) - 128) / 128f * sens).coerceIn(-1f, 1f)
        }
    }

    fun simulate(t: Float, playing: Boolean) {
        val decay = 0.5f + 0.45f * smooth
        for (b in 0 until N) {
            val target = if (playing) {
                val x = b / N.toFloat()
                val beat = 0.5f + 0.5f * sin(t * 6.2f)
                val v = (0.55f + 0.45f * sin(t * (1.3f + x * 5f) + b * 0.7f)) * (1f - 0.65f * x) * (0.55f + 0.45f * beat)
                (v * sens * 0.9f).coerceIn(0f, 1f)
            } else 0f
            bands[b] = if (target > bands[b]) target else bands[b] * decay
        }
        for (i in wave.indices) {
            wave[i] = if (playing) (sin(t * 7f + i * 0.22f) * 0.5f + sin(t * 3f + i * 0.07f) * 0.35f) * sens.coerceAtMost(1.5f) else 0f
        }
    }

    fun tickPeaks() {
        for (i in 0 until N) peaks[i] = max(peaks[i] - 0.012f, bands[i])
    }

    fun energy(): Float {
        var s = 0f
        for (i in 0 until 12) s += bands[i]
        return s / 12f
    }
}

class ParticleSys(val n: Int = 110) {
    val x = FloatArray(n)
    val y = FloatArray(n)
    val vx = FloatArray(n)
    val vy = FloatArray(n)
    val life = FloatArray(n)

    fun update(dt: Float, energy: Float) {
        for (i in 0 until n) {
            if (life[i] <= 0f) {
                if (energy > 0.12f && Random.nextFloat() < 0.35f + energy) {
                    val a = Random.nextFloat() * (2f * PI.toFloat())
                    val s = (0.12f + Random.nextFloat() * 0.5f) * (0.5f + energy * 1.6f)
                    x[i] = 0.5f; y[i] = 0.5f
                    vx[i] = cos(a) * s; vy[i] = sin(a) * s
                    life[i] = 0.8f + Random.nextFloat() * 0.9f
                }
            } else {
                x[i] += vx[i] * dt
                y[i] += vy[i] * dt
                life[i] -= dt
            }
        }
    }
}

private val vizStyleNames = listOf("Spectrum", "Waveform", "Circular", "Bars", "Particles", "Neon", "Minimal")
private val vizPaletteNames = listOf("Theme", "Neon", "Sunset", "Ocean", "Mint", "Mono")
private val vizBgNames = listOf("Theme", "Black", "Artwork", "Gradient")

private fun vizColors(i: Int): List<Color> = when (i) {
    1 -> listOf(Color(0xFF00F5FF), Color(0xFFFF00E5))
    2 -> listOf(Color(0xFFFF9A44), Color(0xFFFC6076))
    3 -> listOf(Color(0xFF00C6FF), Color(0xFF0072FF))
    4 -> listOf(Color(0xFF38EF7D), Color(0xFF11998E))
    5 -> listOf(Color(0xFFFFFFFF), Color(0xFF9AA4B2))
    else -> listOf(Pal.Accent, Pal.Accent2)
}

// ------------------------------------------------------------------ renderers
private fun DrawScope.drawSpectrum(c: List<Color>, k: Float) {
    val n = VisFx.N
    val w = size.width
    val h = size.height
    val line = Path()
    var prevX = 0f
    var prevY = h
    for (i in 0 until n) {
        val x = w * i / (n - 1)
        val y = h - h * 0.8f * (VisFx.bands[i] * k).coerceIn(0f, 1f) - 3f
        if (i == 0) line.moveTo(x, y) else {
            val cx = (prevX + x) / 2f
            line.cubicTo(cx, prevY, cx, y, x, y)
        }
        prevX = x; prevY = y
    }
    val fill = Path().apply {
        addPath(line)
        lineTo(w, h); lineTo(0f, h); close()
    }
    drawPath(fill, Brush.verticalGradient(listOf(c[0].copy(alpha = 0.55f), c[1].copy(alpha = 0.05f))))
    drawPath(line, Brush.horizontalGradient(c), style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawWave(c: List<Color>, k: Float) {
    val n = VisFx.wave.size
    val p = Path()
    for (i in 0 until n) {
        val x = size.width * i / (n - 1)
        val y = size.height / 2f + VisFx.wave[i] * size.height * 0.38f * k
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    drawPath(p, Brush.horizontalGradient(c.map { it.copy(alpha = 0.25f) }), style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(p, Brush.horizontalGradient(c), style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawCircular(c: List<Color>, k: Float, t: Float) {
    val n = VisFx.N
    val center = Offset(size.width / 2f, size.height / 2f)
    val m = min(size.width, size.height)
    val kick = VisFx.energy()
    val r0 = m * 0.2f * (1f + kick * 0.18f * k)
    drawCircle(Brush.radialGradient(listOf(c[0].copy(alpha = 0.35f), Color.Transparent), center = center, radius = r0 * 1.9f), radius = r0 * 1.9f, center = center)
    drawCircle(c[0].copy(alpha = 0.8f), radius = r0, center = center, style = Stroke(width = 2.dp.toPx()))
    val total = n * 2
    val rot = t * 0.35f
    for (i in 0 until total) {
        val idx = if (i < n) i else total - 1 - i
        val v = (VisFx.bands[idx] * k).coerceIn(0f, 1f)
        val a = rot + (2f * PI.toFloat()) * i / total
        val len = m * 0.26f * v + 3.dp.toPx()
        val s = Offset(center.x + cos(a) * r0 * 1.08f, center.y + sin(a) * r0 * 1.08f)
        val e = Offset(center.x + cos(a) * (r0 * 1.08f + len), center.y + sin(a) * (r0 * 1.08f + len))
        drawLine(lerp(c[0], c[1], i / total.toFloat()), s, e, 3.dp.toPx(), cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawBars(c: List<Color>, k: Float) {
    val n = 32
    val gap = size.width * 0.012f
    val bw = (size.width - gap * (n - 1)) / n
    for (i in 0 until n) {
        val v = (((VisFx.bands[i * 2] + VisFx.bands[i * 2 + 1]) / 2f) * k).coerceIn(0f, 1f)
        val h = max(bw, size.height * 0.85f * v)
        val x = i * (bw + gap)
        drawRoundRect(
            Brush.verticalGradient(listOf(c[0], c[1]), startY = size.height - h, endY = size.height),
            Offset(x, size.height - h), Size(bw, h), CornerRadius(bw / 2f)
        )
        val pk = size.height * 0.85f * (VisFx.peaks[i * 2] * k).coerceIn(0f, 1f)
        drawRoundRect(c[0], Offset(x, size.height - pk - bw * 1.4f), Size(bw, bw * 0.6f), CornerRadius(bw / 4f))
    }
}

private fun DrawScope.drawParticles(c: List<Color>, k: Float, ps: ParticleSys) {
    val kick = VisFx.energy()
    val center = Offset(size.width / 2f, size.height / 2f)
    drawCircle(Brush.radialGradient(listOf(c[0].copy(alpha = 0.3f + kick * 0.3f), Color.Transparent), center = center, radius = size.minDimension * (0.25f + kick * 0.2f * k)),
        radius = size.minDimension * (0.25f + kick * 0.2f * k), center = center)
    for (i in 0 until ps.n) {
        val l = ps.life[i]
        if (l <= 0f) continue
        val a = (l / 1.2f).coerceIn(0f, 1f)
        drawCircle(lerp(c[0], c[1], 1f - a).copy(alpha = a), radius = (2f + 5f * a) * density, center = Offset(ps.x[i] * size.width, ps.y[i] * size.height))
    }
}

private fun DrawScope.drawNeon(c: List<Color>, k: Float) {
    val n = 40
    val mid = size.height / 2f
    val gap = size.width * 0.012f
    val bw = (size.width - gap * (n - 1)) / n
    drawLine(c[0].copy(alpha = 0.5f), Offset(0f, mid), Offset(size.width, mid), 2.dp.toPx())
    for (i in 0 until n) {
        val v = (VisFx.bands[i + 2] * k).coerceIn(0f, 1f)
        val h = max(4.dp.toPx(), size.height * 0.42f * v)
        val x = i * (bw + gap) + bw / 2f
        val col = lerp(c[0], c[1], i / (n - 1f))
        drawLine(col.copy(alpha = 0.12f), Offset(x, mid - h), Offset(x, mid + h), bw * 2.6f, cap = StrokeCap.Round)
        drawLine(col.copy(alpha = 0.3f), Offset(x, mid - h), Offset(x, mid + h), bw * 1.6f, cap = StrokeCap.Round)
        drawLine(Color.White.copy(alpha = 0.9f).let { lerp(it, col, 0.35f) }, Offset(x, mid - h), Offset(x, mid + h), bw * 0.7f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawMinimal(c: List<Color>, k: Float) {
    val kick = VisFx.energy()
    val center = Offset(size.width / 2f, size.height / 2f)
    val r = size.minDimension * (0.18f + 0.05f * kick * k)
    drawCircle(c[0].copy(alpha = 0.9f), radius = r, center = center, style = Stroke(width = 2.dp.toPx()))
    drawCircle(c[1].copy(alpha = 0.35f), radius = r * 1.35f, center = center, style = Stroke(width = 1.dp.toPx()))
    val n = 48
    val baseY = size.height * 0.82f
    for (i in 0 until n) {
        val v = (VisFx.bands[i] * k).coerceIn(0f, 1f)
        val x = size.width * (0.08f + 0.84f * i / (n - 1))
        drawCircle(lerp(c[0], c[1], i / (n - 1f)), radius = 2.5.dp.toPx(), center = Offset(x, baseY - v * size.height * 0.12f))
    }
}

// ------------------------------------------------------------------ screen
@Composable
fun VisualizerScreen(avm: PlayerViewModel) {
    val ctx = LocalContext.current
    val view = LocalView.current
    var style by remember { mutableIntStateOf(Store.vizStyle) }
    var palette by remember { mutableIntStateOf(Store.vizColor) }
    var bg by remember { mutableIntStateOf(Store.vizBg) }
    var sens by remember { mutableFloatStateOf(Store.vizSens) }
    var intensity by remember { mutableFloatStateOf(Store.vizIntensity) }
    var speed by remember { mutableFloatStateOf(Store.vizSpeed) }
    var full by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf(false) }
    var micOk by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { micOk = it }
    val particles = remember { ParticleSys() }
    val colors = vizColors(palette)
    val t = avm.current

    DisposableEffect(micOk, avm.isPlaying) {
        if (micOk) VisFx.start(PlaybackService.exo?.audioSessionId ?: 0)
        onDispose { VisFx.stop() }
    }
    DisposableEffect(full) {
        val w = view.context.findActivity()?.window
        if (w != null) {
            val c = WindowInsetsControllerCompat(w, w.decorView)
            if (full) {
                c.hide(WindowInsetsCompat.Type.systemBars())
                c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else c.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (w != null) WindowInsetsControllerCompat(w, w.decorView).show(WindowInsetsCompat.Type.systemBars())
        }
    }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            val ns = androidx.compose.runtime.withFrameNanos { it }
            val dt = if (last == 0L) 0.03f else ((ns - last) / 1_000_000_000f).coerceAtMost(0.1f)
            last = ns
            VisFx.sens = sens
            VisFx.smooth = 1f - speed
            if (!VisFx.live) VisFx.simulate(ns / 1_000_000_000f, avm.isPlaying)
            VisFx.tickPeaks()
            particles.update(dt * (0.4f + speed), VisFx.energy())
            VisFx.time += dt * (0.4f + speed)
            VisFx.frame += 1
            delay(18)
        }
    }

    Box(Modifier.fillMaxSize().background(if (bg == 1) Color.Black else Pal.Bg)) {
        if (bg == 2) Art(t, 400, Modifier.fillMaxSize().graphicsLayer { alpha = 0.22f }, 0.dp)
        if (bg == 3) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(colors[0].copy(alpha = 0.22f), Pal.Bg, colors[1].copy(alpha = 0.22f)))))
        Canvas(
            Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { full = !full } }
        ) {
            @Suppress("UNUSED_VARIABLE") val tick = VisFx.frame
            val k = intensity
            when (style) {
                0 -> drawSpectrum(colors, k)
                1 -> drawWave(colors, k)
                2 -> drawCircular(colors, k, VisFx.time)
                3 -> drawBars(colors, k)
                4 -> drawParticles(colors, k, particles)
                5 -> drawNeon(colors, k)
                else -> drawMinimal(colors, k)
            }
        }

        AnimatedVisibility(visible = !full) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { Nav.back() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Pal.Text) }
                    Column(Modifier.weight(1f)) {
                        Text(t?.title ?: "Nothing playing", color = Pal.Text, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(t?.artist ?: "Start a song to see it dance", color = Pal.Muted, fontSize = 12.sp, maxLines = 1)
                    }
                    IconButton(onClick = { panel = !panel }) { Icon(Icons.Rounded.Tune, null, tint = if (panel) Pal.Accent else Pal.Text) }
                    IconButton(onClick = { full = true }) { Icon(Icons.Rounded.Fullscreen, null, tint = Pal.Text) }
                }
                Spacer(Modifier.weight(1f))
                if (!micOk) {
                    Text(
                        "Simulated animation • tap to enable real audio reactivity (audio is never recorded)",
                        color = Pal.Text, fontSize = 12.sp,
                        modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp).clip(RoundedCornerShape(50))
                            .background(Color(0x66000000)).clickable { launcher.launch(Manifest.permission.RECORD_AUDIO) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
                if (panel) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp).clip(RoundedCornerShape(24.dp))
                            .background(Color(0xCC10131B)).padding(14.dp)
                    ) {
                        Text("Style", color = Pal.Muted, fontSize = 11.sp)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            vizStyleNames.forEachIndexed { i, n -> Chip(n, style == i) { style = i; Store.vizStyle = i } }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Colors", color = Pal.Muted, fontSize = 11.sp)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            vizPaletteNames.forEachIndexed { i, n -> Chip(n, palette == i) { palette = i; Store.vizColor = i } }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Background", color = Pal.Muted, fontSize = 11.sp)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            vizBgNames.forEachIndexed { i, n -> Chip(n, bg == i) { bg = i; Store.vizBg = i } }
                        }
                        val sc = SliderDefaults.colors(thumbColor = Pal.Accent, activeTrackColor = Pal.Accent, inactiveTrackColor = Color(0x33FFFFFF))
                        Text("Sensitivity", color = Pal.Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                        Slider(sens, { sens = it; Store.vizSens = it }, valueRange = 0.3f..3f, colors = sc)
                        Text("Intensity", color = Pal.Muted, fontSize = 11.sp)
                        Slider(intensity, { intensity = it; Store.vizIntensity = it }, valueRange = 0.4f..2f, colors = sc)
                        Text("Animation speed", color = Pal.Muted, fontSize = 11.sp)
                        Slider(speed, { speed = it; Store.vizSpeed = it }, valueRange = 0.1f..0.95f, colors = sc)
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 14.dp),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { avm.prev() }) { Icon(Icons.Rounded.SkipPrevious, null, tint = Pal.Text, modifier = Modifier.size(32.dp)) }
                    Spacer(Modifier.width(14.dp))
                    Box(
                        Modifier.size(62.dp).clip(CircleShape).background(Brush.linearGradient(colors)).clickable { avm.toggle() },
                        contentAlignment = Alignment.Center
                    ) { Icon(if (avm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(36.dp)) }
                    Spacer(Modifier.width(14.dp))
                    IconButton(onClick = { avm.next() }) { Icon(Icons.Rounded.SkipNext, null, tint = Pal.Text, modifier = Modifier.size(32.dp)) }
                }
            }
        }
    }
}
