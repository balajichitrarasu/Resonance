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
    var excluded by mutableStateOf(Store.excluded("video"))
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
    var resume by mutableStateOf<Map<Long, Long>>(Store.allResume())
        private set

    val all: List<VideoItem> by derivedStateOf {
        if (excluded.isEmpty()) raw else raw.filter { it.folder !in excluded }
    }
    val folderStats: List<FolderStat> by derivedStateOf {
        raw.groupBy { it.folder }.map { (f, l) -> FolderStat(f, l.size) }.sortedBy { it.path.lowercase() }
    }
    val videos: List<VideoItem> by derivedStateOf {
        val q = query.trim()
        val base = if (q.isEmpty()) all else all.filter { it.title.contains(q, true) }
        sortVideos(base, sortField, ascending)
    }
    val folders: List<VGroup> by derivedStateOf { buildVideoGroups(videos, sortField, ascending) }
    val detail: VGroup? by derivedStateOf {
        val k = detailKey
        if (k == null) null else folders.firstOrNull { it.key == k }
    }

    fun refreshResume() { resume = Store.allResume() }

    fun load() {
        viewModelScope.launch {
            loading = true
            val l = withContext(Dispatchers.IO) {
                runCatching { VideoRepository.load(app) }.getOrDefault(emptyList())
            }
            raw = l
            loading = false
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
