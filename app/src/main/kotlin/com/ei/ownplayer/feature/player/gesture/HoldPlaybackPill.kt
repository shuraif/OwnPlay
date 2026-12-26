package com.ei.ownplayer.feature.player.gesture

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ei.ownplayer.R
import com.ei.ownplayer.ui.theme.Accent
import com.ei.ownplayer.ui.theme.OnBlack
import com.ei.ownplayer.ui.theme.Surface1
import com.ei.ownplayer.ui.theme.TabularNumbers
import java.util.Locale

@Composable
fun HoldPlaybackPill(
    direction: PlaybackDirection,
    speed: Float,
    modifier: Modifier = Modifier,
) {
    val speedOptions = HOLD_PLAYBACK_SPEEDS
    val speedText = speed.toSpeedText()
    val directionLabel = stringResource(
        if (direction == PlaybackDirection.REWIND) R.string.player_hold_rewinding else R.string.player_hold_fast_forwarding,
        speedText,
    )
    AnimatedVisibility(visible = true, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(40.dp))
                .background(Surface1.copy(alpha = 0.92f))
                .widthIn(max = 800.dp)
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .semantics { contentDescription = directionLabel },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                speedOptions.forEach { option ->
                    val selected = option == speed
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.player_hold_speed_option, option.toSpeedText()),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (selected) Accent else OnBlack,
                        )
                        Box(
                            Modifier
                                .size(6.dp)
                                .background(if (selected) Accent else OnBlack.copy(alpha = 0.35f), CircleShape),
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (direction == PlaybackDirection.REWIND) Icons.Filled.FastRewind else Icons.Filled.FastForward,
                    contentDescription = null,
                    tint = OnBlack,
                    modifier = Modifier.size(20.dp),
                )
                Text(directionLabel, style = TabularNumbers, color = OnBlack)
            }
        }
    }
}

private fun Float.toSpeedText(): String = if (this % 1f == 0f) {
    toInt().toString()
} else {
    String.format(Locale.getDefault(), "%.1f", this)
}
