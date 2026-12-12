package com.balaji.resonance

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(applicationContext)
        applyAccent(Store.accentIdx)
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
    }

    override fun onStop() {
        super.onStop()
        avm.visible = false
    }
}

@Composable
fun Root(avm: PlayerViewModel, vvm: VideoViewModel) {
    val ctx = LocalContext.current
    val wanted: Array<String> = if (Build.VERSION.SDK_INT >= 33)
        arrayOf(
            Manifest.permission.READ_MEDIA_AUDIO,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.POST_NOTIFICATIONS
        )
    else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

    fun has(p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
    fun mediaGranted(): Boolean =
        if (Build.VERSION.SDK_INT >= 33) has(Manifest.permission.READ_MEDIA_AUDIO) || has(Manifest.permission.READ_MEDIA_VIDEO)
        else has(Manifest.permission.READ_EXTERNAL_STORAGE)

    var granted by remember { mutableStateOf(mediaGranted()) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = mediaGranted()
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

    if (!granted) {
        Column(
            Modifier.fillMaxSize().background(Pal.Bg).padding(32.dp),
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
        when (Nav.current) {
            Screen.CHOOSER -> ChooserScreen()
            Screen.AUDIO -> App(avm)
            Screen.VIDEO -> VideoApp(vvm)
            Screen.SETTINGS -> SettingsScreen(avm, vvm)
            Screen.EQ -> EqScreen()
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
