package com.balaji.resonance

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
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
        2 -> clipped.border(1.dp, Color(0x33FFFFFF), shape)
        else -> clipped.background(Color(0x14FFFFFF))
    }
    return if (selected) styled.border(2.dp, Pal.Accent, shape) else styled
}

// ---------------------------------------------------------------- root of the music section
@Composable
fun App(vm: PlayerViewModel) {
    var showNow by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    Box(Modifier.fillMaxSize().background(Pal.Bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Library(vm, Modifier.weight(1f))
            MiniPlayer(vm) { showNow = true }
        }
        AnimatedVisibility(
            visible = showNow,
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) { NowPlaying(vm) { showNow = false } }
        vm.pickFor?.let { PlaylistPickerDialog(vm, it) }
        vm.infoFor?.let { t ->
            InfoDialog(
                t.title,
                listOf(
                    "Artist" to t.artist, "Album" to t.album, "Format" to t.ext,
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
    BackHandler(showNow) { showNow = false }
    BackHandler(vm.selecting && !showNow) { vm.clearSelection() }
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
    Box(
        modifier.clip(RoundedCornerShape(corner))
            .background(Brush.linearGradient(listOf(Pal.Surface2, Pal.Surface))),
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null) Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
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
                onLongClick = { vm.toggleSelect(t.id) }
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
    val compact = Look.layout == 2
    Column(
        modifier.tileBg(selected)
            .combinedClickable(
                onClick = { if (vm.selecting) vm.toggleSelect(t.id) else onClick() },
                onLongClick = { vm.toggleSelect(t.id) }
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
                IconButton(onClick = { vm.deletePlaylist(g.title); vm.detailKey = null; Toasts.show("Playlist deleted") }) {
                    Icon(Icons.Rounded.Delete, null, tint = Pal.Muted)
                }
            }
        }
    }
    if (g.tracks.isEmpty()) {
        Empty(if (isUserList) "Empty playlist.\nUse ⋮ on any song → Add to playlist." else "Nothing here yet")
    } else {
        TrackCollection(vm, g.tracks, songsLabel(g.tracks.size))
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
            .clickable(onClick = onOpen)
    ) {
        Row(Modifier.padding(start = 8.dp, top = 8.dp, bottom = 6.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Art(t, 128, Modifier.size(44.dp), 10.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(t.title, color = Pal.Text, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(t.artist, color = Pal.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = { vm.toggle() }) {
                Icon(if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = Pal.Text)
            }
            IconButton(onClick = { vm.next() }) { Icon(Icons.Rounded.SkipNext, null, tint = Pal.Text) }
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
        if (vm.isPlaying) 1f else 0.88f, spring(dampingRatio = 0.65f, stiffness = 180f), label = "art"
    )
    val haptic = LocalHapticFeedback.current
    val sliderColors = SliderDefaults.colors(
        thumbColor = Pal.Accent, activeTrackColor = Pal.Accent, inactiveTrackColor = Color(0x33FFFFFF)
    )

    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(tintAnim, Pal.Bg, Pal.Bg)))
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.KeyboardArrowDown, null, tint = Pal.Text, modifier = Modifier.size(32.dp))
                }
                Text("NOW PLAYING", color = Pal.Muted, fontSize = 12.sp, letterSpacing = 2.sp,
                    modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                IconButton(onClick = { onClose(); Nav.go(Screen.VISUALIZER) }) {
                    Icon(Icons.Rounded.GraphicEq, null, tint = Pal.Text)
                }
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Art(
                    t, 800,
                    Modifier.fillMaxWidth(0.86f).aspectRatio(1f)
                        .graphicsLayer { scaleX = artScale; scaleY = artScale }
                        .shadow(28.dp, RoundedCornerShape(28.dp), clip = false, ambientColor = tintAnim, spotColor = tintAnim),
                    28.dp,
                    onBitmap = { b -> if (b != null) tint = tintFrom(b) }
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(t?.title ?: "", color = Pal.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Text(t?.artist ?: "", color = Pal.Accent, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (vm.tech.isNotEmpty()) {
                Text(
                    vm.tech, color = Pal.Text, fontSize = 11.sp, maxLines = 1,
                    modifier = Modifier.padding(top = 8.dp).clip(RoundedCornerShape(50))
                        .background(Color(0x22FFFFFF)).padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.height(10.dp))

            val d = drag
            Slider(
                value = d ?: vm.progress,
                onValueChange = { drag = it },
                onValueChangeFinished = { drag?.let { vm.seekToFraction(it) }; drag = null },
                colors = sliderColors
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(fmtTime(if (d != null) (d * vm.durationMs).toLong() else vm.positionMs), color = Pal.Muted, fontSize = 12.sp)
                Text(fmtTime(vm.durationMs), color = Pal.Muted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(8.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.toggleShuffle() }) {
                    Icon(Icons.Rounded.Shuffle, null, tint = if (vm.shuffle) Pal.Accent else Pal.Muted)
                }
                IconButton(onClick = { vm.prev() }, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, null, tint = Pal.Text, modifier = Modifier.size(36.dp))
                }
                Box(
                    Modifier.size(74.dp).shadow(16.dp, CircleShape, ambientColor = Pal.Accent, spotColor = Pal.Accent)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Pal.Accent, Pal.Accent2)))
                        .clickable { haptic.performHapticFeedback(HapticFeedbackType.LongPress); vm.toggle() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null,
                        tint = Color.Black, modifier = Modifier.size(42.dp))
                }
                IconButton(onClick = { vm.next() }, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Rounded.SkipNext, null, tint = Pal.Text, modifier = Modifier.size(36.dp))
                }
                IconButton(onClick = { vm.cycleRepeat() }) {
                    Icon(
                        if (vm.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        null, tint = if (vm.repeatMode == Player.REPEAT_MODE_OFF) Pal.Muted else Pal.Accent
                    )
                }
            }
            Spacer(Modifier.height(6.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.VolumeDown, null, tint = Pal.Muted, modifier = Modifier.size(20.dp))
                Slider(
                    value = vm.masterVolume,
                    onValueChange = { vm.changeMasterVolume(it) },
                    valueRange = 0f..1f,
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                    colors = sliderColors
                )
                Icon(Icons.Rounded.VolumeUp, null, tint = Pal.Muted, modifier = Modifier.size(20.dp))
            }
            Text("Sound level (fine control, on top of your phone volume)", color = Pal.Muted, fontSize = 11.sp,
                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Box {
                    TextButton(onClick = { speedMenu = true }, colors = ButtonDefaults.textButtonColors(contentColor = Pal.Text)) {
                        Icon(Icons.Rounded.Speed, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(vm.speed.toString().removeSuffix(".0") + "x")
                    }
                    DropdownMenu(expanded = speedMenu, onDismissRequest = { speedMenu = false }) {
                        listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { s ->
                            DropdownMenuItem(
                                text = { Text(s.toString().removeSuffix(".0") + "x") },
                                onClick = { vm.changePlaybackSpeed(s); speedMenu = false }
                            )
                        }
                    }
                }
                Box {
                    TextButton(
                        onClick = { sleepMenu = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = if (vm.sleepEndAt > 0) Pal.Accent else Pal.Text)
                    ) {
                        Icon(Icons.Rounded.Timer, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (vm.sleepEndAt > 0) "Sleep on" else "Sleep")
                    }
                    DropdownMenu(expanded = sleepMenu, onDismissRequest = { sleepMenu = false }) {
                        listOf(0, 15, 30, 45, 60, 90).forEach { m ->
                            DropdownMenuItem(
                                text = { Text(if (m == 0) "Off" else "$m min") },
                                onClick = { vm.setSleep(m); sleepMenu = false }
                            )
                        }
                    }
                }
                IconButton(onClick = { showQueue = true }) { Icon(Icons.Rounded.QueueMusic, null, tint = Pal.Text) }
                IconButton(onClick = { t?.let { vm.toggleFavorite(it.id) } }) {
                    val fav = t != null && vm.isFavorite(t.id)
                    Icon(if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, null,
                        tint = if (fav) Pal.Accent else Pal.Text)
                }
            }
            Spacer(Modifier.height(12.dp))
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
                    IconButton(onClick = { vm.removeFromQueue(idx) }) {
                        Icon(Icons.Rounded.Close, null, tint = Pal.Muted)
                    }
                }
            }
        }
    }
}
