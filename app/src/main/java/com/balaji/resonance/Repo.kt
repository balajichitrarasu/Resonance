package com.balaji.resonance

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.MediaStore.Audio.Media
import android.util.LruCache
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object MusicRepository {
    private fun clean(s: String?, fallback: String) =
        if (s.isNullOrBlank() || s == "<unknown>") fallback else s

    fun load(ctx: Context): List<Track> {
        val out = ArrayList<Track>()
        val coll = if (Build.VERSION.SDK_INT >= 29)
            Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        else Media.EXTERNAL_CONTENT_URI
        val proj = arrayOf(
            Media._ID, Media.TITLE, Media.ARTIST, Media.ALBUM, Media.ALBUM_ID, Media.DURATION,
            Media.DATE_ADDED, Media.YEAR, Media.SIZE, Media.TRACK, Media.DATA
        )
        val sel = "${Media.IS_MUSIC} != 0 AND ${Media.DURATION} >= 15000"
        ctx.contentResolver.query(coll, proj, sel, null, null)?.use { c ->
            val iId = c.getColumnIndexOrThrow(Media._ID)
            val iTitle = c.getColumnIndexOrThrow(Media.TITLE)
            val iArtist = c.getColumnIndexOrThrow(Media.ARTIST)
            val iAlbum = c.getColumnIndexOrThrow(Media.ALBUM)
            val iAlbumId = c.getColumnIndexOrThrow(Media.ALBUM_ID)
            val iDur = c.getColumnIndexOrThrow(Media.DURATION)
            val iDate = c.getColumnIndexOrThrow(Media.DATE_ADDED)
            val iYear = c.getColumnIndexOrThrow(Media.YEAR)
            val iSize = c.getColumnIndexOrThrow(Media.SIZE)
            val iTrack = c.getColumnIndexOrThrow(Media.TRACK)
            val iData = c.getColumnIndexOrThrow(Media.DATA)
            while (c.moveToNext()) {
                val id = c.getLong(iId)
                out.add(
                    Track(
                        id = id,
                        uri = ContentUris.withAppendedId(coll, id),
                        title = clean(c.getString(iTitle), "Unknown title"),
                        artist = clean(c.getString(iArtist), "Unknown artist"),
                        album = clean(c.getString(iAlbum), "Unknown album"),
                        albumId = c.getLong(iAlbumId),
                        durationMs = c.getLong(iDur),
                        dateAdded = c.getLong(iDate),
                        year = c.getInt(iYear),
                        size = c.getLong(iSize),
                        trackNo = c.getInt(iTrack),
                        path = c.getString(iData) ?: ""
                    )
                )
            }
        }
        return out
    }
}

object ArtLoader {
    private val cache = LruCache<String, Bitmap>(80)

    suspend fun load(ctx: Context, t: Track, px: Int): Bitmap? = withContext(Dispatchers.IO) {
        val key = (if (t.albumId > 0) "a${t.albumId}" else "t${t.id}") + ":$px"
        cache.get(key)?.let { return@withContext it }
        val bmp: Bitmap? = try {
            if (Build.VERSION.SDK_INT >= 29) {
                ctx.contentResolver.loadThumbnail(t.uri, Size(px, px), null)
            } else {
                val art = ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), t.albumId)
                ctx.contentResolver.openInputStream(art)?.use { BitmapFactory.decodeStream(it) }
            }
        } catch (e: Exception) {
            null
        }
        if (bmp != null) cache.put(key, bmp)
        bmp
    }
}
