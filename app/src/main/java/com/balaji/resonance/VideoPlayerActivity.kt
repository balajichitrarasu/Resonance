package com.balaji.resonance

import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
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
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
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

private enum class Dlg { NONE, AUDIO, SUBS, SPEED, SUBSIZE }

private class TrackOpt(val label: String, val group: Tracks.Group, val index: Int, val selected: Boolean)

@androidx.annotation.OptIn(UnstableApi::class)
class VideoPlayerActivity : ComponentActivity() {
    private lateinit var player: ExoPlayer
    private var pip by mutableStateOf(false)
    private var landscape by mutableStateOf(true)
    private var tracks by mutableStateOf(Tracks.EMPTY)

    private val subPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) addSubtitle(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(applicationContext)
        applyAccent(Store.accentIdx)
        val items = VideoQueue.items
        if (items.isEmpty()) {
            finish()
            return
        }
        val start = intent.getIntExtra("index", 0).coerceIn(0, items.lastIndex)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= 28) {
            val lp = window.attributes
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = lp
        }
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideBars()

        // FFmpeg software decoders kick in when the phone's hardware codec can't handle a format.
        val renderers = NextRenderersFactory(this)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setEnableDecoderFallback(true)
        player = ExoPlayer.Builder(this, renderers)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()

        player.addListener(object : Player.Listener {
            override fun onTracksChanged(t: Tracks) { tracks = t }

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

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) {
                    player.currentMediaItem?.mediaId?.toLongOrNull()?.let { Store.setResume(it, 0L) }
                }
            }
        })

        val mediaItems = items.map {
            MediaItem.Builder()
                .setMediaId(it.id.toString())
                .setUri(it.uri)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(it.title).build())
                .build()
        }
        val resume = Store.resume(items[start].id)
        player.setMediaItems(mediaItems, start, if (resume > 3000L) resume else 0L)
        player.prepare()
        player.playWhenReady = true

        setContent { AppTheme { VideoUi() } }
    }

    // ------------------------------------------------------------ lifecycle
    private fun hideBars() {
        val c = WindowInsetsControllerCompat(window, window.decorView)
        c.hide(WindowInsetsCompat.Type.systemBars())
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideBars()
    }

    private fun saveProgress() {
        if (!::player.isInitialized) return
        val id = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        val dur = player.duration
        val pos = player.currentPosition
        Store.setResume(id, if (dur != C.TIME_UNSET && pos > dur - 5000L) 0L else pos)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (::player.isInitialized && player.isPlaying) enterPip()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pip = isInPictureInPictureMode
    }

    override fun onStop() {
        super.onStop()
        saveProgress()
        if (::player.isInitialized && !isInPictureInPictureMode) player.pause()
    }

    override fun onDestroy() {
        saveProgress()
        if (::player.isInitialized) player.release()
        super.onDestroy()
    }

    private fun enterPip() {
        if (Build.VERSION.SDK_INT < 26) return
        val vs = player.videoSize
        val r = if (vs.width > 0 && vs.height > 0) vs.width.toFloat() / vs.height else 16f / 9f
        val c = r.coerceIn(0.42f, 2.38f)
        try {
            enterPictureInPictureMode(
                PictureInPictureParams.Builder().setAspectRatio(Rational((c * 1000).toInt(), 1000)).build()
            )
        } catch (_: Exception) {
        }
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

        var controls by remember { mutableStateOf(true) }
        var locked by remember { mutableStateOf(false) }
        var resize by remember { mutableIntStateOf(0) }
        var playing by remember { mutableStateOf(player.isPlaying) }
        var buffering by remember { mutableStateOf(player.playbackState == Player.STATE_BUFFERING) }
        var title by remember { mutableStateOf(player.currentMediaItem?.mediaMetadata?.title?.toString() ?: "") }
        var pos by remember { mutableLongStateOf(player.currentPosition) }
        var dur by remember { mutableLongStateOf(0L) }
        var speed by remember { mutableFloatStateOf(1f) }
        var subScale by remember { mutableFloatStateOf(1f) }
        var dialog by remember { mutableStateOf(Dlg.NONE) }
        var menu by remember { mutableStateOf(false) }
        var hud by remember { mutableStateOf<String?>(null) }
        var flash by remember { mutableStateOf<String?>(null) }
        var tick by remember { mutableIntStateOf(0) }
        var vdrag by remember { mutableStateOf<Float?>(null) }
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
            if (controls && playing && dialog == Dlg.NONE && !menu) {
                kotlinx.coroutines.delay(3500)
                controls = false
            }
        }
        LaunchedEffect(hud) { if (hud != null) { kotlinx.coroutines.delay(1400); hud = null } }
        LaunchedEffect(flash) { if (flash != null) { kotlinx.coroutines.delay(600); flash = null } }

        fun seekBy(ms: Long) {
            val d = player.duration
            val t = (player.currentPosition + ms).coerceIn(0L, if (d == C.TIME_UNSET) Long.MAX_VALUE else d)
            player.seekTo(t)
            pos = t
        }

        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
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
                    v.resizeMode = when (resize) {
                        1 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        2 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                    v.subtitleView?.setFractionalTextSize(0.0533f * subScale)
                }
            )

            if (!pip) {
                // ---- gesture layer: tap, double-tap seek, swipe seek / brightness / volume
                Box(
                    Modifier.fillMaxSize()
                        .pointerInput(locked) {
                            detectTapGestures(
                                onTap = { controls = !controls },
                                onDoubleTap = { o ->
                                    if (!locked) {
                                        if (o.x < size.width / 2f) { seekBy(-10_000L); flash = "⏪ 10 s" }
                                        else { seekBy(10_000L); flash = "10 s ⏩" }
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
                                            mode = if (abs(accX) > abs(accY)) 3 else if (leftSide) 1 else 2
                                        }
                                        when (mode) {
                                            1 -> {
                                                bright = (bright - d.y / size.height * 1.5f).coerceIn(0.02f, 1f)
                                                setBrightness(bright)
                                                hud = "Brightness ${(bright * 100).roundToInt()}%"
                                            }
                                            2 -> {
                                                vol = (vol - d.y / size.height * 1.5f).coerceIn(0f, 1f)
                                                audioMgr.setStreamVolume(AudioManager.STREAM_MUSIC, (vol * maxVol).roundToInt(), 0)
                                                hud = "Volume ${(vol * 100).roundToInt()}%"
                                            }
                                            3 -> {
                                                val du = player.duration
                                                val maxT = if (du == C.TIME_UNSET) 0L else du
                                                val t = (startPos + accX / size.width * 120_000f).toLong().coerceIn(0L, maxT)
                                                target = t
                                                hud = "${fmtTime(t)}  (${if (t >= startPos) "+" else "-"}${fmtTime(abs(t - startPos))})"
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
                            IconButton(onClick = { dialog = Dlg.AUDIO }) { Icon(Icons.Rounded.Audiotrack, null, tint = Color.White) }
                            IconButton(onClick = { dialog = Dlg.SUBS }) { Icon(Icons.Rounded.Subtitles, null, tint = Color.White) }
                            Box {
                                IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, null, tint = Color.White) }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Playback speed (${speed.toString().removeSuffix(".0")}x)") },
                                        onClick = { menu = false; dialog = Dlg.SPEED }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Aspect: ${listOf("Fit", "Zoom", "Stretch")[resize]}") },
                                        onClick = { menu = false; resize = (resize + 1) % 3 }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Rotate screen") },
                                        onClick = { menu = false; toggleOrientation() }
                                    )
                                    if (Build.VERSION.SDK_INT >= 26) {
                                        DropdownMenuItem(
                                            text = { Text("Picture-in-picture") },
                                            onClick = { menu = false; enterPip() }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Subtitle size") },
                                        onClick = { menu = false; dialog = Dlg.SUBSIZE }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Add subtitle file…") },
                                        onClick = { menu = false; subPicker.launch(arrayOf("*/*")) }
                                    )
                                }
                            }
                        }

                        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                            val vd = vdrag
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(fmtTime(if (vd != null) (vd * dur).toLong() else pos), color = Color.White, fontSize = 12.sp)
                                Slider(
                                    value = vd ?: (if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f),
                                    onValueChange = { vdrag = it; tick += 1 },
                                    onValueChangeFinished = {
                                        vdrag?.let { f -> player.seekTo((f * dur).toLong()); pos = (f * dur).toLong() }
                                        vdrag = null
                                    },
                                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                                    colors = SliderDefaults.colors(
                                        thumbColor = Pal.Accent, activeTrackColor = Pal.Accent,
                                        inactiveTrackColor = Color(0x55FFFFFF)
                                    )
                                )
                                Text(fmtTime(dur), color = Color.White, fontSize = 12.sp)
                            }
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { locked = true; controls = false }) {
                                    Icon(Icons.Rounded.Lock, null, tint = Color.White)
                                }
                                IconButton(onClick = {
                                    tick += 1
                                    if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem() else player.seekTo(0L)
                                }) { Icon(Icons.Rounded.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(32.dp)) }
                                IconButton(onClick = { tick += 1; seekBy(-10_000L) }) {
                                    Icon(Icons.Rounded.Replay10, null, tint = Color.White, modifier = Modifier.size(32.dp))
                                }
                                Box(
                                    Modifier.size(60.dp).clip(CircleShape).background(Pal.Accent).pointerInput(Unit) {
                                        detectTapGestures {
                                            tick += 1
                                            if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
                                            if (player.isPlaying) player.pause() else player.play()
                                        }
                                    },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null,
                                        tint = Color.Black, modifier = Modifier.size(36.dp))
                                }
                                IconButton(onClick = { tick += 1; seekBy(10_000L) }) {
                                    Icon(Icons.Rounded.Forward10, null, tint = Color.White, modifier = Modifier.size(32.dp))
                                }
                                IconButton(onClick = { tick += 1; if (player.hasNextMediaItem()) player.seekToNextMediaItem() }) {
                                    Icon(Icons.Rounded.SkipNext, null, tint = Color.White, modifier = Modifier.size(32.dp))
                                }
                                IconButton(onClick = { tick += 1; resize = (resize + 1) % 3 }) {
                                    Icon(Icons.Rounded.AspectRatio, null, tint = Color.White)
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
                    Text(
                        msg, color = Color.White, fontSize = 18.sp,
                        modifier = Modifier.align(Alignment.Center)
                            .background(Color(0xAA000000), RoundedCornerShape(12.dp))
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }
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
            Dlg.NONE -> {}
        }
    }
}
