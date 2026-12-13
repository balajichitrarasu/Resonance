package com.balaji.resonance

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.Color

enum class Screen { CHOOSER, AUDIO, VIDEO, SETTINGS, EQ, AUDIO_FOLDERS, VIDEO_FOLDERS, VISUALIZER, VAULT }

object Nav {
    val stack = mutableStateListOf<Screen>()
    val current: Screen get() = stack.lastOrNull() ?: Screen.CHOOSER

    fun go(s: Screen) { stack.add(s) }
    fun back(): Boolean {
        if (stack.size > 1) {
            stack.removeAt(stack.lastIndex)
            return true
        }
        return false
    }
    fun reset(s: Screen) {
        stack.clear()
        stack.add(s)
    }
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Pal.Accent, onPrimary = Color.Black,
            secondary = Pal.Accent2,
            background = Pal.Bg, onBackground = Pal.Text,
            surface = Pal.Surface, onSurface = Pal.Text,
            surfaceVariant = Pal.Surface2, onSurfaceVariant = Pal.Muted
        ),
        content = content
    )
}
