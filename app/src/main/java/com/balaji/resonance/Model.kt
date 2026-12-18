package com.balaji.resonance

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

object Pal {
    var Bg by mutableStateOf(Color(0xFF07080C))
    var Surface by mutableStateOf(Color(0xFF10131B))
    var Surface2 by mutableStateOf(Color(0xFF1A1F2C))
    var Accent by mutableStateOf(Color(0xFF6EE7F9))
    var Accent2 by mutableStateOf(Color(0xFFA78BFA))
    var Text by mutableStateOf(Color(0xFFEAEFF7))
    var Muted by mutableStateOf(Color(0xFF8A94A8))
    var Border by mutableStateOf(Color(0x22FFFFFF))
    var Glass by mutableStateOf(Color(0x1AFFFFFF))
    var Grad by mutableStateOf(listOf(Color(0xFF6EE7F9), Color(0xFFA78BFA)))
}

data class AccentPreset(val name: String, val a: Color, val b: Color)

val AccentPresets = listOf(
    AccentPreset("Cyan", Color(0xFF6EE7F9), Color(0xFFA78BFA)),
    AccentPreset("Violet", Color(0xFFA78BFA), Color(0xFF6EE7F9)),
    AccentPreset("Pink", Color(0xFFFF5CA8), Color(0xFFFFB86B)),
    AccentPreset("Lime", Color(0xFFA3E635), Color(0xFF22D3EE)),
    AccentPreset("Orange", Color(0xFFFB923C), Color(0xFFF472B6))
)

fun applyAmoled(on: Boolean) {
    Pal.Bg = if (on) Color(0xFF000000) else Color(0xFF07080C)
    Pal.Surface = if (on) Color(0xFF0A0A0C) else Color(0xFF10131B)
    Pal.Surface2 = if (on) Color(0xFF15161B) else Color(0xFF1A1F2C)
}

fun applyAccent(i: Int) {
    val p = AccentPresets[i.coerceIn(0, AccentPresets.lastIndex)]
    Pal.Accent = p.a
    Pal.Accent2 = p.b
    Pal.Grad = listOf(p.a, p.b)
}

// ------------------------------------------------------------------ audio
data class Track(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val dateAdded: Long,
    val year: Int,
    val size: Long,
    val trackNo: Int,
    val path: String
) {
    val folder: String = path.substringBeforeLast('/', "")
    val ext: String = path.substringAfterLast('.', "").uppercase()
}

enum class SortField(val label: String, val defaultAsc: Boolean) {
    TITLE("Title", true),
    ARTIST("Artist", true),
    ALBUM("Album", true),
    DATE_ADDED("Date added", false),
    DURATION("Duration", false),
    YEAR("Year", false),
    SIZE("File size", false),
    FOLDER("Folder", true),
    RECENT("Recently played", true),
    CUSTOM("Custom order", true)
}

enum class GroupKind { ALBUM, ARTIST, FOLDER, PLAYLIST }

data class Group(
    val kind: GroupKind,
    val key: String,
    val title: String,
    val subtitle: String,
    val tracks: List<Track>
)

data class Playlist(val name: String, val ids: List<Long>)
data class FolderStat(val path: String, val count: Int)

private val ci = String.CASE_INSENSITIVE_ORDER
private val byTitle: Comparator<Track> = compareBy<Track, String>(ci) { it.title }

fun sortTracks(list: List<Track>, f: SortField, asc: Boolean): List<Track> {
    val cmp: Comparator<Track> = when (f) {
        SortField.TITLE -> byTitle
        SortField.ARTIST -> compareBy<Track, String>(ci) { it.artist }.thenBy(ci) { it.album }.thenBy { it.trackNo }.then(byTitle)
        SortField.ALBUM -> compareBy<Track, String>(ci) { it.album }.thenBy { it.trackNo }.then(byTitle)
        SortField.DATE_ADDED -> compareBy<Track> { it.dateAdded }.then(byTitle)
        SortField.DURATION -> compareBy<Track> { it.durationMs }.then(byTitle)
        SortField.YEAR -> compareBy<Track> { it.year }.then(byTitle)
        SortField.SIZE -> compareBy<Track> { it.size }.then(byTitle)
        SortField.FOLDER -> compareBy<Track, String>(ci) { it.folder }.then(byTitle)
        SortField.RECENT, SortField.CUSTOM -> byTitle
    }
    return if (asc) list.sortedWith(cmp) else list.sortedWith(cmp.reversed())
}

fun songsLabel(n: Int) = if (n == 1) "1 song" else "$n songs"
fun videosLabel(n: Int) = if (n == 1) "1 video" else "$n videos"

fun folderName(path: String): String = path.trimEnd('/').substringAfterLast('/').ifEmpty { "Root" }

fun buildGroups(src: List<Track>, kind: GroupKind, f: SortField, asc: Boolean): List<Group> {
    val map: Map<String, List<Track>> = when (kind) {
        GroupKind.ALBUM -> src.groupBy { "${it.albumId}|${it.album}" }
        GroupKind.ARTIST -> src.groupBy { it.artist }
        GroupKind.FOLDER -> src.groupBy { it.folder }
        GroupKind.PLAYLIST -> emptyMap()
    }
    val groups = map.map { (key, list) ->
        val first = list.first()
        val k = "${kind.name}:$key"
        when (kind) {
            GroupKind.ALBUM -> Group(kind, k, first.album, "${first.artist} • ${songsLabel(list.size)}",
                list.sortedWith(compareBy<Track> { it.trackNo }.then(byTitle)))
            GroupKind.ARTIST -> Group(kind, k, first.artist,
                "${list.map { it.album }.distinct().size} albums • ${songsLabel(list.size)}", list)
            else -> Group(kind, k, folderName(first.folder), first.folder, list)
        }
    }
    val cmp: Comparator<Group> =
        if (f == SortField.DATE_ADDED) compareBy<Group> { g -> g.tracks.maxOf { it.dateAdded } }
        else compareBy<Group, String>(ci) { it.title }
    return if (asc) groups.sortedWith(cmp) else groups.sortedWith(cmp.reversed())
}

// ------------------------------------------------------------------ video
data class VideoItem(
    val id: Long,
    val uri: Uri,
    val title: String,
    val durationMs: Long,
    val size: Long,
    val dateAdded: Long,
    val width: Int,
    val height: Int,
    val path: String
) {
    val folder: String = path.substringBeforeLast('/', "")
    val ext: String = path.substringAfterLast('.', "").uppercase()
    val res: String get() = if (width > 0 && height > 0) "${width}×${height}" else ""
}

enum class VideoSort(val label: String, val defaultAsc: Boolean) {
    TITLE("Title", true),
    DATE_ADDED("Date added", false),
    DURATION("Duration", false),
    SIZE("File size", false),
    RESOLUTION("Resolution", false),
    FOLDER("Folder", true),
    RECENT("Recently played", true)
}

data class VGroup(val key: String, val title: String, val subtitle: String, val items: List<VideoItem>)

private val vTitle: Comparator<VideoItem> = compareBy<VideoItem, String>(ci) { it.title }

fun sortVideos(list: List<VideoItem>, f: VideoSort, asc: Boolean): List<VideoItem> {
    val cmp: Comparator<VideoItem> = when (f) {
        VideoSort.TITLE -> vTitle
        VideoSort.DATE_ADDED -> compareBy<VideoItem> { it.dateAdded }.then(vTitle)
        VideoSort.DURATION -> compareBy<VideoItem> { it.durationMs }.then(vTitle)
        VideoSort.SIZE -> compareBy<VideoItem> { it.size }.then(vTitle)
        VideoSort.RESOLUTION -> compareBy<VideoItem> { it.width.toLong() * it.height }.then(vTitle)
        VideoSort.FOLDER -> compareBy<VideoItem, String>(ci) { it.folder }.then(vTitle)
        VideoSort.RECENT -> vTitle
    }
    return if (asc) list.sortedWith(cmp) else list.sortedWith(cmp.reversed())
}

fun buildVideoGroups(src: List<VideoItem>, f: VideoSort, asc: Boolean): List<VGroup> {
    val groups = src.groupBy { it.folder }.map { (path, list) ->
        VGroup("V:$path", folderName(path), "${videosLabel(list.size)} • $path", list)
    }
    val cmp: Comparator<VGroup> =
        if (f == VideoSort.DATE_ADDED) compareBy<VGroup> { g -> g.items.maxOf { it.dateAdded } }
        else compareBy<VGroup, String>(ci) { it.title }
    return if (asc) groups.sortedWith(cmp) else groups.sortedWith(cmp.reversed())
}

// ------------------------------------------------------------------ formatting
fun fmtTime(ms: Long): String {
    val t = ms.coerceAtLeast(0L) / 1000
    val h = t / 3600
    val m = (t % 3600) / 60
    val s = t % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun fmtSize(bytes: Long): String =
    if (bytes >= 1073741824L) "%.2f GB".format(bytes / 1073741824.0) else "%.1f MB".format(bytes / 1048576.0)


// ------------------------------------------------------------------ themes & tile look
data class ThemePreset(val name: String, val bg: Color, val s1: Color, val s2: Color)

val Themes = listOf(
    ThemePreset("Dark", Color(0xFF07080C), Color(0xFF10131B), Color(0xFF1A1F2C)),
    ThemePreset("AMOLED", Color(0xFF000000), Color(0xFF0A0A0C), Color(0xFF15161B)),
    ThemePreset("Midnight", Color(0xFF060A18), Color(0xFF0E1530), Color(0xFF17214A)),
    ThemePreset("Forest", Color(0xFF060D0A), Color(0xFF0E1A14), Color(0xFF16291F)),
    ThemePreset("Wine", Color(0xFF0E0609), Color(0xFF1C0F14), Color(0xFF2B1620)),
    ThemePreset("Slate", Color(0xFF0D0F12), Color(0xFF181B20), Color(0xFF242830))
)

fun applyTheme(i: Int) {
    val t = Themes[i.coerceIn(0, Themes.lastIndex)]
    Pal.Bg = t.bg
    Pal.Surface = t.s1
    Pal.Surface2 = t.s2
}

/** User-customisable tile look; persisted through [Store]. */
object Look {
    var layout by mutableIntStateOf(0)   // 0 list, 1 grid, 2 compact grid
    var tile by mutableIntStateOf(1)     // 0 small, 1 medium, 2 large
    var radius by mutableIntStateOf(16)
    var gap by mutableIntStateOf(8)
    var style by mutableIntStateOf(0)    // 0 glass, 1 solid, 2 outline

    fun load() {
        layout = Store.layoutMode
        tile = Store.tileSize
        radius = Store.cornerRadius
        gap = Store.tileGap
        style = Store.tileStyle
    }

    val gridMin: Int
        get() = if (layout == 2) 92 else when (tile) { 0 -> 120; 2 -> 190; else -> 150 }
}


/** Customisable Now Playing look (Settings -> Music UI). */
object MusicUi {
    var play by mutableIntStateOf(0)   // 0 gradient, 1 glass ring, 2 squircle, 3 solid, 4 outline
    var ctrl by mutableIntStateOf(1)   // 0 plain, 1 glass, 2 outlined
    var seek by mutableIntStateOf(0)   // 0 classic, 1 thin+dot, 2 wavy, 3 waveform bars, 4 gradient pill
    var art by mutableIntStateOf(0)    // 0 rounded, 1 vinyl, 2 square, 3 big round
    var bg by mutableIntStateOf(0)     // 0 album tint, 1 solid, 2 accent glow
    var tech by mutableStateOf(true)

    fun load() {
        play = Store.mpPlay; ctrl = Store.mpCtrl; seek = Store.mpSeek
        art = Store.mpArt; bg = Store.mpBg; tech = Store.mpTech
    }
}


// ------------------------------------------------------------------ Royal themes (central theme config)
data class RoyalTheme(
    val id: Int, val name: String, val tagline: String,
    val bg: Color, val s1: Color, val s2: Color,
    val accent: Color, val accent2: Color, val grad: List<Color>,
    val text: Color, val muted: Color, val border: Color, val glass: Color
)

val RoyalThemes = listOf(
    RoyalTheme(
        0, "Royal Gold", "Black, charcoal and metallic gold",
        Color(0xFF060504), Color(0xFF14110C), Color(0xFF211B10),
        Color(0xFFD4AF37), Color(0xFFF3DC8A),
        listOf(Color(0xFFF6E3A1), Color(0xFFD4AF37), Color(0xFF9A7B1F)),
        Color(0xFFF7F0DC), Color(0xFFAA9F83), Color(0x66D4AF37), Color(0x14D4AF37)
    ),
    RoyalTheme(
        1, "Emerald Royal", "Deep emerald on black",
        Color(0xFF040A07), Color(0xFF0B1711), Color(0xFF12261B),
        Color(0xFF2FD98B), Color(0xFF0E9F6E),
        listOf(Color(0xFF7CF2B8), Color(0xFF2FD98B), Color(0xFF0E7C54)),
        Color(0xFFE8F7EF), Color(0xFF86A596), Color(0x662FD98B), Color(0x142FD98B)
    ),
    RoyalTheme(
        2, "Platinum Chromium", "Graphite with polished silver",
        Color(0xFF0A0B0D), Color(0xFF15171B), Color(0xFF1F2227),
        Color(0xFFC9D1DB), Color(0xFF8E9AAB),
        listOf(Color(0xFFF4F6F8), Color(0xFFB8C2CF), Color(0xFF6F7B8C)),
        Color(0xFFF2F4F7), Color(0xFF98A1AE), Color(0x66C9D1DB), Color(0x14C9D1DB)
    )
)

/** Lets the root fade between the old and new theme instead of snapping. */
object ThemeSwap {
    var stamp by mutableIntStateOf(0)
    var prevBg: Color = Color(0xFF07080C)
}

private fun markSwap() {
    ThemeSwap.prevBg = Pal.Bg
    ThemeSwap.stamp++
}

fun applyRoyal(i: Int) {
    val t = RoyalThemes[i.coerceIn(0, RoyalThemes.lastIndex)]
    markSwap()
    Pal.Bg = t.bg; Pal.Surface = t.s1; Pal.Surface2 = t.s2
    Pal.Accent = t.accent; Pal.Accent2 = t.accent2; Pal.Grad = t.grad
    Pal.Text = t.text; Pal.Muted = t.muted; Pal.Border = t.border; Pal.Glass = t.glass
}

fun applyBasic(themeIdx: Int, accentIdx: Int) {
    markSwap()
    applyTheme(themeIdx)
    applyAccent(accentIdx)
    Pal.Text = Color(0xFFEAEFF7); Pal.Muted = Color(0xFF8A94A8)
    Pal.Border = Color(0x22FFFFFF); Pal.Glass = Color(0x1AFFFFFF)
}

fun applyStoredTheme() {
    val r = Store.royalIdx
    if (r in RoyalThemes.indices) applyRoyal(r) else applyBasic(Store.themeIdx, Store.accentIdx)
}

// ------------------------------------------------------------------ player control layout
object VC {
    const val PREV = 1; const val NEXT = 2; const val REW = 4; const val FWD = 8
    const val ASPECT = 16; const val SUBS = 32; const val AUDIO = 64; const val LOCK = 128
    const val ROTATE = 256; const val REPEAT = 512; const val SPEED = 1024
    const val ALL = 2047
}

object MC {
    const val SHUFFLE = 1; const val PREV = 2; const val NEXT = 4; const val REPEAT = 8
    const val QUEUE = 16; const val FAV = 32; const val SPEED = 64; const val SLEEP = 128
    const val ALL = 255
}

object Controls {
    var vc by mutableIntStateOf(VC.ALL)
    var mc by mutableIntStateOf(MC.ALL)
    fun load() { vc = Store.vcBits; mc = Store.mcBits }
    fun on(bits: Int, flag: Int): Boolean = (bits and flag) != 0
    fun toggleVc(flag: Int) { vc = vc xor flag; Store.vcBits = vc }
    fun toggleMc(flag: Int) { mc = mc xor flag; Store.mcBits = mc }
    fun reset() { vc = VC.ALL; mc = MC.ALL; Store.vcBits = vc; Store.mcBits = mc }
}

/** Full-screen Now Playing overlay is owned by the root so every screen can open it. */
object NowUi {
    var open by mutableStateOf(false)
}
