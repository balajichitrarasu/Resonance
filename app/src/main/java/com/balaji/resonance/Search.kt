package com.balaji.resonance

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
private fun ResultRow(title: String, subtitle: String, icon: ImageVector?, art: @Composable () -> Unit, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            androidx.compose.foundation.layout.Box(
                Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(Pal.Surface2),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = Pal.Accent) }
        } else art()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Pal.Text, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = Pal.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Universal search across songs, artists, albums, music folders and videos. */
@Composable
fun SearchScreen(avm: PlayerViewModel, vvm: VideoViewModel) {
    val ctx = LocalContext.current
    var q by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val query = q.trim()

    val songs = remember(query, avm.all) {
        if (query.isEmpty()) emptyList() else avm.all.filter {
            it.title.contains(query, true) || it.artist.contains(query, true) || it.album.contains(query, true)
        }.take(25)
    }
    val artists = remember(query, avm.all) {
        if (query.isEmpty()) emptyList() else avm.all.map { it.artist }.distinct().filter { it.contains(query, true) }.take(10)
    }
    val albums = remember(query, avm.all) {
        if (query.isEmpty()) emptyList() else avm.all.distinctBy { "${it.albumId}|${it.album}" }
            .filter { it.album.contains(query, true) }.take(10)
    }
    val folders = remember(query, avm.folderStats) {
        if (query.isEmpty()) emptyList() else avm.folderStats.filter { folderName(it.path).contains(query, true) }.take(8)
    }
    val videos = remember(query, vvm.all) {
        if (query.isEmpty()) emptyList() else vvm.all.filter { it.title.contains(query, true) }.take(25)
    }
    val empty = songs.isEmpty() && artists.isEmpty() && albums.isEmpty() && folders.isEmpty() && videos.isEmpty()

    ScreenFrame("Search") {
        Column(Modifier.fillMaxSize()) {
            TextField(
                value = q, onValueChange = { q = it }, singleLine = true,
                placeholder = { Text("Songs, artists, albums, videos, folders") },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Pal.Muted) },
                trailingIcon = { if (q.isNotEmpty()) IconButton(onClick = { q = "" }) { Icon(Icons.Rounded.Close, null, tint = Pal.Muted) } },
                shape = RoundedCornerShape(16.dp), colors = fieldColors(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).focusRequester(focus)
            )
            if (query.isEmpty()) Empty("Type to search your whole library")
            else if (empty) Empty("No results for \"$query\"")
            else LazyColumn {
                if (songs.isNotEmpty()) {
                    item { SectionTitle("Songs") }
                    items(songs.size) { i ->
                        val t = songs[i]
                        ResultRow(t.title, "${t.artist} • ${t.album}", null, { Art(t, 128, Modifier.size(46.dp), 12.dp) }) {
                            avm.play(songs, i)
                        }
                    }
                }
                if (artists.isNotEmpty()) {
                    item { SectionTitle("Artists") }
                    items(artists.size) { i ->
                        val a = artists[i]
                        ResultRow(a, "Artist", Icons.Rounded.Person, {}) { avm.detailKey = "ARTIST:$a"; Nav.go(Screen.AUDIO) }
                    }
                }
                if (albums.isNotEmpty()) {
                    item { SectionTitle("Albums") }
                    items(albums.size) { i ->
                        val t = albums[i]
                        ResultRow(t.album, t.artist, null, { Art(t, 128, Modifier.size(46.dp), 12.dp) }) {
                            avm.detailKey = "ALBUM:${t.albumId}|${t.album}"; Nav.go(Screen.AUDIO)
                        }
                    }
                }
                if (folders.isNotEmpty()) {
                    item { SectionTitle("Music folders") }
                    items(folders.size) { i ->
                        val f = folders[i]
                        ResultRow(folderName(f.path), "${f.count} songs • ${f.path}", Icons.Rounded.Folder, {}) {
                            avm.detailKey = "FOLDER:${f.path}"; Nav.go(Screen.AUDIO)
                        }
                    }
                }
                if (videos.isNotEmpty()) {
                    item { SectionTitle("Videos") }
                    items(videos.size) { i ->
                        val v = videos[i]
                        ResultRow(v.title, "${fmtTime(v.durationMs)} • ${v.res}", null, {
                            VideoThumb(v, Modifier.width(72.dp).height(46.dp).clip(RoundedCornerShape(10.dp)))
                        }) { openVideo(ctx, videos, i) }
                    }
                }
            }
        }
    }
}
