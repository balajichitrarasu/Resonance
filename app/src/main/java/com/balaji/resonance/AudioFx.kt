package com.balaji.resonance

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** System equalizer + bass boost + loudness gain attached to the music player's audio session. */
object AudioFx {
    private var eq: Equalizer? = null
    private var bass: BassBoost? = null
    private var loud: LoudnessEnhancer? = null

    var available by mutableStateOf(false)
        private set
    var enabled by mutableStateOf(false)
        private set
    var minLevel by mutableIntStateOf(-1500)
        private set
    var maxLevel by mutableIntStateOf(1500)
        private set
    var freqs by mutableStateOf<List<Int>>(emptyList())
        private set
    var presets by mutableStateOf<List<String>>(emptyList())
        private set
    val levels = mutableStateListOf<Int>()
    var bassSupported by mutableStateOf(false)
        private set
    var bassStrength by mutableIntStateOf(0)
        private set
    var loudGain by mutableIntStateOf(0)
        private set

    fun attach(session: Int) {
        release()
        if (session <= 0) return
        try {
            val e = Equalizer(0, session)
            eq = e
            val n = e.numberOfBands.toInt()
            val r = e.bandLevelRange
            minLevel = r[0].toInt()
            maxLevel = r[1].toInt()
            freqs = (0 until n).map { e.getCenterFreq(it.toShort()) / 1000 }
            presets = (0 until e.numberOfPresets.toInt()).map { e.getPresetName(it.toShort()) }
            val saved = Store.eqLevels
            levels.clear()
            for (i in 0 until n) levels.add((saved.getOrNull(i) ?: 0).coerceIn(minLevel, maxLevel))
            enabled = Store.eqEnabled
            e.setEnabled(enabled)
            levels.forEachIndexed { i, v -> e.setBandLevel(i.toShort(), v.toShort()) }
            available = true
        } catch (ex: Exception) {
            eq = null
            available = false
        }
        try {
            val b = BassBoost(0, session)
            bass = b
            bassSupported = b.strengthSupported
            bassStrength = Store.bassStrength
            if (bassSupported) b.setStrength(bassStrength.toShort())
            b.setEnabled(bassStrength > 0)
        } catch (ex: Exception) {
            bass = null
            bassSupported = false
        }
        try {
            val l = LoudnessEnhancer(session)
            loud = l
            loudGain = Store.loudGain
            l.setTargetGain(loudGain)
            l.setEnabled(loudGain > 0)
        } catch (ex: Exception) {
            loud = null
        }
    }

    fun release() {
        runCatching { eq?.release() }
        runCatching { bass?.release() }
        runCatching { loud?.release() }
        eq = null; bass = null; loud = null
        available = false
    }

    fun enable(v: Boolean) {
        enabled = v
        Store.eqEnabled = v
        runCatching { eq?.setEnabled(v) }
    }

    fun setBand(i: Int, v: Int) {
        if (i !in levels.indices) return
        levels[i] = v
        runCatching { eq?.setBandLevel(i.toShort(), v.toShort()) }
        Store.eqLevels = levels.toList()
    }

    fun usePreset(index: Int) {
        val e = eq ?: return
        runCatching {
            e.usePreset(index.toShort())
            for (i in levels.indices) levels[i] = e.getBandLevel(i.toShort()).toInt()
            Store.eqLevels = levels.toList()
        }
    }

    fun reset() {
        for (i in levels.indices) setBand(i, 0)
        setBass(0)
        setLoud(0)
    }

    fun setBass(v: Int) {
        bassStrength = v
        Store.bassStrength = v
        runCatching {
            bass?.let {
                if (it.strengthSupported) it.setStrength(v.toShort())
                it.setEnabled(v > 0)
            }
        }
    }

    fun setLoud(v: Int) {
        loudGain = v
        Store.loudGain = v
        runCatching {
            loud?.let {
                it.setTargetGain(v)
                it.setEnabled(v > 0)
            }
        }
    }
}
