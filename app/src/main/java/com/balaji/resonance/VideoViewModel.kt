package com.balaji.resonance

import android.app.Application
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class VideoViewModel(private val app: Application) : AndroidViewModel(app) {
    init { Store.init(app) }

    var raw by mutableStateOf<List<VideoItem>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var scanning by mutableStateOf(false)
        private set
    var excluded by mutableStateOf(Store.excluded("video"))
        private set
    var vaultIds by mutableStateOf(Store.vaultIds("video"))
        private set
    var query by mutableStateOf("")
    var sortField by mutableStateOf(
        runCatching { VideoSort.valueOf(Store.videoSort) }.getOrDefault(VideoSort.DATE_ADDED)
    )
        private set
    var ascending by mutableStateOf(Store.videoAsc)
        private set
    var detailKey by mutableStateOf<String?>(null)
    var infoFor by mutableStateOf<VideoItem?>(null)
    var confirmDelete by mutableStateOf(false)
    var resume by mutableStateOf<Map<Long, Long>>(Store.allResume())
        private set
    var played by mutableStateOf<Map<Long, Long>>(Store.allVideoPlayed())
        private set

    var selection by mutableStateOf<Set<Long>>(emptySet())
        private set
    val selecting: Boolean get() = selection.isNotEmpty()

    val all: List<VideoItem> by derivedStateOf {
        raw.filter { it.id !in vaultIds && (excluded.isEmpty() || it.folder !in excluded) }
    }
    val vaultVideos: List<VideoItem> by derivedStateOf {
        raw.filter { it.id in vaultIds }.sortedBy { it.title.lowercase() }
    }
    val folderStats: List<FolderStat> by derivedStateOf {
        raw.filter { it.id !in vaultIds }.groupBy { it.folder }
            .map { (f, l) -> FolderStat(f, l.size) }.sortedBy { it.path.lowercase() }
    }
    val videos: List<VideoItem> by derivedStateOf {
        val q = query.trim()
        val base = if (q.isEmpty()) all else all.filter { it.title.contains(q, true) }
        if (sortField == VideoSort.RECENT) {
            val l = base.sortedWith(
                compareByDescending<VideoItem> { played[it.id] ?: 0L }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            )
            if (ascending) l else l.reversed()
        } else sortVideos(base, sortField, ascending)
    }
    val folders: List<VGroup> by derivedStateOf { buildVideoGroups(videos, sortField, ascending) }
    val detail: VGroup? by derivedStateOf {
        val k = detailKey
        if (k == null) null else folders.firstOrNull { it.key == k }
    }

    var favorites by mutableStateOf(Store.getLongs("vfav").toSet())
        private set
    val favoriteVideos: List<VideoItem> by derivedStateOf { all.filter { it.id in favorites } }

    fun isFavorite(id: Long) = id in favorites

    fun toggleFavorite(id: Long) {
        favorites = if (id in favorites) favorites - id else favorites + id
        Store.putLongs("vfav", favorites)
    }

    fun clearHistory() {
        Store.clearVideoPlayed()
        played = emptyMap()
    }

    fun refreshResume() {
        resume = Store.allResume()
        played = Store.allVideoPlayed()
    }

    fun toggleSelect(id: Long) { selection = if (id in selection) selection - id else selection + id }
    fun selectAll(list: List<VideoItem>) { selection = list.map { it.id }.toSet() }
    fun clearSelection() { selection = emptySet() }

    fun moveToVault(ids: List<Long>) {
        vaultIds = vaultIds + ids
        Store.setVaultIds("video", vaultIds)
        selection = emptySet()
    }

    fun restoreFromVault(ids: List<Long>) {
        vaultIds = vaultIds - ids.toSet()
        Store.setVaultIds("video", vaultIds)
    }

    fun onDeleted(ids: Set<Long>) {
        raw = raw.filter { it.id !in ids }
        selection = emptySet()
        Toasts.show(if (ids.size == 1) "Deleted 1 video" else "Deleted ${ids.size} videos")
    }

    private suspend fun reload() {
        val l = withContext(Dispatchers.IO) {
            runCatching { VideoRepository.load(app) }.getOrDefault(emptyList())
        }
        raw = l
        loading = false
    }

    fun load() {
        viewModelScope.launch { reload() }
    }

    fun rescan() {
        if (scanning || LibraryScanner.running) return
        viewModelScope.launch {
            scanning = true
            val r = withContext(Dispatchers.IO) { runCatching { LibraryScanner.run(app) }.getOrNull() }
            reload()
            scanning = false
            when {
                r == null -> Toasts.show("Rescan failed. Check storage permission.", true)
                r.added == 0 && r.removed == 0 -> Toasts.show("Library is up to date • ${raw.size} videos")
                else -> Toasts.show("Library updated • ${r.added} new, ${r.removed} removed")
            }
        }
    }

    fun setSort(f: VideoSort) {
        if (f == sortField) ascending = !ascending
        else {
            sortField = f
            ascending = f.defaultAsc
        }
        Store.videoSort = sortField.name
        Store.videoAsc = ascending
    }

    fun setFolderVisible(path: String, visible: Boolean) {
        excluded = if (visible) excluded - path else excluded + path
        Store.setExcluded("video", excluded)
    }

    fun setAllFolders(visible: Boolean) {
        excluded = if (visible) emptySet() else folderStats.map { it.path }.toSet()
        Store.setExcluded("video", excluded)
    }
}
