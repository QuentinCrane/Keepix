package com.futureape.kanleme.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.futureape.kanleme.R
import kotlinx.coroutines.delay
import kotlin.math.abs

internal const val VIDEO_SEEK_STEP_MS = 10_000L
internal const val VIDEO_HOLD_SPEED = 2f

internal fun videoDoubleTapSeek(x: Float, width: Float): Long = when {
    x < width / 3f -> -VIDEO_SEEK_STEP_MS
    x > width * 2f / 3f -> VIDEO_SEEK_STEP_MS
    else -> 0L
}

internal fun Player.seekVideoBy(delta: Long): Long {
    val length = duration
    if (length <= 0L || !isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)) return 0L
    val position = currentPosition.coerceIn(0L, length)
    val target = (position + delta).coerceIn(0L, length)
    if (position != target) seekTo(target)
    return target - position
}

internal fun Player.canBoostPlayback(): Boolean = playWhenReady &&
    (playbackState == Player.STATE_READY || playbackState == Player.STATE_BUFFERING) &&
    isCommandAvailable(Player.COMMAND_SET_SPEED_AND_PITCH)

@Stable
internal class VideoSeekFeedback {
    var delta by mutableLongStateOf(0L)
        private set

    fun show(amount: Long) {
        if (amount == 0L) return
        delta = if ((delta > 0L && amount > 0L) || (delta < 0L && amount < 0L)) delta + amount else amount
    }

    fun clear() { delta = 0L }
}

@Composable
internal fun rememberVideoSeekFeedback(key: Any): VideoSeekFeedback {
    val feedback = remember(key) { VideoSeekFeedback() }
    LaunchedEffect(feedback, feedback.delta) {
        if (feedback.delta != 0L) {
            delay(720)
            feedback.clear()
        }
    }
    return feedback
}

@Composable
internal fun BoxScope.VideoGestureFeedback(boosted: Boolean, seekDelta: Long, modifier: Modifier = Modifier) {
    if (boosted) {
        VideoFeedbackPill(
            stringResource(R.string.advanced_gesture_hold_speed),
            Modifier.align(Alignment.TopCenter).then(modifier).padding(top = 16.dp),
            forward = true,
        )
    } else if (seekDelta != 0L) {
        val forward = seekDelta > 0L
        VideoFeedbackPill(
            stringResource(
                if (forward) R.string.advanced_gesture_seek_forward else R.string.advanced_gesture_seek_back,
                ((abs(seekDelta) + 999L) / 1_000L).toInt(),
            ),
            Modifier.align(if (forward) AbsoluteAlignment.CenterRight else AbsoluteAlignment.CenterLeft).then(modifier)
                .padding(horizontal = 18.dp),
            forward = forward,
        )
    }
}

@Composable
private fun VideoFeedbackPill(label: String, modifier: Modifier, forward: Boolean) {
    Surface(
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.76f),
        contentColor = Color.White,
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(if (forward) Icons.Rounded.FastForward else Icons.Rounded.FastRewind, null, Modifier.size(19.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}
