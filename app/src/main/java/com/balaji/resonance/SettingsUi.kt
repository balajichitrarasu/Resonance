package com.balaji.resonance

import androidx.compose.foundation.background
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
fun ChooserScreen() {
    var keep by remember { mutableStateOf(false) }
    fun pick(s: Screen) {
        if (keep) Store.startMode = if (s == Screen.AUDIO) "audio" else "video"
        Nav.go(s)
    }
    Column(
        Modifier.fillMaxSize().background(Pal.Bg).statusBarsPadding().navigationBarsPadding().padding(24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Resonance", color = Pal.Text, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                Text("What do you want to play?", color = Pal.Muted, fontSize = 15.sp)
            }
            IconButton(onClick = { Nav.go(Screen.SETTINGS) }) { Icon(Icons.Rounded.Settings, null, tint = Pal.Text) }
        }
        Spacer(Modifier.height(24.dp))
        ModeCard(
            "Music", "Songs, albums, playlists, equalizer, queue",
            Icons.Rounded.MusicNote, listOf(Pal.Accent, Pal.Accent2), Modifier.weight(1f)
        ) { pick(Screen.AUDIO) }
        Spacer(Modifier.height(16.dp))
        ModeCard(
            "Videos", "Every format • audio tracks • subtitles • resume",
            Icons.Rounded.Movie, listOf(Pal.Accent2, Pal.Accent), Modifier.weight(1f)
        ) { pick(Screen.VIDEO) }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.clickable { keep = !keep }, verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = keep, onCheckedChange = { keep = it },
                colors = CheckboxDefaults.colors(checkedColor = Pal.Accent, checkmarkColor = Color.Black)
            )
            Text("Remember my choice (change later in Settings)", color = Pal.Muted, fontSize = 13.sp)
        }
    }
}

@Composable
fun ModeCard(title: String, sub: String, icon: ImageVector, colors: List<Color>, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(colors))
            .clickable(onClick = onClick).padding(24.dp)
    ) {
        Icon(icon, null, tint = Color.Black.copy(alpha = 0.85f), modifier = Modifier.size(64.dp).align(Alignment.TopStart))
        Column(Modifier.align(Alignment.BottomStart)) {
            Text(title, color = Color.Black, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = Color.Black.copy(alpha = 0.7f), fontSize = 14.sp)
        }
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
            SettingRow("Rescan libraries", "Pick up newly added files", { avm.load(); vvm.load() })

            SectionTitle("Music playback")
            SettingRow("Equalizer, bass boost, loudness", "Tune the sound", { Nav.go(Screen.EQ) })
            SettingRow("Skip silence", "Trim silent gaps inside tracks") {
                Switch(checked = skip, onCheckedChange = { skip = it; avm.setSkipSilence(it) }, colors = switchColors())
            }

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
