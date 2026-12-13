package com.balaji.resonance

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

// ---------------------------------------------------------------- shared bits
@Composable
fun ScreenFrame(title: String, trailing: @Composable () -> Unit = {}, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().background(Pal.Bg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { Nav.back() }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Pal.Text)
            }
            Text(title, color = Pal.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            trailing()
        }
        content()
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text.uppercase(), color = Pal.Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 6.dp))
}

@Composable
fun SettingRow(title: String, subtitle: String? = null, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Pal.Text, fontSize = 16.sp)
            if (subtitle != null) Text(subtitle, color = Pal.Muted, fontSize = 13.sp)
        }
        trailing()
    }
}

@Composable
fun switchColors() = SwitchDefaults.colors(
    checkedThumbColor = Color.Black, checkedTrackColor = Pal.Accent,
    uncheckedThumbColor = Pal.Muted, uncheckedTrackColor = Pal.Surface2, uncheckedBorderColor = Pal.Muted
)

// ---------------------------------------------------------------- chooser (shown at launch)
@Composable
fun Modifier.entrance(shown: Boolean, delayMs: Int): Modifier {
    val a by animateFloatAsState(
        if (shown) 1f else 0f, tween(650, delayMs, FastOutSlowInEasing), label = "entrance"
    )
    return this.graphicsLayer { alpha = a; translationY = (1f - a) * 70f }
}

@Composable
fun BarsArt(modifier: Modifier, c1: Color, c2: Color) {
    val t = rememberInfiniteTransition(label = "bars")
    val n = 7
    val phases = (0 until n).map { i ->
        t.animateFloat(
            0.22f, 1f,
            infiniteRepeatable(tween(650 + i * 140, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "b$i"
        )
    }
    Canvas(modifier) {
        val gap = size.width * 0.06f
        val bw = (size.width - gap * (n - 1)) / n
        for (i in 0 until n) {
            val h = size.height * phases[i].value
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(c1, c2), startY = size.height - h, endY = size.height),
                topLeft = Offset(i * (bw + gap), size.height - h),
                size = Size(bw, h),
                cornerRadius = CornerRadius(bw / 2f)
            )
        }
    }
}

@Composable
fun PlayArt(modifier: Modifier, c1: Color, c2: Color) {
    val t = rememberInfiniteTransition(label = "play")
    val pulse by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart), label = "p")
    Canvas(modifier) {
        val c = center
        val r = size.minDimension / 2f
        for (k in 0..1) {
            val f = (pulse + k * 0.5f) % 1f
            drawCircle(c1.copy(alpha = (1f - f) * 0.5f), radius = r * (0.55f + 0.45f * f), center = c,
                style = Stroke(width = 2.dp.toPx()))
        }
        drawCircle(Brush.linearGradient(listOf(c1, c2)), radius = r * 0.55f, center = c)
        val p = Path().apply {
            moveTo(c.x - r * 0.12f, c.y - r * 0.22f)
            lineTo(c.x + r * 0.24f, c.y)
            lineTo(c.x - r * 0.12f, c.y + r * 0.22f)
            close()
        }
        drawPath(p, Color.Black)
    }
}

@Composable
fun ChooserScreen(avm: PlayerViewModel, vvm: VideoViewModel) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val haptic = LocalHapticFeedback.current
    val hour = remember { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
    val greeting = when {
        hour < 5 -> "NIGHT OWL MODE"
        hour < 12 -> "GOOD MORNING"
        hour < 17 -> "GOOD AFTERNOON"
        hour < 22 -> "GOOD EVENING"
        else -> "NIGHT OWL MODE"
    }
    fun pick(s: Screen) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        Nav.go(s)
    }

    val inf = rememberInfiniteTransition(label = "orbs")
    val drift by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse), label = "drift")

    Box(Modifier.fillMaxSize().background(Pal.Bg)) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.width * 0.85f
            val c1 = Offset(size.width * (0.1f + 0.25f * drift), size.height * 0.1f)
            val c2 = Offset(size.width * (0.9f - 0.25f * drift), size.height * 0.88f)
            drawCircle(Brush.radialGradient(listOf(Pal.Accent.copy(alpha = 0.26f), Color.Transparent), center = c1, radius = r),
                radius = r, center = c1)
            drawCircle(Brush.radialGradient(listOf(Pal.Accent2.copy(alpha = 0.24f), Color.Transparent), center = c2, radius = r),
                radius = r, center = c2)
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 16.dp)) {
            Row(Modifier.entrance(shown, 0), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(greeting, color = Pal.Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                    Text(
                        "Resonance",
                        style = TextStyle(
                            brush = Brush.linearGradient(listOf(Pal.Text, Pal.Accent, Pal.Accent2)),
                            fontSize = 38.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp
                        )
                    )
                    Text("Your music and videos. Offline. Yours.", color = Pal.Muted, fontSize = 14.sp)
                }
                Box(
                    Modifier.size(46.dp).clip(CircleShape).background(Color(0x1AFFFFFF)).clickable { Nav.go(Screen.SETTINGS) },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.Settings, null, tint = Pal.Text) }
            }
            Spacer(Modifier.height(22.dp))
            ModeCard(
                "Music", "Songs • albums • playlists • equalizer", "${avm.all.size} songs",
                0, Pal.Accent, Pal.Accent2, Modifier.weight(1f).entrance(shown, 120)
            ) { pick(Screen.AUDIO) }
            Spacer(Modifier.height(16.dp))
            ModeCard(
                "Videos", "Any format • audio tracks • subtitles", "${vvm.all.size} videos",
                1, Pal.Accent2, Pal.Accent, Modifier.weight(1f).entrance(shown, 260)
            ) { pick(Screen.VIDEO) }
            Spacer(Modifier.height(14.dp))
            avm.current?.let { t ->
                Row(
                    Modifier.fillMaxWidth().entrance(shown, 380).clip(RoundedCornerShape(20.dp))
                        .background(Color(0x1AFFFFFF)).clickable { Nav.go(Screen.AUDIO) }.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Art(t, 128, Modifier.size(42.dp), 10.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (avm.isPlaying) "Now playing" else "Paused", color = Pal.Accent, fontSize = 11.sp)
                        Text(t.title, color = Pal.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    PlayingBars(avm.isPlaying)
                    Spacer(Modifier.width(6.dp))
                }
                Spacer(Modifier.height(10.dp))
            }
            Row(
                Modifier.fillMaxWidth().entrance(shown, 450),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickPill("Visualizer", Icons.Rounded.GraphicEq, Modifier.weight(1f)) { Nav.go(Screen.VISUALIZER) }
                QuickPill("Private", Icons.Rounded.Lock, Modifier.weight(1f)) { Nav.go(Screen.VAULT) }
                QuickPill("Settings", Icons.Rounded.Settings, Modifier.weight(1f)) { Nav.go(Screen.SETTINGS) }
            }
        }
    }
}

@Composable
fun ModeCard(
    title: String, sub: String, stat: String, kind: Int,
    c1: Color, c2: Color, modifier: Modifier, onClick: () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        if (pressed) 0.965f else 1f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "press"
    )
    val shape = RoundedCornerShape(32.dp)
    Box(
        modifier.fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(Brush.linearGradient(listOf(c1.copy(alpha = 0.22f), Pal.Surface, c2.copy(alpha = 0.16f))))
            .border(1.dp, Brush.linearGradient(listOf(c1.copy(alpha = 0.7f), Color.Transparent, c2.copy(alpha = 0.5f))), shape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { pressed = true; tryAwaitRelease(); pressed = false },
                    onTap = { onClick() }
                )
            }
            .padding(22.dp)
    ) {
        if (kind == 0) BarsArt(Modifier.align(Alignment.TopEnd).size(width = 112.dp, height = 84.dp), c1, c2)
        else PlayArt(Modifier.align(Alignment.TopEnd).size(96.dp), c1, c2)
        Column(Modifier.align(Alignment.BottomStart)) {
            Text(
                stat, color = c1, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.background(c1.copy(alpha = 0.14f), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(title, color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)
            Text(sub, color = Pal.Muted, fontSize = 14.sp)
        }
        Box(
            Modifier.align(Alignment.BottomEnd).size(50.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(c1, c2))),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = Color.Black) }
    }
}

// ---------------------------------------------------------------- settings
@Composable
fun SettingsScreen(avm: PlayerViewModel, vvm: VideoViewModel) {
    var accent by remember { mutableStateOf(Store.accentIdx) }
    var start by remember { mutableStateOf(Store.startMode) }
    var skip by remember { mutableStateOf(Store.skipSilence) }
    var minSec by remember { mutableStateOf(Store.minAudioSec) }
    var minMenu by remember { mutableStateOf(false) }
    var theme by remember { mutableStateOf(Store.themeIdx) }
    var seekStep by remember { mutableStateOf(Store.seekStep) }
    var hideDelay by remember { mutableStateOf(Store.hideDelay) }
    var cap by remember { mutableStateOf(Store.volumeCap) }
    var headroom by remember { mutableStateOf(Store.autoHeadroom) }
    var hires by remember { mutableStateOf(Store.hiRes) }

    ScreenFrame("Settings") {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            SectionTitle("Appearance")
            Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                AccentPresets.forEachIndexed { i, p ->
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(p.a).clickable {
                            accent = i; Store.accentIdx = i; applyAccent(i)
                        },
                        contentAlignment = Alignment.Center
                    ) { if (accent == i) Icon(Icons.Rounded.Check, null, tint = Color.Black) }
                }
            }

            SectionTitle("Theme")
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Themes.forEachIndexed { i, th -> Chip(th.name, theme == i) { theme = i; Store.themeIdx = i; applyTheme(i) } }
            }

            SectionTitle("Layout & tiles")
            Text("Layout", color = Pal.Muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 20.dp))
            Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("List", "Grid", "Compact grid").forEachIndexed { i, n ->
                    Chip(n, Look.layout == i) { Look.layout = i; Store.layoutMode = i }
                }
            }
            Text("Tile size", color = Pal.Muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 20.dp))
            Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Small", "Medium", "Large").forEachIndexed { i, n ->
                    Chip(n, Look.tile == i) { Look.tile = i; Store.tileSize = i }
                }
            }
            Text("Tile style", color = Pal.Muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 20.dp))
            Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Glass", "Solid", "Outline").forEachIndexed { i, n ->
                    Chip(n, Look.style == i) { Look.style = i; Store.tileStyle = i }
                }
            }
            val sl = SliderDefaults.colors(thumbColor = Pal.Accent, activeTrackColor = Pal.Accent, inactiveTrackColor = Pal.Surface2)
            Text("Corner radius: ${Look.radius} dp", color = Pal.Text, modifier = Modifier.padding(start = 20.dp, top = 8.dp))
            Slider(
                value = Look.radius.toFloat(),
                onValueChange = { Look.radius = it.roundToInt(); Store.cornerRadius = it.roundToInt() },
                valueRange = 0f..32f, colors = sl, modifier = Modifier.padding(horizontal = 12.dp)
            )
            Text("Spacing: ${Look.gap} dp", color = Pal.Text, modifier = Modifier.padding(start = 20.dp))
            Slider(
                value = Look.gap.toFloat(),
                onValueChange = { Look.gap = it.roundToInt(); Store.tileGap = it.roundToInt() },
                valueRange = 0f..20f, colors = sl, modifier = Modifier.padding(horizontal = 12.dp)
            )

            SectionTitle("Library")
            SettingRow(
                "Music folders",
                "${avm.folderStats.count { it.path !in avm.excluded }} of ${avm.folderStats.size} folders shown",
                { Nav.go(Screen.AUDIO_FOLDERS) }
            )
            SettingRow(
                "Video folders",
                "${vvm.folderStats.count { it.path !in vvm.excluded }} of ${vvm.folderStats.size} folders shown",
                { Nav.go(Screen.VIDEO_FOLDERS) }
            )
            Box {
                SettingRow(
                    "Ignore short audio",
                    if (minSec == 0) "Show everything" else "Hide audio shorter than $minSec s (voice notes, clips)",
                    { minMenu = true }
                )
                DropdownMenu(expanded = minMenu, onDismissRequest = { minMenu = false }) {
                    listOf(0, 15, 30, 60, 120).forEach { s ->
                        DropdownMenuItem(
                            text = { Text(if (s == 0) "Off" else "$s seconds") },
                            onClick = { minSec = s; avm.setMinSec(s); minMenu = false }
                        )
                    }
                }
            }
            SettingRow("Rescan libraries", if (avm.scanning) "Scanning…" else "Find new, changed and deleted files", { avm.rescan() })

            SectionTitle("Music playback")
            SettingRow("Equalizer, bass boost, loudness", "Tune the sound", { Nav.go(Screen.EQ) })
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text("Volume limit: ${(cap * 100).roundToInt()}%", color = Pal.Text, fontSize = 16.sp)
                Text("Caps the app's output level to protect your ears and speakers.", color = Pal.Muted, fontSize = 13.sp)
                Slider(
                    value = cap,
                    onValueChange = { cap = it; Store.volumeCap = it; AudioFx.refreshVolume() },
                    valueRange = 0.2f..1f,
                    colors = SliderDefaults.colors(thumbColor = Pal.Accent, activeTrackColor = Pal.Accent, inactiveTrackColor = Pal.Surface2)
                )
            }
            SettingRow("Anti-distortion headroom", "Lowers level automatically when EQ or bass boost would clip") {
                Switch(checked = headroom, onCheckedChange = { headroom = it; Store.autoHeadroom = it; AudioFx.refreshVolume() }, colors = switchColors())
            }
            SettingRow("Hi-res float output", "For 24-bit files. Off is safest; may distort on some phones. Applies after you close and reopen the app.") {
                Switch(checked = hires, onCheckedChange = { hires = it; Store.hiRes = it }, colors = switchColors())
            }
            SettingRow("Skip silence", "Trim silent gaps inside tracks") {
                Switch(checked = skip, onCheckedChange = { skip = it; avm.setSkipSilence(it) }, colors = switchColors())
            }

            SectionTitle("Video player")
            Text("Seek step (double-tap and buttons)", color = Pal.Muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 20.dp))
            Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(5, 10, 30).forEach { s -> Chip("$s s", seekStep == s) { seekStep = s; Store.seekStep = s } }
            }
            Text("Hide controls after", color = Pal.Muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 20.dp))
            Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(2, 3, 5, 8).forEach { s -> Chip("$s s", hideDelay == s) { hideDelay = s; Store.hideDelay = s } }
            }
            val ms = Store.lastStartMs
            SettingRow("Last video start time", if (ms > 0) "$ms ms from tap to first frame" else "Play a video to measure")

            SectionTitle("Privacy & extras")
            SettingRow("Private folder", "PIN, pattern or fingerprint", { Nav.go(Screen.VAULT) })
            SettingRow("Music visualizer", "7 animated styles", { Nav.go(Screen.VISUALIZER) })

            SectionTitle("When the app opens")
            listOf("" to "Ask me every time", "audio" to "Open Music", "video" to "Open Videos").forEach { (key, label) ->
                SettingRow(label, null, { start = key; Store.startMode = key }) {
                    RadioButton(
                        selected = start == key,
                        onClick = { start = key; Store.startMode = key },
                        colors = RadioButtonDefaults.colors(selectedColor = Pal.Accent)
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ---------------------------------------------------------------- folder include / exclude
@Composable
fun FolderScreen(
    title: String,
    stats: List<FolderStat>,
    excluded: Set<String>,
    onToggle: (String, Boolean) -> Unit,
    onAll: (Boolean) -> Unit
) {
    ScreenFrame(title) {
        Column(Modifier.fillMaxSize()) {
            Text(
                "Switch a folder off to hide its media everywhere in the app. To use only a few folders: tap Hide all, then switch those on.",
                color = Pal.Muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
            Row(Modifier.padding(horizontal = 12.dp)) {
                TextButton(onClick = { onAll(true) }) { Text("Show all", color = Pal.Accent) }
                TextButton(onClick = { onAll(false) }) { Text("Hide all", color = Pal.Accent) }
            }
            HorizontalDivider(color = Pal.Surface2)
            if (stats.isEmpty()) {
                Empty("No media folders found yet")
            } else {
                LazyColumn {
                    items(stats, key = { it.path }) { f ->
                        val on = f.path !in excluded
                        Row(
                            Modifier.fillMaxWidth().clickable { onToggle(f.path, !on) }.padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(folderName(f.path), color = if (on) Pal.Text else Pal.Muted, fontWeight = FontWeight.Medium,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${f.count} files • ${f.path}", color = Pal.Muted, fontSize = 12.sp, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                            }
                            Spacer(Modifier.width(12.dp))
                            Switch(checked = on, onCheckedChange = { onToggle(f.path, it) }, colors = switchColors())
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- equalizer
@Composable
fun EqScreen() {
    ScreenFrame("Equalizer", trailing = {
        if (AudioFx.available) Switch(checked = AudioFx.enabled, onCheckedChange = { AudioFx.enable(it) }, colors = switchColors())
    }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            if (!AudioFx.available) {
                Text(
                    "The equalizer attaches to the music player. Start playing any song once, then come back here.",
                    color = Pal.Muted, modifier = Modifier.padding(top = 24.dp)
                )
            } else {
                if (AudioFx.presets.isNotEmpty()) {
                    Text("Presets", color = Pal.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AudioFx.presets.forEachIndexed { i, name ->
                            Box(
                                Modifier.clip(RoundedCornerShape(50)).background(Pal.Surface2)
                                    .clickable { AudioFx.usePreset(i) }.padding(horizontal = 14.dp, vertical = 8.dp)
                            ) { Text(name, color = Pal.Text, fontSize = 13.sp) }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                EqCurve(Modifier.fillMaxWidth().height(110.dp))
                Spacer(Modifier.height(8.dp))
                val lo = AudioFx.minLevel.toFloat()
                val hi = AudioFx.maxLevel.toFloat()
                if (hi > lo) {
                    AudioFx.levels.forEachIndexed { i, level ->
                        val f = AudioFx.freqs.getOrNull(i) ?: 0
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (f >= 1000) "%.1f kHz".format(f / 1000f) else "$f Hz",
                                color = Pal.Muted, fontSize = 12.sp, modifier = Modifier.width(64.dp))
                            Slider(
                                value = level.toFloat().coerceIn(lo, hi),
                                onValueChange = { AudioFx.setBand(i, it.roundToInt()) },
                                valueRange = lo..hi,
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(thumbColor = Pal.Accent, activeTrackColor = Pal.Accent, inactiveTrackColor = Pal.Surface2)
                            )
                            Text("%+.1f dB".format(level / 100f), color = Pal.Muted, fontSize = 12.sp, modifier = Modifier.width(60.dp))
                        }
                    }
                }
                if (AudioFx.bassSupported) {
                    Text("Bass boost", color = Pal.Text, modifier = Modifier.padding(top = 16.dp))
                    Slider(
                        value = AudioFx.bassStrength.toFloat(),
                        onValueChange = { AudioFx.setBass(it.roundToInt()) },
                        valueRange = 0f..1000f,
                        colors = SliderDefaults.colors(thumbColor = Pal.Accent, activeTrackColor = Pal.Accent, inactiveTrackColor = Pal.Surface2)
                    )
                }
                Text("Loudness boost (+%.1f dB)".format(AudioFx.loudGain / 100f), color = Pal.Text, modifier = Modifier.padding(top = 8.dp))
                Slider(
                    value = AudioFx.loudGain.toFloat(),
                    onValueChange = { AudioFx.setLoud(it.roundToInt()) },
                    valueRange = 0f..1500f,
                    colors = SliderDefaults.colors(thumbColor = Pal.Accent, activeTrackColor = Pal.Accent, inactiveTrackColor = Pal.Surface2)
                )
                TextButton(onClick = { AudioFx.reset() }) { Text("Reset to flat", color = Pal.Accent) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}


@Composable
fun EqCurve(modifier: Modifier) {
    val lv = AudioFx.levels.toList()
    val lo = AudioFx.minLevel.toFloat()
    val hi = AudioFx.maxLevel.toFloat()
    Canvas(modifier.clip(RoundedCornerShape(16.dp)).background(Pal.Surface)) {
        if (lv.size < 2 || hi <= lo) return@Canvas
        val pts = lv.mapIndexed { i, v ->
            Offset(
                size.width * (0.06f + 0.88f * i / (lv.size - 1)),
                size.height * (1f - (v - lo) / (hi - lo)).coerceIn(0.06f, 0.94f)
            )
        }
        val zy = size.height * (1f - (0f - lo) / (hi - lo))
        drawLine(Color(0x33FFFFFF), Offset(0f, zy), Offset(size.width, zy), 1.dp.toPx())
        val path = Path().apply {
            moveTo(pts[0].x, pts[0].y)
            for (i in 1 until pts.size) {
                val p0 = pts[i - 1]
                val p1 = pts[i]
                val cx = (p0.x + p1.x) / 2f
                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            }
        }
        val fill = Path().apply {
            addPath(path)
            lineTo(pts.last().x, size.height)
            lineTo(pts[0].x, size.height)
            close()
        }
        drawPath(fill, Brush.verticalGradient(listOf(Pal.Accent.copy(alpha = 0.35f), Color.Transparent)))
        drawPath(path, Pal.Accent, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
        pts.forEach { drawCircle(Pal.Accent, 4.dp.toPx(), it) }
    }
}


@Composable
fun QuickPill(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(50)).background(Color(0x1AFFFFFF)).clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Pal.Accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Pal.Text, fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(50))
            .background(if (selected) Pal.Accent else Pal.Surface2)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) { Text(label, color = if (selected) Color.Black else Pal.Text, fontSize = 13.sp) }
}
