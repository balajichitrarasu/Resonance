package com.balaji.resonance

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

object Pal {
    val Bg = Color(0xFF0B0D12)
    val Surface = Color(0xFF141824)
    val Surface2 = Color(0xFF1D2335)
    var Accent by mutableStateOf(Color(0xFF6EE7F9))
    var Accent2 by mutableStateOf(Color(0xFFA78BFA))
    val Text = Color(0xFFEAEFF7)
    val Muted = Color(0xFF8A94A8)
}

data class AccentPreset(val name: String, val a: Color, val b: Color)

val AccentPresets = listOf(
    AccentPreset("Cyan", Color(0xFF6EE7F9), Color(0xFFA78BFA)),
    AccentPreset("Violet", Color(0xFFA78BFA), Color(0xFF6EE7F9)),
    AccentPreset("Pink", Color(0xFFFF5CA8), Color(0xFFFFB86B)),
    AccentPreset("Lime", Color(0xFFA3E635), Color(0xFF22D3EE)),
    AccentPreset("Orange", Color(0xFFFB923C), Color(0xFFF472B6))
)

fun applyAccent(i: Int) {
    val p = AccentPresets[i.coerceIn(0, AccentPresets.lastIndex)]
    Pal.Accent = p.a
    Pal.Accent2 = p.b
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
    val folder: String get() = path.substringBeforeLast('/', "")
    val ext: String get() = path.substringAfterLast('.', "").uppercase()
}

enum class SortField(val label: String, val defaultAsc: Boolean) {
    TITLE("Title", true),
    ARTIST("Artist", true),
    ALBUM("Album", true),
    DATE_ADDED("Date added", false),
    DURATION("Duration", false),
    YEAR("Year", false),
    SIZE("File size", false),
    FOLDER("Folder", true)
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
    val folder: String get() = path.substringBeforeLast('/', "")
    val ext: String get() = path.substringAfterLast('.', "").uppercase()
    val res: String get() = if (width > 0 && height > 0) "${width}×${height}" else ""
}

enum class VideoSort(val label: String, val defaultAsc: Boolean) {
    TITLE("Title", true),
    DATE_ADDED("Date added", false),
    DURATION("Duration", false),
    SIZE("File size", false),
    RESOLUTION("Resolution", false),
    FOLDER("Folder", true)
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
