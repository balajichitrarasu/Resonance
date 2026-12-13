package com.balaji.resonance

import android.app.RecoverableSecurityException
import android.content.Context
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Coordinates the two players so only one of them is ever audible. */
object Playback {
    @Volatile
    var video: androidx.media3.exoplayer.ExoPlayer? = null
}

/**
 * Real "rescan": finds media files MediaStore has not indexed yet, asks the system scanner to
 * index them, and asks it to drop entries whose files were deleted outside the app.
 */
object LibraryScanner {
    @Volatile
    var running = false

    data class Result(val added: Int, val removed: Int)

    private val exts = setOf(
        "mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "oga", "wma", "amr", "mid", "midi", "ac3", "aiff", "mka",
        "mp4", "mkv", "webm", "avi", "mov", "flv", "wmv", "3gp", "ts", "m4v", "mpg", "mpeg", "vob", "mts", "m2ts"
    )

    private fun knownPaths(ctx: Context): HashSet<String> {
        val out = HashSet<String>()
        val uris = listOf(
            if (Build.VERSION.SDK_INT >= 29) MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            if (Build.VERSION.SDK_INT >= 29) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        )
        for (u in uris) {
            try {
                ctx.contentResolver.query(u, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)?.use { c ->
                    while (c.moveToNext()) c.getString(0)?.let { out.add(it) }
                }
            } catch (_: Exception) {
            }
        }
        return out
    }

    private fun roots(ctx: Context): List<File> {
        val list = ArrayList<File>()
        list.add(Environment.getExternalStorageDirectory())
        try {
            ctx.getExternalFilesDirs(null).forEach { d ->
                val p = d?.absolutePath?.substringBefore("/Android/")
                if (p != null && p.isNotEmpty()) list.add(File(p))
            }
        } catch (_: Exception) {
        }
        return list.distinctBy { it.absolutePath }
    }

    private fun walk(dir: File, out: MutableSet<String>, depth: Int) {
        if (depth > 12 || out.size > 200_000) return
        val children = try { dir.listFiles() } catch (e: Exception) { null } ?: return
        if (children.any { it.name == ".nomedia" }) return
        for (f in children) {
            val n = f.name
            if (n.startsWith(".")) continue
            if (f.isDirectory) {
                if (depth == 0 && n == "Android") continue
                walk(f, out, depth + 1)
            } else if (n.substringAfterLast('.', "").lowercase() in exts) {
                out.add(f.absolutePath)
            }
        }
    }

    private fun scan(ctx: Context, paths: List<String>) {
        val latch = CountDownLatch(paths.size)
        MediaScannerConnection.scanFile(ctx, paths.toTypedArray(), null) { _, _ -> latch.countDown() }
        latch.await(25, TimeUnit.SECONDS)
    }

    /** Blocking; call from a background thread. */
    fun run(ctx: Context): Result {
        running = true
        try {
            val known = knownPaths(ctx)
            val missing = known.filter { it.isNotEmpty() && !File(it).exists() }
            val found = HashSet<String>()
            roots(ctx).forEach { walk(it, found, 0) }
            val unknown = found.filter { it !in known }
            val toScan = (unknown + missing).take(4000)
            if (toScan.isNotEmpty()) scan(ctx, toScan)
            return Result(unknown.size, missing.size)
        } finally {
            running = false
        }
    }
}

/** File operations that need the system's consent dialog (delete). */
object Ops {
    var launch: ((IntentSender) -> Unit)? = null
    var pending: (() -> Unit)? = null

    fun delete(ctx: Context, uris: List<Uri>, onDone: () -> Unit) {
        if (uris.isEmpty()) return
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                val pi = MediaStore.createDeleteRequest(ctx.contentResolver, uris)
                pending = onDone
                launch?.invoke(pi.intentSender)
            } catch (e: Exception) {
                Toasts.show("Couldn't start delete", true)
            }
            return
        }
        var failed = false
        for (u in uris) {
            try {
                ctx.contentResolver.delete(u, null, null)
            } catch (e: SecurityException) {
                if (Build.VERSION.SDK_INT >= 29 && e is RecoverableSecurityException) {
                    pending = onDone
                    launch?.invoke(e.userAction.actionIntent.intentSender)
                    return
                }
                failed = true
            }
        }
        if (failed) Toasts.show("Android blocked deleting some files", true) else onDone()
    }
}
