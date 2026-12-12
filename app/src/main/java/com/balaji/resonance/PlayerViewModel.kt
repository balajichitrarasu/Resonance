package com.balaji.resonance

import android.app.Application
import android.content.ComponentName
import android.content.ContentUris
import android.net.Uri
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PlayerViewModel(private val app: Application) : AndroidViewModel(app) {
    init { Store.init(app) }

    // ---------------------------------------------------------- library
    var raw by mutableStateOf<List<Track>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var excluded by mutableStateOf(Store.excluded("audio"))
        private set
    var query by mutableStateOf("")
    var sortField by mutableStateOf(
        runCatching { SortField.valueOf(Store.audioSort) }.getOrDefault(SortField.TITLE)
    )
        private set
    var ascending by mutableStateOf(Store.audioAsc)
        private set
    var detailKey by mutableStateOf<String?>(null)

    val all: List<Track> by derivedStateOf {
        if (excluded.isEmpty()) raw else raw.filter { it.folder !in excluded }
    }
    val folderStats: List<FolderStat> by derivedStateOf {
        raw.groupBy { it.folder }.map { (f, l) -> FolderStat(f, l.size) }.sortedBy { it.path.lowercase() }
    }
    private val byId by derivedStateOf { all.associateBy { it.id } }
    private val rawById by derivedStateOf { raw.associateBy { it.id } }

    val songs: List<Track> by derivedStateOf {
        val q = query.trim()
        val base = if (q.isEmpty()) all else all.filter {
            it.title.contains(q, true) || it.artist.contains(q, true) || it.album.contains(q, true)
        }
        sortTracks(base, sortField, ascending)
    }
    val albums: List<Group> by derivedStateOf { buildGroups(songs, GroupKind.ALBUM, sortField, ascending) }
    val artists: List<Group> by derivedStateOf { buildGroups(songs, GroupKind.ARTIST, sortField, ascending) }
    val folders: List<Group> by derivedStateOf { buildGroups(songs, GroupKind.FOLDER, sortField, ascending) }

    // ---------------------------------------------------------- playlists / favourites / history
    var playlists by mutableStateOf(Store.loadPlaylists())
        private set
    var favorites by mutableStateOf(Store.getLongs("fav").toSet())
        private set
    var recents by mutableStateOf(Store.getLongs("recent"))
        private set
    var counts by mutableStateOf(Store.loadCounts())
        private set
    var pickFor by mutableStateOf<Track?>(null)
    var infoFor by mutableStateOf<Track?>(null)

    val autoLists: List<Group> by derivedStateOf {
        val fav = favorites.mapNotNull { byId[it] }
        val rec = recents.mapNotNull { byId[it] }
        val most = counts.entries.sortedByDescending { it.value }.mapNotNull { byId[it.key] }.take(50)
        listOf(
            Group(GroupKind.PLAYLIST, "auto:fav", "Favorites", songsLabel(fav.size), fav),
            Group(GroupKind.PLAYLIST, "auto:recent", "Recently played", songsLabel(rec.size), rec),
            Group(GroupKind.PLAYLIST, "auto:most", "Most played", songsLabel(most.size), most)
        )
    }
    val userLists: List<Group> by derivedStateOf {
        playlists.map { p ->
            val t = p.ids.mapNotNull { byId[it] }
            Group(GroupKind.PLAYLIST, "pl:${p.name}", p.name, songsLabel(t.size), t)
        }
    }
    val detail: Group? by derivedStateOf {
        val k = detailKey
        if (k == null) null else (albums + artists + folders + autoLists + userLists).firstOrNull { it.key == k }
    }

    fun isFavorite(id: Long) = id in favorites

    fun toggleFavorite(id: Long) {
        favorites = if (id in favorites) favorites - id else favorites + id
        Store.putLongs("fav", favorites)
    }

    fun createPlaylist(name: String, firstId: Long? = null) {
        val n = name.trim()
        if (n.isEmpty() || playlists.any { it.name.equals(n, true) }) return
        playlists = playlists + Playlist(n, listOfNotNull(firstId))
        Store.savePlaylists(playlists)
    }

    fun addToPlaylist(name: String, id: Long) {
        playlists = playlists.map { if (it.name == name && id !in it.ids) it.copy(ids = it.ids + id) else it }
        Store.savePlaylists(playlists)
    }

    fun removeFromPlaylist(name: String, id: Long) {
        playlists = playlists.map { if (it.name == name) it.copy(ids = it.ids - id) else it }
        Store.savePlaylists(playlists)
    }

    fun deletePlaylist(name: String) {
        playlists = playlists.filter { it.name != name }
        Store.savePlaylists(playlists)
    }

    private fun recordPlay(id: Long) {
        recents = (listOf(id) + recents.filter { it != id }).take(100)
        counts = counts + (id to ((counts[id] ?: 0) + 1))
        Store.putLongs("recent", recents)
        Store.saveCounts(counts)
    }

    // ---------------------------------------------------------- playback state
    var currentId by mutableStateOf<Long?>(null)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var shuffle by mutableStateOf(false)
        private set
    var repeatMode by mutableIntStateOf(Player.REPEAT_MODE_OFF)
        private set
    var speed by mutableStateOf(1f)
        private set
    var positionMs by mutableLongStateOf(0L)
        private set
    var durationMs by mutableLongStateOf(0L)
        private set
    var sleepEndAt by mutableLongStateOf(0L)
        private set
    var queue by mutableStateOf<List<Long>>(emptyList())
        private set
    var queueIndex by mutableIntStateOf(0)
        private set

    val current: Track? get() = currentId?.let { rawById[it] }
    val queueEntries: List<Pair<Int, Track>> by derivedStateOf {
        queue.mapIndexedNotNull { i, id -> rawById[id]?.let { i to it } }
    }
    val progress: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    var visible = false
    private var controller: MediaController? = null
    private var sleepJob: Job? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            sync(player)
            if (events.contains(Player.EVENT_TIMELINE_CHANGED)) rebuildQueue(player)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            mediaItem?.mediaId?.toLongOrNull()?.let { recordPlay(it) }
        }
    }

    init {
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        future.addListener({
            try {
                val c = future.get()
                controller = c
                c.addListener(listener)
                sync(c)
                rebuildQueue(c)
            } catch (_: Exception) {
            }
        }, ContextCompat.getMainExecutor(app))

        viewModelScope.launch {
            while (isActive) {
                if (visible && isPlaying) refreshPosition()
                delay(250)
            }
        }
    }

    private fun sync(p: Player) {
        currentId = p.currentMediaItem?.mediaId?.toLongOrNull()
        isPlaying = p.isPlaying
        shuffle = p.shuffleModeEnabled
        repeatMode = p.repeatMode
        speed = p.playbackParameters.speed
        durationMs = if (p.duration == C.TIME_UNSET) 0L else p.duration
        positionMs = p.currentPosition
        queueIndex = p.currentMediaItemIndex
    }

    private fun rebuildQueue(p: Player) {
        queue = (0 until p.mediaItemCount).map { p.getMediaItemAt(it).mediaId.toLongOrNull() ?: -1L }
    }

    fun refreshPosition() {
        controller?.let {
            positionMs = it.currentPosition
            val d = it.duration
            if (d != C.TIME_UNSET) durationMs = d
        }
    }

    // ---------------------------------------------------------- library actions
    fun load() {
        viewModelScope.launch {
            loading = true
            val minSec = Store.minAudioSec
            val l = withContext(Dispatchers.IO) {
                runCatching { MusicRepository.load(app, minSec) }.getOrDefault(emptyList())
            }
            raw = l
            loading = false
        }
    }

    fun setMinSec(v: Int) {
        Store.minAudioSec = v
        load()
    }

    fun setSort(f: SortField) {
        if (f == sortField) ascending = !ascending
        else {
            sortField = f
            ascending = f.defaultAsc
        }
        Store.audioSort = sortField.name
        Store.audioAsc = ascending
    }

    fun setFolderVisible(path: String, visible: Boolean) {
        excluded = if (visible) excluded - path else excluded + path
        Store.setExcluded("audio", excluded)
    }

    fun setAllFolders(visible: Boolean) {
        excluded = if (visible) emptySet() else folderStats.map { it.path }.toSet()
        Store.setExcluded("audio", excluded)
    }

    // ---------------------------------------------------------- playback actions
    private fun Track.toItem(): MediaItem = MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(uri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setArtworkUri(
                    ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId)
                )
                .build()
        )
        .build()

    fun play(list: List<Track>, index: Int, shuffleOn: Boolean? = null) {
        val c = controller ?: return
        if (list.isEmpty()) return
        if (shuffleOn != null) c.shuffleModeEnabled = shuffleOn
        c.setMediaItems(list.map { it.toItem() }, index.coerceIn(0, list.lastIndex), 0L)
        c.prepare()
        c.play()
    }

    fun shuffleAll(list: List<Track>) {
        if (list.isNotEmpty()) play(list, list.indices.random(), true)
    }

    fun playNext(t: Track) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) play(listOf(t), 0)
        else c.addMediaItem(c.currentMediaItemIndex + 1, t.toItem())
    }

    fun enqueue(t: Track) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) play(listOf(t), 0) else c.addMediaItem(t.toItem())
    }

    fun jumpTo(index: Int) {
        val c = controller ?: return
        c.seekToDefaultPosition(index)
        c.play()
    }

    fun removeFromQueue(index: Int) { controller?.removeMediaItem(index) }

    fun toggle() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else c.play()
    }

    fun next() { controller?.seekToNext() }
    fun prev() { controller?.seekToPrevious() }

    fun seekToFraction(f: Float) {
        val c = controller ?: return
        val d = c.duration
        if (d != C.TIME_UNSET) {
            c.seekTo((d * f).toLong())
            positionMs = (d * f).toLong()
        }
    }

    fun toggleShuffle() { controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }

    fun cycleRepeat() {
        controller?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun changePlaybackSpeed(s: Float) { controller?.setPlaybackSpeed(s) }

    fun setSkipSilence(v: Boolean) {
        Store.skipSilence = v
        PlaybackService.exo?.skipSilenceEnabled = v
    }

    fun setSleep(minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0) {
            sleepEndAt = 0L
            return
        }
        sleepEndAt = System.currentTimeMillis() + minutes * 60_000L
        sleepJob = viewModelScope.launch {
            delay(minutes * 60_000L)
            controller?.pause()
            sleepEndAt = 0L
        }
    }

    override fun onCleared() {
        controller?.release()
        super.onCleared()
    }
}
