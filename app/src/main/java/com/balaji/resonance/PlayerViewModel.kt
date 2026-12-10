package com.balaji.resonance

import android.app.Application
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
    private val prefs = app.getSharedPreferences("resonance", Context.MODE_PRIVATE)

    // ---- library state ----
    var all by mutableStateOf<List<Track>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var query by mutableStateOf("")
    var sortField by mutableStateOf(
        runCatching { SortField.valueOf(prefs.getString("sort", "TITLE") ?: "TITLE") }.getOrDefault(SortField.TITLE)
    )
        private set
    var ascending by mutableStateOf(prefs.getBoolean("asc", true))
        private set
    var detail by mutableStateOf<Group?>(null)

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

    // ---- playback state ----
    var currentId by mutableStateOf<Long?>(null)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var shuffle by mutableStateOf(false)
        private set
    var repeatMode by mutableStateOf(Player.REPEAT_MODE_OFF)
        private set
    var speed by mutableStateOf(1f)
        private set
    var positionMs by mutableLongStateOf(0L)
        private set
    var durationMs by mutableLongStateOf(0L)
        private set
    var sleepEndAt by mutableLongStateOf(0L)
        private set

    private val byId by derivedStateOf { all.associateBy { it.id } }
    val current: Track? get() = currentId?.let { byId[it] }
    val progress: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    var visible = false
    private var controller: MediaController? = null
    private var sleepJob: Job? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = sync(player)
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
    }

    fun refreshPosition() {
        controller?.let {
            positionMs = it.currentPosition
            val d = it.duration
            if (d != C.TIME_UNSET) durationMs = d
        }
    }

    // ---- library actions ----
    fun load() {
        viewModelScope.launch {
            loading = true
            val l = withContext(Dispatchers.IO) {
                runCatching { MusicRepository.load(app) }.getOrDefault(emptyList())
            }
            all = l
            loading = false
        }
    }

    fun setSort(f: SortField) {
        if (f == sortField) ascending = !ascending
        else {
            sortField = f
            ascending = f.defaultAsc
        }
        prefs.edit().putString("sort", sortField.name).putBoolean("asc", ascending).apply()
    }

    // ---- playback actions ----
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
