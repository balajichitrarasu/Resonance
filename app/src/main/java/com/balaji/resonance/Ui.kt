package com.balaji.resonance

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

// ---------------------------------------------------------------- root of the music section
@Composable
fun App(vm: PlayerViewModel) {
    var showNow by remember { mutableStateOf(false) }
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
    }
    BackHandler(showNow) { showNow = false }
}

@Composable
fun Art(track: Track?, px: Int, modifier: Modifier = Modifier, corner: Dp = 12.dp) {
    val ctx = LocalContext.current
    var bmp by remember(track?.id) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(track?.id) { bmp = track?.let { ArtLoader.load(ctx, it, px) } }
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
    BackHandler(detail != null) { vm.detailKey = null }

    Column(modifier) {
        if (detail != null) {
            DetailScreen(vm, detail)
        } else {
            TopBar(vm)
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
            Text("Music", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Pal.Text,
                modifier = Modifier.weight(1f))
            IconButton(onClick = { searching = true }) { Icon(Icons.Rounded.Search, null, tint = Pal.Text) }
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
                    DropdownMenuItem(text = { Text("Equalizer") }, onClick = { moreMenu = false; Nav.go(Screen.EQ) })
                    DropdownMenuItem(text = { Text("Music folders") }, onClick = { moreMenu = false; Nav.go(Screen.AUDIO_FOLDERS) })
                    DropdownMenuItem(text = { Text("Settings") }, onClick = { moreMenu = false; Nav.go(Screen.SETTINGS) })
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text("Rescan library") }, onClick = { moreMenu = false; vm.load() })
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
                vm.raw.isNotEmpty() -> "All music folders are hidden.\nOpen ⋮ → Music folders to show some."
                else -> "No music found.\nCheck permission, the 'ignore short audio' setting, or rescan from ⋮."
            }
        )
    } else {
        val arrow = if (vm.ascending) "↑" else "↓"
        LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
            item { ActionRow(vm, list, "${songsLabel(list.size)} • ${vm.sortField.label} $arrow") }
            itemsIndexed(list, key = { _, t -> t.id }) { i, t -> TrackRow(vm, t) { vm.play(list, i) } }
        }
    }
}

@Composable
fun TrackRow(vm: PlayerViewModel, t: Track, onClick: () -> Unit) {
    val active = vm.currentId == t.id
    var menu by remember { mutableStateOf(false) }
    val fav = vm.isFavorite(t.id)
    val inUserList = vm.detail?.key?.startsWith("pl:") == true
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 16.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Art(t, 160, Modifier.size(50.dp), 10.dp)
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
                DropdownMenuItem(text = { Text("Add to playlist…") }, onClick = { vm.pickFor = t; menu = false })
                if (inUserList) {
                    DropdownMenuItem(
                        text = { Text("Remove from this playlist") },
                        onClick = { vm.detail?.let { vm.removeFromPlaylist(it.title, t.id) }; menu = false }
                    )
                }
                DropdownMenuItem(text = { Text("Song info") }, onClick = { vm.infoFor = t; menu = false })
            }
        }
    }
}

@Composable
fun GroupRow(g: Group, icon: ImageVector? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Box(
                Modifier.size(58.dp).clip(RoundedCornerShape(12.dp)).background(Pal.Surface2),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = Pal.Accent) }
        } else {
            Art(g.tracks.firstOrNull(), 200, Modifier.size(58.dp), 12.dp)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(g.title, color = Pal.Text, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(g.subtitle, color = Pal.Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun GroupList(vm: PlayerViewModel, groups: List<Group>) {
    if (groups.isEmpty()) {
        Empty(if (vm.loading) "Scanning your music…" else "Nothing here yet")
    } else {
        LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
            items(groups, key = { it.key }) { g -> GroupRow(g) { vm.detailKey = g.key } }
        }
    }
}

@Composable
fun PlaylistsTab(vm: PlayerViewModel) {
    var newDialog by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
        items(vm.autoLists, key = { it.key }) { g ->
            val icon = when (g.key) {
                "auto:fav" -> Icons.Rounded.Favorite
                "auto:recent" -> Icons.Rounded.History
                else -> Icons.Rounded.TrendingUp
            }
            GroupRow(g, icon) { vm.detailKey = g.key }
        }
        item {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("My playlists", color = Pal.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { newName = ""; newDialog = true }) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp), tint = Pal.Accent)
                    Spacer(Modifier.width(4.dp))
                    Text("New playlist", color = Pal.Accent)
                }
            }
        }
        items(vm.userLists, key = { it.key }) { g -> GroupRow(g, Icons.Rounded.QueueMusic) { vm.detailKey = g.key } }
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
}

@Composable
fun PlaylistPickerDialog(vm: PlayerViewModel, t: Track) {
    var creating by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { vm.pickFor = null },
        containerColor = Pal.Surface2,
        title = { Text("Add to playlist", color = Pal.Text) },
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
                            Modifier.fillMaxWidth().clickable { vm.addToPlaylist(p.name, t.id); vm.pickFor = null }
                                .padding(vertical = 12.dp, horizontal = 8.dp),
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
            if (creating) TextButton(onClick = { vm.createPlaylist(name, t.id); vm.pickFor = null }) {
                Text("Create", color = Pal.Accent)
            }
        },
        dismissButton = { TextButton(onClick = { vm.pickFor = null }) { Text("Cancel", color = Pal.Muted) } }
    )
}

@Composable
fun DetailScreen(vm: PlayerViewModel, g: Group) {
    val isUserList = g.key.startsWith("pl:")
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
            IconButton(onClick = { vm.deletePlaylist(g.title); vm.detailKey = null }) {
                Icon(Icons.Rounded.Delete, null, tint = Pal.Muted)
            }
        }
    }
    if (g.tracks.isEmpty()) {
        Empty(if (isUserList) "Empty playlist.\nUse ⋮ on any song → Add to playlist." else "Nothing here yet")
    } else {
        LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
            item { ActionRow(vm, g.tracks, songsLabel(g.tracks.size)) }
            itemsIndexed(g.tracks, key = { _, t -> t.id }) { i, t -> TrackRow(vm, t) { vm.play(g.tracks, i) } }
        }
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

// ---------------------------------------------------------------- now playing
@Composable
fun NowPlaying(vm: PlayerViewModel, onClose: () -> Unit) {
    val t = vm.current
    var drag by remember { mutableStateOf<Float?>(null) }
    var speedMenu by remember { mutableStateOf(false) }
    var sleepMenu by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }

    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Pal.Surface2, Pal.Bg)))
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.KeyboardArrowDown, null, tint = Pal.Text, modifier = Modifier.size(32.dp))
                }
                Text("Now playing", color = Pal.Muted, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                Spacer(Modifier.size(48.dp))
            }
            Spacer(Modifier.height(12.dp))
            Art(t, 800, Modifier.fillMaxWidth().aspectRatio(1f), 24.dp)
            Spacer(Modifier.height(24.dp))
            Text(t?.title ?: "", color = Pal.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Text(t?.artist ?: "", color = Pal.Accent, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (t != null) {
                Text("${t.ext} • ${fmtSize(t.size)} • ${t.album}", color = Pal.Muted, fontSize = 12.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
            }
            Spacer(Modifier.height(12.dp))

            val d = drag
            Slider(
                value = d ?: vm.progress,
                onValueChange = { drag = it },
                onValueChangeFinished = { drag?.let { vm.seekToFraction(it) }; drag = null },
                colors = SliderDefaults.colors(
                    thumbColor = Pal.Accent, activeTrackColor = Pal.Accent, inactiveTrackColor = Pal.Surface2
                )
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
                    Modifier.size(72.dp).clip(CircleShape).background(Pal.Accent).clickable { vm.toggle() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null,
                        tint = Color.Black, modifier = Modifier.size(40.dp))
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
            Spacer(Modifier.height(8.dp))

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
