package com.balaji.resonance

import android.app.Application
import android.content.ComponentName
import android.content.ContentUris
import android.net.Uri
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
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
    var scanning by mutableStateOf(false)
        private set
    var excluded by mutableStateOf(Store.excluded("audio"))
        private set
    var vaultIds by mutableStateOf(Store.vaultIds("audio"))
        private set
    var customOrder by mutableStateOf(Store.getLongs("custom"))
        private set
    var query by mutableStateOf("")
    var sortField by mutableStateOf(
        runCatching { SortField.valueOf(Store.audioSort) }.getOrDefault(SortField.TITLE)
    )
        private set
    var ascending by mutableStateOf(Store.audioAsc)
        private set
    var detailKey by mutableStateOf<String?>(null)

    // multi-select
    var selection by mutableStateOf<Set<Long>>(emptySet())
        private set
    val selecting: Boolean get() = selection.isNotEmpty()

    val all: List<Track> by derivedStateOf {
        raw.filter { it.id !in vaultIds && (excluded.isEmpty() || it.folder !in excluded) }
    }
    val vaultTracks: List<Track> by derivedStateOf {
        raw.filter { it.id in vaultIds }.sortedBy { it.title.lowercase() }
    }
    val folderStats: List<FolderStat> by derivedStateOf {
        raw.filter { it.id !in vaultIds }.groupBy { it.folder }
            .map { (f, l) -> FolderStat(f, l.size) }.sortedBy { it.path.lowercase() }
    }
    private val byId by derivedStateOf { all.associateBy { it.id } }
    private val rawById by derivedStateOf { raw.associateBy { it.id } }

    val songs: List<Track> by derivedStateOf {
        val q = query.trim()
        val base = if (q.isEmpty()) all else all.filter {
            it.title.contains(q, true) || it.artist.contains(q, true) || it.album.contains(q, true)
        }
        when (sortField) {
            SortField.RECENT -> {
                val rank = HashMap<Long, Int>()
                recents.forEachIndexed { i, id -> rank[id] = i }
                val l = base.sortedWith(
                    compareBy<Track> { rank[it.id] ?: Int.MAX_VALUE }
                        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
                )
                if (ascending) l else l.reversed()
            }
            SortField.CUSTOM -> {
                val rank = HashMap<Long, Int>()
                customOrder.forEachIndexed { i, id -> rank[id] = i }
                val l = base.sortedWith(
                    compareBy<Track> { rank[it.id] ?: Int.MAX_VALUE }
                        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
                )
                if (ascending) l else l.reversed()
            }
            else -> sortTracks(base, sortField, ascending)
        }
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
    var pickFor by mutableStateOf<List<Track>?>(null)
    var infoFor by mutableStateOf<Track?>(null)
    var confirmDelete by mutableStateOf(false)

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

    fun createPlaylist(name: String, first: List<Long> = emptyList()) {
        val n = name.trim()
        if (n.isEmpty() || playlists.any { it.name.equals(n, true) }) return
        playlists = playlists + Playlist(n, first)
        Store.savePlaylists(playlists)
    }

    fun addToPlaylist(name: String, ids: List<Long>) {
        playlists = playlists.map { p ->
            if (p.name == name) p.copy(ids = p.ids + ids.filter { it !in p.ids }) else p
        }
        Store.savePlaylists(playlists)
    }

    fun removeFromPlaylist(name: String, id: Long) {
        playlists = playlists.map { if (it.name == name) it.copy(ids = it.ids - id) else it }
        Store.savePlaylists(playlists)
    }

    /** Custom order inside a user playlist. */
    fun movePlaylistItem(name: String, id: Long, delta: Int) {
        playlists = playlists.map { p ->
            if (p.name != name) p else {
                val l = p.ids.toMutableList()
                val i = l.indexOf(id)
                if (i < 0) p else {
                    l.removeAt(i)
                    l.add((if (delta == Int.MIN_VALUE) 0 else i + delta).coerceIn(0, l.size), id)
                    p.copy(ids = l)
                }
            }
        }
        Store.savePlaylists(playlists)
    }

    fun deletePlaylist(name: String) {
        playlists = playlists.filter { it.name != name }
        Store.savePlaylists(playlists)
    }

    fun clearHistory() {
        recents = emptyList()
        counts = emptyMap()
        Store.putLongs("recent", recents)
        Store.saveCounts(counts)
    }

    fun renamePlaylist(old: String, new: String): Boolean {
        val n = new.trim()
        if (n.isEmpty()) return false
        if (playlists.any { it.name.equals(n, true) && it.name != old }) return false
        playlists = playlists.map { if (it.name == old) it.copy(name = n) else it }
        Store.savePlaylists(playlists)
        if (detailKey == "pl:$old") detailKey = "pl:$n"
        return true
    }

    fun moveQueueItem(from: Int, to: Int) {
        val c = controller ?: return
        if (from in 0 until c.mediaItemCount && to in 0 until c.mediaItemCount) c.moveMediaItem(from, to)
    }

    private fun recordPlay(id: Long) {
        recents = (listOf(id) + recents.filter { it != id }).take(200)
        counts = counts + (id to ((counts[id] ?: 0) + 1))
        Store.putLongs("recent", recents)
        Store.saveCounts(counts)
    }

    // ---------------------------------------------------------- selection / private / delete
    fun toggleSelect(id: Long) { selection = if (id in selection) selection - id else selection + id }
    fun selectAll(list: List<Track>) { selection = list.map { it.id }.toSet() }
    fun clearSelection() { selection = emptySet() }
    fun selectedTracks(): List<Track> = songs.filter { it.id in selection }

    fun moveToVault(ids: List<Long>) {
        vaultIds = vaultIds + ids
        Store.setVaultIds("audio", vaultIds)
        selection = emptySet()
    }

    fun restoreFromVault(ids: List<Long>) {
        vaultIds = vaultIds - ids.toSet()
        Store.setVaultIds("audio", vaultIds)
    }

    fun onDeleted(ids: Set<Long>) {
        raw = raw.filter { it.id !in ids }
        selection = emptySet()
        Toasts.show(if (ids.size == 1) "Deleted 1 song" else "Deleted ${ids.size} songs")
    }

    fun moveCustom(id: Long, delta: Int) {
        val view = (if (ascending) songs else songs.reversed()).map { it.id }.toMutableList()
        val i = view.indexOf(id)
        if (i < 0) return
        view.removeAt(i)
        view.add((if (delta == Int.MIN_VALUE) 0 else i + delta).coerceIn(0, view.size), id)
        val inView = view.toSet()
        customOrder = view + customOrder.filter { it !in inView }
        Store.putLongs("custom", customOrder)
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
    var sleepAfterTrack by mutableStateOf(false)
        private set
    val sleepActive: Boolean get() = sleepEndAt > 0L || sleepAfterTrack
    var queue by mutableStateOf<List<Long>>(emptyList())
        private set
    var queueIndex by mutableIntStateOf(0)
        private set
    var masterVolume by mutableFloatStateOf(Store.masterVolume)
        private set
    var tech by mutableStateOf("")
        private set

    val current: Track? get() = currentId?.let { rawById[it] }
    val queueEntries: List<Pair<Int, Track>> by derivedStateOf {
        queue.mapIndexedNotNull { i, id -> rawById[id]?.let { i to it } }
    }
    val progress: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    fun changeMasterVolume(v: Float) {
        masterVolume = v
        Store.masterVolume = v
        AudioFx.refreshVolume()
    }

    private fun describeTech(t: Tracks): String {
        val g = t.groups.firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.isSelected } ?: return ""
        val f = g.getTrackFormat(0)
        val parts = ArrayList<String>()
        val codec = when (val m = f.sampleMimeType) {
            null -> null
            "audio/mpeg" -> "MP3"
            "audio/mp4a-latm" -> "AAC"
            "audio/raw" -> "PCM/WAV"
            else -> m.substringAfter('/').uppercase()
        }
        if (codec != null) parts.add(codec)
        if (f.sampleRate > 0) parts.add("%.1f kHz".format(f.sampleRate / 1000f))
        if (f.pcmEncoding == C.ENCODING_PCM_24BIT || f.pcmEncoding == C.ENCODING_PCM_32BIT) {
            parts.add(if (f.pcmEncoding == C.ENCODING_PCM_24BIT) "24-bit" else "32-bit")
        }
        if (f.bitrate > 0) parts.add("${f.bitrate / 1000} kbps")
        return parts.joinToString(" • ")
    }

    var visible = false
    private var controller: MediaController? = null
    private var sleepJob: Job? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            sync(player)
            if (events.contains(Player.EVENT_TIMELINE_CHANGED)) rebuildQueue(player)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (controller?.playWhenReady == true) mediaItem?.mediaId?.toLongOrNull()?.let { recordPlay(it) }
        }

        override fun onTracksChanged(tracks: Tracks) {
            tech = describeTech(tracks)
        }

        override fun onPlayerError(error: PlaybackException) {
            val c = controller ?: return
            Toasts.show("Can't play this file, skipping", true)
            if (c.hasNextMediaItem()) {
                c.seekToNextMediaItem()
                c.prepare()
                c.play()
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!playWhenReady) saveSession()
            if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM && sleepAfterTrack) {
                sleepAfterTrack = false
                PlaybackService.exo?.pauseAtEndOfMediaItems = false
                sleepEndAt = 0L
            }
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
                tryRestore()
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

    /** Remember the queue + position so the next launch continues where you stopped. */
    fun saveSession() {
        val c = controller ?: return
        if (c.mediaItemCount == 0) return
        val id = c.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        Store.putLongs("sess_q", queue)
        Store.sessId = id
        Store.sessPos = c.currentPosition
    }

    private var restored = false

    private fun tryRestore() {
        if (restored) return
        val c = controller ?: return
        if (raw.isEmpty()) return
        restored = true
        if (!Store.restoreQueue || c.mediaItemCount > 0) return
        val list = Store.getLongs("sess_q").mapNotNull { rawById[it] }
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.id == Store.sessId }.coerceAtLeast(0)
        c.setMediaItems(list.map { it.toItem() }, idx, Store.sessPos)
        c.prepare()
    }

    fun refreshPosition() {
        controller?.let {
            positionMs = it.currentPosition
            val d = it.duration
            if (d != C.TIME_UNSET) durationMs = d
        }
    }

    // ---------------------------------------------------------- library actions
    private suspend fun reload() {
        val minSec = Store.minAudioSec
        val l = withContext(Dispatchers.IO) {
            runCatching { MusicRepository.load(app, minSec) }.getOrDefault(emptyList())
        }
        raw = l
        loading = false
        tryRestore()
    }

    fun load() {
        viewModelScope.launch { reload() }
    }

    /** Full rescan: indexes new files, drops deleted ones, then refreshes the list. */
    fun rescan() {
        if (scanning || LibraryScanner.running) return
        viewModelScope.launch {
            scanning = true
            val r = withContext(Dispatchers.IO) { runCatching { LibraryScanner.run(app) }.getOrNull() }
            reload()
            scanning = false
            when {
                r == null -> Toasts.show("Rescan failed. Check storage permission.", true)
                r.added == 0 && r.removed == 0 -> Toasts.show("Library is up to date • ${raw.size} songs")
                else -> Toasts.show("Library updated • ${r.added} new, ${r.removed} removed")
            }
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
        Playback.video?.pause()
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

    fun enqueueAll(list: List<Track>) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) play(list, 0) else c.addMediaItems(list.map { it.toItem() })
    }

    fun jumpTo(index: Int) {
        val c = controller ?: return
        Playback.video?.pause()
        c.seekToDefaultPosition(index)
        c.play()
    }

    fun removeFromQueue(index: Int) { controller?.removeMediaItem(index) }

    fun toggle() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else {
            Playback.video?.pause()
            c.play()
        }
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

    fun changeSpeed(s: Float) { controller?.setPlaybackSpeed(s) }

    fun setSkipSilence(v: Boolean) {
        Store.skipSilence = v
        PlaybackService.exo?.skipSilenceEnabled = v
    }

    fun setSleepEndOfTrack() {
        sleepJob?.cancel()
        sleepEndAt = 0L
        sleepAfterTrack = true
        PlaybackService.exo?.pauseAtEndOfMediaItems = true
        Toasts.show("Music will pause when this track ends")
    }

    fun setSleep(minutes: Int) {
        sleepJob?.cancel()
        sleepAfterTrack = false
        PlaybackService.exo?.pauseAtEndOfMediaItems = false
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
