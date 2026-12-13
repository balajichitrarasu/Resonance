package com.balaji.resonance

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.os.CancellationSignal
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.items
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.security.MessageDigest
import java.util.UUID

fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

/** PIN / pattern secret handling (salted SHA-256, local only) + optional fingerprint. */
object Vault {
    fun hasLock() = Store.vaultMethod.isNotEmpty()

    private fun hash(secret: String, salt: String): String =
        MessageDigest.getInstance("SHA-256").digest((salt + secret).toByteArray())
            .joinToString("") { "%02x".format(it) }

    fun setSecret(method: String, secret: String) {
        val salt = UUID.randomUUID().toString()
        Store.vaultSalt = salt
        Store.vaultHash = hash(secret, salt)
        Store.vaultMethod = method
        Store.vaultFails = 0
        Store.vaultLockUntil = 0L
    }

    fun check(secret: String): Boolean = hash(secret, Store.vaultSalt) == Store.vaultHash

    fun fail() {
        val f = Store.vaultFails + 1
        Store.vaultFails = f
        if (f >= 5) Store.vaultLockUntil = System.currentTimeMillis() + 30_000L * (f / 5)
    }

    fun ok() {
        Store.vaultFails = 0
        Store.vaultLockUntil = 0L
    }

    fun canBiometric(ctx: Context): Boolean =
        Build.VERSION.SDK_INT >= 28 && ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)

    fun promptBiometric(ctx: Context, onOk: () -> Unit, onFail: () -> Unit) {
        if (Build.VERSION.SDK_INT < 28) { onFail(); return }
        try {
            val ex = ContextCompat.getMainExecutor(ctx)
            val prompt = android.hardware.biometrics.BiometricPrompt.Builder(ctx)
                .setTitle("Private folder")
                .setSubtitle("Confirm it's you")
                .setNegativeButton("Use PIN / pattern", ex) { _, _ -> onFail() }
                .build()
            prompt.authenticate(
                CancellationSignal(), ex,
                object : android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: android.hardware.biometrics.BiometricPrompt.AuthenticationResult?) {
                        onOk()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        onFail()
                    }
                }
            )
        } catch (e: Exception) {
            onFail()
        }
    }
}

// ------------------------------------------------------------------ input widgets
@Composable
fun PinPad(prompt: String, error: String?, onSubmit: (String) -> Unit) {
    var pin by remember { mutableStateOf("") }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(prompt, color = Pal.Text, fontSize = 18.sp)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(20.dp)) {
            repeat(maxOf(4, pin.length)) { i ->
                Box(Modifier.size(14.dp).clip(CircleShape).background(if (i < pin.length) Pal.Accent else Pal.Surface2))
            }
        }
        Text(error ?: " ", color = Color(0xFFFF6B6B), fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(10.dp))
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "⌫", "0", "OK")
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            for (r in 0 until 4) {
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    for (c in 0 until 3) {
                        val k = keys[r * 3 + c]
                        Box(
                            Modifier.size(68.dp).clip(CircleShape).background(Pal.Surface2).clickable {
                                if (k == "⌫") {
                                    pin = pin.dropLast(1)
                                } else if (k == "OK") {
                                    if (pin.length >= 4) {
                                        val p = pin
                                        pin = ""
                                        onSubmit(p)
                                    }
                                } else if (pin.length < 8) {
                                    pin += k
                                }
                            },
                            contentAlignment = Alignment.Center
                        ) { Text(k, color = Pal.Text, fontSize = if (k == "OK") 18.sp else 24.sp) }
                    }
                }
            }
        }
    }
}

@Composable
fun PatternPad(onDone: (String) -> Unit) {
    var path by remember { mutableStateOf(listOf<Int>()) }
    var cur by remember { mutableStateOf<Offset?>(null) }
    Canvas(
        Modifier.size(280.dp).pointerInput(Unit) {
            fun nodeAt(p: Offset): Int? {
                val cell = size.width / 3f
                for (r in 0 until 3) {
                    for (c in 0 until 3) {
                        val cx = (c + 0.5f) * cell
                        val cy = (r + 0.5f) * cell
                        val dx = p.x - cx
                        val dy = p.y - cy
                        if (dx * dx + dy * dy < (cell * 0.3f) * (cell * 0.3f)) return r * 3 + c
                    }
                }
                return null
            }
            detectDragGestures(
                onDragStart = { o ->
                    path = emptyList()
                    cur = o
                    nodeAt(o)?.let { path = listOf(it) }
                },
                onDrag = { change, _ ->
                    cur = change.position
                    val n = nodeAt(change.position)
                    if (n != null && n !in path) path = path + n
                },
                onDragEnd = {
                    val p = path
                    path = emptyList()
                    cur = null
                    if (p.size >= 4) onDone(p.joinToString("-"))
                },
                onDragCancel = { path = emptyList(); cur = null }
            )
        }
    ) {
        val cell = size.width / 3f
        fun center(i: Int) = Offset((i % 3 + 0.5f) * cell, (i / 3 + 0.5f) * cell)
        for (i in 0 until 9) {
            val on = i in path
            drawCircle(if (on) Pal.Accent else Pal.Surface2, radius = if (on) 14.dp.toPx() else 10.dp.toPx(), center = center(i))
        }
        for (k in 1 until path.size) {
            drawLine(Pal.Accent, center(path[k - 1]), center(path[k]), 5.dp.toPx(), cap = StrokeCap.Round)
        }
        val last = path.lastOrNull()
        val c = cur
        if (last != null && c != null) drawLine(Pal.Accent.copy(alpha = 0.5f), center(last), c, 4.dp.toPx(), cap = StrokeCap.Round)
    }
}

// ------------------------------------------------------------------ screens
@Composable
fun VaultScreen(avm: PlayerViewModel, vvm: VideoViewModel) {
    val ctx = LocalContext.current
    var unlocked by remember { mutableStateOf(false) }
    var resetting by remember { mutableStateOf(false) }

    // keep private content out of screenshots / recents
    DisposableEffect(Unit) {
        val w = ctx.findActivity()?.window
        w?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { w?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }

    when {
        !Vault.hasLock() || resetting -> VaultSetup {
            resetting = false
            unlocked = true
        }
        !unlocked -> VaultAuth { unlocked = true }
        else -> VaultContent(avm, vvm) { resetting = true }
    }
}

@Composable
fun VaultAuth(onSuccess: () -> Unit) {
    val ctx = LocalContext.current
    var err by remember { mutableStateOf<String?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(500)
        }
    }
    LaunchedEffect(Unit) {
        if (Store.vaultBio && Vault.canBiometric(ctx)) Vault.promptBiometric(ctx, { Vault.ok(); onSuccess() }, {})
    }
    val lockLeft = ((Store.vaultLockUntil - now) / 1000).coerceAtLeast(0)
    val method = Store.vaultMethod
    fun attempt(secret: String) {
        if (lockLeft > 0) return
        if (Vault.check(secret)) {
            Vault.ok()
            onSuccess()
        } else {
            Vault.fail()
            err = if (method == "pin") "Wrong PIN" else "Wrong pattern"
        }
    }
    ScreenFrame("Private folder") {
        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(12.dp))
            Icon(Icons.Rounded.Lock, null, tint = Pal.Accent, modifier = Modifier.size(44.dp))
            Spacer(Modifier.height(10.dp))
            if (lockLeft > 0) {
                Text("Too many attempts.\nTry again in ${lockLeft}s", color = Pal.Muted, textAlign = TextAlign.Center)
            } else if (method == "pin") {
                PinPad("Enter your PIN", err) { attempt(it) }
            } else {
                Text(err ?: "Draw your pattern", color = if (err != null) Color(0xFFFF6B6B) else Pal.Text, fontSize = 18.sp)
                Spacer(Modifier.height(16.dp))
                PatternPad { attempt(it) }
            }
            if (Store.vaultBio && Vault.canBiometric(ctx)) {
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = { Vault.promptBiometric(ctx, { Vault.ok(); onSuccess() }, {}) }) {
                    Icon(Icons.Rounded.Fingerprint, null, tint = Pal.Accent)
                    Spacer(Modifier.width(6.dp))
                    Text("Use fingerprint", color = Pal.Accent)
                }
            }
        }
    }
}

@Composable
fun VaultSetup(onDone: () -> Unit) {
    val ctx = LocalContext.current
    var method by remember { mutableStateOf("") }
    var first by remember { mutableStateOf<String?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var askBio by remember { mutableStateOf(false) }

    ScreenFrame("Set up private folder") {
        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(12.dp))
            Icon(Icons.Rounded.Lock, null, tint = Pal.Accent, modifier = Modifier.size(44.dp))
            Spacer(Modifier.height(10.dp))
            when {
                askBio -> {
                    Text("Unlock with fingerprint too?", color = Pal.Text, fontSize = 18.sp)
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Chip("Yes, enable", true) { Store.vaultBio = true; onDone() }
                        Chip("Not now", false) { Store.vaultBio = false; onDone() }
                    }
                }
                method.isEmpty() -> {
                    Text("Choose how to lock your private folder", color = Pal.Text, fontSize = 18.sp, textAlign = TextAlign.Center)
                    Text("Private media is hidden from your normal library.", color = Pal.Muted, fontSize = 13.sp,
                        modifier = Modifier.padding(top = 6.dp, bottom = 18.dp), textAlign = TextAlign.Center)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Chip("PIN", false) { method = "pin" }
                        Chip("Pattern", false) { method = "pattern" }
                    }
                }
                method == "pin" -> PinPad(
                    if (first == null) "Create a PIN (4–8 digits)" else "Confirm your PIN", err
                ) { s ->
                    val f = first
                    if (f == null) { first = s; err = null }
                    else if (f == s) {
                        Vault.setSecret("pin", s)
                        if (Vault.canBiometric(ctx)) askBio = true else onDone()
                    } else { first = null; err = "PINs didn't match, try again" }
                }
                else -> {
                    Text(err ?: if (first == null) "Draw a pattern (min 4 dots)" else "Draw it again to confirm",
                        color = if (err != null) Color(0xFFFF6B6B) else Pal.Text, fontSize = 18.sp)
                    Spacer(Modifier.height(16.dp))
                    PatternPad { s ->
                        val f = first
                        if (f == null) { first = s; err = null }
                        else if (f == s) {
                            Vault.setSecret("pattern", s)
                            if (Vault.canBiometric(ctx)) askBio = true else onDone()
                        } else { first = null; err = "Patterns didn't match, try again" }
                    }
                }
            }
        }
    }
}

@Composable
fun VaultContent(avm: PlayerViewModel, vvm: VideoViewModel, onChangeLock: () -> Unit) {
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    var bio by remember { mutableStateOf(Store.vaultBio) }
    ScreenFrame("Private folder", trailing = {
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, null, tint = Pal.Text) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Change lock") }, onClick = { menu = false; onChangeLock() })
                if (Vault.canBiometric(ctx)) {
                    DropdownMenuItem(
                        text = { Text(if (bio) "Turn off fingerprint" else "Turn on fingerprint") },
                        onClick = { menu = false; bio = !bio; Store.vaultBio = bio }
                    )
                }
            }
        }
    }) {
        val songs = avm.vaultTracks
        val videos = vvm.vaultVideos
        if (songs.isEmpty() && videos.isEmpty()) {
            Empty("Nothing private yet.\nLong-press songs or videos in your library, then tap the lock icon.")
        } else {
            LazyColumn {
                if (songs.isNotEmpty()) {
                    item { SectionTitle("Private music • ${songs.size}") }
                    items(songs, key = { "a${it.id}" }) { t ->
                        Row(
                            Modifier.fillMaxWidth().clickable { avm.play(songs, songs.indexOf(t)) }
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Art(t, 128, Modifier.size(46.dp), 10.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(t.title, color = Pal.Text, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                                Text(t.artist, color = Pal.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { avm.restoreFromVault(listOf(t.id)); Toasts.show("Moved back to library") }) {
                                Icon(Icons.Rounded.VisibilityOff, null, tint = Pal.Muted)
                            }
                        }
                    }
                }
                if (videos.isNotEmpty()) {
                    item { SectionTitle("Private videos • ${videos.size}") }
                    items(videos, key = { "v${it.id}" }) { v ->
                        Row(
                            Modifier.fillMaxWidth().clickable { openVideo(ctx, videos, videos.indexOf(v)) }
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VideoThumb(v, Modifier.width(96.dp).height(54.dp).clip(RoundedCornerShape(8.dp)))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(v.title, color = Pal.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(fmtTime(v.durationMs), color = Pal.Muted, fontSize = 12.sp)
                            }
                            IconButton(onClick = { vvm.restoreFromVault(listOf(v.id)); Toasts.show("Moved back to library") }) {
                                Icon(Icons.Rounded.VisibilityOff, null, tint = Pal.Muted)
                            }
                        }
                    }
                }
            }
        }
    }
}
