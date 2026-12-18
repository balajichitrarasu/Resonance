package com.balaji.resonance

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.OpenableColumns
import android.provider.Settings
import android.util.Rational
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Forward5
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Replay30
import androidx.compose.material.icons.rounded.Replay5
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Hand-off of the list to play (too large to pass through an Intent). */
object VideoQueue {
    @Volatile
    var items: List<VideoItem> = emptyList()
}

private enum class Dlg { NONE, AUDIO, SUBS, SPEED, SUBSIZE, ASPECT, SLEEP, INFO, SUBSTYLE }

private class TrackOpt(val label: String, val group: Tracks.Group, val index: Int, val selected: Boolean)

private val aspectNames = listOf("Fit", "Fill (crop)", "Stretch", "Original", "16:9", "4:3")

@androidx.annotation.OptIn(UnstableApi::class)
class VideoPlayerActivity : ComponentActivity() {
    private lateinit var player: ExoPlayer
    private var pip by mutableStateOf(false)
    private var pipActive = false
    private var landscape by mutableStateOf(true)
    private var tracks by mutableStateOf(Tracks.EMPTY)
    private var vw by mutableIntStateOf(0)
    private var vh by mutableIntStateOf(0)
    private var openedAt = 0L
    private var awaitingFirstFrame = false
    private var askResume by mutableStateOf<Long?>(null)

    private val subPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) addSubtitle(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openedAt = SystemClock.elapsedRealtime()
        Store.init(applicationContext)
        applyStoredTheme()
        Controls.load()
        val items = VideoQueue.items
        if (items.isEmpty()) {
            finish()
            return
        }

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= 28) {
            val lp = window.attributes
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = lp
        }
        landscape = Store.videoOrientation != 1
        requestedOrientation = when (Store.videoOrientation) {
            1 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            2 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR
            else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideBars()

        // FFmpeg software decoders kick in when the phone's hardware codec can't handle a format.
        val renderers = NextRenderersFactory(this)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setEnableDecoderFallback(true)
        // Local files: start playback after a very small buffer for fast startup.
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(3000, 20000, 250, 500)
            .build()
        player = ExoPlayer.Builder(this, renderers)
            .setLoadControl(loadControl)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        player.volume = Store.volumeCap
        player.setSeekParameters(SeekParameters.CLOSEST_SYNC)
        val tsp = player.trackSelectionParameters.buildUpon()
        if (Store.prefAudioLang.isNotEmpty()) tsp.setPreferredAudioLanguage(Store.prefAudioLang)
        if (Store.prefSubLang.isNotEmpty()) tsp.setPreferredTextLanguage(Store.prefSubLang)
        if (!Store.subsDefault) tsp.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        player.trackSelectionParameters = tsp.build()
        player.setPlaybackSpeed(Store.defaultSpeed)
        Playback.video = player

        player.addListener(object : Player.Listener {
            override fun onTracksChanged(t: Tracks) { tracks = t }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                vw = videoSize.width
                vh = videoSize.height
                updatePipParams()
            }

            override fun onRenderedFirstFrame() {
                if (awaitingFirstFrame) {
                    awaitingFirstFrame = false
                    Store.lastStartMs = SystemClock.elapsedRealtime() - openedAt
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                // exactly one playback owner: starting video silences the music player
                if (isPlaying) PlaybackService.exo?.pause()
                updatePipParams()
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                if (oldPosition.mediaItemIndex != newPosition.mediaItemIndex) {
                    oldPosition.mediaItem?.mediaId?.toLongOrNull()?.let { id ->
                        val done = reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION
                        Store.setResume(id, if (done) 0L else oldPosition.positionMs)
                    }
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                mediaItem?.mediaId?.toLongOrNull()?.let { Store.setVideoPlayed(it, System.currentTimeMillis()) }
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) {
                    player.currentMediaItem?.mediaId?.toLongOrNull()?.let { Store.setResume(it, 0L) }
                }
            }
        })

        loadQueue(items, intent.getIntExtra("index", 0))
        setContent { AppTheme { VideoUi() } }
        updatePipParams()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val items = VideoQueue.items
        if (items.isNotEmpty() && ::player.isInitialized) {
            openedAt = SystemClock.elapsedRealtime()
            loadQueue(items, intent.getIntExtra("index", 0))
        }
    }

    private fun loadQueue(items: List<VideoItem>, startIdx: Int) {
        val start = startIdx.coerceIn(0, items.lastIndex)
        awaitingFirstFrame = true
        // only a window around the chosen video is handed to the player (faster timeline setup)
        val from = (start - 20).coerceAtLeast(0)
        val to = (start + 200).coerceAtMost(items.lastIndex)
        val mediaItems = items.subList(from, to + 1).map {
            MediaItem.Builder()
                .setMediaId(it.id.toString())
                .setUri(it.uri)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(it.title).build())
                .build()
        }
        val resume = Store.resume(items[start].id)
        val hasResume = resume > 3000L
        val mode = Store.resumeMode   // 0 ask, 1 always resume, 2 start over
        player.setMediaItems(mediaItems, start - from, if (hasResume && mode == 1) resume else 0L)
        player.prepare()
        if (hasResume && mode == 0) {
            askResume = resume
            player.playWhenReady = false
        } else {
            askResume = null
            if (hasResume && mode == 2) Store.setResume(items[start].id, 0L)
            player.playWhenReady = true
        }
        Store.setVideoPlayed(items[start].id, System.currentTimeMillis())
    }

    // ------------------------------------------------------------ lifecycle / PiP
    private fun hideBars() {
        val c = WindowInsetsControllerCompat(window, window.decorView)
        c.hide(WindowInsetsCompat.Type.systemBars())
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !pipActive) hideBars()
    }

    private fun saveProgress() {
        if (!::player.isInitialized) return
        val id = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        val dur = player.duration
        val pos = player.currentPosition
        Store.setResume(id, if (dur != C.TIME_UNSET && pos > dur - 5000L) 0L else pos)
    }

    private fun pipParams(): PictureInPictureParams? {
        if (Build.VERSION.SDK_INT < 26) return null
        val r = if (vw > 0 && vh > 0) vw.toFloat() / vh else 16f / 9f
        val c = r.coerceIn(0.42f, 2.38f)
        val b = PictureInPictureParams.Builder().setAspectRatio(Rational((c * 1000).toInt(), 1000))
        if (Build.VERSION.SDK_INT >= 31) b.setAutoEnterEnabled(::player.isInitialized && player.isPlaying)
        return b.build()
    }

    private fun updatePipParams() {
        val p = pipParams() ?: return
        try { setPictureInPictureParams(p) } catch (_: Exception) {}
    }

    private fun enterPip() {
        val p = pipParams() ?: return
        try { enterPictureInPictureMode(p) } catch (_: Exception) {}
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (::player.isInitialized && player.isPlaying && !pipActive) enterPip()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pip = isInPictureInPictureMode
        pipActive = isInPictureInPictureMode
        // PiP window closed with its X while we are stopped -> stop and release, no ghost playback
        if (!isInPictureInPictureMode && lifecycle.currentState == Lifecycle.State.CREATED) dismissPlayback()
    }

    private fun dismissPlayback() {
        saveProgress()
        if (::player.isInitialized) player.pause()
        finishAndRemoveTask()
    }

    override fun onStop() {
        super.onStop()
        if (isChangingConfigurations) return
        saveProgress()
        if (::player.isInitialized) player.pause()
        // onStop while PiP is active == the PiP window was dismissed
        if (pipActive || isInPictureInPictureMode) finishAndRemoveTask()
    }

    override fun onDestroy() {
        saveProgress()
        if (Playback.video === (if (::player.isInitialized) player else null)) Playback.video = null
        if (::player.isInitialized) player.release()
        super.onDestroy()
    }

    private fun toggleOrientation() {
        landscape = !landscape
        requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        else ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
    }

    private fun currentBrightness(): Float {
        val b = window.attributes.screenBrightness
        if (b >= 0f) return b
        return try {
            Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
        } catch (e: Exception) {
            0.5f
        }
    }

    private fun setBrightness(v: Float) {
        val lp = window.attributes
        lp.screenBrightness = v
        window.attributes = lp
    }

    /** Maps a 0..1 level onto system volume steps plus a software gain, so quiet levels are really quiet. */
    private fun applyVolume(am: AudioManager, max: Int, v: Float) {
        val cap = Store.volumeCap
        if (v <= 0f) {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
            player.volume = 0f
            return
        }
        val sys = Math.ceil((v * max).toDouble()).toInt().coerceIn(1, max)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, sys, 0)
        player.volume = ((v * max) / sys).coerceIn(0f, 1f) * cap
    }

    // ------------------------------------------------------------ tracks & subtitles
    private fun codecName(mime: String): String = when (mime) {
        MimeTypes.AUDIO_AC3 -> "AC3"
        MimeTypes.AUDIO_E_AC3, MimeTypes.AUDIO_E_AC3_JOC -> "E-AC3"
        MimeTypes.AUDIO_DTS, MimeTypes.AUDIO_DTS_HD -> "DTS"
        MimeTypes.AUDIO_TRUEHD -> "TrueHD"
        MimeTypes.AUDIO_AAC -> "AAC"
        MimeTypes.AUDIO_OPUS -> "Opus"
        MimeTypes.AUDIO_FLAC -> "FLAC"
        MimeTypes.APPLICATION_SUBRIP -> "SRT"
        MimeTypes.TEXT_VTT -> "VTT"
        MimeTypes.TEXT_SSA -> "ASS/SSA"
        else -> mime.substringAfter('/').uppercase()
    }

    private fun describe(f: Format, type: Int, n: Int): String {
        val parts = ArrayList<String>()
        val lang = f.language
        if (!lang.isNullOrBlank() && lang != "und") {
            val name = Locale(lang).displayLanguage
            parts.add(if (name.isNotBlank()) name else lang)
        }
        val lbl = f.label
        if (!lbl.isNullOrBlank() && parts.none { it.equals(lbl, true) }) parts.add(lbl)
        val mime = f.sampleMimeType
        if (mime != null) parts.add(codecName(mime))
        if (type == C.TRACK_TYPE_AUDIO && f.channelCount > 0) {
            parts.add(
                when (f.channelCount) {
                    1 -> "Mono"
                    2 -> "Stereo"
                    6 -> "5.1"
                    8 -> "7.1"
                    else -> "${f.channelCount}ch"
                }
            )
        }
        return if (parts.isEmpty()) "Track $n" else parts.joinToString(" • ")
    }

    private fun trackOptions(t: Tracks, type: Int): List<TrackOpt> {
        val out = ArrayList<TrackOpt>()
        var n = 0
        for (g in t.groups) {
            if (g.type != type) continue
            for (i in 0 until g.length) {
                if (!g.isTrackSupported(i)) continue
                n++
                out.add(TrackOpt(describe(g.getTrackFormat(i), type, n), g, i, g.isTrackSelected(i)))
            }
        }
        return out
    }

    private fun selectTrack(o: TrackOpt) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(o.group.type, false)
            .setOverrideForType(TrackSelectionOverride(o.group.mediaTrackGroup, o.index))
            .build()
    }

    private fun disableSubtitles() {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
    }

    private fun displayName(uri: Uri): String {
        var name = uri.lastPathSegment ?: "subtitle"
        try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0)?.let { name = it }
            }
        } catch (_: Exception) {
        }
        return name
    }

    private fun addSubtitle(uri: Uri) {
        val cur = player.currentMediaItem ?: return
        val name = displayName(uri)
        val mime = when (name.substringAfterLast('.', "").lowercase()) {
            "vtt" -> MimeTypes.TEXT_VTT
            "ass", "ssa" -> MimeTypes.TEXT_SSA
            "ttml", "xml", "dfxp" -> MimeTypes.APPLICATION_TTML
            else -> MimeTypes.APPLICATION_SUBRIP
        }
        val cfg = MediaItem.SubtitleConfiguration.Builder(uri)
            .setMimeType(mime)
            .setLabel(name)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
        val existing = cur.localConfiguration?.subtitleConfigurations ?: emptyList()
        val updated = cur.buildUpon().setSubtitleConfigurations(existing + cfg).build()
        val idx = player.currentMediaItemIndex
        val pos = player.currentPosition
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .build()
        player.replaceMediaItem(idx, updated)
        player.seekTo(idx, pos)
        Toast.makeText(this, "Subtitle added: $name", Toast.LENGTH_SHORT).show()
    }

    // ------------------------------------------------------------ UI
    @Composable
    private fun VideoUi() {
        val audioMgr = remember { getSystemService(Context.AUDIO_SERVICE) as AudioManager }
        val maxVol = remember { audioMgr.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
        val stepMs = remember { Store.seekStep * 1000L }
        val hideMs = remember { Store.hideDelay * 1000L }

        var controls by remember { mutableStateOf(true) }
        var locked by remember { mutableStateOf(false) }
        var aspect by remember { mutableIntStateOf(Store.aspectMode.coerceIn(0, aspectNames.lastIndex)) }
        var playing by remember { mutableStateOf(player.isPlaying) }
        var buffering by remember { mutableStateOf(player.playbackState == Player.STATE_BUFFERING) }
        var title by remember { mutableStateOf(player.currentMediaItem?.mediaMetadata?.title?.toString() ?: "") }
        var pos by remember { mutableLongStateOf(player.currentPosition) }
        var dur by remember { mutableLongStateOf(0L) }
        var speed by remember { mutableFloatStateOf(Store.defaultSpeed) }
        var subTick by remember { mutableIntStateOf(0) }
        var subScale by remember { mutableFloatStateOf(1f) }
        var dialog by remember { mutableStateOf(Dlg.NONE) }
        var menu by remember { mutableStateOf(false) }
        var hud by remember { mutableStateOf<String?>(null) }
        var hudFrac by remember { mutableStateOf<Float?>(null) }
        var repeat by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }
        var flash by remember { mutableStateOf<String?>(null) }
        var tick by remember { mutableIntStateOf(0) }
        var vdrag by remember { mutableStateOf<Float?>(null) }
        var sleepAt by remember { mutableLongStateOf(0L) }
        var bright by remember { mutableFloatStateOf(currentBrightness()) }
        var vol by remember {
            mutableFloatStateOf(audioMgr.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol)
        }

        DisposableEffect(Unit) {
            val l = object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
                override fun onPlaybackStateChanged(state: Int) {
                    buffering = state == Player.STATE_BUFFERING
                    if (state == Player.STATE_ENDED) controls = true
                }
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    title = mediaItem?.mediaMetadata?.title?.toString() ?: ""
                }
                override fun onPlayerError(error: PlaybackException) {
                    hud = "Can't play this file (${error.errorCodeName})"
                    controls = true
                }
            }
            player.addListener(l)
            onDispose { player.removeListener(l) }
        }

        LaunchedEffect(Unit) {
            while (true) {
                if (controls && !pip) {
                    pos = player.currentPosition
                    val d = player.duration
                    dur = if (d == C.TIME_UNSET) 0L else d
                }
                kotlinx.coroutines.delay(300)
            }
        }
        LaunchedEffect(controls, playing, dialog, menu, tick) {
            if (hideMs > 0L && controls && playing && dialog == Dlg.NONE && !menu) {
                kotlinx.coroutines.delay(hideMs)
                controls = false
            }
        }
        LaunchedEffect(sleepAt) {
            if (sleepAt > 0L) {
                kotlinx.coroutines.delay((sleepAt - System.currentTimeMillis()).coerceAtLeast(0L))
                player.pause()
                sleepAt = 0L
                hud = "Sleep timer: paused"
                hudFrac = null
            }
        }
        LaunchedEffect(hud) { if (hud != null) { kotlinx.coroutines.delay(1400); hud = null; hudFrac = null } }
        LaunchedEffect(flash) { if (flash != null) { kotlinx.coroutines.delay(600); flash = null } }

        fun seekBy(ms: Long) {
            val d = player.duration
            val t = (player.currentPosition + ms).coerceIn(0L, if (d == C.TIME_UNSET) Long.MAX_VALUE else d)
            player.seekTo(t)
            pos = t
        }
        fun cycleAspect() {
            aspect = (aspect + 1) % aspectNames.size
            Store.aspectMode = aspect
            hud = "Aspect: ${aspectNames[aspect]}"
            hudFrac = null
        }

        Box(Modifier.fillMaxSize().background(Color.Black)) {
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val density = LocalDensity.current
                val pvMod: Modifier = when (aspect) {
                    3 -> if (vw > 0 && vh > 0) {
                        val s = minOf(1f, constraints.maxWidth.toFloat() / vw, constraints.maxHeight.toFloat() / vh)
                        with(density) { Modifier.size((vw * s).toDp(), (vh * s).toDp()) }
                    } else Modifier.fillMaxSize()
                    4 -> Modifier.aspectRatio(16f / 9f)
                    5 -> Modifier.aspectRatio(4f / 3f)
                    else -> Modifier.fillMaxSize()
                }
                AndroidView(
                    modifier = pvMod,
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            this.player = this@VideoPlayerActivity.player
                            subtitleView?.setStyle(
                                CaptionStyleCompat(
                                    0xFFFFFFFF.toInt(), 0x66000000, 0,
                                    CaptionStyleCompat.EDGE_TYPE_OUTLINE, 0xFF000000.toInt(), null
                                )
                            )
                        }
                    },
                    update = { v ->
                        v.resizeMode = when (aspect) {
                            1 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            2, 4, 5 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                        @Suppress("UNUSED_VARIABLE") val st = subTick
                        val sizes = floatArrayOf(0.75f, 1f, 1.25f, 1.5f, 2f)
                        val cols = intArrayOf(0xFFFFFFFF.toInt(), 0xFFFFE066.toInt(), 0xFF6EE7F9.toInt(), 0xFF7CF2B8.toInt(), 0xFFFF8FC8.toInt())
                        val bgs = intArrayOf(0x00000000, 0x66000000, 0xCC000000.toInt())
                        v.subtitleView?.setFractionalTextSize(0.0533f * sizes[Store.subSize.coerceIn(0, 4)])
                        v.subtitleView?.setStyle(
                            CaptionStyleCompat(
                                cols[Store.subColor.coerceIn(0, 4)], bgs[Store.subBg.coerceIn(0, 2)], 0,
                                CaptionStyleCompat.EDGE_TYPE_OUTLINE, 0xFF000000.toInt(), null
                            )
                        )
                    }
                )
            }

            if (!pip) {
                // ---- gesture layer: tap, double-tap seek, hold = 2x, swipe seek / brightness / volume
                Box(
                    Modifier.fillMaxSize()
                        .pointerInput(locked) {
                            var boosting = false
                            detectTapGestures(
                                onPress = {
                                    tryAwaitRelease()
                                    if (boosting) { boosting = false; player.setPlaybackSpeed(speed); hud = null }
                                },
                                onLongPress = {
                                    if (!locked && Store.gestHold) { boosting = true; player.setPlaybackSpeed(2f); hud = "⏩ 2x while holding" }
                                },
                                onTap = { controls = !controls },
                                onDoubleTap = { o ->
                                    if (!locked && Store.gestDouble) {
                                        val third = size.width / 3f
                                        if (o.x < third) { seekBy(-stepMs); flash = "⏪ ${stepMs / 1000} s" }
                                        else if (o.x > 2f * third) { seekBy(stepMs); flash = "${stepMs / 1000} s ⏩" }
                                        else {
                                            val was = player.isPlaying
                                            if (was) player.pause() else player.play()
                                            flash = if (was) "⏸" else "▶"
                                        }
                                    }
                                }
                            )
                        }
                        .pointerInput(locked) {
                            if (!locked) {
                                var mode = 0
                                var accX = 0f
                                var accY = 0f
                                var leftSide = true
                                var startPos = 0L
                                var target = -1L
                                detectDragGestures(
                                    onDragStart = { o ->
                                        mode = 0; accX = 0f; accY = 0f; target = -1L
                                        leftSide = o.x < size.width / 2f
                                        startPos = player.currentPosition
                                    },
                                    onDragEnd = {
                                        if (mode == 3 && target >= 0L) { player.seekTo(target); pos = target }
                                        mode = 0
                                    },
                                    onDragCancel = { mode = 0 },
                                    onDrag = { change, d ->
                                        change.consume()
                                        accX += d.x
                                        accY += d.y
                                        if (mode == 0 && (abs(accX) > 24f || abs(accY) > 24f)) {
                                            val m = if (abs(accX) > abs(accY)) 3 else if (leftSide) 1 else 2
                                            mode = when (m) {
                                                1 -> if (Store.gestBright) 1 else -1
                                                2 -> if (Store.gestVolume) 2 else -1
                                                else -> if (Store.gestSeek) 3 else -1
                                            }
                                        }
                                        when (mode) {
                                            1 -> {
                                                bright = (bright - d.y / size.height * 1.5f).coerceIn(0.02f, 1f)
                                                setBrightness(bright)
                                                hud = "Brightness ${(bright * 100).roundToInt()}%"
                                                hudFrac = bright
                                            }
                                            2 -> {
                                                vol = (vol - d.y / size.height * 1.5f).coerceIn(0f, 1f)
                                                applyVolume(audioMgr, maxVol, vol)
                                                hud = "Volume ${(vol * 100).roundToInt()}%"
                                                hudFrac = vol
                                            }
                                            3 -> {
                                                val du = player.duration
                                                val maxT = if (du == C.TIME_UNSET) 0L else du
                                                val t = (startPos + accX / size.width * 120_000f).toLong().coerceIn(0L, maxT)
                                                target = t
                                                hud = "${fmtTime(t)}  (${if (t >= startPos) "+" else "-"}${fmtTime(abs(t - startPos))})"
                                                hudFrac = null
                                            }
                                            else -> {}
                                        }
                                    }
                                )
                            }
                        }
                )

                if (buffering) {
                    CircularProgressIndicator(Modifier.align(Alignment.Center), color = Pal.Accent)
                }

                // ---- full controls
                AnimatedVisibility(visible = controls && !locked, enter = fadeIn(), exit = fadeOut()) {
                    Box(Modifier.fillMaxSize().background(Color(0x77000000)).displayCutoutPadding()) {
                        Row(
                            Modifier.align(Alignment.TopStart).fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { finish() }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Color.White)
                            }
                            Text(title, color = Color.White, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f))
                            if (Controls.on(Controls.vc, VC.AUDIO)) {
                                IconButton(onClick = { dialog = Dlg.AUDIO }) { Icon(Icons.Rounded.Audiotrack, null, tint = Color.White) }
                            }
                            if (Controls.on(Controls.vc, VC.SUBS)) {
                                IconButton(onClick = { dialog = Dlg.SUBS }) { Icon(Icons.Rounded.Subtitles, null, tint = Color.White) }
                            }
                            Box {
                                IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, null, tint = Color.White) }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Playback speed (${speed.toString().removeSuffix(".0")}x)") },
                                        leadingIcon = { Icon(Icons.Rounded.Speed, null) },
                                        onClick = { menu = false; dialog = Dlg.SPEED }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Aspect ratio: ${aspectNames[aspect]}") },
                                        leadingIcon = { Icon(Icons.Rounded.AspectRatio, null) },
                                        onClick = { menu = false; dialog = Dlg.ASPECT }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Repeat: ${listOf("Off", "One", "All")[repeat]}") },
                                        leadingIcon = { Icon(Icons.Rounded.Repeat, null) },
                                        onClick = { menu = false; repeat = (repeat + 1) % 3; player.repeatMode = repeat }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (sleepAt > 0L) "Sleep timer (on)" else "Sleep timer") },
                                        leadingIcon = { Icon(Icons.Rounded.Timer, null) },
                                        onClick = { menu = false; dialog = Dlg.SLEEP }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Video info") },
                                        leadingIcon = { Icon(Icons.Rounded.Info, null) },
                                        onClick = { menu = false; dialog = Dlg.INFO }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Rotate screen") },
                                        leadingIcon = { Icon(Icons.Rounded.ScreenRotation, null) },
                                        onClick = { menu = false; toggleOrientation() }
                                    )
                                    if (Build.VERSION.SDK_INT >= 26) {
                                        DropdownMenuItem(
                                            text = { Text("Picture-in-picture") },
                                            leadingIcon = { Icon(Icons.Rounded.PictureInPictureAlt, null) },
                                            onClick = { menu = false; enterPip() }
                                        )
                                    }
                                }
                            }
                        }

                        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                            val vd = vdrag
                            SeekBar(
                                value = vd ?: (if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f),
                                playing = playing,
                                onChange = { vdrag = it; tick += 1 },
                                onDone = {
                                    vdrag?.let { f -> player.seekTo((f * dur).toLong()); pos = (f * dur).toLong() }
                                    vdrag = null
                                }
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(fmtTime(if (vd != null) (vd * dur).toLong() else pos), color = Color.White, fontSize = 12.sp)
                                Text(fmtTime(dur), color = Color.White, fontSize = 12.sp)
                            }
                            Spacer(Modifier.height(6.dp))
                            // Previous | Rewind | PLAY | Forward | Next: five equal slots keep Play exactly centred
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Slot {
                                    if (Controls.on(Controls.vc, VC.PREV)) IconButton(onClick = {
                                        tick += 1
                                        if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem() else player.seekTo(0L)
                                    }, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Rounded.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(30.dp))
                                    }
                                }
                                Slot {
                                    if (Controls.on(Controls.vc, VC.REW)) IconButton(onClick = { tick += 1; seekBy(-stepMs) }, modifier = Modifier.size(48.dp)) {
                                        Icon(
                                            when (stepMs) { 5000L -> Icons.Rounded.Replay5; 30000L -> Icons.Rounded.Replay30; else -> Icons.Rounded.Replay10 },
                                            null, tint = Color.White, modifier = Modifier.size(30.dp)
                                        )
                                    }
                                }
                                Slot {
                                    Box(
                                        Modifier.size(64.dp).clip(CircleShape).background(Brush.linearGradient(Pal.Grad)).pointerInput(Unit) {
                                            detectTapGestures {
                                                tick += 1
                                                if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
                                                if (player.isPlaying) player.pause() else player.play()
                                            }
                                        },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null,
                                            tint = Color.Black, modifier = Modifier.size(38.dp))
                                    }
                                }
                                Slot {
                                    if (Controls.on(Controls.vc, VC.FWD)) IconButton(onClick = { tick += 1; seekBy(stepMs) }, modifier = Modifier.size(48.dp)) {
                                        Icon(
                                            when (stepMs) { 5000L -> Icons.Rounded.Forward5; 30000L -> Icons.Rounded.Forward30; else -> Icons.Rounded.Forward10 },
                                            null, tint = Color.White, modifier = Modifier.size(30.dp)
                                        )
                                    }
                                }
                                Slot {
                                    if (Controls.on(Controls.vc, VC.NEXT)) IconButton(onClick = {
                                        tick += 1
                                        if (player.hasNextMediaItem()) player.seekToNextMediaItem()
                                    }, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Rounded.SkipNext, null, tint = Color.White, modifier = Modifier.size(30.dp))
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Slot {
                                    if (Controls.on(Controls.vc, VC.LOCK)) IconButton(onClick = { locked = true; controls = false }, modifier = Modifier.size(44.dp)) {
                                        Icon(Icons.Rounded.Lock, null, tint = Color.White)
                                    }
                                }
                                Slot {
                                    if (Controls.on(Controls.vc, VC.ROTATE)) IconButton(onClick = { tick += 1; toggleOrientation() }, modifier = Modifier.size(44.dp)) {
                                        Icon(Icons.Rounded.ScreenRotation, null, tint = Color.White)
                                    }
                                }
                                Slot {
                                    if (Controls.on(Controls.vc, VC.ASPECT)) IconButton(onClick = { tick += 1; cycleAspect() }, modifier = Modifier.size(44.dp)) {
                                        Icon(Icons.Rounded.AspectRatio, null, tint = Color.White)
                                    }
                                }
                                Slot {
                                    if (Controls.on(Controls.vc, VC.SPEED)) TextButton(onClick = { tick += 1; dialog = Dlg.SPEED }) {
                                        Text(speed.toString().removeSuffix(".0") + "x", color = Color.White, fontSize = 14.sp)
                                    }
                                }
                                Slot {
                                    if (Controls.on(Controls.vc, VC.REPEAT)) IconButton(onClick = {
                                        tick += 1
                                        repeat = (repeat + 1) % 3
                                        player.repeatMode = repeat
                                        hud = "Repeat: ${listOf("Off", "One", "All")[repeat]}"
                                        hudFrac = null
                                    }, modifier = Modifier.size(44.dp)) {
                                        Icon(
                                            if (repeat == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                            null, tint = if (repeat == Player.REPEAT_MODE_OFF) Color.White else Pal.Accent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ---- unlock button
                AnimatedVisibility(visible = controls && locked, enter = fadeIn(), exit = fadeOut()) {
                    Box(Modifier.fillMaxSize().displayCutoutPadding()) {
                        IconButton(
                            onClick = { locked = false },
                            modifier = Modifier.align(Alignment.CenterStart).padding(start = 24.dp)
                                .clip(CircleShape).background(Color(0x88000000))
                        ) { Icon(Icons.Rounded.LockOpen, null, tint = Color.White) }
                    }
                }

                // ---- HUD / double-tap feedback
                val msg = hud ?: flash
                if (msg != null) {
                    Column(
                        Modifier.align(Alignment.Center)
                            .background(Color(0xCC000000), RoundedCornerShape(16.dp))
                            .padding(horizontal = 22.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(msg, color = Color.White, fontSize = 18.sp)
                        val hf = hudFrac
                        if (hf != null && hud != null) {
                            LinearProgressIndicator(
                                progress = { hf },
                                modifier = Modifier.padding(top = 8.dp).width(150.dp),
                                color = Pal.Accent,
                                trackColor = Color(0x44FFFFFF)
                            )
                        }
                    }
                }
            }
        }

        // ---- resume prompt
        val ar = askResume
        if (ar != null) {
            AlertDialog(
                onDismissRequest = {},
                containerColor = Pal.Surface2,
                title = { Text("Resume playback?", color = Pal.Text) },
                text = { Text("You stopped at ${fmtTime(ar)}.", color = Pal.Muted) },
                confirmButton = {
                    TextButton(onClick = { askResume = null; player.seekTo(ar); player.play() }) { Text("Resume", color = Pal.Accent) }
                },
                dismissButton = {
                    TextButton(onClick = {
                        askResume = null
                        player.currentMediaItem?.mediaId?.toLongOrNull()?.let { Store.setResume(it, 0L) }
                        player.play()
                    }) { Text("Start from beginning", color = Pal.Muted) }
                }
            )
        }

        // ---- dialogs
        when (dialog) {
            Dlg.AUDIO -> {
                val opts = trackOptions(tracks, C.TRACK_TYPE_AUDIO)
                PickerDialog(
                    "Audio track", opts.map { it.label }, opts.indexOfFirst { it.selected },
                    { i -> selectTrack(opts[i]); dialog = Dlg.NONE },
                    { dialog = Dlg.NONE }
                )
            }
            Dlg.SUBS -> {
                val opts = trackOptions(tracks, C.TRACK_TYPE_TEXT)
                val sel = opts.indexOfFirst { it.selected }
                PickerDialog(
                    "Subtitles", listOf("Off") + opts.map { it.label }, if (sel < 0) 0 else sel + 1,
                    { i -> if (i == 0) disableSubtitles() else selectTrack(opts[i - 1]); dialog = Dlg.NONE },
                    { dialog = Dlg.NONE },
                    footer = {
                        TextButton(onClick = { dialog = Dlg.NONE; subPicker.launch(arrayOf("*/*")) }) {
                            Text("Add subtitle file… (SRT, VTT, ASS)", color = Pal.Accent)
                        }
                        TextButton(onClick = { dialog = Dlg.SUBSTYLE }) {
                            Text("Subtitle size & colour…", color = Pal.Accent)
                        }
                    }
                )
            }
            Dlg.SPEED -> {
                val opts = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 3f)
                PickerDialog(
                    "Playback speed", opts.map { it.toString().removeSuffix(".0") + "x" }, opts.indexOf(speed),
                    { i -> speed = opts[i]; player.setPlaybackSpeed(opts[i]); dialog = Dlg.NONE },
                    { dialog = Dlg.NONE }
                )
            }
            Dlg.SUBSIZE -> {
                val opts = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)
                PickerDialog(
                    "Subtitle size", listOf("Small", "Normal", "Large", "Larger", "Huge"), opts.indexOf(subScale),
                    { i -> subScale = opts[i]; dialog = Dlg.NONE },
                    { dialog = Dlg.NONE }
                )
            }
            Dlg.ASPECT -> {
                PickerDialog(
                    "Aspect ratio", aspectNames, aspect,
                    { i -> aspect = i; Store.aspectMode = i; dialog = Dlg.NONE },
                    { dialog = Dlg.NONE }
                )
            }
            Dlg.SLEEP -> {
                val mins = listOf(0, 15, 30, 45, 60, 90)
                PickerDialog(
                    "Sleep timer", mins.map { if (it == 0) "Off" else "$it min" }, if (sleepAt == 0L) 0 else -1,
                    { i ->
                        sleepAt = if (i == 0) 0L else System.currentTimeMillis() + mins[i] * 60_000L
                        dialog = Dlg.NONE
                    },
                    { dialog = Dlg.NONE }
                )
            }
            Dlg.INFO -> {
                val vf = player.videoFormat
                val af = player.audioFormat
                InfoDialog(
                    title,
                    listOf(
                        "Resolution" to (if (vf != null && vf.width > 0) "${vf.width}×${vf.height}" else if (vw > 0) "${vw}×${vh}" else ""),
                        "Frame rate" to (if (vf != null && vf.frameRate > 0f) "%.2f fps".format(vf.frameRate) else ""),
                        "Video codec" to (vf?.sampleMimeType?.let { codecName(it) } ?: ""),
                        "Video bitrate" to (if (vf != null && vf.bitrate > 0) "${vf.bitrate / 1000} kbps" else ""),
                        "Audio" to (if (af != null) listOfNotNull(
                            af.sampleMimeType?.let { codecName(it) },
                            if (af.channelCount > 0) "${af.channelCount} ch" else null,
                            if (af.sampleRate > 0) "${af.sampleRate} Hz" else null
                        ).joinToString(" • ") else "")
                    )
                ) { dialog = Dlg.NONE }
            }
            Dlg.SUBSTYLE -> {
                AlertDialog(
                    onDismissRequest = { dialog = Dlg.NONE },
                    containerColor = Pal.Surface2,
                    title = { Text("Subtitle style", color = Pal.Text) },
                    text = {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            SubtitleStyleEditor { subTick += 1 }
                        }
                    },
                    confirmButton = { TextButton(onClick = { dialog = Dlg.NONE }) { Text("Done", color = Pal.Accent) } }
                )
            }
            Dlg.NONE -> {}
        }
    }
}
