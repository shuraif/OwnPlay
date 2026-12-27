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
    compact: Boolean,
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
                .clip(RoundedCornerShape(if (compact) 18.dp else 28.dp))
                .background(Surface1.copy(alpha = 0.92f))
                .padding(
                    horizontal = if (compact) 8.dp else 14.dp,
                    vertical = if (compact) 6.dp else 12.dp,
                )
                .semantics { contentDescription = directionLabel },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                speedOptions.forEach { option ->
                    val selected = option == speed
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.player_hold_speed_option, option.toSpeedText()),
                            style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                            color = if (selected) Accent else OnBlack,
                        )
                        Box(
                            Modifier
                                .size(if (compact) 4.dp else 6.dp)
                                .background(if (selected) Accent else OnBlack.copy(alpha = 0.35f), CircleShape),
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (direction == PlaybackDirection.REWIND) Icons.Filled.FastRewind else Icons.Filled.FastForward,
                    contentDescription = null,
                    tint = OnBlack,
                    modifier = Modifier.size(if (compact) 16.dp else 20.dp),
                )
                Text(
                    directionLabel,
                    style = if (compact) MaterialTheme.typography.labelMedium else TabularNumbers,
                    color = OnBlack,
                )
            }
        }
    }
}

private fun Float.toSpeedText(): String = if (this % 1f == 0f) {
    toInt().toString()
} else {
    String.format(Locale.getDefault(), "%.1f", this)
}
