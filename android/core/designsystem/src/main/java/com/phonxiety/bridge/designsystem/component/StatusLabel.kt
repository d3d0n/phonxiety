package com.phonxiety.bridge.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.phonxiety.bridge.designsystem.LocalStatusColors

/**
 * A state in a row: a small dot in the tone's indicator colour and the word in the tone's text
 * colour, with no container. This is how every state reads except a call in progress, which keeps
 * its [StatusPill].
 *
 * The visible text is the whole accessible name: the tone is a colour, not something to announce.
 */
@Composable
fun StatusLabel(text: String, tone: StatusTone, modifier: Modifier = Modifier) {
    val colors = LocalStatusColors.current
    val (dot: Color, content: Color) = when (tone) {
        StatusTone.POSITIVE -> colors.positiveIndicator to colors.positive.content
        StatusTone.WARNING -> colors.warning.content to colors.warning.content
        StatusTone.NEGATIVE -> colors.negativeIndicator to colors.negative.content
        StatusTone.NEUTRAL -> colors.neutralIndicator to MaterialTheme.colorScheme.onSurfaceVariant
        StatusTone.ACCENT -> colors.accent.content to colors.accent.content
    }
    Row(
        modifier = modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(dot, CircleShape)
        )
        Spacer(Modifier.width(6.dp))
        Text(text = text, style = MaterialTheme.typography.labelLarge, color = content)
    }
}
