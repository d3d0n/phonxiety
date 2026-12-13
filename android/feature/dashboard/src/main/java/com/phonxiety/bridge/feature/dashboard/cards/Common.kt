package com.phonxiety.bridge.feature.dashboard.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.phonxiety.bridge.designsystem.LocalPhonxietyType
import com.phonxiety.bridge.designsystem.LocalStatusColors
import com.phonxiety.bridge.designsystem.component.STACK_AT_FONT_SCALE
import com.phonxiety.bridge.designsystem.component.StatTone
import com.phonxiety.bridge.designsystem.component.StatusTone
import com.phonxiety.bridge.model.CallPhase
import com.phonxiety.bridge.model.CallState
import java.util.concurrent.TimeUnit

/** Unit symbols are not translated; they are joined to the value with a no-break space. */
internal const val UNIT_MILLISECONDS = "ms"
internal const val UNIT_KILOBITS = "kbit/s"

/** A missing measurement is a dash, never a fabricated zero. */
internal const val MISSING_VALUE = "—"

/** Joins the facts of one line, the way the status header and a row's second line read them. */
private const val LINE_SEPARATOR = " · "

/** A value and its unit, joined so the unit never wraps away from the number. */
internal fun withUnit(value: Any, unit: String): String = "$value\u00A0$unit"

/**
 * One fact of a joined line. [mono] puts a number or an identifier in the code face with tabular
 * figures; [label] is a word in the sans face before it ("Connected at 14:02"); [tone] colours the
 * fact only when it is not the normal state.
 */
internal data class LinePart(
    val text: String,
    val mono: Boolean = false,
    val label: String? = null,
    val tone: StatTone = StatTone.NEUTRAL
)

/** The facts joined with a middle dot: words in the sans face, numbers in the code face. */
@Composable
internal fun joinLine(parts: List<LinePart>): AnnotatedString {
    val type = LocalPhonxietyType.current
    val colors = parts.map { it.tone.textColor() }
    return buildAnnotatedString {
        parts.forEachIndexed { index, part ->
            if (index > 0) append(LINE_SEPARATOR)
            part.label?.let {
                append(it)
                append('\u00A0')
            }
            val style = if (part.mono) {
                SpanStyle(fontFamily = type.codeFamily, fontFeatureSettings = type.tabularFigures, color = colors[index])
            } else {
                SpanStyle(color = colors[index])
            }
            withStyle(style) { append(part.text) }
        }
    }
}

/** A single value in the code face. */
@Composable
internal fun monoText(text: String): AnnotatedString = joinLine(listOf(LinePart(text, mono = true)))

/** The colour of a value that is not normal; the normal state keeps the surrounding colour. */
@Composable
internal fun StatTone.textColor(): Color {
    val status = LocalStatusColors.current
    return when (this) {
        StatTone.NEUTRAL -> Color.Unspecified
        StatTone.POSITIVE -> status.positive.content
        StatTone.WARNING -> status.warning.content
        StatTone.NEGATIVE -> status.negative.content
    }
}

/** The dot of a state, in the same colours [com.phonxiety.bridge.designsystem.component.StatusLabel] uses. */
@Composable
internal fun ToneDot(tone: StatusTone, modifier: Modifier = Modifier, size: Dp = 8.dp) {
    val status = LocalStatusColors.current
    val color = when (tone) {
        StatusTone.POSITIVE -> status.positiveIndicator
        StatusTone.WARNING -> status.warning.content
        StatusTone.NEGATIVE -> status.negativeIndicator
        StatusTone.NEUTRAL -> status.neutralIndicator
        StatusTone.ACCENT -> status.accent.content
    }
    Box(
        modifier = modifier
            .size(size)
            .background(color, CircleShape)
    )
}

/**
 * A row of a flat section with a value at its end, laid out like the designsystem's `ListRow`
 * but able to colour the value when it is not normal, which `ListRow` cannot. The row is one
 * accessible node. At [STACK_AT_FONT_SCALE] and above the value drops under the label.
 */
@Composable
internal fun ValueRow(
    label: String,
    value: AnnotatedString,
    modifier: Modifier = Modifier,
    supporting: AnnotatedString? = null,
    tone: StatTone = StatTone.NEUTRAL
) {
    val stacked = LocalDensity.current.fontScale >= STACK_AT_FONT_SCALE
    val variant = MaterialTheme.colorScheme.onSurfaceVariant
    val valueColor = tone.textColor().takeIf { it != Color.Unspecified } ?: variant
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
            Text(text = label, style = MaterialTheme.typography.bodyLarge)
            if (supporting != null) {
                Text(text = supporting, style = MaterialTheme.typography.bodyMedium, color = variant)
            }
            if (stacked) {
                Text(text = value, style = MaterialTheme.typography.bodyMedium, color = valueColor)
            }
        }
        if (!stacked) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = valueColor,
                textAlign = TextAlign.End
            )
        }
    }
}

/** [ValueRow] for a plain value: [mono] for numbers and identifiers. */
@Composable
internal fun ValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    mono: Boolean = false,
    supporting: String? = null,
    tone: StatTone = StatTone.NEUTRAL
) {
    ValueRow(
        label = label,
        value = if (mono) monoText(value) else AnnotatedString(value),
        modifier = modifier,
        supporting = supporting?.let { AnnotatedString(it) },
        tone = tone
    )
}

/** An ended call stays on Home for review; only a call still in progress counts as live. */
internal fun CallState?.isLive(): Boolean = this != null && phase != CallPhase.ENDED

internal fun CallState?.takeIfLive(): CallState? = takeIf { it.isLive() }

internal fun secondsBetween(fromEpochMs: Long, toEpochMs: Long): Long = TimeUnit.MILLISECONDS.toSeconds((toEpochMs - fromEpochMs).coerceAtLeast(0))
