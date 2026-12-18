package com.balaji.resonance

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.Color as AColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    private val avm: PlayerViewModel by viewModels()
    private val vvm: VideoViewModel by viewModels()
    private val handler = Handler(Looper.getMainLooper())
    private val refresh = Runnable {
        avm.load()
        vvm.load()
    }
    private val observer = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) {
            // media files were added / removed / changed: refresh (debounced)
            handler.removeCallbacks(refresh)
            handler.postDelayed(refresh, 900)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(applicationContext)
        applyStoredTheme()
        Look.load()
        MusicUi.load()
        Controls.load()
        Store.masterVolume = 1f
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT)
        )
        setContent { AppTheme { Root(avm, vvm) } }
    }

    override fun onStart() {
        super.onStart()
        avm.visible = true
        avm.refreshPosition()
        vvm.refreshResume()
        try {
            contentResolver.registerContentObserver(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, observer)
            contentResolver.registerContentObserver(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, observer)
        } catch (_: Exception) {
        }
    }

    override fun onStop() {
        super.onStop()
        avm.visible = false
        avm.saveSession()
        handler.removeCallbacks(refresh)
        try { contentResolver.unregisterContentObserver(observer) } catch (_: Exception) {}
    }
}

@Composable
fun Root(avm: PlayerViewModel, vvm: VideoViewModel) {
    val ctx = LocalContext.current
    val wanted: Array<String> = when {
        Build.VERSION.SDK_INT >= 33 -> arrayOf(
            Manifest.permission.READ_MEDIA_AUDIO,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.POST_NOTIFICATIONS
        )
        Build.VERSION.SDK_INT >= 29 -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }

    fun has(p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
    fun mediaGranted(): Boolean =
        if (Build.VERSION.SDK_INT >= 33) has(Manifest.permission.READ_MEDIA_AUDIO) || has(Manifest.permission.READ_MEDIA_VIDEO)
        else has(Manifest.permission.READ_EXTERNAL_STORAGE)

    var granted by remember { mutableStateOf(mediaGranted()) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = mediaGranted()
    }
    val deleteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        val p = Ops.pending
        Ops.pending = null
        if (res.resultCode == Activity.RESULT_OK) p?.invoke() else Toasts.show("Delete cancelled")
    }
    SideEffect {
        Ops.launch = { sender -> deleteLauncher.launch(IntentSenderRequest.Builder(sender).build()) }
    }

    remember {
        if (Nav.stack.isEmpty()) {
            Nav.reset(
                when (Store.startMode) {
                    "audio" -> Screen.AUDIO
                    "video" -> Screen.VIDEO
                    else -> Screen.CHOOSER
                }
            )
        }
        0
    }

    LaunchedEffect(Unit) {
        val missing = wanted.filter { !has(it) }
        if (missing.isNotEmpty()) launcher.launch(missing.toTypedArray())
    }
    LaunchedEffect(granted) {
        if (granted) {
            avm.load()
            vvm.load()
        }
    }

    BackHandler(Nav.stack.size > 1) { Nav.back() }
    BackHandler(NowUi.open) { NowUi.open = false }
    var splash by remember { mutableStateOf(!Boot.splashDone && Store.animations) }
    val fade = remember { Animatable(0f) }
    var seen by remember { mutableIntStateOf(ThemeSwap.stamp) }
    LaunchedEffect(ThemeSwap.stamp) {
        if (ThemeSwap.stamp != seen) {
            seen = ThemeSwap.stamp
            fade.snapTo(0.9f)
            fade.animateTo(0f, tween(if (Store.animations) 450 else 0))
        }
    }

    Box(Modifier.fillMaxSize().background(Pal.Bg)) {
        if (!granted) {
            Column(
                Modifier.fillMaxSize().padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Rounded.MusicNote, null, tint = Pal.Accent, modifier = Modifier.size(64.dp))
                Spacer(Modifier.height(16.dp))
                Text(
                    "Resonance needs access to your audio and video files to build your library. Everything stays on your device.",
                    color = Pal.Text, fontSize = 16.sp, textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = { launcher.launch(wanted) },
                    colors = ButtonDefaults.buttonColors(containerColor = Pal.Accent, contentColor = Color.Black)
                ) { Text("Grant access") }
                TextButton(onClick = {
                    ctx.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
                    )
                }) { Text("Open app settings", color = Pal.Muted) }
            }
        } else {
            Column(Modifier.fillMaxSize().navigationBarsPadding()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    AnimatedContent(
                        targetState = Nav.current,
                        transitionSpec = {
                            val d = if (Store.animations) 260 else 0
                            (fadeIn(tween(d)) + scaleIn(initialScale = 0.97f, animationSpec = tween(d))) togetherWith
                                fadeOut(tween(d / 2))
                        },
                        label = "nav"
                    ) { screen ->
                        when (screen) {
                            Screen.CHOOSER -> ChooserScreen(avm, vvm)
                            Screen.AUDIO -> App(avm)
                            Screen.VIDEO -> VideoApp(vvm)
                            Screen.SETTINGS -> SettingsScreen(avm, vvm)
                            Screen.EQ -> EqScreen()
                            Screen.VISUALIZER -> VisualizerScreen(avm)
                            Screen.VAULT -> VaultScreen(avm, vvm)
                            Screen.SEARCH -> SearchScreen(avm, vvm)
                            Screen.AUDIO_FOLDERS -> FolderScreen(
                                "Music folders", avm.folderStats, avm.excluded,
                                { p, v -> avm.setFolderVisible(p, v) }, { v -> avm.setAllFolders(v) }
                            )
                            Screen.VIDEO_FOLDERS -> FolderScreen(
                                "Video folders", vvm.folderStats, vvm.excluded,
                                { p, v -> vvm.setFolderVisible(p, v) }, { v -> vvm.setAllFolders(v) }
                            )
                        }
                    }
                }
                val miniOk = Nav.current != Screen.VISUALIZER && Nav.current != Screen.VAULT
                AnimatedVisibility(
                    visible = miniOk && avm.current != null,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut()
                ) { MiniPlayer(avm) { NowUi.open = true } }
            }
            AnimatedVisibility(
                visible = NowUi.open,
                enter = slideInVertically { it },
                exit = slideOutVertically { it }
            ) { NowPlaying(avm) { NowUi.open = false } }
        }
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }.background(ThemeSwap.prevBg))
        ToastHost()
        AnimatedVisibility(visible = splash, exit = fadeOut(tween(420))) {
            SplashOverlay {
                Boot.splashDone = true
                splash = false
            }
        }
    }
}
