package com.balaji.resonance

import android.net.Uri
import androidx.compose.ui.graphics.Color

object Pal {
    val Bg = Color(0xFF0B0D12)
    val Surface = Color(0xFF141824)
    val Surface2 = Color(0xFF1D2335)
    val Accent = Color(0xFF6EE7F9)
    val Accent2 = Color(0xFFA78BFA)
    val Text = Color(0xFFEAEFF7)
    val Muted = Color(0xFF8A94A8)
}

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

enum class GroupKind { ALBUM, ARTIST, FOLDER }

data class Group(
    val kind: GroupKind,
    val key: String,
    val title: String,
    val subtitle: String,
    val tracks: List<Track>
)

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

fun buildGroups(src: List<Track>, kind: GroupKind, f: SortField, asc: Boolean): List<Group> {
    val map: Map<String, List<Track>> = when (kind) {
        GroupKind.ALBUM -> src.groupBy { "${it.albumId}|${it.album}" }
        GroupKind.ARTIST -> src.groupBy { it.artist }
        GroupKind.FOLDER -> src.groupBy { it.folder }
    }
    val groups = map.map { (key, list) ->
        val first = list.first()
        when (kind) {
            GroupKind.ALBUM -> Group(kind, key, first.album, "${first.artist} • ${songsLabel(list.size)}",
                list.sortedWith(compareBy<Track> { it.trackNo }.then(byTitle)))
            GroupKind.ARTIST -> Group(kind, key, first.artist,
                "${list.map { it.album }.distinct().size} albums • ${songsLabel(list.size)}", list)
            GroupKind.FOLDER -> Group(kind, key, first.folder.substringAfterLast('/').ifEmpty { "Root" },
                first.folder, list)
        }
    }
    val cmp: Comparator<Group> =
        if (f == SortField.DATE_ADDED) compareBy<Group> { g -> g.tracks.maxOf { it.dateAdded } }
        else compareBy<Group, String>(ci) { it.title }
    return if (asc) groups.sortedWith(cmp) else groups.sortedWith(cmp.reversed())
}

fun fmtTime(ms: Long): String {
    val t = ms.coerceAtLeast(0L) / 1000
    val h = t / 3600
    val m = (t % 3600) / 60
    val s = t % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun fmtSize(bytes: Long): String = "%.1f MB".format(bytes / 1048576.0)
