package com.phonxiety.bridge.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.phonxiety.bridge.designsystem.LocalPhonxietyType

/**
 * One row of a flat section: an optional leading slot, a headline with an optional supporting
 * line ([supportingMono] when that line is a version, an address or an identifier), an optional
 * value at the end ([valueMono] for numbers and identifiers, with tabular figures), and an optional
 * trailing slot. With [onClick] the whole row is one button and, unless a trailing slot is given,
 * ends in a chevron. At [STACK_AT_FONT_SCALE] and above the value drops under the headline so
 * neither is squeezed.
 */
@Composable
fun ListRow(
    headline: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    value: String? = null,
    valueMono: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    supportingMono: Boolean = false
) {
    val stacked = LocalDensity.current.fontScale >= STACK_AT_FONT_SCALE
    val valueStyle = MaterialTheme.typography.bodyMedium.let { style ->
        if (valueMono) LocalPhonxietyType.current.code(style, tabular = true) else style
    }
    val supportingStyle = MaterialTheme.typography.bodyMedium.let { style ->
        if (supportingMono) LocalPhonxietyType.current.code(style, tabular = true) else style
    }
    val variant = MaterialTheme.colorScheme.onSurfaceVariant
    val click = if (onClick != null) {
        Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(click)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        leading?.invoke()
        Column(modifier = Modifier.weight(1f)) {
            Text(text = headline, style = MaterialTheme.typography.bodyLarge)
            if (supporting != null) {
                Text(text = supporting, style = supportingStyle, color = variant)
            }
            if (stacked && value != null) {
                Text(text = value, style = valueStyle, color = variant)
            }
        }
        if (!stacked && value != null) {
            Text(text = value, style = valueStyle, color = variant, textAlign = TextAlign.End)
        }
        when {
            trailing != null -> trailing()

            onClick != null -> Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = variant
            )
        }
    }
}
