package com.balaji.resonance

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

fun openVideo(ctx: Context, list: List<VideoItem>, index: Int) {
    VideoQueue.items = list
    ctx.startActivity(Intent(ctx, VideoPlayerActivity::class.java).putExtra("index", index))
}

@Composable
fun VideoApp(vm: VideoViewModel) {
    val pager = rememberPagerState { 2 }
    val scope = rememberCoroutineScope()
    val detail = vm.detail
    BackHandler(detail != null) { vm.detailKey = null }

    Box(Modifier.fillMaxSize().background(Pal.Bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            if (detail != null) {
                VDetail(vm, detail)
            } else {
                VTopBar(vm)
                TabRow(
                    selectedTabIndex = pager.currentPage,
                    containerColor = Color.Transparent,
                    contentColor = Pal.Accent,
                    divider = {}
                ) {
                    listOf("All videos", "Folders").forEachIndexed { i, title ->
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
                    if (page == 0) VideosTab(vm) else VFolderList(vm)
                }
            }
        }
        vm.infoFor?.let { v ->
            InfoDialog(
                v.title,
                listOf(
                    "Format" to v.ext, "Resolution" to v.res, "Duration" to fmtTime(v.durationMs),
                    "Size" to fmtSize(v.size), "Path" to v.path
                )
            ) { vm.infoFor = null }
        }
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
                    DropdownMenuItem(text = { Text("Video folders") }, onClick = { moreMenu = false; Nav.go(Screen.VIDEO_FOLDERS) })
                    DropdownMenuItem(text = { Text("Settings") }, onClick = { moreMenu = false; Nav.go(Screen.SETTINGS) })
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text("Rescan library") }, onClick = { moreMenu = false; vm.load() })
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
    if (list.isEmpty()) {
        Empty(
            when {
                vm.loading -> "Scanning your videos…"
                vm.query.isNotBlank() -> "No matches"
                vm.raw.isNotEmpty() -> "All video folders are hidden.\nOpen ⋮ → Video folders to show some."
                else -> "No videos found.\nCheck permission or rescan from ⋮."
            }
        )
    } else {
        val arrow = if (vm.ascending) "↑" else "↓"
        LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
            item { VActionRow(list, "${videosLabel(list.size)} • ${vm.sortField.label} $arrow") }
            itemsIndexed(list, key = { _, v -> v.id }) { i, v -> VideoRow(vm, v) { openVideo(ctx, list, i) } }
        }
    }
}

@Composable
fun VideoThumb(v: VideoItem, modifier: Modifier) {
    val ctx = LocalContext.current
    var bmp by remember(v.id) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(v.id) { bmp = ArtLoader.loadVideo(ctx, v, 320, 180) }
    Box(
        modifier.background(Brush.linearGradient(listOf(Pal.Surface2, Pal.Surface))),
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null) Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(Icons.Rounded.PlayArrow, null, tint = Pal.Muted)
    }
}

@Composable
fun VideoRow(vm: VideoViewModel, v: VideoItem, onClick: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val frac = vm.resume[v.id]?.let {
        if (v.durationMs > 0) (it.toFloat() / v.durationMs).coerceIn(0f, 1f) else 0f
    } ?: 0f
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 16.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(128.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp))) {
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
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(v.title, color = Pal.Text, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(listOf(v.ext, v.res, fmtSize(v.size)).filter { it.isNotBlank() }.joinToString(" • "),
                color = Pal.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, null, tint = Pal.Muted) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("Play from start") },
                    onClick = { Store.setResume(v.id, 0L); vm.refreshResume(); menu = false; onClick() }
                )
                DropdownMenuItem(text = { Text("Details") }, onClick = { vm.infoFor = v; menu = false })
            }
        }
    }
}

@Composable
fun VFolderList(vm: VideoViewModel) {
    val groups = vm.folders
    if (groups.isEmpty()) {
        Empty(if (vm.loading) "Scanning your videos…" else "Nothing here yet")
    } else {
        LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
            items(groups, key = { it.key }) { g ->
                Row(
                    Modifier.fillMaxWidth().clickable { vm.detailKey = g.key }.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VideoThumb(g.items.first(), Modifier.width(96.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(g.title, color = Pal.Text, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(g.subtitle, color = Pal.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
fun VDetail(vm: VideoViewModel, g: VGroup) {
    val ctx = LocalContext.current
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
    LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
        item { VActionRow(g.items, videosLabel(g.items.size)) }
        itemsIndexed(g.items, key = { _, v -> v.id }) { i, v -> VideoRow(vm, v) { openVideo(ctx, g.items, i) } }
    }
}
