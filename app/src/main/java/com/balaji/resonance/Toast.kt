package com.balaji.resonance

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** App-wide translucent bottom toast (success / error). */
object Toasts {
    var msg by mutableStateOf<String?>(null)
    var error by mutableStateOf(false)

    fun show(m: String, isError: Boolean = false) {
        error = isError
        msg = m
    }
}

@Composable
fun ToastHost() {
    val m = Toasts.msg
    val holder = remember { arrayOf("") }
    if (m != null) holder[0] = m
    LaunchedEffect(m) {
        if (m != null) {
            delay(2600)
            if (Toasts.msg == m) Toasts.msg = null
        }
    }
    Box(
        Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 92.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = m != null,
            enter = fadeIn(tween(220)) + slideInVertically(tween(280)) { it / 2 },
            exit = fadeOut(tween(220)) + slideOutVertically(tween(220)) { it / 2 }
        ) {
            val shape = RoundedCornerShape(50)
            Row(
                Modifier.clip(shape).background(Color(0xD0151926)).border(1.dp, Color(0x33FFFFFF), shape)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (Toasts.error) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle, null,
                    tint = if (Toasts.error) Color(0xFFFF6B6B) else Pal.Accent, modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(holder[0], color = Pal.Text, fontSize = 14.sp)
            }
        }
    }
}
