package com.phonxiety.bridge.feature.dashboard.cards

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.phonxiety.bridge.designsystem.component.ListRow
import com.phonxiety.bridge.designsystem.component.Section
import com.phonxiety.bridge.designsystem.component.StatusTone
import com.phonxiety.bridge.feature.dashboard.R

/**
 * The permissions as one row: all granted, or how many are missing and which, opening Doctor. A
 * permission this build has no word for keeps its system name.
 */
@Composable
internal fun PermissionSection(missing: List<String>, onOpenDoctor: () -> Unit) {
    Section(title = stringResource(R.string.dashboard_permissions_title)) {
        if (missing.isEmpty()) {
            ListRow(headline = stringResource(R.string.dashboard_permissions_all_text))
        } else {
            val names = missing.map { permission ->
                knownPermission(permission)?.let { stringResource(it) } ?: permission
            }
            ListRow(
                headline = pluralStringResource(
                    R.plurals.dashboard_permissions_missing,
                    missing.size,
                    missing.size
                ),
                supporting = names.joinToString(", "),
                leading = { ToneDot(tone = StatusTone.NEGATIVE) },
                onClick = onOpenDoctor
            )
        }
    }
}

internal fun knownPermission(permission: String): Int? = when (permission) {
    "android.permission.RECORD_AUDIO" -> R.string.dashboard_permission_microphone
    "android.permission.CALL_PHONE" -> R.string.dashboard_permission_calls
    "android.permission.READ_PHONE_STATE" -> R.string.dashboard_permission_phone_state
    "android.permission.MODIFY_AUDIO_SETTINGS" -> R.string.dashboard_permission_audio_settings
    "android.permission.POST_NOTIFICATIONS" -> R.string.dashboard_permission_notifications
    "android.permission.ACCESS_LOCAL_NETWORK" -> R.string.dashboard_permission_local_network
    else -> null
}
