package com.phonxiety.bridge.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.phonxiety.bridge.designsystem.component.RadioRow
import com.phonxiety.bridge.designsystem.component.Section
import java.text.NumberFormat

/** One option of a [RadioGroup]: its value, its label and, when it needs one, its explanation. */
internal data class Choice<T>(val value: T, val label: String, val supporting: String? = null)

/**
 * A choice among options: a small heading, one radio row per option, then [content] for what
 * depends on the choice or explains it.
 */
@Composable
internal fun <T> RadioGroup(
    title: String,
    choices: List<Choice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    Section(title = title) {
        Column(modifier = Modifier.selectableGroup()) {
            choices.forEach { choice ->
                RadioRow(
                    label = choice.label,
                    selected = choice.value == selected,
                    onClick = { onSelect(choice.value) },
                    supporting = choice.supporting
                )
            }
        }
        content()
    }
}

/** A short explanation under a group, in the secondary text colour. */
@Composable
internal fun Paragraph(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** A text action that starts at the text edge of the page instead of 12 dp to the right of it. */
@Composable
internal fun InlineTextButton(label: String, onClick: () -> Unit, enabled: Boolean = true) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.heightIn(min = 48.dp),
        contentPadding = PaddingValues(start = 0.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
    ) {
        Text(label)
    }
}

/** The daemon's audio codec by name; a value this phone does not know is shown as sent. */
@Composable
internal fun daemonCodecLabel(codec: String): String = when (codec) {
    "opus" -> stringResource(R.string.settings_codec_opus)
    "pcm" -> stringResource(R.string.settings_codec_pcm)
    else -> codec
}

/** The daemon's voice backend by name; a value this phone does not know is shown as sent. */
@Composable
internal fun voiceBackendLabel(backend: String): String = when (backend) {
    "codex" -> stringResource(R.string.settings_daemon_backend_codex)
    "gemini" -> stringResource(R.string.settings_daemon_backend_gemini)
    "deepgram" -> stringResource(R.string.settings_daemon_backend_deepgram)
    else -> backend
}

/** "32 kbit/s" with a no-break space and the reader's digits. */
internal fun formatKbit(bitsPerSecond: Int): String {
    val number = NumberFormat.getIntegerInstance().format(bitsPerSecond / 1000)
    return "$number\u00A0kbit/s"
}
