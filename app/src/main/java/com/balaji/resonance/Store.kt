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

    var masterVolume: Float
        get() = sp.getFloat("vol", 1f)
        set(v) { sp.edit().putFloat("vol", v).apply() }
    var volumeCap: Float
        get() = sp.getFloat("vol_cap", 1f)
        set(v) { sp.edit().putFloat("vol_cap", v).apply() }
    var autoHeadroom: Boolean
        get() = sp.getBoolean("headroom", true)
        set(v) { sp.edit().putBoolean("headroom", v).apply() }
    var hiRes: Boolean
        get() = sp.getBoolean("hires", false)
        set(v) { sp.edit().putBoolean("hires", v).apply() }
    var amoled: Boolean
        get() = sp.getBoolean("amoled", false)
        set(v) { sp.edit().putBoolean("amoled", v).apply() }

    var mpPlay: Int
        get() = sp.getInt("mp_play", 0)
        set(v) { sp.edit().putInt("mp_play", v).apply() }
    var mpCtrl: Int
        get() = sp.getInt("mp_ctrl", 1)
        set(v) { sp.edit().putInt("mp_ctrl", v).apply() }
    var mpSeek: Int
        get() = sp.getInt("mp_seek", 0)
        set(v) { sp.edit().putInt("mp_seek", v).apply() }
    var mpArt: Int
        get() = sp.getInt("mp_art", 0)
        set(v) { sp.edit().putInt("mp_art", v).apply() }
    var mpBg: Int
        get() = sp.getInt("mp_bg", 0)
        set(v) { sp.edit().putInt("mp_bg", v).apply() }
    var mpTech: Boolean
        get() = sp.getBoolean("mp_tech", true)
        set(v) { sp.edit().putBoolean("mp_tech", v).apply() }

    var restoreQueue: Boolean
        get() = sp.getBoolean("restore_q", true)
        set(v) { sp.edit().putBoolean("restore_q", v).apply() }
    var haptics: Boolean
        get() = sp.getBoolean("haptics", true)
        set(v) { sp.edit().putBoolean("haptics", v).apply() }
    var sessId: Long
        get() = sp.getLong("sess_id", 0L)
        set(v) { sp.edit().putLong("sess_id", v).apply() }
    var sessPos: Long
        get() = sp.getLong("sess_pos", 0L)
        set(v) { sp.edit().putLong("sess_pos", v).apply() }

    var royalIdx: Int
        get() = sp.getInt("royal", -1)
        set(v) { sp.edit().putInt("royal", v).apply() }
    var vcBits: Int
        get() = sp.getInt("vc_bits", VC.ALL)
        set(v) { sp.edit().putInt("vc_bits", v).apply() }
    var mcBits: Int
        get() = sp.getInt("mc_bits", MC.ALL)
        set(v) { sp.edit().putInt("mc_bits", v).apply() }
    var gestDouble: Boolean
        get() = sp.getBoolean("g_double", true)
        set(v) { sp.edit().putBoolean("g_double", v).apply() }
    var gestBright: Boolean
        get() = sp.getBoolean("g_bright", true)
        set(v) { sp.edit().putBoolean("g_bright", v).apply() }
    var gestVolume: Boolean
        get() = sp.getBoolean("g_volume", true)
        set(v) { sp.edit().putBoolean("g_volume", v).apply() }
    var gestSeek: Boolean
        get() = sp.getBoolean("g_seek", true)
        set(v) { sp.edit().putBoolean("g_seek", v).apply() }
    var gestHold: Boolean
        get() = sp.getBoolean("g_hold", true)
        set(v) { sp.edit().putBoolean("g_hold", v).apply() }
    var resumeMode: Int
        get() = sp.getInt("resume_mode", 0)
        set(v) { sp.edit().putInt("resume_mode", v).apply() }
    var defaultSpeed: Float
        get() = sp.getFloat("def_speed", 1f)
        set(v) { sp.edit().putFloat("def_speed", v).apply() }
    var videoOrientation: Int
        get() = sp.getInt("vid_orient", 0)
        set(v) { sp.edit().putInt("vid_orient", v).apply() }
    var prefAudioLang: String
        get() = sp.getString("pref_audio", "") ?: ""
        set(v) { sp.edit().putString("pref_audio", v).apply() }
    var prefSubLang: String
        get() = sp.getString("pref_sub", "") ?: ""
        set(v) { sp.edit().putString("pref_sub", v).apply() }
    var subsDefault: Boolean
        get() = sp.getBoolean("subs_default", true)
        set(v) { sp.edit().putBoolean("subs_default", v).apply() }
    var subSize: Int
        get() = sp.getInt("sub_size", 1)
        set(v) { sp.edit().putInt("sub_size", v).apply() }
    var subColor: Int
        get() = sp.getInt("sub_color", 0)
        set(v) { sp.edit().putInt("sub_color", v).apply() }
    var subBg: Int
        get() = sp.getInt("sub_bg", 1)
        set(v) { sp.edit().putInt("sub_bg", v).apply() }
    var animations: Boolean
        get() = sp.getBoolean("animations", true)
        set(v) { sp.edit().putBoolean("animations", v).apply() }

    fun clearVideoPlayed() {
        val e = sp.edit()
        for (k in sp.all.keys) if (k.startsWith("vp_")) e.remove(k)
        e.apply()
    }

    /** Resets look & behaviour settings only. Playlists, favourites, history, resume points and the private folder are kept. */
    fun resetSettings() {
        val keep = setOf("playlists", "fav", "vfav", "recent", "counts", "custom", "sess_q", "sess_id", "sess_pos") +
            sp.all.keys.filter { it.startsWith("r_") || it.startsWith("vp_") || it.startsWith("vault") || it.startsWith("ex_") }
        val e = sp.edit()
        for (k in sp.all.keys) if (k !in keep) e.remove(k)
        e.apply()
    }

    var themeIdx: Int
        get() = sp.getInt("theme", 0)
        set(v) { sp.edit().putInt("theme", v).apply() }
    var layoutMode: Int
        get() = sp.getInt("layout", 0)
        set(v) { sp.edit().putInt("layout", v).apply() }
    var tileSize: Int
        get() = sp.getInt("tile", 1)
        set(v) { sp.edit().putInt("tile", v).apply() }
    var cornerRadius: Int
        get() = sp.getInt("radius", 16)
        set(v) { sp.edit().putInt("radius", v).apply() }
    var tileGap: Int
        get() = sp.getInt("gap", 8)
        set(v) { sp.edit().putInt("gap", v).apply() }
    var tileStyle: Int
        get() = sp.getInt("tile_style", 0)
        set(v) { sp.edit().putInt("tile_style", v).apply() }
    var seekStep: Int
        get() = sp.getInt("seek_step", 10)
        set(v) { sp.edit().putInt("seek_step", v).apply() }
    var hideDelay: Int
        get() = sp.getInt("hide_delay", 3)
        set(v) { sp.edit().putInt("hide_delay", v).apply() }
    var aspectMode: Int
        get() = sp.getInt("aspect", 0)
        set(v) { sp.edit().putInt("aspect", v).apply() }
    var lastStartMs: Long
        get() = sp.getLong("last_start_ms", 0L)
        set(v) { sp.edit().putLong("last_start_ms", v).apply() }

    // ---- visualizer
    var vizStyle: Int
        get() = sp.getInt("viz_style", 0)
        set(v) { sp.edit().putInt("viz_style", v).apply() }
    var vizColor: Int
        get() = sp.getInt("viz_color", 0)
        set(v) { sp.edit().putInt("viz_color", v).apply() }
    var vizBg: Int
        get() = sp.getInt("viz_bg", 0)
        set(v) { sp.edit().putInt("viz_bg", v).apply() }
    var vizSens: Float
        get() = sp.getFloat("viz_sens", 1f)
        set(v) { sp.edit().putFloat("viz_sens", v).apply() }
    var vizIntensity: Float
        get() = sp.getFloat("viz_int", 1f)
        set(v) { sp.edit().putFloat("viz_int", v).apply() }
    var vizSpeed: Float
        get() = sp.getFloat("viz_speed", 0.5f)
        set(v) { sp.edit().putFloat("viz_speed", v).apply() }

    // ---- private folder
    var vaultMethod: String
        get() = sp.getString("vault_method", "") ?: ""
        set(v) { sp.edit().putString("vault_method", v).apply() }
    var vaultHash: String
        get() = sp.getString("vault_hash", "") ?: ""
        set(v) { sp.edit().putString("vault_hash", v).apply() }
    var vaultSalt: String
        get() = sp.getString("vault_salt", "") ?: ""
        set(v) { sp.edit().putString("vault_salt", v).apply() }
    var vaultBio: Boolean
        get() = sp.getBoolean("vault_bio", false)
        set(v) { sp.edit().putBoolean("vault_bio", v).apply() }
    var vaultFails: Int
        get() = sp.getInt("vault_fails", 0)
        set(v) { sp.edit().putInt("vault_fails", v).apply() }
    var vaultLockUntil: Long
        get() = sp.getLong("vault_lock_until", 0L)
        set(v) { sp.edit().putLong("vault_lock_until", v).apply() }
    fun vaultIds(kind: String): Set<Long> = getLongs("vault_$kind").toSet()
    fun setVaultIds(kind: String, s: Set<Long>) { putLongs("vault_$kind", s) }

    // ---- video last-played timestamps
    fun setVideoPlayed(id: Long, t: Long) { sp.edit().putLong("vp_$id", t).apply() }
    fun allVideoPlayed(): Map<Long, Long> {
        val out = HashMap<Long, Long>()
        for ((k, v) in sp.all) {
            if (k.startsWith("vp_") && v is Long) k.removePrefix("vp_").toLongOrNull()?.let { out[it] = v }
        }
        return out
    }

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
