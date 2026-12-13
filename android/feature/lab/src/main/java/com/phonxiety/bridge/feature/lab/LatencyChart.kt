package com.phonxiety.bridge.feature.lab

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.phonxiety.bridge.designsystem.LocalPhonxietyType

/**
 * The p95 of recent runs, oldest to newest, so a trend is visible without reading a table. The
 * line ends at the newest value, written out with its unit, so the chart reads without an axis.
 */
@Composable
fun RttHistoryChart(p95Values: List<Long>, modifier: Modifier = Modifier) {
    if (p95Values.size < 2) return
    val line = MaterialTheme.colorScheme.tertiary
    val worn = MaterialTheme.colorScheme.error
    val grid = MaterialTheme.colorScheme.outlineVariant
    val newest = p95Values.last()
    val newestWorn = newest > THRESHOLD_MS
    val top = maxOf(p95Values.max().toFloat(), THRESHOLD_MS)
    val description = stringResource(R.string.lab_history_chart_description, millisText(newest))
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(56.dp)
        ) {
            val dot = 3.dp.toPx()
            val usable = size.height - 4.dp.toPx()
            val right = size.width - dot
            val step = right / (p95Values.size - 1)
            drawLine(grid, Offset(0f, usable), Offset(size.width, usable), strokeWidth = 1.dp.toPx())
            val path = Path()
            p95Values.forEachIndexed { index, value ->
                val x = index * step
                val y = usable * (1f - (value.toFloat() / top).coerceIn(0f, 1f))
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = line, style = Stroke(width = 2.dp.toPx()))
            val lastY = usable * (1f - (newest.toFloat() / top).coerceIn(0f, 1f))
            drawCircle(
                color = if (newestWorn) worn else line,
                radius = dot,
                center = Offset(right, lastY)
            )
        }
        Text(
            text = monoMillis(newest),
            style = LocalPhonxietyType.current.code(MaterialTheme.typography.bodyMedium, tabular = true),
            color = if (newestWorn) worn else MaterialTheme.colorScheme.onSurface
        )
    }
}

/** A conversation is comfortable below this p95; above it the chart marks the newest run in error colour. */
const val THRESHOLD_MS = 400f
