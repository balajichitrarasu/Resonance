package com.balaji.resonance
import androidx.compose.runtime.LaunchedEffect

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.rememberUpdatedState
import java.io.File
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextField
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.text.style.TextAlign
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
fun ScreenFrame(title: String, trailing: @Composable () -> Unit = {}, onBack: () -> Unit = { Nav.back() }, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().background(Pal.Bg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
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

// ---------------------------------------------------------------- home (shown at launch)
@Composable
fun Modifier.entrance(shown: Boolean, delayMs: Int): Modifier {
    val a by animateFloatAsState(
        if (shown) 1f else 0f, tween(if (Store.animations) 650 else 0, if (Store.animations) delayMs else 0, FastOutSlowInEasing), label = "entrance"
    )
    return this.graphicsLayer { alpha = a; translationY = (1f - a) * 60f }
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
    var confirmClear by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val haptic = LocalHapticFeedback.current
    val ctx = LocalContext.current
    val hour = remember { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
    val greeting = when {
        hour < 5 -> "NIGHT OWL MODE"
        hour < 12 -> "GOOD MORNING"
        hour < 17 -> "GOOD AFTERNOON"
        hour < 22 -> "GOOD EVENING"
        else -> "NIGHT OWL MODE"
    }
    fun pick(s: Screen) {
        if (Store.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        Nav.go(s)
    }
    val recentMusic = avm.autoLists.getOrNull(1)?.tracks?.take(12) ?: emptyList()
    val recentVideos = remember(vvm.videos, vvm.played) {
        vvm.videos.filter { (vvm.played[it.id] ?: 0L) > 0L }.sortedByDescending { vvm.played[it.id] ?: 0L }.take(12)
    }
    val videoCover = recentVideos.firstOrNull() ?: vvm.videos.firstOrNull()
    val nowTrack = avm.current

    val inf = rememberInfiniteTransition(label = "orbs")
    val drift by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse), label = "drift")

    Box(Modifier.fillMaxSize().background(Pal.Bg)) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.width * 0.85f
            val c1 = Offset(size.width * (0.1f + 0.25f * drift), size.height * 0.1f)
            val c2 = Offset(size.width * (0.9f - 0.25f * drift), size.height * 0.88f)
            drawCircle(Brush.radialGradient(listOf(Pal.Accent.copy(alpha = 0.22f), Color.Transparent), center = c1, radius = r),
                radius = r, center = c1)
            drawCircle(Brush.radialGradient(listOf(Pal.Accent2.copy(alpha = 0.20f), Color.Transparent), center = c2, radius = r),
                radius = r, center = c2)
        }
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Row(Modifier.entrance(shown, 0), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(greeting, color = Pal.Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                    Text(
                        "Resonance",
                        style = TextStyle(
                            brush = Brush.linearGradient(listOf(Pal.Text, Pal.Accent, Pal.Accent2)),
                            fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp
                        )
                    )
                    Text("Your Music. Your Videos. Your Experience.", color = Pal.Muted, fontSize = 13.sp, maxLines = 2)
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(Pal.Glass).clickable { Nav.go(Screen.SEARCH) },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.Search, null, tint = Pal.Text) }
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(Pal.Glass).clickable { Nav.go(Screen.SETTINGS) },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.Settings, null, tint = Pal.Text) }
            }
            Spacer(Modifier.height(18.dp))
            ModeCard(
                "Music", "Songs, albums, playlists and equalizer", "${avm.all.size} songs",
                Pal.Accent, Pal.Accent2, Modifier.height(190.dp).entrance(shown, 120),
                preview = { m ->
                    if (nowTrack != null) {
                        Box(m.clip(RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
                            Art(nowTrack, 200, Modifier.fillMaxSize(), 0.dp)
                            Box(Modifier.fillMaxSize().background(Color(0x66000000)), contentAlignment = Alignment.Center) {
                                PlayingBars(avm.isPlaying)
                            }
                        }
                    } else BarsArt(m, Pal.Accent, Pal.Accent2)
                }
            ) { pick(Screen.AUDIO) }
            Spacer(Modifier.height(14.dp))
            ModeCard(
                "Videos", "Any format, subtitles and audio tracks", "${vvm.all.size} videos",
                Pal.Accent2, Pal.Accent, Modifier.height(190.dp).entrance(shown, 260),
                preview = { m ->
                    if (videoCover != null) {
                        Box(m.clip(RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
                            VideoThumb(videoCover, Modifier.fillMaxSize())
                            Box(Modifier.size(30.dp).clip(CircleShape).background(Color(0x88000000)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    } else PlayArt(m, Pal.Accent2, Pal.Accent)
                }
            ) { pick(Screen.VIDEO) }

            if (recentMusic.isNotEmpty() || recentVideos.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth().entrance(shown, 360), verticalAlignment = Alignment.CenterVertically) {
                    Text("Recently played", color = Pal.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TextButton(onClick = { confirmClear = true }) { Text("Clear", color = Pal.Muted, fontSize = 13.sp) }
                }
                if (recentMusic.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(recentMusic.size) { i ->
                            val t = recentMusic[i]
                            Column(Modifier.width(104.dp).clickable { avm.play(recentMusic, i) }) {
                                Box(Modifier.size(104.dp).clip(RoundedCornerShape(16.dp))) {
                                    Art(t, 240, Modifier.fillMaxSize(), 0.dp)
                                    if (avm.currentId == t.id) {
                                        Box(Modifier.fillMaxSize().background(Color(0x88000000)), contentAlignment = Alignment.Center) {
                                            PlayingBars(avm.isPlaying)
                                        }
                                    }
                                }
                                Text(t.title, color = Pal.Text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 6.dp))
                                Text(t.artist, color = Pal.Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                if (recentVideos.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(recentVideos.size) { i ->
                            val v = recentVideos[i]
                            Column(Modifier.width(160.dp).clickable { openVideo(ctx, recentVideos, i) }) {
                                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(14.dp))) {
                                    VideoThumb(v, Modifier.fillMaxSize())
                                    Box(
                                        Modifier.align(Alignment.Center).size(34.dp).clip(CircleShape).background(Color(0x88000000)),
                                        contentAlignment = Alignment.Center
                                    ) { Icon(Icons.Rounded.PlayArrow, null, tint = Color.White) }
                                }
                                Text(v.title, color = Pal.Text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 6.dp))
                                Text(fmtTime(v.durationMs), color = Pal.Muted, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(
                "Developed by Lawlite \uD83E\uDD0D", color = Pal.Muted, fontSize = 12.sp, letterSpacing = 1.5.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().entrance(shown, 450)
            )
            Spacer(Modifier.height(10.dp))
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = Pal.Surface2,
            title = { Text("Clear recently played?", color = Pal.Text) },
            text = { Text("Favourites and playlists are not affected.", color = Pal.Muted) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    avm.clearHistory(); vvm.clearHistory()
                    Toasts.show("History cleared")
                }) { Text("Clear", color = Color(0xFFFF6B6B)) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel", color = Pal.Muted) } }
        )
    }
}

@Composable
fun ModeCard(
    title: String, sub: String, stat: String,
    c1: Color, c2: Color, modifier: Modifier,
    preview: @Composable (Modifier) -> Unit, onClick: () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        if (pressed) 0.97f else 1f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "press"
    )
    val cb by rememberUpdatedState(onClick)
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier.fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(Brush.linearGradient(listOf(c1.copy(alpha = 0.20f), Pal.Surface, c2.copy(alpha = 0.14f))))
            .border(1.dp, Brush.linearGradient(listOf(c1.copy(alpha = 0.6f), Color.Transparent, c2.copy(alpha = 0.4f))), shape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { pressed = true; tryAwaitRelease(); pressed = false },
                    onTap = { cb() }
                )
            }
            .padding(20.dp)
    ) {
        preview(Modifier.align(Alignment.TopEnd).size(76.dp))
        Column(Modifier.align(Alignment.BottomStart).padding(end = 80.dp)) {
            Text(
                stat, color = c1, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.background(c1.copy(alpha = 0.14f), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(title, color = Pal.Text, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp, maxLines = 1)
            Text(sub, color = Pal.Muted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Box(
            Modifier.align(Alignment.BottomEnd).size(48.dp).clip(CircleShape)
                .background(Brush.linearGradient(Pal.Grad)),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = Color.Black) }
    }
}

// ---------------------------------------------------------------- settings
enum class SPage { HOME, APPEARANCE, THEMES, PLAYER, AUDIO, VIDEO, BEHAVIOUR, LIBRARY, SLEEP, STORAGE, ABOUT }

/** Real back stack for Settings so Back always returns to the page you came from. */
object SettingsNav {
    val stack = mutableStateListOf(SPage.HOME)
    val current: SPage get() = stack.last()
    fun go(p: SPage) { if (stack.last() != p) stack.add(p) }
    fun back(): Boolean {
        if (stack.size > 1) {
            stack.removeAt(stack.lastIndex)
            return true
        }
        return false
    }
}

@Composable
fun SettingsScreen(avm: PlayerViewModel, vvm: VideoViewModel) {
    val page = SettingsNav.current
    BackHandler(SettingsNav.stack.size > 1) { SettingsNav.back() }
    AnimatedContent(
        targetState = page,
        transitionSpec = {
            val d = if (Store.animations) 200 else 0
            fadeIn(tween(d)) togetherWith fadeOut(tween(d / 2))
        },
        label = "settings"
    ) { p ->
        val back: () -> Unit = { SettingsNav.back() }
        when (p) {
            SPage.HOME -> SettingsHome(avm, vvm)
            SPage.APPEARANCE -> AppearancePage(back)
            SPage.THEMES -> ThemesPage(back)
            SPage.PLAYER -> PlayerCustomPage(back)
            SPage.AUDIO -> AudioSettingsPage(avm, back)
            SPage.VIDEO -> VideoSettingsPage(back)
            SPage.BEHAVIOUR -> BehaviourPage(back)
            SPage.LIBRARY -> LibraryPage(avm, vvm, back)
            SPage.SLEEP -> SleepPage(avm, back)
            SPage.STORAGE -> StoragePage(avm, vvm, back)
            SPage.ABOUT -> AboutPage(back)
        }
    }
}

@Composable
fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
            .clip(RoundedCornerShape(22.dp)).background(Pal.Surface),
        content = content
    )
}

@Composable
fun CategoryRow(icon: ImageVector, tint: Color, title: String, subtitle: String, divider: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(tint.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = tint) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Pal.Text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Pal.Muted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(6.dp))
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Pal.Muted)
    }
    if (divider) HorizontalDivider(color = Pal.Bg, modifier = Modifier.padding(start = 72.dp))
}

@Composable
fun SubPage(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ScreenFrame(title, onBack = onBack) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            content()
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
fun ToggleRow(title: String, subtitle: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    SettingRow(title, subtitle, { onChange(!checked) }) {
        Switch(checked = checked, onCheckedChange = onChange, colors = switchColors())
    }
}

@Composable
fun SettingsHome(avm: PlayerViewModel, vvm: VideoViewModel) {
    val royal = Store.royalIdx
    val themeLabel = if (royal in RoyalThemes.indices) RoyalThemes[royal].name else Themes[Store.themeIdx.coerceIn(0, Themes.lastIndex)].name
    ScreenFrame("Settings") {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            SectionTitle("Look & feel")
            SettingsGroup {
                CategoryRow(Icons.Rounded.Palette, Pal.Accent, "Appearance & Themes",
                    "$themeLabel • Royal Themes • accent • layout") { SettingsNav.go(SPage.APPEARANCE) }
                CategoryRow(Icons.Rounded.Tune, Pal.Accent2, "Player customisation",
                    "Control layout, seek bar, gestures, intervals", divider = false) { SettingsNav.go(SPage.PLAYER) }
            }
            SectionTitle("Media")
            SettingsGroup {
                CategoryRow(Icons.Rounded.MusicNote, Color(0xFFFF7AB6), "Audio",
                    "Equalizer, volume safety, visualizer") { SettingsNav.go(SPage.AUDIO) }
                CategoryRow(Icons.Rounded.Movie, Color(0xFFFFB86B), "Video",
                    "Aspect, orientation, subtitles, audio tracks") { SettingsNav.go(SPage.VIDEO) }
                CategoryRow(Icons.Rounded.PlayArrow, Color(0xFF8AB4FF), "Playback behaviour",
                    "Resume, restore queue, haptics, startup") { SettingsNav.go(SPage.BEHAVIOUR) }
                CategoryRow(Icons.Rounded.Folder, Color(0xFF7DD3A8), "Library management",
                    "${avm.all.size} songs • ${vvm.all.size} videos • folders & rescan", divider = false) { SettingsNav.go(SPage.LIBRARY) }
            }
            SectionTitle("Tools")
            SettingsGroup {
                CategoryRow(Icons.Rounded.Timer, Color(0xFF9FE870), "Sleep timer",
                    if (avm.sleepActive) "Timer running" else "Presets, custom, stop after track") { SettingsNav.go(SPage.SLEEP) }
                CategoryRow(Icons.Rounded.Storage, Color(0xFFFF6B6B), "Storage & advanced",
                    "Cache, history, private folder, reset", divider = false) { SettingsNav.go(SPage.STORAGE) }
            }
            SectionTitle("More")
            SettingsGroup {
                CategoryRow(Icons.Rounded.Info, Pal.Muted, "About Resonance",
                    "Version 4.0 • Developed by Lawlite \uD83E\uDD0D", divider = false) { SettingsNav.go(SPage.ABOUT) }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

// ------------------------------------------------------------ appearance & themes
@Composable
fun AppearancePage(onBack: () -> Unit) {
    var accent by remember { mutableStateOf(Store.accentIdx) }
    var theme by remember { mutableStateOf(Store.themeIdx) }
    var royal by remember { mutableStateOf(Store.royalIdx) }
    var anim by remember { mutableStateOf(Store.animations) }
    var confirmReset by remember { mutableStateOf(false) }
    SubPage("Appearance & Themes", onBack) {
        SectionTitle("Royal Themes")
        SettingsGroup {
            CategoryRow(
                Icons.Rounded.Star, Color(0xFFD4AF37), "Royal Themes",
                if (royal in RoyalThemes.indices) "${RoyalThemes[royal].name} is active" else "Royal Gold • Emerald Royal • Platinum Chromium",
                divider = false
            ) { SettingsNav.go(SPage.THEMES) }
        }
        SectionTitle("Accent colour")
        Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            AccentPresets.forEachIndexed { i, p ->
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(p.a).clickable {
                        accent = i; royal = -1
                        Store.accentIdx = i; Store.royalIdx = -1
                        applyStoredTheme()
                    },
                    contentAlignment = Alignment.Center
                ) { if (accent == i && royal < 0) Icon(Icons.Rounded.Check, null, tint = Color.Black) }
            }
        }
        SectionTitle("Base theme")
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Themes.forEachIndexed { i, th ->
                Chip(th.name, theme == i && royal < 0) {
                    theme = i; royal = -1
                    Store.themeIdx = i; Store.royalIdx = -1
                    applyStoredTheme()
                }
            }
        }
        SectionTitle("Layout & tiles")
        OptionRow("Layout", listOf("List", "Grid", "Compact grid"), Look.layout) { Look.layout = it; Store.layoutMode = it }
        OptionRow("Tile size", listOf("Small", "Medium", "Large"), Look.tile) { Look.tile = it; Store.tileSize = it }
        OptionRow("Tile style", listOf("Glass", "Solid", "Outline"), Look.style) { Look.style = it; Store.tileStyle = it }
        val sl = SliderDefaults.colors(thumbColor = Pal.Accent, activeTrackColor = Pal.Accent, inactiveTrackColor = Pal.Surface2)
        Text("Corner radius: ${Look.radius} dp", color = Pal.Text, modifier = Modifier.padding(start = 20.dp, top = 12.dp))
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
        SectionTitle("Motion")
        SettingsGroup {
            ToggleRow("Interface animations", "Screen transitions and splash. Turn off for instant screens.", anim) {
                anim = it; Store.animations = it
            }
        }
        SectionTitle("Reset")
        SettingsGroup {
            SettingRow("Reset appearance", "Back to the default Resonance look", { confirmReset = true })
        }
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = Pal.Surface2,
            title = { Text("Reset appearance?", color = Pal.Text) },
            text = { Text("Theme, accent, layout and tile style return to the defaults.", color = Pal.Muted) },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    Store.royalIdx = -1; Store.themeIdx = 0; Store.accentIdx = 0
                    Store.layoutMode = 0; Store.tileSize = 1; Store.cornerRadius = 16; Store.tileGap = 8; Store.tileStyle = 0
                    accent = 0; theme = 0; royal = -1
                    applyStoredTheme(); Look.load()
                    Toasts.show("Appearance reset")
                }) { Text("Reset", color = Pal.Accent) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel", color = Pal.Muted) } }
        )
    }
}

@Composable
fun ThemeCard(
    name: String, tagline: String, bg: Color, s1: Color, grad: List<Color>, accent: Color, text: Color, border: Color,
    selected: Boolean, previewing: Boolean, onPreview: () -> Unit, onApply: () -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
            .clip(shape).background(bg)
            .border(if (selected) 2.dp else 1.dp, if (selected) accent else border, shape)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(name, color = text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(tagline, color = text.copy(alpha = 0.6f), fontSize = 12.sp)
            }
            if (selected || previewing) {
                Text(
                    if (selected) "SELECTED" else "PREVIEWING", color = Color.Black, fontSize = 10.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(accent).padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(grad)),
                contentAlignment = Alignment.Center
            ) { Text("Play", color = Color.Black, fontWeight = FontWeight.Bold) }
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, accent, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) { Text("Shuffle", color = accent) }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(s1)
                .border(1.dp, border, RoundedCornerShape(14.dp)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(grad)))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Sample song", color = text, fontSize = 14.sp)
                Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(border)) {
                    Box(Modifier.fillMaxWidth(0.45f).height(4.dp).background(Brush.horizontalGradient(grad)))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = onPreview, colors = ButtonDefaults.outlinedButtonColors(contentColor = accent)) { Text("Preview") }
            Button(
                onClick = onApply,
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
            ) { Text(if (selected) "Applied" else "Apply") }
        }
    }
}

@Composable
fun ThemesPage(onBack: () -> Unit) {
    var applied by remember { mutableStateOf(Store.royalIdx) }
    var previewing by remember { mutableStateOf<Int?>(null) }
    // leaving the page without pressing Apply restores the saved theme
    DisposableEffect(Unit) { onDispose { applyStoredTheme() } }
    SubPage("Royal Themes", onBack) {
        Text(
            "Preview shows the theme live across this screen. Apply keeps it for the whole app.",
            color = Pal.Muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
        )
        ThemeCard(
            "Default Resonance", "Charcoal with cyan & violet",
            Color(0xFF07080C), Color(0xFF10131B), listOf(Color(0xFF6EE7F9), Color(0xFFA78BFA)),
            Color(0xFF6EE7F9), Color(0xFFEAEFF7), Color(0x22FFFFFF),
            selected = applied < 0, previewing = previewing == -1,
            onPreview = { previewing = -1; applyBasic(0, 0) },
            onApply = {
                applied = -1; previewing = null
                Store.royalIdx = -1; Store.themeIdx = 0; Store.accentIdx = 0
                applyStoredTheme(); Toasts.show("Default Resonance applied")
            }
        )
        RoyalThemes.forEach { t ->
            ThemeCard(
                t.name, t.tagline, t.bg, t.s1, t.grad, t.accent, t.text, t.border,
                selected = applied == t.id, previewing = previewing == t.id,
                onPreview = { previewing = t.id; applyRoyal(t.id) },
                onApply = {
                    applied = t.id; previewing = null
                    Store.royalIdx = t.id
                    applyRoyal(t.id); Toasts.show("${t.name} applied")
                }
            )
        }
        SettingsGroup {
            SettingRow("Reset to default", "Return to the default Resonance theme", {
                applied = -1; previewing = null
                Store.royalIdx = -1; Store.themeIdx = 0; Store.accentIdx = 0
                applyStoredTheme(); Toasts.show("Theme reset")
            })
        }
    }
}

// ------------------------------------------------------------ player customisation
@Composable
fun PlayerCustomPage(onBack: () -> Unit) {
    var seekStep by remember { mutableStateOf(Store.seekStep) }
    var hideDelay by remember { mutableStateOf(Store.hideDelay) }
    var gDouble by remember { mutableStateOf(Store.gestDouble) }
    var gBright by remember { mutableStateOf(Store.gestBright) }
    var gVolume by remember { mutableStateOf(Store.gestVolume) }
    var gSeek by remember { mutableStateOf(Store.gestSeek) }
    var gHold by remember { mutableStateOf(Store.gestHold) }
    fun on(bits: Int, f: Int) = (bits and f) != 0
    SubPage("Player customisation", onBack) {
        SectionTitle("Music player look")
        MusicUiPreview()
        OptionRow("Play button", listOf("Gradient", "Glass ring", "Squircle", "Solid", "Outline"), MusicUi.play) { MusicUi.play = it; Store.mpPlay = it }
        OptionRow("Control buttons", listOf("Plain", "Glass", "Outlined"), MusicUi.ctrl) { MusicUi.ctrl = it; Store.mpCtrl = it }
        OptionRow("Seek bar", listOf("Classic", "Thin dot", "Wavy", "Waveform bars", "Gradient pill"), MusicUi.seek) { MusicUi.seek = it; Store.mpSeek = it }
        OptionRow("Artwork", listOf("Rounded", "Vinyl (spins)", "Square", "Big round"), MusicUi.art) { MusicUi.art = it; Store.mpArt = it }
        OptionRow("Now Playing background", listOf("Album tint", "Solid", "Accent glow"), MusicUi.bg) { MusicUi.bg = it; Store.mpBg = it }
        SettingsGroup {
            ToggleRow("Show format badge", "MP3 • 44.1 kHz • 320 kbps under the title", MusicUi.tech) { MusicUi.tech = it; Store.mpTech = it }
        }

        SectionTitle("Music controls (play button stays centred)")
        SettingsGroup {
            ToggleRow("Shuffle", null, on(Controls.mc, MC.SHUFFLE)) { Controls.toggleMc(MC.SHUFFLE) }
            ToggleRow("Previous", null, on(Controls.mc, MC.PREV)) { Controls.toggleMc(MC.PREV) }
            ToggleRow("Next", null, on(Controls.mc, MC.NEXT)) { Controls.toggleMc(MC.NEXT) }
            ToggleRow("Repeat", null, on(Controls.mc, MC.REPEAT)) { Controls.toggleMc(MC.REPEAT) }
            ToggleRow("Speed", null, on(Controls.mc, MC.SPEED)) { Controls.toggleMc(MC.SPEED) }
            ToggleRow("Sleep timer", null, on(Controls.mc, MC.SLEEP)) { Controls.toggleMc(MC.SLEEP) }
            ToggleRow("Queue", null, on(Controls.mc, MC.QUEUE)) { Controls.toggleMc(MC.QUEUE) }
            ToggleRow("Favourite", null, on(Controls.mc, MC.FAV)) { Controls.toggleMc(MC.FAV) }
        }

        SectionTitle("Video controls (play button stays centred)")
        SettingsGroup {
            ToggleRow("Previous", null, on(Controls.vc, VC.PREV)) { Controls.toggleVc(VC.PREV) }
            ToggleRow("Rewind", null, on(Controls.vc, VC.REW)) { Controls.toggleVc(VC.REW) }
            ToggleRow("Forward", null, on(Controls.vc, VC.FWD)) { Controls.toggleVc(VC.FWD) }
            ToggleRow("Next", null, on(Controls.vc, VC.NEXT)) { Controls.toggleVc(VC.NEXT) }
            ToggleRow("Lock", "Locks the screen so touches are ignored", on(Controls.vc, VC.LOCK)) { Controls.toggleVc(VC.LOCK) }
            ToggleRow("Rotate", null, on(Controls.vc, VC.ROTATE)) { Controls.toggleVc(VC.ROTATE) }
            ToggleRow("Aspect ratio", null, on(Controls.vc, VC.ASPECT)) { Controls.toggleVc(VC.ASPECT) }
            ToggleRow("Speed", null, on(Controls.vc, VC.SPEED)) { Controls.toggleVc(VC.SPEED) }
            ToggleRow("Repeat", null, on(Controls.vc, VC.REPEAT)) { Controls.toggleVc(VC.REPEAT) }
            ToggleRow("Audio track", null, on(Controls.vc, VC.AUDIO)) { Controls.toggleVc(VC.AUDIO) }
            ToggleRow("Subtitles", null, on(Controls.vc, VC.SUBS)) { Controls.toggleVc(VC.SUBS) }
        }
        SettingsGroup {
            SettingRow("Restore default layout", "Show every control again", { Controls.reset(); Toasts.show("Control layout restored") })
        }

        SectionTitle("Seek & controls")
        OptionRow("Seek interval", listOf(5, 10, 30).map { "$it s" }, listOf(5, 10, 30).indexOf(seekStep)) {
            seekStep = listOf(5, 10, 30)[it]; Store.seekStep = seekStep
        }
        OptionRow(
            "Auto-hide controls (Never = they stay on screen)",
            listOf("Never hide", "2 s", "3 s", "5 s", "8 s"),
            listOf(0, 2, 3, 5, 8).indexOf(hideDelay)
        ) { hideDelay = listOf(0, 2, 3, 5, 8)[it]; Store.hideDelay = hideDelay }

        SectionTitle("Video gestures")
        SettingsGroup {
            ToggleRow("Double-tap to seek / play", "Left and right thirds skip, centre play/pause", gDouble) { gDouble = it; Store.gestDouble = it }
            ToggleRow("Swipe for brightness", "Vertical swipe on the left half", gBright) { gBright = it; Store.gestBright = it }
            ToggleRow("Swipe for volume", "Vertical swipe on the right half", gVolume) { gVolume = it; Store.gestVolume = it }
            ToggleRow("Swipe to seek", "Horizontal swipe", gSeek) { gSeek = it; Store.gestSeek = it }
            ToggleRow("Hold for 2x speed", "Press and hold anywhere", gHold) { gHold = it; Store.gestHold = it }
        }
    }
}

// ------------------------------------------------------------ audio
@Composable
fun AudioSettingsPage(avm: PlayerViewModel, onBack: () -> Unit) {
    var skip by remember { mutableStateOf(Store.skipSilence) }
    var cap by remember { mutableStateOf(Store.volumeCap) }
    var headroom by remember { mutableStateOf(Store.autoHeadroom) }
    var hires by remember { mutableStateOf(Store.hiRes) }
    SubPage("Audio", onBack) {
        SectionTitle("Tools")
        SettingsGroup {
            SettingRow("Equalizer, bass boost, loudness", "Tune the sound", { Nav.go(Screen.EQ) })
            SettingRow("Music visualizer", "7 animated styles", { Nav.go(Screen.VISUALIZER) })
        }
        SectionTitle("Volume behaviour")
        SettingsGroup {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Volume limit: ${(cap * 100).roundToInt()}%", color = Pal.Text, fontSize = 16.sp)
                Text("Caps the app's output level to protect your ears and speakers.", color = Pal.Muted, fontSize = 13.sp)
                Slider(
                    value = cap,
                    onValueChange = { cap = it; Store.volumeCap = it; AudioFx.refreshVolume() },
                    valueRange = 0.2f..1f,
                    colors = SliderDefaults.colors(thumbColor = Pal.Accent, activeTrackColor = Pal.Accent, inactiveTrackColor = Pal.Surface2)
                )
            }
            ToggleRow("Anti-distortion headroom", "Lowers level automatically when EQ or bass boost would clip", headroom) {
                headroom = it; Store.autoHeadroom = it; AudioFx.refreshVolume()
            }
        }
        SectionTitle("Enhancements")
        SettingsGroup {
            ToggleRow("Skip silence", "Trim silent gaps inside tracks", skip) { skip = it; avm.setSkipSilence(it) }
            ToggleRow("Hi-res float output", "For 24-bit files. Off is safest; may distort on some phones. Applies after you close and reopen the app.", hires) {
                hires = it; Store.hiRes = it
            }
        }
        SectionTitle("Output")
        SettingsGroup {
            SettingRow("Audio output", "Follows your phone: speaker, wired or Bluetooth. Change it from Android's volume panel.")
        }
    }
}

// ------------------------------------------------------------ video
@Composable
fun SubtitleStyleEditor(onChange: () -> Unit = {}) {
    var size by remember { mutableStateOf(Store.subSize) }
    var color by remember { mutableStateOf(Store.subColor) }
    var bg by remember { mutableStateOf(Store.subBg) }
    OptionRow("Subtitle size", listOf("Small", "Normal", "Large", "Larger", "Huge"), size) { size = it; Store.subSize = it; onChange() }
    OptionRow("Subtitle colour", listOf("White", "Yellow", "Cyan", "Green", "Pink"), color) { color = it; Store.subColor = it; onChange() }
    OptionRow("Subtitle background", listOf("None", "Soft", "Solid"), bg) { bg = it; Store.subBg = it; onChange() }
}

private val langCodes = listOf("", "en", "ta", "hi", "te", "ml", "kn", "ja", "ko")
private val langNames = listOf("Auto", "English", "Tamil", "Hindi", "Telugu", "Malayalam", "Kannada", "Japanese", "Korean")

@Composable
fun VideoSettingsPage(onBack: () -> Unit) {
    var aspect by remember { mutableStateOf(Store.aspectMode) }
    var orient by remember { mutableStateOf(Store.videoOrientation) }
    var speed by remember { mutableStateOf(Store.defaultSpeed) }
    var subsOn by remember { mutableStateOf(Store.subsDefault) }
    var audioLang by remember { mutableStateOf(Store.prefAudioLang) }
    var subLang by remember { mutableStateOf(Store.prefSubLang) }
    val speeds = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)
    SubPage("Video", onBack) {
        OptionRow("Default aspect ratio", listOf("Fit", "Fill (crop)", "Stretch", "Original", "16:9", "4:3"), aspect) { aspect = it; Store.aspectMode = it }
        OptionRow("Default orientation", listOf("Landscape", "Portrait", "Auto-rotate"), orient) { orient = it; Store.videoOrientation = it }
        OptionRow("Default playback speed", speeds.map { it.toString().removeSuffix(".0") + "x" }, speeds.indexOf(speed).coerceAtLeast(1)) {
            speed = speeds[it]; Store.defaultSpeed = speed
        }
        SectionTitle("Subtitles")
        SettingsGroup {
            ToggleRow("Show subtitles by default", "Off keeps them hidden until you pick a track", subsOn) { subsOn = it; Store.subsDefault = it }
        }
        OptionRow("Preferred subtitle language", langNames, langCodes.indexOf(subLang).coerceAtLeast(0)) { subLang = langCodes[it]; Store.prefSubLang = subLang }
        SubtitleStyleEditor()
        SectionTitle("Audio tracks")
        OptionRow("Preferred audio language", langNames, langCodes.indexOf(audioLang).coerceAtLeast(0)) { audioLang = langCodes[it]; Store.prefAudioLang = audioLang }
        SettingsGroup {
            SettingRow("Subtitle delay", "ExoPlayer cannot shift subtitle timing, so this is not offered. Use another subtitle file if timing is off.")
            val ms = Store.lastStartMs
            SettingRow("Last video start time", if (ms > 0) "$ms ms from tap to first frame" else "Play a video to measure")
        }
    }
}

// ------------------------------------------------------------ playback behaviour
@Composable
fun BehaviourPage(onBack: () -> Unit) {
    var start by remember { mutableStateOf(Store.startMode) }
    var restore by remember { mutableStateOf(Store.restoreQueue) }
    var haptics by remember { mutableStateOf(Store.haptics) }
    var resume by remember { mutableStateOf(Store.resumeMode) }
    SubPage("Playback behaviour", onBack) {
        OptionRow("Video resume", listOf("Ask me", "Always resume", "Start over"), resume) { resume = it; Store.resumeMode = it }
        SettingsGroup {
            ToggleRow("Restore last queue", "Continue the last song where you stopped when you reopen the app", restore) {
                restore = it; Store.restoreQueue = it
            }
            ToggleRow("Haptic feedback", "Gentle vibration on play and selection", haptics) { haptics = it; Store.haptics = it }
        }
        SectionTitle("When the app opens")
        SettingsGroup {
            listOf("" to "Ask me every time", "audio" to "Open Music", "video" to "Open Videos").forEach { (key, label) ->
                SettingRow(label, null, { start = key; Store.startMode = key }) {
                    RadioButton(
                        selected = start == key,
                        onClick = { start = key; Store.startMode = key },
                        colors = RadioButtonDefaults.colors(selectedColor = Pal.Accent)
                    )
                }
            }
        }
        SectionTitle("Background playback")
        SettingsGroup {
            SettingRow("Music keeps playing", "Music continues with the screen off or the app closed, with notification and lock-screen controls. Videos pause when you leave, or continue in Picture-in-Picture.")
        }
    }
}

// ------------------------------------------------------------ library
@Composable
fun LibraryPage(avm: PlayerViewModel, vvm: VideoViewModel, onBack: () -> Unit) {
    var minSec by remember { mutableStateOf(Store.minAudioSec) }
    var minMenu by remember { mutableStateOf(false) }
    SubPage("Library management", onBack) {
        SectionTitle("Folders")
        SettingsGroup {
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
        }
        SectionTitle("Filtering")
        SettingsGroup {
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
        }
        SectionTitle("Scan & refresh")
        SettingsGroup {
            SettingRow(
                "Scan media",
                if (avm.scanning) "Scanning…" else "Find new, changed and deleted files in all folders",
                { avm.rescan() }
            )
            SettingRow("Auto refresh", "The library also refreshes by itself when files are added or removed")
        }
        SectionTitle("Sorting")
        SettingsGroup {
            SettingRow("Sort order", "Use the sort button in Music or Videos: name, date added, recently played, duration, artist, album, custom order")
        }
    }
}

// ------------------------------------------------------------ sleep timer
@Composable
fun SleepPage(avm: PlayerViewModel, onBack: () -> Unit) {
    var custom by remember { mutableStateOf("") }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(avm.sleepEndAt) {
        while (avm.sleepEndAt > 0L) {
            nowMs = System.currentTimeMillis()
            kotlinx.coroutines.delay(15_000)
        }
    }
    val status = when {
        avm.sleepAfterTrack -> "Music will pause when the current track ends"
        avm.sleepEndAt > 0L -> "Music pauses in ${((avm.sleepEndAt - nowMs) / 60_000L + 1).coerceAtLeast(1)} min"
        else -> "No timer running"
    }
    SubPage("Sleep timer", onBack) {
        SettingsGroup { SettingRow("Status", status) }
        OptionRow("Preset durations", listOf("15 min", "30 min", "45 min", "60 min", "90 min"), -1) {
            avm.setSleep(listOf(15, 30, 45, 60, 90)[it])
            Toasts.show("Sleep timer set")
        }
        SectionTitle("Custom duration")
        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            TextField(
                value = custom, onValueChange = { v -> custom = v.filter { it.isDigit() }.take(3) },
                singleLine = true, placeholder = { Text("Minutes") }, colors = fieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(12.dp))
            Button(
                onClick = {
                    val m = custom.toIntOrNull() ?: 0
                    if (m > 0) { avm.setSleep(m); custom = ""; Toasts.show("Sleep timer set for $m min") }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Pal.Accent, contentColor = Color.Black)
            ) { Text("Start") }
        }
        SectionTitle("Other")
        SettingsGroup {
            SettingRow("Stop after current track", "Pause music when this song finishes", { avm.setSleepEndOfTrack() })
            SettingRow("Cancel timer", "Turn off any running timer", { avm.setSleep(0); Toasts.show("Sleep timer cancelled") })
        }
        Text("Video has its own timer in the player menu.", color = Pal.Muted, fontSize = 12.sp, modifier = Modifier.padding(20.dp))
    }
}

// ------------------------------------------------------------ storage & advanced
private fun dirSize(f: File): Long = if (!f.exists()) 0L else f.walkTopDown().filter { it.isFile }.sumOf { it.length() }

@Composable
fun StoragePage(avm: PlayerViewModel, vvm: VideoViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var cacheBytes by remember { mutableLongStateOf(dirSize(ctx.cacheDir)) }
    var confirmHistory by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    SubPage("Storage & advanced", onBack) {
        SectionTitle("Storage")
        SettingsGroup {
            SettingRow("Music library", "${avm.raw.size} songs • ${fmtSize(avm.raw.sumOf { it.size })}")
            SettingRow("Video library", "${vvm.raw.size} videos • ${fmtSize(vvm.raw.sumOf { it.size })}")
            SettingRow("App data", fmtSize(dirSize(ctx.filesDir)))
            SettingRow("Cache", fmtSize(cacheBytes))
        }
        SectionTitle("Maintenance")
        SettingsGroup {
            SettingRow("Clear temporary cache", "Frees cache and thumbnails. They are rebuilt when needed.", {
                runCatching { ctx.cacheDir.listFiles()?.forEach { it.deleteRecursively() } }
                ArtLoader.clear()
                cacheBytes = dirSize(ctx.cacheDir)
                Toasts.show("Cache cleared")
            })
            SettingRow("Clear playback history", "Recently played and most played. Favourites and playlists are kept.", { confirmHistory = true })
            SettingRow("Reset settings", "Appearance and behaviour back to defaults. Playlists, favourites and history are kept.", { confirmReset = true })
        }
        SectionTitle("Security")
        SettingsGroup {
            SettingRow(
                "Private folder",
                if (Vault.hasLock()) "Locked with ${Store.vaultMethod} • fingerprint ${if (Store.vaultBio) "on" else "off"}" else "Set up a PIN, pattern or fingerprint",
                { Nav.go(Screen.VAULT) }
            )
            SettingRow("Offline only", "Resonance has no internet permission. Nothing leaves your device.")
        }
    }
    if (confirmHistory) {
        AlertDialog(
            onDismissRequest = { confirmHistory = false },
            containerColor = Pal.Surface2,
            title = { Text("Clear playback history?", color = Pal.Text) },
            text = { Text("This removes recently played and most played for music and videos.", color = Pal.Muted) },
            confirmButton = {
                TextButton(onClick = {
                    confirmHistory = false
                    avm.clearHistory(); vvm.clearHistory()
                    Toasts.show("History cleared")
                }) { Text("Clear", color = Color(0xFFFF6B6B)) }
            },
            dismissButton = { TextButton(onClick = { confirmHistory = false }) { Text("Cancel", color = Pal.Muted) } }
        )
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = Pal.Surface2,
            title = { Text("Reset settings?", color = Pal.Text) },
            text = { Text("Your playlists, favourites, history, resume points and private folder are kept.", color = Pal.Muted) },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    Store.resetSettings()
                    applyStoredTheme(); Look.load(); MusicUi.load(); Controls.load()
                    Toasts.show("Settings reset")
                }) { Text("Reset", color = Color(0xFFFF6B6B)) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel", color = Pal.Muted) } }
        )
    }
}

// ------------------------------------------------------------ about
@Composable
fun AboutPage(onBack: () -> Unit) {
    SubPage("About Resonance", onBack) {
        SettingsGroup {
            SettingRow("Resonance", "Your Music. Your Videos. Your Experience.")
            SettingRow("Version", "4.0")
            SettingRow("Developed by", "Lawlite \uD83E\uDD0D")
        }
        SectionTitle("Technology")
        SettingsGroup {
            SettingRow("Playback engine", "Media3 ExoPlayer with FFmpeg software decoders as fallback")
            SettingRow(
                "Formats",
                "Audio: MP3, AAC/M4A, FLAC, WAV, OGG, Opus, AC3, DTS and more. Video: MP4, MKV, WebM, AVI, MOV, TS and more. Final support depends on your phone's codecs."
            )
        }
        SectionTitle("Licences")
        SettingsGroup {
            SettingRow("Open-source components", "Jetpack Compose and Media3 (Apache 2.0). FFmpeg decoders via NextLib (GPL/LGPL).")
            SettingRow("Project", "Offline-first media player. No ads, no tracking, no account.")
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
        modifier.clip(RoundedCornerShape(50)).background(Pal.Glass).clickable(onClick = onClick)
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


@Composable
fun OptionRow(title: String, options: List<String>, selected: Int, onPick: (Int) -> Unit) {
    Text(title, color = Pal.Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 20.dp, top = 8.dp))
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        options.forEachIndexed { i, n -> Chip(n, selected == i) { onPick(i) } }
    }
}

@Composable
fun MusicUiPreview() {
    var p by remember { mutableFloatStateOf(0.45f) }
    Column(
        Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth()
            .clip(RoundedCornerShape(20.dp)).background(Pal.Surface).padding(16.dp)
    ) {
        SeekBar(value = p, playing = true, onChange = { p = it }, onDone = {})
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            CtrlButton(Icons.Rounded.Shuffle, {}, size = 42.dp, active = true)
            CtrlButton(Icons.Rounded.SkipPrevious, {}, size = 50.dp)
            PlayButton(true, 62.dp) {}
            CtrlButton(Icons.Rounded.SkipNext, {}, size = 50.dp)
            CtrlButton(Icons.Rounded.Repeat, {}, size = 42.dp)
        }
    }
}
