package com.balaji.resonance

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** Tiny persistence layer on top of SharedPreferences. Everything stays on-device. */
object Store {
    private lateinit var sp: SharedPreferences

    fun init(ctx: Context) {
        if (!::sp.isInitialized) {
            sp = ctx.applicationContext.getSharedPreferences("resonance", Context.MODE_PRIVATE)
        }
    }

    // ---- simple settings
    var startMode: String
        get() = sp.getString("start", "") ?: ""
        set(v) { sp.edit().putString("start", v).apply() }

    var accentIdx: Int
        get() = sp.getInt("accent", 0)
        set(v) { sp.edit().putInt("accent", v).apply() }

    var minAudioSec: Int
        get() = sp.getInt("min_audio_sec", 15)
        set(v) { sp.edit().putInt("min_audio_sec", v).apply() }

    var skipSilence: Boolean
        get() = sp.getBoolean("skip_silence", false)
        set(v) { sp.edit().putBoolean("skip_silence", v).apply() }

    var audioSort: String
        get() = sp.getString("a_sort", "TITLE") ?: "TITLE"
        set(v) { sp.edit().putString("a_sort", v).apply() }

    var audioAsc: Boolean
        get() = sp.getBoolean("a_asc", true)
        set(v) { sp.edit().putBoolean("a_asc", v).apply() }

    var videoSort: String
        get() = sp.getString("v_sort", "DATE_ADDED") ?: "DATE_ADDED"
        set(v) { sp.edit().putString("v_sort", v).apply() }

    var videoAsc: Boolean
        get() = sp.getBoolean("v_asc", false)
        set(v) { sp.edit().putBoolean("v_asc", v).apply() }

    // ---- hidden folders ("audio" / "video")
    fun excluded(kind: String): Set<String> = HashSet(sp.getStringSet("ex_$kind", emptySet()) ?: emptySet())
    fun setExcluded(kind: String, s: Set<String>) { sp.edit().putStringSet("ex_$kind", HashSet(s)).apply() }

    // ---- video resume positions
    fun resume(id: Long): Long = sp.getLong("r_$id", 0L)
    fun setResume(id: Long, pos: Long) {
        if (pos <= 0L) sp.edit().remove("r_$id").apply() else sp.edit().putLong("r_$id", pos).apply()
    }
    fun allResume(): Map<Long, Long> {
        val out = HashMap<Long, Long>()
        for ((k, v) in sp.all) {
            if (k.startsWith("r_") && v is Long) k.removePrefix("r_").toLongOrNull()?.let { out[it] = v }
        }
        return out
    }

    // ---- equalizer
    var eqEnabled: Boolean
        get() = sp.getBoolean("eq_on", false)
        set(v) { sp.edit().putBoolean("eq_on", v).apply() }
    var eqLevels: List<Int>
        get() = (sp.getString("eq_levels", "") ?: "").split(',').mapNotNull { it.toIntOrNull() }
        set(v) { sp.edit().putString("eq_levels", v.joinToString(",")).apply() }
    var bassStrength: Int
        get() = sp.getInt("bass", 0)
        set(v) { sp.edit().putInt("bass", v).apply() }
    var loudGain: Int
        get() = sp.getInt("loud", 0)
        set(v) { sp.edit().putInt("loud", v).apply() }

    // ---- id lists (favorites, recents)
    fun getLongs(key: String): List<Long> =
        (sp.getString(key, "") ?: "").split(',').mapNotNull { it.toLongOrNull() }
    fun putLongs(key: String, v: Collection<Long>) { sp.edit().putString(key, v.joinToString(",")).apply() }

    // ---- play counts
    fun loadCounts(): Map<Long, Int> {
        val out = HashMap<Long, Int>()
        (sp.getString("counts", "") ?: "").split(';').forEach {
            val p = it.split(':')
            if (p.size == 2) {
                val id = p[0].toLongOrNull()
                val n = p[1].toIntOrNull()
                if (id != null && n != null) out[id] = n
            }
        }
        return out
    }
    fun saveCounts(m: Map<Long, Int>) {
        sp.edit().putString("counts", m.entries.joinToString(";") { "${it.key}:${it.value}" }).apply()
    }

    // ---- playlists
    fun loadPlaylists(): List<Playlist> {
        val raw = sp.getString("playlists", "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val ids = o.getJSONArray("ids")
                Playlist(o.getString("name"), (0 until ids.length()).map { ids.getLong(it) })
            }
        } catch (e: Exception) {
            emptyList()
        }
    }
    fun savePlaylists(list: List<Playlist>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(JSONObject().put("name", p.name).put("ids", JSONArray(p.ids)))
        }
        sp.edit().putString("playlists", arr.toString()).apply()
    }
}
