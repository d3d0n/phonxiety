package com.phonxiety.bridge.designsystem

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow

/**
 * A caption in the brand's caption face: the sans label style at 12 sp with normal tracking. The
 * text is drawn as given, in sentence case, so a translation keeps its own casing and accessibility
 * reads exactly what is on screen.
 */
@Composable
fun Caption(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip
) {
    Text(
        text = text,
        modifier = modifier,
        style = LocalPhonxietyType.current.caption,
        color = color,
        maxLines = maxLines,
        overflow = overflow
    )
}
