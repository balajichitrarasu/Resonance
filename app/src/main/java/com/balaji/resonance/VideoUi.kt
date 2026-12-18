package com.balaji.resonance

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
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
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.launch

fun openVideo(ctx: Context, list: List<VideoItem>, index: Int) {
    VideoQueue.items = list
    ctx.startActivity(
        Intent(ctx, VideoPlayerActivity::class.java).putExtra("index", index)
    )
}

@Composable
fun VideoApp(vm: VideoViewModel) {
    val pager = rememberPagerState { 3 }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val detail = vm.detail
    BackHandler(vm.selecting) { vm.clearSelection() }
    BackHandler(detail != null && !vm.selecting) { vm.detailKey = null }

    Box(Modifier.fillMaxSize().background(Pal.Bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            if (detail != null) {
                VDetail(vm, detail)
            } else {
                if (vm.selecting) VSelectionBar(vm, vm.videos) else VTopBar(vm)
                TabRow(
                    selectedTabIndex = pager.currentPage,
                    containerColor = Color.Transparent,
                    contentColor = Pal.Accent,
                    divider = {}
                ) {
                    listOf("All videos", "Folders", "Favourites").forEachIndexed { i, title ->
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
                        0 -> VideosTab(vm)
                        1 -> VFolderList(vm)
                        else -> VFavorites(vm)
                    }
                }
            }
        }
        vm.infoFor?.let { v ->
            InfoDialog(
                v.title,
                listOf(
                    "File" to v.path.substringAfterLast('/'), "Format" to v.ext, "Resolution" to v.res, "Duration" to fmtTime(v.durationMs),
                    "Size" to fmtSize(v.size), "Path" to v.path
                )
            ) { vm.infoFor = null }
        }
        if (vm.confirmDelete) {
            val sel = vm.videos.filter { it.id in vm.selection }
            AlertDialog(
                onDismissRequest = { vm.confirmDelete = false },
                containerColor = Pal.Surface2,
                title = { Text("Delete ${videosLabel(sel.size)}?", color = Pal.Text) },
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
}

@Composable
fun VSelectionBar(vm: VideoViewModel, list: List<VideoItem>) {
    val ctx = LocalContext.current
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
        IconButton(onClick = {
            val s = list.filter { it.id in vm.selection }
            vm.clearSelection()
            if (s.isNotEmpty()) openVideo(ctx, s, 0)
        }) { Icon(Icons.Rounded.PlayArrow, null, tint = Pal.Text) }
        IconButton(onClick = {
            vm.moveToVault(vm.selection.toList())
            Toasts.show("Moved to private folder")
        }) { Icon(Icons.Rounded.Lock, null, tint = Pal.Text) }
        IconButton(onClick = { vm.confirmDelete = true }) { Icon(Icons.Rounded.Delete, null, tint = Color(0xFFFF6B6B)) }
    }
}

@Composable
fun VTopBar(vm: VideoViewModel) {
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
                placeholder = { Text("Search videos") },
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors(),
                modifier = Modifier.weight(1f).focusRequester(focus)
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
            IconButton(onClick = { searching = false; vm.query = "" }) {
                Icon(Icons.Rounded.Close, null, tint = Pal.Text)
            }
        } else {
            Text("Videos", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Pal.Text, modifier = Modifier.weight(1f))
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
                    VideoSort.entries.forEach { f ->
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
                    DropdownMenuItem(text = { Text("Switch to Music / Home") }, onClick = { moreMenu = false; Nav.reset(Screen.CHOOSER) })
                    DropdownMenuItem(text = { Text("Private folder") }, onClick = { moreMenu = false; Nav.go(Screen.VAULT) })
                    DropdownMenuItem(text = { Text("Video folders") }, onClick = { moreMenu = false; Nav.go(Screen.VIDEO_FOLDERS) })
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
fun VActionRow(list: List<VideoItem>, label: String) {
    val ctx = LocalContext.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Pal.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1,
            overflow = TextOverflow.Ellipsis)
        Button(
            onClick = { openVideo(ctx, list.shuffled(), 0) },
            colors = ButtonDefaults.buttonColors(containerColor = Pal.Accent, contentColor = Color.Black),
            contentPadding = PaddingValues(horizontal = 14.dp)
        ) {
            Icon(Icons.Rounded.Shuffle, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Shuffle")
        }
        Spacer(Modifier.width(8.dp))
        OutlinedButton(onClick = { openVideo(ctx, list, 0) }, contentPadding = PaddingValues(horizontal = 14.dp)) {
            Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp), tint = Pal.Text)
            Spacer(Modifier.width(4.dp))
            Text("Play", color = Pal.Text)
        }
    }
}

@Composable
fun VideosTab(vm: VideoViewModel) {
    val list = vm.videos
    val ctx = LocalContext.current
    val cont = remember(list, vm.resume) { list.filter { (vm.resume[it.id] ?: 0L) > 3000L }.take(12) }
    if (list.isEmpty()) {
        Empty(
            when {
                vm.loading -> "Scanning your videos…"
                vm.query.isNotBlank() -> "No matches"
                vm.raw.isNotEmpty() -> "All video folders are hidden or private.\nOpen ⋮ → Video folders to show some."
                else -> "No videos found.\nCheck permission or tap ⋮ → Rescan library."
            }
        )
    } else {
        val arrow = if (vm.ascending) "↑" else "↓"
        val label = "${videosLabel(list.size)} • ${vm.sortField.label} $arrow"
        if (Look.layout == 0) {
            LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
                if (cont.isNotEmpty() && vm.query.isBlank()) item { ContinueRow(vm, cont) }
                item { VActionRow(list, label) }
                itemsIndexed(list, key = { _, v -> v.id }) { i, v ->
                    VideoRow(vm, v, Modifier.animateItem()) { openVideo(ctx, list, i) }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive((Look.gridMin + 40).dp),
                contentPadding = PaddingValues(Look.gap.dp),
                horizontalArrangement = Arrangement.spacedBy(Look.gap.dp),
                verticalArrangement = Arrangement.spacedBy(Look.gap.dp)
            ) {
                if (cont.isNotEmpty() && vm.query.isBlank()) item(span = { GridItemSpan(maxLineSpan) }) { ContinueRow(vm, cont) }
                item(span = { GridItemSpan(maxLineSpan) }) { VActionRow(list, label) }
                itemsIndexed(list, key = { _, v -> v.id }) { i, v ->
                    VideoTile(vm, v, Modifier.animateItem()) { openVideo(ctx, list, i) }
                }
            }
        }
    }
}

@Composable
fun VideoThumb(v: VideoItem, modifier: Modifier) {
    val ctx = LocalContext.current
    var bmp by remember(v.id) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(v.id) { bmp = ArtLoader.loadVideo(ctx, v, 320, 180) }
    val fade by animateFloatAsState(if (bmp != null) 1f else 0f, tween(280), label = "thumbfade")
    Box(
        modifier.background(Brush.linearGradient(listOf(Pal.Surface2, Pal.Surface))),
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null) Image(b.asImageBitmap(), null, Modifier.fillMaxSize().graphicsLayer { alpha = fade }, contentScale = ContentScale.Crop)
        else Icon(Icons.Rounded.PlayArrow, null, tint = Pal.Muted)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoRow(vm: VideoViewModel, v: VideoItem, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val selected = v.id in vm.selection
    val frac = vm.resume[v.id]?.let {
        if (v.durationMs > 0) (it.toFloat() / v.durationMs).coerceIn(0f, 1f) else 0f
    } ?: 0f
    Row(
        modifier.fillMaxWidth()
            .background(if (selected) Pal.Accent.copy(alpha = 0.14f) else Color.Transparent)
            .combinedClickable(
                onClick = { if (vm.selecting) vm.toggleSelect(v.id) else onClick() },
                onLongClick = { vm.toggleSelect(v.id) }
            )
            .padding(start = 16.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(128.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(Look.radius.coerceAtMost(14).dp))) {
            VideoThumb(v, Modifier.fillMaxSize())
            Text(
                fmtTime(v.durationMs), color = Color.White, fontSize = 11.sp,
                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                    .background(Color(0xAA000000), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 1.dp)
            )
            if (frac > 0.01f) {
                LinearProgressIndicator(
                    progress = { frac },
                    modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp),
                    color = Pal.Accent,
                    trackColor = Color(0x66000000)
                )
            }
            if (selected) {
                Box(Modifier.fillMaxSize().background(Color(0xAA000000)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = Pal.Accent)
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(v.title, color = Pal.Text, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(listOf(if (vm.isFavorite(v.id)) "♥" else "", v.ext, v.res, fmtSize(v.size)).filter { it.isNotBlank() }.joinToString(" • "),
                color = Pal.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, null, tint = Pal.Muted) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(if (vm.isFavorite(v.id)) "Remove from favourites" else "Add to favourites") },
                    onClick = { vm.toggleFavorite(v.id); menu = false }
                )
                DropdownMenuItem(
                    text = { Text("Play from start") },
                    onClick = { Store.setResume(v.id, 0L); vm.refreshResume(); menu = false; onClick() }
                )
                DropdownMenuItem(text = { Text("Select") }, onClick = { vm.toggleSelect(v.id); menu = false })
                DropdownMenuItem(
                    text = { Text("Move to private folder") },
                    onClick = { vm.moveToVault(listOf(v.id)); menu = false; Toasts.show("Moved to private folder") }
                )
                DropdownMenuItem(text = { Text("Share") }, onClick = { menu = false; shareMedia(ctx, v.uri, "video/*") })
                DropdownMenuItem(text = { Text("Details") }, onClick = { vm.infoFor = v; menu = false })
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoTile(vm: VideoViewModel, v: VideoItem, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val selected = v.id in vm.selection
    val frac = vm.resume[v.id]?.let {
        if (v.durationMs > 0) (it.toFloat() / v.durationMs).coerceIn(0f, 1f) else 0f
    } ?: 0f
    Column(
        modifier.tileBg(selected)
            .combinedClickable(
                onClick = { if (vm.selecting) vm.toggleSelect(v.id) else onClick() },
                onLongClick = { vm.toggleSelect(v.id) }
            )
            .padding(8.dp)
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape((Look.radius - 4).coerceAtLeast(4).dp))) {
            VideoThumb(v, Modifier.fillMaxSize())
            Text(
                fmtTime(v.durationMs), color = Color.White, fontSize = 11.sp,
                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                    .background(Color(0xAA000000), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 1.dp)
            )
            if (frac > 0.01f) {
                LinearProgressIndicator(
                    progress = { frac },
                    modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp),
                    color = Pal.Accent, trackColor = Color(0x66000000)
                )
            }
            if (selected) {
                Box(Modifier.fillMaxSize().background(Color(0xAA000000)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = Pal.Accent)
                }
            }
        }
        Text(v.title, color = Pal.Text, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
fun VFolderList(vm: VideoViewModel) {
    val groups = vm.folders
    if (groups.isEmpty()) {
        Empty(if (vm.loading) "Scanning your videos…" else "Nothing here yet")
    } else if (Look.layout == 0) {
        LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
            items(groups, key = { it.key }) { g ->
                Row(
                    Modifier.fillMaxWidth().clickable { vm.detailKey = g.key }.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VideoThumb(g.items.first(), Modifier.width(96.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(Look.radius.coerceAtMost(14).dp)))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(g.title, color = Pal.Text, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(g.subtitle, color = Pal.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Adaptive((Look.gridMin + 40).dp),
            contentPadding = PaddingValues(Look.gap.dp),
            horizontalArrangement = Arrangement.spacedBy(Look.gap.dp),
            verticalArrangement = Arrangement.spacedBy(Look.gap.dp)
        ) {
            items(groups, key = { it.key }) { g ->
                Column(Modifier.tileBg().clickable { vm.detailKey = g.key }.padding(8.dp)) {
                    VideoThumb(g.items.first(), Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape((Look.radius - 4).coerceAtLeast(4).dp)))
                    Text(g.title, color = Pal.Text, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                    Text(videosLabel(g.items.size), color = Pal.Muted, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun VDetail(vm: VideoViewModel, g: VGroup) {
    val ctx = LocalContext.current
    if (vm.selecting) {
        VSelectionBar(vm, g.items)
    } else {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { vm.detailKey = null }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Pal.Text)
            }
            Column(Modifier.weight(1f)) {
                Text(g.title, color = Pal.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(g.subtitle, color = Pal.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    if (Look.layout == 0) {
        LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
            item { VActionRow(g.items, videosLabel(g.items.size)) }
            itemsIndexed(g.items, key = { _, v -> v.id }) { i, v ->
                VideoRow(vm, v, Modifier.animateItem()) { openVideo(ctx, g.items, i) }
            }
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Adaptive((Look.gridMin + 40).dp),
            contentPadding = PaddingValues(Look.gap.dp),
            horizontalArrangement = Arrangement.spacedBy(Look.gap.dp),
            verticalArrangement = Arrangement.spacedBy(Look.gap.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { VActionRow(g.items, videosLabel(g.items.size)) }
            itemsIndexed(g.items, key = { _, v -> v.id }) { i, v ->
                VideoTile(vm, v, Modifier.animateItem()) { openVideo(ctx, g.items, i) }
            }
        }
    }
}

@Composable
fun ContinueRow(vm: VideoViewModel, list: List<VideoItem>) {
    val ctx = LocalContext.current
    Column(Modifier.padding(top = 4.dp)) {
        Text("Continue watching", color = Pal.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(list, key = { it.id }) { v ->
                val pos = vm.resume[v.id] ?: 0L
                val frac = if (v.durationMs > 0) (pos.toFloat() / v.durationMs).coerceIn(0f, 1f) else 0f
                Column(Modifier.width(176.dp).clickable { openVideo(ctx, list, list.indexOf(v)) }) {
                    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(14.dp))) {
                        VideoThumb(v, Modifier.fillMaxSize())
                        Box(
                            Modifier.align(Alignment.Center).size(40.dp).clip(CircleShape).background(Color(0x88000000)),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Rounded.PlayArrow, null, tint = Color.White) }
                        LinearProgressIndicator(
                            progress = { frac },
                            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp),
                            color = Pal.Accent, trackColor = Color(0x66000000)
                        )
                    }
                    Text(v.title, color = Pal.Text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp))
                    Text("${fmtTime(v.durationMs - pos)} left", color = Pal.Muted, fontSize = 11.sp)
                }
            }
        }
    }
}


@Composable
fun VFavorites(vm: VideoViewModel) {
    val list = vm.favoriteVideos
    val ctx = LocalContext.current
    if (list.isEmpty()) {
        Empty("No favourite videos yet.\nUse ⋮ on a video → Add to favourites.")
    } else {
        LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
            itemsIndexed(list, key = { _, v -> v.id }) { i, v ->
                VideoRow(vm, v, Modifier.animateItem()) { openVideo(ctx, list, i) }
            }
        }
    }
}
