package com.phonxiety.bridge.feature.lab.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import com.phonxiety.bridge.designsystem.LocalPhonxietyType
import com.phonxiety.bridge.designsystem.component.RadioRow
import com.phonxiety.bridge.designsystem.component.STACK_AT_FONT_SCALE
import com.phonxiety.bridge.designsystem.component.StatusLabel
import com.phonxiety.bridge.designsystem.component.StatusTone
import com.phonxiety.bridge.feature.lab.R

/** How many lines a captured block shows before it offers the rest. */
internal const val PREVIEW_LINES = 12
internal const val MAX_PREVIEW_LINES = 500

/** The code face token: a captured value never picks a font family of its own. */
@Composable
internal fun codeStyle(): TextStyle = LocalPhonxietyType.current.code(MaterialTheme.typography.bodySmall)

/** Chips and buttons wrap instead of scrolling: a clipped label reads as a broken control, not as content. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WrapRow(content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        content = content
    )
}

@Composable
internal fun SelectedCheck(selected: Boolean) {
    if (selected) {
        Icon(
            imageVector = Icons.Filled.Check,
            contentDescription = null,
            modifier = Modifier.size(FilterChipDefaults.IconSize)
        )
    }
}

/**
 * A choice of two or three short options under a small label: one segmented row at normal text.
 * From [STACK_AT_FONT_SCALE] a segment would break its word over two lines, so the same options
 * become a list of radio rows instead.
 */
@Composable
internal fun <T> SegmentedChoice(
    label: String,
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    optionLabel: @Composable (T) -> String
) {
    val stacked = LocalDensity.current.fontScale >= STACK_AT_FONT_SCALE
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (stacked) {
            Column(modifier = Modifier.selectableGroup()) {
                options.forEach { option ->
                    RadioRow(
                        label = optionLabel(option),
                        selected = option == selected,
                        onClick = { onSelect(option) }
                    )
                }
            }
        } else {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                options.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = option == selected,
                        onClick = { onSelect(option) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                        label = { Text(optionLabel(option)) }
                    )
                }
            }
        }
    }
}

/**
 * A slider under its name, with the current value at the end of the name's line in the data face.
 * The slider itself carries the name and the value for TalkBack, so it moves one step at a time
 * without dragging. From [STACK_AT_FONT_SCALE] the value drops under the name.
 */
@Composable
internal fun LabeledSlider(
    name: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    enabled: Boolean = true
) {
    val stacked = LocalDensity.current.fontScale >= STACK_AT_FONT_SCALE
    val nameStyle = MaterialTheme.typography.bodyMedium
    val valueStyle = LocalPhonxietyType.current.code(MaterialTheme.typography.bodyMedium, tabular = true)
    val variant = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier = Modifier.fillMaxWidth()) {
        if (stacked) {
            Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                Text(text = name, style = nameStyle)
                Text(text = valueText, style = valueStyle, color = variant)
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = name, style = nameStyle, modifier = Modifier.weight(1f))
                Text(text = valueText, style = valueStyle, color = variant, modifier = Modifier.padding(start = 16.dp))
            }
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = name
                    stateDescription = valueText
                }
        )
    }
}

/**
 * The one row shape every measured result takes: what was measured as the headline, its numbers
 * on the supporting line, its verdict at the end. From [STACK_AT_FONT_SCALE] the verdict drops
 * under the text so neither squeezes the other.
 */
@Composable
internal fun ResultRow(
    headline: String,
    supporting: AnnotatedString?,
    status: String,
    tone: StatusTone,
    modifier: Modifier = Modifier
) {
    val stacked = LocalDensity.current.fontScale >= STACK_AT_FONT_SCALE
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .semantics(mergeDescendants = true) {}
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = headline, style = MaterialTheme.typography.bodyLarge)
            if (supporting != null) {
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (stacked) {
                StatusLabel(text = status, tone = tone, modifier = Modifier.padding(top = 4.dp))
            }
        }
        if (!stacked) {
            StatusLabel(text = status, tone = tone)
        }
    }
}

/**
 * [text] with each of [values], found in order, set in the data face with tabular figures; the
 * words around them stay in the sans.
 */
@Composable
internal fun monoValues(text: String, vararg values: String): AnnotatedString {
    val type = LocalPhonxietyType.current
    val span = SpanStyle(fontFamily = type.codeFamily, fontFeatureSettings = type.tabularFigures)
    return buildAnnotatedString {
        append(text)
        var from = 0
        values.forEach { value ->
            val start = text.indexOf(value, from)
            if (value.isNotEmpty() && start >= 0) {
                addStyle(span, start, start + value.length)
                from = start + value.length
            }
        }
    }
}

/**
 * A monospace block with a disclosure instead of its own scroll box: a nested scroll swallows the
 * page's drag, and the page is what a reader needs to move.
 */
@Composable
internal fun PreviewText(
    lines: List<String>,
    expanded: Boolean,
    more: Boolean,
    onToggle: () -> Unit
) {
    Text(
        text = lines.joinToString("\n"),
        style = codeStyle()
    )
    if (more) {
        TextButton(onClick = onToggle) {
            Text(stringResource(if (expanded) R.string.lab_show_less else R.string.lab_show_all))
        }
    }
}
