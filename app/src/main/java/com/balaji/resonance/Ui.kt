package com.balaji.resonance
import androidx.compose.ui.graphics.drawscope.Stroke

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.delay
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.media3.common.Player
import kotlinx.coroutines.launch

// ---------------------------------------------------------------- shared helpers
@Composable
fun fieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = Pal.Surface,
    unfocusedContainerColor = Pal.Surface,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    cursorColor = Pal.Accent
)

@Composable
fun Empty(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = Pal.Muted, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(24.dp))
    }
}

@Composable
fun PickerDialog(
    title: String,
    options: List<String>,
    selected: Int,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
    footer: (@Composable () -> Unit)? = null
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Pal.Surface2,
        title = { Text(title, color = Pal.Text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (options.isEmpty()) Text("Nothing available", color = Pal.Muted)
                options.forEachIndexed { i, label ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(i) }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = i == selected,
                            onClick = { onPick(i) },
                            colors = RadioButtonDefaults.colors(selectedColor = Pal.Accent)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(label, color = Pal.Text)
                    }
                }
                footer?.invoke()
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = Pal.Accent) } }
    )
}

@Composable
fun InfoDialog(title: String, lines: List<Pair<String, String>>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Pal.Surface2,
        title = { Text(title, color = Pal.Text, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                lines.filter { it.second.isNotBlank() }.forEach { (k, v) ->
                    Text(k, color = Pal.Muted, fontSize = 12.sp)
                    Text(v, color = Pal.Text, modifier = Modifier.padding(bottom = 8.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = Pal.Accent) } }
    )
}

// ---------------------------------------------------------------- tile look
@Composable
fun Modifier.tileBg(selected: Boolean = false): Modifier {
    val shape = RoundedCornerShape(Look.radius.dp)
    val clipped = this.clip(shape)
    val styled = when (Look.style) {
        1 -> clipped.background(Pal.Surface2)
        2 -> clipped.border(1.dp, Pal.Border, shape)
        else -> clipped.background(Pal.Glass)
    }
    return if (selected) styled.border(2.dp, Pal.Accent, shape) else styled
}

// ---------------------------------------------------------------- root of the music section
@Composable
fun App(vm: PlayerViewModel) {
    val ctx = LocalContext.current
    Box(Modifier.fillMaxSize().background(Pal.Bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Library(vm, Modifier.weight(1f))
        }
        vm.pickFor?.let { PlaylistPickerDialog(vm, it) }
        vm.infoFor?.let { t ->
            InfoDialog(
                t.title,
                listOf(
                    "File" to t.path.substringAfterLast('/'), "Artist" to t.artist, "Album" to t.album, "Format" to t.ext,
                    "Duration" to fmtTime(t.durationMs), "Size" to fmtSize(t.size),
                    "Year" to (if (t.year > 0) t.year.toString() else ""), "Path" to t.path
                )
            ) { vm.infoFor = null }
        }
        if (vm.confirmDelete) {
            val sel = vm.selectedTracks()
            AlertDialog(
                onDismissRequest = { vm.confirmDelete = false },
                containerColor = Pal.Surface2,
                title = { Text("Delete ${songsLabel(sel.size)}?", color = Pal.Text) },
                text = { Text("This permanently deletes the file(s) from your device. It can't be undone.", color = Pal.Muted) },
                confirmButton = {
                    TextButton(onClick = {
                        vm.confirmDelete = false
                        val ids = sel.map { it.id }.toSet()
                        Ops.delete(ctx, sel.map { it.uri }) { vm.onDeleted(ids) }
                    }) { Text("Delete", color = Color(0xFFFF6B6B)) }
                },
                dismissButton = { TextButton(onClick = { vm.confirmDelete = false }) { Text("Cancel", color = Pal.Muted) } }
            )
        }
    }
    BackHandler(vm.selecting) { vm.clearSelection() }
}

@Composable
fun Art(
    track: Track?, px: Int, modifier: Modifier = Modifier, corner: Dp = 12.dp,
    onBitmap: ((Bitmap?) -> Unit)? = null
) {
    val ctx = LocalContext.current
    var bmp by remember(track?.id) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(track?.id) {
        bmp = track?.let { ArtLoader.load(ctx, it, px) }
        onBitmap?.invoke(bmp)
    }
    val fade by animateFloatAsState(if (bmp != null) 1f else 0f, tween(280), label = "artfade")
    Box(
        modifier.clip(RoundedCornerShape(corner))
            .background(Brush.linearGradient(listOf(Pal.Surface2, Pal.Surface))),
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null) Image(b.asImageBitmap(), null, Modifier.fillMaxSize().graphicsLayer { alpha = fade }, contentScale = ContentScale.Crop)
        else Icon(Icons.Rounded.MusicNote, null, tint = Pal.Muted)
    }
}

// ---------------------------------------------------------------- library
@Composable
fun Library(vm: PlayerViewModel, modifier: Modifier) {
    val pager = rememberPagerState { 5 }
    val scope = rememberCoroutineScope()
    val detail = vm.detail
    BackHandler(detail != null && !vm.selecting) { vm.detailKey = null }

    Column(modifier) {
        if (detail != null) {
            DetailScreen(vm, detail)
        } else {
            if (vm.selecting) SelectionBar(vm, vm.songs) else TopBar(vm)
            ScrollableTabRow(
                selectedTabIndex = pager.currentPage,
                containerColor = Color.Transparent,
                contentColor = Pal.Accent,
                edgePadding = 8.dp,
                divider = {}
            ) {
                listOf("Songs", "Albums", "Artists", "Folders", "Playlists").forEachIndexed { i, title ->
                    Tab(
                        selected = pager.currentPage == i,
                        onClick = { scope.launch { pager.animateScrollToPage(i) } },
                        text = { Text(title, maxLines = 1) },
                        selectedContentColor = Pal.Accent,
                        unselectedContentColor = Pal.Muted
                    )
                }
            }
            if (vm.scanning) {
                LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = Pal.Accent, trackColor = Color.Transparent)
            }
            HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
                when (page) {
                    0 -> SongsTab(vm)
                    1 -> GroupList(vm, vm.albums)
                    2 -> GroupList(vm, vm.artists)
                    3 -> GroupList(vm, vm.folders)
                    else -> PlaylistsTab(vm)
                }
            }
        }
    }
}

@Composable
fun SelectionBar(vm: PlayerViewModel, list: List<Track>) {
    val n = vm.selection.size
    val allSelected = n >= list.size && list.isNotEmpty()
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 4.dp).heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = { vm.clearSelection() }) { Icon(Icons.Rounded.Close, null, tint = Pal.Text) }
        Text("$n selected", color = Pal.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        IconButton(onClick = { if (allSelected) vm.clearSelection() else vm.selectAll(list) }) {
            Icon(Icons.Rounded.SelectAll, null, tint = if (allSelected) Pal.Accent else Pal.Text)
        }
        IconButton(onClick = { val s = vm.selectedTracks(); vm.clearSelection(); vm.play(s, 0) }) {
            Icon(Icons.Rounded.PlayArrow, null, tint = Pal.Text)
        }
        IconButton(onClick = { vm.pickFor = vm.selectedTracks() }) { Icon(Icons.Rounded.QueueMusic, null, tint = Pal.Text) }
        IconButton(onClick = {
            vm.moveToVault(vm.selection.toList())
            Toasts.show("Moved to private folder")
        }) { Icon(Icons.Rounded.Lock, null, tint = Pal.Text) }
        IconButton(onClick = { vm.confirmDelete = true }) { Icon(Icons.Rounded.Delete, null, tint = Color(0xFFFF6B6B)) }
    }
}

@Composable
fun TopBar(vm: PlayerViewModel) {
    var searching by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 4.dp, top = 8.dp, bottom = 4.dp).heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (searching) {
            val focus = remember { FocusRequester() }
            TextField(
                value = vm.query,
                onValueChange = { vm.query = it },
                singleLine = true,
                placeholder = { Text("Search songs, artists, albums") },
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors(),
                modifier = Modifier.weight(1f).focusRequester(focus)
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
            IconButton(onClick = { searching = false; vm.query = "" }) {
                Icon(Icons.Rounded.Close, null, tint = Pal.Text)
            }
        } else {
            Text("Music", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Pal.Text, modifier = Modifier.weight(1f))
            IconButton(onClick = { searching = true }) { Icon(Icons.Rounded.Search, null, tint = Pal.Text) }
            IconButton(onClick = { val n = (Look.layout + 1) % 3; Look.layout = n; Store.layoutMode = n }) {
                Icon(
                    when (Look.layout) { 0 -> Icons.Rounded.GridView; 1 -> Icons.Rounded.ViewModule; else -> Icons.Rounded.ViewAgenda },
                    null, tint = Pal.Text
                )
            }
            Box {
                IconButton(onClick = { sortMenu = true }) { Icon(Icons.Rounded.Sort, null, tint = Pal.Text) }
                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                    Text("Sort by (tap again to reverse)", color = Pal.Muted, fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                    SortField.entries.forEach { f ->
                        val sel = f == vm.sortField
                        DropdownMenuItem(
                            text = { Text(f.label, color = if (sel) Pal.Accent else Pal.Text) },
                            trailingIcon = {
                                if (sel) Icon(
                                    if (vm.ascending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                                    null, tint = Pal.Accent
                                )
                            },
                            onClick = { vm.setSort(f); sortMenu = false }
                        )
                    }
                }
            }
            Box {
                IconButton(onClick = { moreMenu = true }) { Icon(Icons.Rounded.MoreVert, null, tint = Pal.Text) }
                DropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                    DropdownMenuItem(text = { Text("Switch to Video / Home") }, onClick = { moreMenu = false; Nav.reset(Screen.CHOOSER) })
                    DropdownMenuItem(text = { Text("Visualizer") }, onClick = { moreMenu = false; Nav.go(Screen.VISUALIZER) })
                    DropdownMenuItem(text = { Text("Private folder") }, onClick = { moreMenu = false; Nav.go(Screen.VAULT) })
                    DropdownMenuItem(text = { Text("Equalizer") }, onClick = { moreMenu = false; Nav.go(Screen.EQ) })
                    DropdownMenuItem(text = { Text("Music folders") }, onClick = { moreMenu = false; Nav.go(Screen.AUDIO_FOLDERS) })
                    DropdownMenuItem(text = { Text("Settings") }, onClick = { moreMenu = false; Nav.go(Screen.SETTINGS) })
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(if (vm.scanning) "Scanning…" else "Rescan library") },
                        onClick = { moreMenu = false; vm.rescan() }
                    )
                }
            }
        }
    }
}

@Composable
fun ActionRow(vm: PlayerViewModel, list: List<Track>, label: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Pal.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1,
            overflow = TextOverflow.Ellipsis)
        Button(
            onClick = { vm.shuffleAll(list) },
            colors = ButtonDefaults.buttonColors(containerColor = Pal.Accent, contentColor = Color.Black),
            contentPadding = PaddingValues(horizontal = 14.dp)
        ) {
            Icon(Icons.Rounded.Shuffle, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Shuffle")
        }
        Spacer(Modifier.width(8.dp))
        OutlinedButton(onClick = { vm.play(list, 0) }, contentPadding = PaddingValues(horizontal = 14.dp)) {
            Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp), tint = Pal.Text)
            Spacer(Modifier.width(4.dp))
            Text("Play", color = Pal.Text)
        }
    }
}

@Composable
fun SongsTab(vm: PlayerViewModel) {
    val list = vm.songs
    if (list.isEmpty()) {
        Empty(
            when {
                vm.loading -> "Scanning your music…"
                vm.query.isNotBlank() -> "No matches"
                vm.raw.isNotEmpty() -> "All music folders are hidden or private.\nOpen ⋮ → Music folders to show some."
                else -> "No music found.\nCheck permission, the 'ignore short audio' setting, or tap ⋮ → Rescan library."
            }
        )
    } else {
        val arrow = if (vm.ascending) "↑" else "↓"
        TrackCollection(vm, list, "${songsLabel(list.size)} • ${vm.sortField.label} $arrow")
    }
}

@Composable
fun TrackCollection(vm: PlayerViewModel, list: List<Track>, label: String) {
    if (Look.layout == 0) {
        LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
            item { ActionRow(vm, list, label) }
            itemsIndexed(list, key = { _, t -> t.id }) { i, t ->
                TrackRow(vm, t, Modifier.animateItem()) { vm.play(list, i) }
            }
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(Look.gridMin.dp),
            contentPadding = PaddingValues(Look.gap.dp),
            horizontalArrangement = Arrangement.spacedBy(Look.gap.dp),
            verticalArrangement = Arrangement.spacedBy(Look.gap.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { ActionRow(vm, list, label) }
            itemsIndexed(list, key = { _, t -> t.id }) { i, t ->
                TrackTile(vm, t, Modifier.animateItem()) { vm.play(list, i) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(vm: PlayerViewModel, t: Track, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val active = vm.currentId == t.id
    val selected = t.id in vm.selection
    val haptic = LocalHapticFeedback.current
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    val fav = vm.isFavorite(t.id)
    val d = vm.detail
    val inUserList = d?.key?.startsWith("pl:") == true
    val customSort = vm.sortField == SortField.CUSTOM && d == null
    Row(
        modifier.fillMaxWidth()
            .background(if (selected) Pal.Accent.copy(alpha = 0.14f) else Color.Transparent)
            .combinedClickable(
                onClick = { if (vm.selecting) vm.toggleSelect(t.id) else onClick() },
                onLongClick = { haptic.tap(); vm.toggleSelect(t.id) }
            )
            .padding(start = 16.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(50.dp)) {
            Art(t, 160, Modifier.fillMaxSize(), Look.radius.coerceAtMost(14).dp)
            if (selected) {
                Box(
                    Modifier.matchParentSize().clip(RoundedCornerShape(Look.radius.coerceAtMost(14).dp)).background(Color(0xAA000000)),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.CheckCircle, null, tint = Pal.Accent) }
            } else if (active) {
                Box(
                    Modifier.matchParentSize().clip(RoundedCornerShape(Look.radius.coerceAtMost(14).dp)).background(Color(0x99000000)),
                    contentAlignment = Alignment.Center
                ) { PlayingBars(vm.isPlaying) }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(t.title, color = if (active) Pal.Accent else Pal.Text, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${t.artist} • ${t.album}", color = Pal.Muted, fontSize = 13.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        if (fav) Icon(Icons.Rounded.Favorite, null, tint = Pal.Accent, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(fmtTime(t.durationMs), color = Pal.Muted, fontSize = 12.sp)
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, null, tint = Pal.Muted) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Play next") }, onClick = { vm.playNext(t); menu = false })
                DropdownMenuItem(text = { Text("Add to queue") }, onClick = { vm.enqueue(t); menu = false })
                DropdownMenuItem(
                    text = { Text(if (fav) "Remove from favorites" else "Add to favorites") },
                    onClick = { vm.toggleFavorite(t.id); menu = false }
                )
                DropdownMenuItem(text = { Text("Add to playlist…") }, onClick = { vm.pickFor = listOf(t); menu = false })
                DropdownMenuItem(text = { Text("Select") }, onClick = { vm.toggleSelect(t.id); menu = false })
                DropdownMenuItem(
                    text = { Text("Move to private folder") },
                    onClick = { vm.moveToVault(listOf(t.id)); menu = false; Toasts.show("Moved to private folder") }
                )
                if (customSort) {
                    DropdownMenuItem(text = { Text("Move to top") }, onClick = { vm.moveCustom(t.id, Int.MIN_VALUE); menu = false })
                    DropdownMenuItem(text = { Text("Move up") }, onClick = { vm.moveCustom(t.id, -1); menu = false })
                    DropdownMenuItem(text = { Text("Move down") }, onClick = { vm.moveCustom(t.id, 1); menu = false })
                }
                if (inUserList && d != null) {
                    DropdownMenuItem(text = { Text("Move up in playlist") }, onClick = { vm.movePlaylistItem(d.title, t.id, -1); menu = false })
                    DropdownMenuItem(text = { Text("Move down in playlist") }, onClick = { vm.movePlaylistItem(d.title, t.id, 1); menu = false })
                    DropdownMenuItem(text = { Text("Remove from this playlist") }, onClick = { vm.removeFromPlaylist(d.title, t.id); menu = false })
                }
                DropdownMenuItem(text = { Text("Share") }, onClick = { menu = false; shareMedia(ctx, t.uri, "audio/*") })
                DropdownMenuItem(text = { Text("Song info") }, onClick = { vm.infoFor = t; menu = false })
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackTile(vm: PlayerViewModel, t: Track, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val active = vm.currentId == t.id
    val selected = t.id in vm.selection
    val haptic = LocalHapticFeedback.current
    val compact = Look.layout == 2
    Column(
        modifier.tileBg(selected)
            .combinedClickable(
                onClick = { if (vm.selecting) vm.toggleSelect(t.id) else onClick() },
                onLongClick = { haptic.tap(); vm.toggleSelect(t.id) }
            )
            .padding(if (compact) 6.dp else 8.dp)
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
            Art(t, if (compact) 200 else 360, Modifier.fillMaxSize(), (Look.radius - 4).coerceAtLeast(4).dp)
            if (selected) {
                Box(Modifier.matchParentSize().clip(RoundedCornerShape((Look.radius - 4).coerceAtLeast(4).dp)).background(Color(0xAA000000)),
                    contentAlignment = Alignment.Center) { Icon(Icons.Rounded.CheckCircle, null, tint = Pal.Accent) }
            } else if (active) {
                Box(Modifier.matchParentSize().clip(RoundedCornerShape((Look.radius - 4).coerceAtLeast(4).dp)).background(Color(0x88000000)),
                    contentAlignment = Alignment.Center) { PlayingBars(vm.isPlaying) }
            }
        }
        Text(t.title, color = if (active) Pal.Accent else Pal.Text, fontSize = if (compact) 12.sp else 14.sp,
            fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp))
        if (!compact) Text(t.artist, color = Pal.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GroupRow(g: Group, icon: ImageVector? = null, onLong: (() -> Unit)? = null, onClick: () -> Unit) {
    if (Look.layout == 0) {
        Row(
            Modifier.fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = onLong)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Box(
                    Modifier.size(58.dp).clip(RoundedCornerShape(Look.radius.coerceAtMost(16).dp)).background(Pal.Surface2),
                    contentAlignment = Alignment.Center
                ) { Icon(icon, null, tint = Pal.Accent) }
            } else {
                Art(g.tracks.firstOrNull(), 200, Modifier.size(58.dp), Look.radius.coerceAtMost(16).dp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(g.title, color = Pal.Text, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(g.subtitle, color = Pal.Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    } else {
        Column(Modifier.tileBg().combinedClickable(onClick = onClick, onLongClick = onLong).padding(8.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape((Look.radius - 4).coerceAtLeast(4).dp)),
                contentAlignment = Alignment.Center) {
                if (icon != null) {
                    Box(Modifier.fillMaxSize().background(Pal.Surface2), contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = Pal.Accent, modifier = Modifier.size(36.dp))
                    }
                } else {
                    Art(g.tracks.firstOrNull(), 360, Modifier.fillMaxSize(), 0.dp)
                }
            }
            Text(g.title, color = Pal.Text, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
            if (Look.layout != 2) Text(g.subtitle, color = Pal.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun GroupList(vm: PlayerViewModel, groups: List<Group>) {
    if (groups.isEmpty()) {
        Empty(if (vm.loading) "Scanning your music…" else "Nothing here yet")
    } else if (Look.layout == 0) {
        LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
            items(groups, key = { it.key }) { g -> GroupRow(g, null, null) { vm.detailKey = g.key } }
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(Look.gridMin.dp),
            contentPadding = PaddingValues(Look.gap.dp),
            horizontalArrangement = Arrangement.spacedBy(Look.gap.dp),
            verticalArrangement = Arrangement.spacedBy(Look.gap.dp)
        ) {
            items(groups, key = { it.key }) { g -> GroupRow(g, null, null) { vm.detailKey = g.key } }
        }
    }
}

@Composable
fun PlaylistsTab(vm: PlayerViewModel) {
    var newDialog by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var deleteName by remember { mutableStateOf<String?>(null) }
    LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
        items(vm.autoLists, key = { it.key }) { g ->
            val icon = when (g.key) {
                "auto:fav" -> Icons.Rounded.Favorite
                "auto:recent" -> Icons.Rounded.History
                else -> Icons.Rounded.TrendingUp
            }
            GroupRow(g, icon, null) { vm.detailKey = g.key }
        }
        item {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("My playlists (long-press to delete)", color = Pal.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { newName = ""; newDialog = true }) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp), tint = Pal.Accent)
                    Spacer(Modifier.width(4.dp))
                    Text("New", color = Pal.Accent)
                }
            }
        }
        items(vm.userLists, key = { it.key }) { g ->
            GroupRow(g, Icons.Rounded.QueueMusic, { deleteName = g.title }) { vm.detailKey = g.key }
        }
    }
    if (newDialog) {
        AlertDialog(
            onDismissRequest = { newDialog = false },
            containerColor = Pal.Surface2,
            title = { Text("New playlist", color = Pal.Text) },
            text = {
                TextField(value = newName, onValueChange = { newName = it }, singleLine = true,
                    placeholder = { Text("Name") }, colors = fieldColors())
            },
            confirmButton = {
                TextButton(onClick = { vm.createPlaylist(newName); newDialog = false }) { Text("Create", color = Pal.Accent) }
            },
            dismissButton = { TextButton(onClick = { newDialog = false }) { Text("Cancel", color = Pal.Muted) } }
        )
    }
    deleteName?.let { n ->
        AlertDialog(
            onDismissRequest = { deleteName = null },
            containerColor = Pal.Surface2,
            title = { Text("Delete playlist \"$n\"?", color = Pal.Text) },
            text = { Text("Your songs are not deleted, only the playlist.", color = Pal.Muted) },
            confirmButton = {
                TextButton(onClick = { vm.deletePlaylist(n); deleteName = null; Toasts.show("Playlist deleted") }) {
                    Text("Delete", color = Color(0xFFFF6B6B))
                }
            },
            dismissButton = { TextButton(onClick = { deleteName = null }) { Text("Cancel", color = Pal.Muted) } }
        )
    }
}

@Composable
fun PlaylistPickerDialog(vm: PlayerViewModel, tracks: List<Track>) {
    var creating by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    val ids = tracks.map { it.id }
    AlertDialog(
        onDismissRequest = { vm.pickFor = null },
        containerColor = Pal.Surface2,
        title = { Text("Add ${songsLabel(tracks.size)} to playlist", color = Pal.Text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (creating) {
                    TextField(value = name, onValueChange = { name = it }, singleLine = true,
                        placeholder = { Text("Playlist name") }, colors = fieldColors())
                } else {
                    TextButton(onClick = { creating = true }) {
                        Icon(Icons.Rounded.Add, null, Modifier.size(18.dp), tint = Pal.Accent)
                        Spacer(Modifier.width(6.dp))
                        Text("New playlist", color = Pal.Accent)
                    }
                    vm.playlists.forEach { p ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                vm.addToPlaylist(p.name, ids); vm.pickFor = null; vm.clearSelection()
                                Toasts.show("Added to ${p.name}")
                            }.padding(vertical = 12.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(p.name, color = Pal.Text, modifier = Modifier.weight(1f))
                            Text("${p.ids.size}", color = Pal.Muted)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (creating) TextButton(onClick = {
                vm.createPlaylist(name, ids); vm.pickFor = null; vm.clearSelection()
                Toasts.show("Playlist created")
            }) { Text("Create", color = Pal.Accent) }
        },
        dismissButton = { TextButton(onClick = { vm.pickFor = null }) { Text("Cancel", color = Pal.Muted) } }
    )
}

@Composable
fun DetailScreen(vm: PlayerViewModel, g: Group) {
    val isUserList = g.key.startsWith("pl:")
    var renaming by remember { mutableStateOf(false) }
    var confirmDel by remember { mutableStateOf(false) }
    var newName by remember(g.title) { mutableStateOf(g.title) }
    if (vm.selecting) {
        SelectionBar(vm, g.tracks)
    } else {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { vm.detailKey = null }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Pal.Text)
            }
            Art(g.tracks.firstOrNull(), 200, Modifier.size(56.dp), 12.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(g.title, color = Pal.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                Text(g.subtitle, color = Pal.Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (isUserList) {
                IconButton(onClick = { renaming = true }) { Icon(Icons.Rounded.Edit, null, tint = Pal.Muted) }
                IconButton(onClick = { confirmDel = true }) { Icon(Icons.Rounded.Delete, null, tint = Pal.Muted) }
            }
        }
    }
    if (g.tracks.isEmpty()) {
        Empty(if (isUserList) "Empty playlist.\nUse ⋮ on any song → Add to playlist." else "Nothing here yet")
    } else {
        TrackCollection(vm, g.tracks, songsLabel(g.tracks.size))
    }
    if (renaming) {
        AlertDialog(
            onDismissRequest = { renaming = false },
            containerColor = Pal.Surface2,
            title = { Text("Rename playlist", color = Pal.Text) },
            text = { TextField(value = newName, onValueChange = { newName = it }, singleLine = true, colors = fieldColors()) },
            confirmButton = {
                TextButton(onClick = {
                    if (vm.renamePlaylist(g.title, newName)) { renaming = false; Toasts.show("Playlist renamed") }
                    else Toasts.show("Name is empty or already used", true)
                }) { Text("Save", color = Pal.Accent) }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancel", color = Pal.Muted) } }
        )
    }
    if (confirmDel) {
        AlertDialog(
            onDismissRequest = { confirmDel = false },
            containerColor = Pal.Surface2,
            title = { Text("Delete playlist \"${g.title}\"?", color = Pal.Text) },
            text = { Text("Your songs are not deleted, only the playlist.", color = Pal.Muted) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDel = false
                    vm.deletePlaylist(g.title); vm.detailKey = null; Toasts.show("Playlist deleted")
                }) { Text("Delete", color = Color(0xFFFF6B6B)) }
            },
            dismissButton = { TextButton(onClick = { confirmDel = false }) { Text("Cancel", color = Pal.Muted) } }
        )
    }
}

// ---------------------------------------------------------------- mini player
@Composable
fun MiniPlayer(vm: PlayerViewModel, onOpen: () -> Unit) {
    val t = vm.current ?: return
    Column(
        Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Pal.Surface2)
            .pointerInput(Unit) {
                var dx = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dx = 0f },
                    onHorizontalDrag = { c, d -> c.consume(); dx += d },
                    onDragEnd = { if (dx < -120f) vm.next() else if (dx > 120f) vm.prev() }
                )
            }
            .clickable(onClick = onOpen)
    ) {
        Row(Modifier.padding(start = 8.dp, top = 8.dp, bottom = 6.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Art(t, 128, Modifier.size(44.dp), 10.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(t.title, color = Pal.Text, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(t.artist, color = Pal.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            PlayButton(vm.isPlaying, 40.dp) { vm.toggle() }
            Spacer(Modifier.width(4.dp))
            CtrlButton(Icons.Rounded.SkipNext, { vm.next() }, size = 40.dp)
        }
        LinearProgressIndicator(
            progress = { vm.progress },
            modifier = Modifier.fillMaxWidth().height(2.dp),
            color = Pal.Accent,
            trackColor = Color.Transparent
        )
    }
}

// ---------------------------------------------------------------- premium helpers
@Composable
fun PlayingBars(playing: Boolean, color: Color = Pal.Accent, modifier: Modifier = Modifier.size(18.dp)) {
    val t = rememberInfiniteTransition(label = "bars")
    val a = t.animateFloat(0.3f, 1f, infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "a")
    val b = t.animateFloat(0.2f, 0.9f, infiniteRepeatable(tween(680, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b")
    val c = t.animateFloat(0.35f, 1f, infiniteRepeatable(tween(760, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "c")
    Canvas(modifier) {
        val w = size.width / 5f
        val vals = if (playing) listOf(a.value, b.value, c.value) else listOf(0.3f, 0.3f, 0.3f)
        vals.forEachIndexed { i, v ->
            val h = size.height * v
            drawRoundRect(color, Offset(i * 2 * w, size.height - h), Size(w, h), CornerRadius(w / 2f))
        }
    }
}

/** Picks a rich dark tint from album art for the Now Playing background. */
fun tintFrom(b: Bitmap): Color = try {
    val s = Bitmap.createScaledBitmap(b, 12, 12, true)
    var r = 0.0
    var g = 0.0
    var bl = 0.0
    var w = 0.0
    for (x in 0 until 12) {
        for (y in 0 until 12) {
            val p = s.getPixel(x, y)
            val rr = (p shr 16) and 0xFF
            val gg = (p shr 8) and 0xFF
            val bb = p and 0xFF
            val sat = (maxOf(rr, gg, bb) - minOf(rr, gg, bb)) / 255.0
            val wt = 0.05 + sat * sat
            r += rr * wt; g += gg * wt; bl += bb * wt; w += wt
        }
    }
    lerp(Color((r / w / 255.0).toFloat(), (g / w / 255.0).toFloat(), (bl / w / 255.0).toFloat()), Pal.Bg, 0.45f)
} catch (e: Exception) {
    Pal.Surface2
}

// ---------------------------------------------------------------- music UI building blocks
@Composable
fun CtrlButton(
    icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier,
    size: Dp = 52.dp, active: Boolean = false, tint: Color = Pal.Text
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.86f else 1f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "ctrl")
    val cb by rememberUpdatedState(onClick)
    val look: Modifier = when (MusicUi.ctrl) {
        1 -> Modifier.background(if (active) Pal.Accent.copy(alpha = 0.22f) else Pal.Glass, CircleShape)
        2 -> Modifier.border(1.5.dp, if (active) Pal.Accent else Pal.Border, CircleShape)
        else -> Modifier
    }
    Box(
        modifier.size(size)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .then(look)
            .clip(CircleShape)
            .pointerInput(Unit) {
                detectTapGestures(onPress = { pressed = true; tryAwaitRelease(); pressed = false }, onTap = { cb() })
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = if (active) Pal.Accent else tint, modifier = Modifier.size(size * 0.46f))
    }
}

@Composable
fun PlayButton(playing: Boolean, size: Dp = 78.dp, onClick: () -> Unit) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, spring(dampingRatio = 0.5f, stiffness = 500f), label = "play")
    val cb by rememberUpdatedState(onClick)
    val style = MusicUi.play
    val shape = if (style == 2) RoundedCornerShape(size * 0.3f) else CircleShape
    val brush = Brush.linearGradient(Pal.Grad)
    val deco: Modifier = when (style) {
        0 -> Modifier.shadow(18.dp, shape, ambientColor = Pal.Accent, spotColor = Pal.Accent).background(brush, shape)
        1 -> Modifier.background(Pal.Glass, shape).border(2.dp, brush, shape)
        2 -> Modifier.shadow(14.dp, shape, ambientColor = Pal.Accent, spotColor = Pal.Accent).background(brush, shape)
        3 -> Modifier.background(Pal.Accent, shape)
        else -> Modifier.border(2.dp, Pal.Accent, shape)
    }
    val iconTint = if (style == 1 || style == 4) Pal.Accent else Color.Black
    Box(
        Modifier.size(size)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .then(deco)
            .clip(shape)
            .pointerInput(Unit) {
                detectTapGestures(onPress = { pressed = true; tryAwaitRelease(); pressed = false }, onTap = { cb() })
            },
        contentAlignment = Alignment.Center
    ) {
        Crossfade(playing, label = "pp") { p ->
            Icon(
                if (p) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null,
                tint = iconTint, modifier = Modifier.size(size * 0.54f)
            )
        }
    }
}

@Composable
fun PillButton(icon: ImageVector, label: String?, active: Boolean = false, onClick: () -> Unit) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, spring(dampingRatio = 0.55f, stiffness = 500f), label = "pill")
    val cb by rememberUpdatedState(onClick)
    val shape = RoundedCornerShape(50)
    Row(
        Modifier.graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(if (active) Pal.Accent.copy(alpha = 0.2f) else Pal.Glass)
            .border(1.dp, if (active) Pal.Accent.copy(alpha = 0.6f) else Pal.Border, shape)
            .pointerInput(Unit) {
                detectTapGestures(onPress = { pressed = true; tryAwaitRelease(); pressed = false }, onTap = { cb() })
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = if (active) Pal.Accent else Pal.Text, modifier = Modifier.size(20.dp))
        if (label != null) {
            Spacer(Modifier.width(6.dp))
            Text(label, color = if (active) Pal.Accent else Pal.Text, fontSize = 13.sp, maxLines = 1)
        }
    }
}

@Composable
fun SeekBar(
    value: Float, playing: Boolean, modifier: Modifier = Modifier,
    onChange: (Float) -> Unit, onDone: () -> Unit
) {
    val onC by rememberUpdatedState(onChange)
    val onD by rememberUpdatedState(onDone)
    val phaseState: State<Float>? = if (MusicUi.seek == 2 && playing) {
        val t = rememberInfiniteTransition(label = "wave")
        t.animateFloat(0f, (2.0 * PI).toFloat(), infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "ph")
    } else null
    Canvas(
        modifier.fillMaxWidth().height(40.dp)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { o -> onC((o.x / size.width).coerceIn(0f, 1f)); onD() })
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { o -> onC((o.x / size.width).coerceIn(0f, 1f)) },
                    onHorizontalDrag = { c, _ -> c.consume(); onC((c.position.x / size.width).coerceIn(0f, 1f)) },
                    onDragEnd = { onD() },
                    onDragCancel = { onD() }
                )
            }
    ) {
        val w = size.width
        val h = size.height
        val mid = h / 2f
        val p = value.coerceIn(0f, 1f)
        val px = w * p
        val dim = Color(0x33FFFFFF)
        val grad = Brush.horizontalGradient(Pal.Grad, startX = 0f, endX = max(px, 1f))
        when (MusicUi.seek) {
            0 -> {
                val th = 6.dp.toPx()
                drawRoundRect(dim, Offset(0f, mid - th / 2f), Size(w, th), CornerRadius(th / 2f))
                drawRoundRect(grad, Offset(0f, mid - th / 2f), Size(px, th), CornerRadius(th / 2f))
                drawCircle(Pal.Accent.copy(alpha = 0.3f), 13.dp.toPx(), Offset(px, mid))
                drawCircle(Color.White, 7.dp.toPx(), Offset(px, mid))
            }
            1 -> {
                val th = 2.dp.toPx()
                drawRoundRect(dim, Offset(0f, mid - th / 2f), Size(w, th), CornerRadius(th / 2f))
                drawRoundRect(Pal.Text, Offset(0f, mid - th / 2f), Size(px, th), CornerRadius(th / 2f))
                drawCircle(Pal.Accent, 6.dp.toPx(), Offset(px, mid))
            }
            2 -> {
                val ph = phaseState?.value ?: 0f
                val amp = if (playing) 5.dp.toPx() else 1.5.dp.toPx()
                val wl = 26.dp.toPx()
                val path = Path()
                path.moveTo(0f, mid + sin(ph) * amp)
                var x = 0f
                while (x < px) {
                    x += 3f
                    path.lineTo(x, mid + sin(x / wl * 2f * PI.toFloat() + ph) * amp)
                }
                drawPath(path, grad, style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawLine(dim, Offset(px, mid), Offset(w, mid), 3.dp.toPx(), cap = StrokeCap.Round)
                drawRoundRect(Color.White, Offset(px - 2.dp.toPx(), mid - 12.dp.toPx()), Size(4.dp.toPx(), 24.dp.toPx()), CornerRadius(2.dp.toPx()))
            }
            3 -> {
                val n = 46
                val step = w / n
                for (i in 0 until n) {
                    val ht = (0.3f + 0.7f * abs(sin(i * 1.7f) * cos(i * 0.55f + 1f))) * h * 0.92f
                    val x = (i + 0.5f) * step
                    drawLine(
                        if (x <= px) Pal.Accent else dim,
                        Offset(x, mid - ht / 2f), Offset(x, mid + ht / 2f), step * 0.55f, cap = StrokeCap.Round
                    )
                }
            }
            else -> {
                val th = 14.dp.toPx()
                drawRoundRect(dim, Offset(0f, mid - th / 2f), Size(w, th), CornerRadius(th / 2f))
                drawRoundRect(grad, Offset(0f, mid - th / 2f), Size(max(px, th), th), CornerRadius(th / 2f))
                drawCircle(Color.White.copy(alpha = 0.9f), 3.dp.toPx(), Offset(max(px, th) - th / 2f, mid))
            }
        }
    }
}

// ---------------------------------------------------------------- now playing
@Composable
fun NowPlaying(vm: PlayerViewModel, onClose: () -> Unit) {
    val t = vm.current
    var drag by remember { mutableStateOf<Float?>(null) }
    var speedMenu by remember { mutableStateOf(false) }
    var sleepMenu by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var tint by remember(t?.id) { mutableStateOf(Pal.Surface2) }
    val tintAnim by animateColorAsState(tint, tween(700), label = "tint")
    val artScale by animateFloatAsState(
        if (vm.isPlaying) 1f else 0.9f, spring(dampingRatio = 0.65f, stiffness = 180f), label = "art"
    )
    var angle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(vm.isPlaying, MusicUi.art) {
        if (MusicUi.art == 1 && vm.isPlaying) {
            var last = 0L
            while (true) {
                val ns = withFrameNanos { it }
                if (last != 0L) angle = (angle + (ns - last) / 1_000_000_000f * 22f) % 360f
                last = ns
            }
        }
    }
    val haptic = LocalHapticFeedback.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(vm.sleepEndAt) {
        while (vm.sleepEndAt > 0L) {
            nowMs = System.currentTimeMillis()
            delay(15_000)
        }
    }
    val sleepLabel = when {
        vm.sleepAfterTrack -> "End of track"
        vm.sleepEndAt > 0L -> "${((vm.sleepEndAt - nowMs) / 60_000L + 1).coerceAtLeast(1)} min"
        else -> "Sleep"
    }
    val bgBrush = when (MusicUi.bg) {
        1 -> Brush.verticalGradient(listOf(Pal.Bg, Pal.Bg))
        2 -> Brush.verticalGradient(listOf(Pal.Accent.copy(alpha = 0.30f), Pal.Bg, Pal.Accent2.copy(alpha = 0.2f)))
        else -> Brush.verticalGradient(listOf(tintAnim, Pal.Bg, Pal.Bg))
    }
    val corner = when (MusicUi.art) { 1 -> 999.dp; 2 -> 6.dp; 3 -> 44.dp; else -> 28.dp }

    Box(
        Modifier.fillMaxSize()
            .background(bgBrush)
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                CtrlButton(Icons.Rounded.KeyboardArrowDown, onClose, size = 44.dp)
                Text("NOW PLAYING", color = Pal.Muted, fontSize = 12.sp, letterSpacing = 2.sp,
                    modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                CtrlButton(Icons.Rounded.GraphicEq, { onClose(); Nav.go(Screen.VISUALIZER) }, size = 44.dp)
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.fillMaxWidth(if (MusicUi.art == 3) 0.92f else 0.84f).aspectRatio(1f)
                        .graphicsLayer {
                            scaleX = artScale; scaleY = artScale
                            rotationZ = if (MusicUi.art == 1) angle else 0f
                        }
                        .shadow(28.dp, RoundedCornerShape(corner), clip = false, ambientColor = tintAnim, spotColor = tintAnim)
                        .pointerInput(Unit) {
                            var ax = 0f
                            var ay = 0f
                            detectDragGestures(
                                onDragStart = { ax = 0f; ay = 0f },
                                onDrag = { c, d -> c.consume(); ax += d.x; ay += d.y },
                                onDragEnd = {
                                    if (abs(ax) > abs(ay)) {
                                        if (ax < -140f) vm.next() else if (ax > 140f) vm.prev()
                                    } else if (ay > 200f) onClose()
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Art(t, 800, Modifier.fillMaxSize(), corner, onBitmap = { b -> if (b != null) tint = tintFrom(b) })
                    if (MusicUi.art == 1) Box(Modifier.size(26.dp).clip(CircleShape).background(Pal.Bg))
                }
            }
            Spacer(Modifier.height(22.dp))
            AnimatedContent(
                targetState = t,
                transitionSpec = {
                    (slideInVertically { it / 3 } + fadeIn(tween(260))) togetherWith
                        (slideOutVertically { -it / 3 } + fadeOut(tween(160)))
                },
                label = "title"
            ) { tr ->
                Column {
                    Text(tr?.title ?: "", color = Pal.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                    Text(tr?.artist ?: "", color = Pal.Accent, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (MusicUi.tech && vm.tech.isNotEmpty()) {
                Text(
                    vm.tech, color = Pal.Text, fontSize = 11.sp, maxLines = 1,
                    modifier = Modifier.padding(top = 8.dp).clip(RoundedCornerShape(50))
                        .background(Color(0x22FFFFFF)).padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.height(8.dp))

            val d = drag
            SeekBar(
                value = d ?: vm.progress,
                playing = vm.isPlaying,
                onChange = { drag = it },
                onDone = { drag?.let { vm.seekToFraction(it) }; drag = null }
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(fmtTime(if (d != null) (d * vm.durationMs).toLong() else vm.positionMs), color = Pal.Muted, fontSize = 12.sp)
                Text(fmtTime(vm.durationMs), color = Pal.Muted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(14.dp))

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Slot {
                    if (Controls.on(Controls.mc, MC.SHUFFLE))
                        CtrlButton(Icons.Rounded.Shuffle, { vm.toggleShuffle() }, size = 48.dp, active = vm.shuffle, tint = Pal.Muted)
                }
                Slot {
                    if (Controls.on(Controls.mc, MC.PREV)) CtrlButton(Icons.Rounded.SkipPrevious, { vm.prev() }, size = 58.dp)
                }
                Slot {
                    PlayButton(vm.isPlaying, 78.dp) {
                        haptic.tap()
                        vm.toggle()
                    }
                }
                Slot {
                    if (Controls.on(Controls.mc, MC.NEXT)) CtrlButton(Icons.Rounded.SkipNext, { vm.next() }, size = 58.dp)
                }
                Slot {
                    if (Controls.on(Controls.mc, MC.REPEAT))
                        CtrlButton(
                            if (vm.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            { vm.cycleRepeat() }, size = 48.dp,
                            active = vm.repeatMode != Player.REPEAT_MODE_OFF, tint = Pal.Muted
                        )
                }
            }
            Spacer(Modifier.height(22.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                if (Controls.on(Controls.mc, MC.SPEED)) Box {
                    PillButton(Icons.Rounded.Speed, vm.speed.toString().removeSuffix(".0") + "x", vm.speed != 1f) { speedMenu = true }
                    DropdownMenu(expanded = speedMenu, onDismissRequest = { speedMenu = false }) {
                        listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { s ->
                            DropdownMenuItem(
                                text = { Text(s.toString().removeSuffix(".0") + "x") },
                                onClick = { vm.changeSpeed(s); speedMenu = false }
                            )
                        }
                    }
                }
                if (Controls.on(Controls.mc, MC.SLEEP)) Box {
                    PillButton(Icons.Rounded.Timer, sleepLabel, vm.sleepActive) { sleepMenu = true }
                    DropdownMenu(expanded = sleepMenu, onDismissRequest = { sleepMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("End of this track") },
                            onClick = { vm.setSleepEndOfTrack(); sleepMenu = false }
                        )
                        listOf(0, 15, 30, 45, 60, 90).forEach { m ->
                            DropdownMenuItem(
                                text = { Text(if (m == 0) "Off" else "$m min") },
                                onClick = { vm.setSleep(m); sleepMenu = false }
                            )
                        }
                    }
                }
                if (Controls.on(Controls.mc, MC.QUEUE)) PillButton(Icons.Rounded.QueueMusic, null) { showQueue = true }
                if (Controls.on(Controls.mc, MC.FAV)) {
                    val fav = t != null && vm.isFavorite(t.id)
                    PillButton(if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, null, fav) {
                        t?.let { vm.toggleFavorite(it.id) }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        AnimatedVisibility(
            visible = showQueue,
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) { QueuePanel(vm) { showQueue = false } }
    }
    BackHandler(showQueue) { showQueue = false }
}

@Composable
fun QueuePanel(vm: PlayerViewModel, onClose: () -> Unit) {
    val entries = vm.queueEntries
    val state = rememberLazyListState(
        initialFirstVisibleItemIndex = (vm.queueIndex - 2).coerceIn(0, (entries.size - 1).coerceAtLeast(0))
    )
    Column(
        Modifier.fillMaxSize().background(Pal.Bg).pointerInput(Unit) { detectTapGestures { } }
            .statusBarsPadding().navigationBarsPadding()
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Queue • ${entries.size}", color = Pal.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, null, tint = Pal.Text) }
        }
        LazyColumn(state = state, modifier = Modifier.weight(1f)) {
            itemsIndexed(entries, key = { _, e -> e.first }) { _, e ->
                val idx = e.first
                val tr = e.second
                val active = idx == vm.queueIndex
                Row(
                    Modifier.fillMaxWidth().clickable { vm.jumpTo(idx) }.padding(start = 16.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Art(tr, 128, Modifier.size(44.dp), 10.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(tr.title, color = if (active) Pal.Accent else Pal.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(tr.artist, color = Pal.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { vm.moveQueueItem(idx, idx - 1) }, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Rounded.KeyboardArrowUp, null, tint = Pal.Muted)
                    }
                    IconButton(onClick = { vm.moveQueueItem(idx, idx + 1) }, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Rounded.KeyboardArrowDown, null, tint = Pal.Muted)
                    }
                    IconButton(onClick = { vm.removeFromQueue(idx) }, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Rounded.Close, null, tint = Pal.Muted)
                    }
                }
            }
        }
    }
}


fun androidx.compose.ui.hapticfeedback.HapticFeedback.tap() {
    if (Store.haptics) performHapticFeedback(HapticFeedbackType.LongPress)
}

fun shareMedia(ctx: Context, uri: Uri, mime: String) {
    try {
        val i = Intent(Intent.ACTION_SEND).setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(i, "Share"))
    } catch (e: Exception) {
        Toasts.show("Couldn't share this file", true)
    }
}


@Composable
fun RowScope.Slot(content: @Composable () -> Unit) {
    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { content() }
}
