package com.bysnstudio.versealarm.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

const val HOLD_MS = 10_000L

/**
 * Stops the alarm without finishing. Hold for 10 seconds, or with TalkBack and other accessibility services, which can't hold,
 * activate it like a normal button and confirm.
 */
@Composable
fun HoldToStop(onStop: () -> Unit, modifier: Modifier = Modifier) {
    var held by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var confirm by remember { mutableStateOf(false) }
    val stop by rememberUpdatedState(onStop)

    LaunchedEffect(held) {
        progress = 0f
        if (!held) return@LaunchedEffect
        val start = withFrameMillis { it }
        while (progress < 1f) progress = withFrameMillis { (it - start).toFloat() / HOLD_MS }
        stop()
    }

    if (confirm) return Column(modifier, Arrangement.spacedBy(8.dp)) {
        Text("Stop without finishing the verse?", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuietButton("Keep ringing", Modifier.weight(1f)) { confirm = false }
            QuietButton("Stop", Modifier.weight(1f), onStop)
        }
    }

    val fill = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(
        modifier.fillMaxWidth().heightIn(min = 56.dp).clip(MaterialTheme.shapes.medium)
            .drawBehind { drawRect(fill, size = Size(size.width * progress.coerceAtMost(1f), size.height)) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    held = true
                    waitForUpOrCancellation()
                    held = false
                }
            }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick("stop without finishing") { confirm = true; true }
            }.padding(horizontal = 12.dp),
        Alignment.Center,
    ) {
        val left = ceil((1 - progress) * HOLD_MS / 1000).toInt()
        Text(
            if (held) "Keep holding, $left" else "Hold 10 s to stop",
            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
    }
}
