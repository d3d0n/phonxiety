package com.phonxiety.bridge.feature.updates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.phonxiety.bridge.data.updates.AppInstallState
import com.phonxiety.bridge.data.updates.CompatibilityNote
import com.phonxiety.bridge.data.updates.ModuleInstallState
import com.phonxiety.bridge.data.updates.UpdateRowState
import com.phonxiety.bridge.data.updates.UpdateStatus
import com.phonxiety.bridge.data.updates.UpdateVerdict
import com.phonxiety.bridge.designsystem.LocalPhonxietyType
import com.phonxiety.bridge.designsystem.asString
import com.phonxiety.bridge.designsystem.component.ActionEmphasis
import com.phonxiety.bridge.designsystem.component.ErrorCard
import com.phonxiety.bridge.designsystem.component.ListRow
import com.phonxiety.bridge.designsystem.component.PrimaryActionButton
import com.phonxiety.bridge.designsystem.component.STACK_AT_FONT_SCALE
import com.phonxiety.bridge.designsystem.component.StatusLabel
import com.phonxiety.bridge.designsystem.privilegedTitle
import com.phonxiety.bridge.model.FailureKind

/**
 * The release against this phone. An incompatibility comes first, as an error. Then the one
 * install this phone can run now (the app, else the module) is the screen's only block, with the
 * only filled button; every other component is one quiet row. When both the app and the module
 * have updates, the module waits for the app, so it stays a row with its reason.
 */
@Composable
internal fun UpdateComponents(
    state: UpdatesUiState,
    verdict: UpdateVerdict,
    onInstallApp: () -> Unit,
    onInstallModule: () -> Unit,
    onDismiss: () -> Unit
) {
    val moduleDisabled = state.check?.installed?.moduleDisabled == true
    // A pending reboot leaves nothing to install: it is the module row's state, not a block.
    val rebootPending = state.moduleInstall is ModuleInstallState.RebootPending
    val appBlock = verdict.app.hasUpdate || state.appInstall !is AppInstallState.Idle
    val moduleBlock = !appBlock && !rebootPending &&
        (verdict.module.hasUpdate || state.moduleInstall !is ModuleInstallState.Idle)
    if (!verdict.compatible) {
        IncompatibleCard(verdict)
    }
    if (appBlock) {
        UpdateBlock(row = verdict.app, condition = rowCondition(verdict.app)) {
            AppAction(
                row = verdict.app,
                install = state.appInstall,
                callActive = state.callActive,
                onInstall = onInstallApp,
                onDismiss = onDismiss
            )
        }
    }
    if (moduleBlock) {
        UpdateBlock(row = verdict.module, condition = rowCondition(verdict.module, moduleDisabled)) {
            ModuleAction(
                row = verdict.module,
                install = state.moduleInstall,
                callActive = state.callActive,
                emphasis = ActionEmphasis.PRIMARY,
                onInstall = onInstallModule,
                onDismiss = onDismiss
            )
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!appBlock) {
            ComponentRow(row = verdict.app, condition = rowCondition(verdict.app))
            HorizontalDivider()
        }
        if (!moduleBlock) {
            ComponentRow(
                row = verdict.module,
                condition = rowCondition(verdict.module, moduleDisabled, rebootPending)
            ) {
                ModuleAction(
                    row = verdict.module,
                    install = state.moduleInstall,
                    callActive = state.callActive,
                    emphasis = ActionEmphasis.TONAL,
                    onInstall = onInstallModule,
                    onDismiss = onDismiss
                )
            }
            HorizontalDivider()
        }
        ComponentRow(row = verdict.daemon, condition = rowCondition(verdict.daemon)) {
            if (verdict.daemon.status == UpdateStatus.UPDATE_AVAILABLE) {
                DaemonInstructions()
            }
        }
    }
}

/**
 * Shown only when something cannot take this release. A note belongs to the error that carries
 * the fix: a blocked row's notes are shown here once, and its own row does not repeat them.
 */
@Composable
private fun IncompatibleCard(verdict: UpdateVerdict) {
    val problems = verdict.rows
        .filter { it.status == UpdateStatus.INCOMPATIBLE }
        .flatMap { it.notes }
        .map { it.text().asString() }
    ErrorCard(
        title = stringResource(R.string.updates_compatibility_title),
        message = problems.joinToString("\n\n"),
        kind = FailureKind.REFUSED
    )
}

/**
 * The one component this phone can install now: its name, the change in versions, why and how,
 * and its action with that action's progress and failure.
 */
@Composable
private fun UpdateBlock(
    row: UpdateRowState,
    condition: RowCondition,
    action: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.semantics(mergeDescendants = true) { heading() },
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(text = row.target.title(), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = row.versionLine(),
                    style = LocalPhonxietyType.current.code(MaterialTheme.typography.titleLarge, tabular = true)
                )
            }
            // The block itself says an update is offered; only a state beyond that gets a label.
            if (condition != RowCondition.UPDATE_AVAILABLE) {
                condition.tone()?.let { tone -> StatusLabel(text = condition.label(), tone = tone) }
            }
            row.ownNotes().forEach { note ->
                NoteItem(note, tone = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            action()
        }
    }
}

/**
 * A component that needs nothing from this phone right now, or waits for something else: name,
 * versions and state in one row, then its notes and whatever it still offers.
 */
@Composable
private fun ComponentRow(
    row: UpdateRowState,
    condition: RowCondition,
    below: @Composable ColumnScope.() -> Unit = {}
) {
    // Beside the name at double text the state leaves the versions a few characters per line,
    // so from the shared threshold on it drops under them instead.
    val stacked = LocalDensity.current.fontScale >= STACK_AT_FONT_SCALE
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(modifier = Modifier.semantics(mergeDescendants = true) { heading() }) {
            ListRow(
                headline = row.target.title(),
                supporting = row.versionLine(),
                supportingMono = true,
                trailing = if (stacked) {
                    null
                } else {
                    { ConditionLabel(condition) }
                }
            )
            if (stacked) {
                ConditionLabel(condition, modifier = Modifier.padding(bottom = 8.dp))
            }
        }
        row.ownNotes().forEach { note ->
            NoteItem(note, tone = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        below()
    }
}

/** The normal state is quiet text; a state that needs attention is a dot and a word. */
@Composable
private fun ConditionLabel(condition: RowCondition, modifier: Modifier = Modifier) {
    val tone = condition.tone()
    if (tone == null) {
        Text(
            text = condition.label(),
            modifier = modifier,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        StatusLabel(text = condition.label(), tone = tone, modifier = modifier)
    }
}

/** An incompatible row's notes live in the error at the top, so the row itself shows none. */
private fun UpdateRowState.ownNotes(): List<CompatibilityNote> = if (status == UpdateStatus.INCOMPATIBLE) emptyList() else notes

@Composable
private fun NoteItem(note: CompatibilityNote, tone: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = note.text().asString(),
            style = MaterialTheme.typography.bodySmall,
            color = tone
        )
        if (note is CompatibilityNote.NewPrivilegedGrants) {
            PermissionDetails(note.permissions)
        }
    }
}

/** The raw permission identifiers stay one disclosure below their human titles. */
@Composable
private fun PermissionDetails(permissions: List<String>) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    TextButton(
        onClick = { expanded = !expanded },
        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)
    ) {
        Text(
            stringResource(
                if (expanded) R.string.updates_hide_details else R.string.updates_show_details
            )
        )
    }
    if (expanded) {
        Column(
            modifier = Modifier.padding(start = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            permissions.forEach { permission ->
                Column {
                    Text(
                        text = privilegedTitle(permission).asString(),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = permission,
                        style = LocalPhonxietyType.current.code(MaterialTheme.typography.bodySmall),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
internal fun AppAction(
    row: UpdateRowState,
    install: AppInstallState,
    callActive: Boolean,
    onInstall: () -> Unit,
    onDismiss: () -> Unit
) {
    when (install) {
        AppInstallState.Idle -> if (row.status == UpdateStatus.UPDATE_AVAILABLE) {
            val version = row.availableVersion
            PrimaryActionButton(
                label = version?.let { stringResource(R.string.updates_install_app, it) }
                    ?: stringResource(R.string.updates_install_app_generic),
                onClick = onInstall,
                enabled = !callActive,
                supportingText = if (callActive) {
                    stringResource(R.string.updates_blocked_call_app)
                } else {
                    stringResource(R.string.updates_install_app_support)
                }
            )
        }

        is AppInstallState.Downloading -> PrimaryActionButton(
            label = install.progress?.let {
                stringResource(R.string.updates_downloading_percent, downloadPercent(it))
            } ?: stringResource(R.string.updates_downloading),
            onClick = {},
            busy = true,
            progress = install.progress
        )

        AppInstallState.Verifying -> PrimaryActionButton(
            label = stringResource(R.string.updates_verifying),
            onClick = {},
            busy = true
        )

        is AppInstallState.Installing -> PrimaryActionButton(
            label = row.availableVersion?.let {
                stringResource(R.string.updates_installing_version, it)
            } ?: stringResource(R.string.updates_installing),
            onClick = {},
            busy = true
        )

        AppInstallState.AwaitingConfirmation -> Text(
            text = stringResource(R.string.updates_awaiting_text),
            style = MaterialTheme.typography.bodyMedium
        )

        is AppInstallState.Installed -> Text(
            text = install.versionName?.let {
                stringResource(R.string.updates_installed_done, it)
            } ?: stringResource(R.string.updates_installed_done_unknown),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.tertiary
        )

        is AppInstallState.Failed -> InstallFailureCard(
            title = install.code.title(),
            message = install.code.message(),
            detail = install.detail,
            callActive = callActive,
            blockedCopy = stringResource(R.string.updates_blocked_call_app),
            retryLabel = stringResource(R.string.updates_install_again),
            onRetry = onInstall,
            onDismiss = onDismiss
        )
    }
}

/**
 * The module's install. [emphasis] is the filled button only when the module is the screen's
 * block; under its row, waiting for the app or beside another block, it steps down.
 */
@Composable
internal fun ModuleAction(
    row: UpdateRowState,
    install: ModuleInstallState,
    callActive: Boolean,
    emphasis: ActionEmphasis,
    onInstall: () -> Unit,
    onDismiss: () -> Unit
) {
    when (install) {
        ModuleInstallState.Idle -> if (row.status == UpdateStatus.UPDATE_AVAILABLE) {
            val version = row.availableVersion
            PrimaryActionButton(
                label = version?.let { stringResource(R.string.updates_install_module, it) }
                    ?: stringResource(R.string.updates_install_module_generic),
                onClick = onInstall,
                // The payload is the running APK: installing before the app update would rebuild
                // the old module with the old allowlist and send the phone into a reboot for it.
                enabled = !callActive && !row.needsAppFirst,
                emphasis = emphasis,
                supportingText = when {
                    callActive -> stringResource(R.string.updates_blocked_call_module)
                    row.needsAppFirst -> stringResource(R.string.updates_install_module_after_app)
                    row.requiresReboot -> stringResource(R.string.updates_install_module_support_reboot)
                    else -> stringResource(R.string.updates_install_module_support)
                }
            )
        }

        ModuleInstallState.Building -> PrimaryActionButton(
            label = stringResource(R.string.updates_module_building),
            onClick = {},
            busy = true,
            emphasis = emphasis
        )

        ModuleInstallState.Installing -> PrimaryActionButton(
            label = stringResource(R.string.updates_module_installing),
            onClick = {},
            busy = true,
            emphasis = emphasis
        )

        // The row's state already says a reboot is needed; this says why and what to do.
        is ModuleInstallState.RebootPending -> Text(
            text = install.detail ?: stringResource(R.string.updates_module_reboot_detail),
            style = MaterialTheme.typography.bodyMedium
        )

        is ModuleInstallState.Failed -> InstallFailureCard(
            title = install.code.title(),
            message = install.code.message(),
            detail = install.detail,
            callActive = callActive,
            blockedCopy = stringResource(R.string.updates_blocked_call_module),
            retryLabel = stringResource(R.string.updates_install_module_again),
            onRetry = onInstall,
            onDismiss = onDismiss
        )
    }
}

/**
 * A failure with its retry: the cause first, the next step second, and the provider's or the
 * installer's own output either behind Details or as its own code line. Every card names its
 * own retry, because two identical "Try again" buttons cannot be told apart by a screen reader.
 * Retrying is an install, so a running call blocks it.
 */
@Composable
internal fun InstallFailureCard(
    title: String,
    message: String,
    detail: String?,
    callActive: Boolean,
    blockedCopy: String,
    retryLabel: String,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    inlineDetail: Boolean = false,
    kind: FailureKind = FailureKind.DAEMON
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ErrorCard(
            title = title,
            message = if (callActive) "$message\n\n$blockedCopy" else message,
            kind = kind,
            output = detail.takeUnless { inlineDetail },
            actionLabel = retryLabel.takeUnless { callActive },
            onAction = onRetry.takeUnless { callActive },
            dismissLabel = stringResource(R.string.updates_dismiss),
            onDismiss = onDismiss
        )
        if (inlineDetail) {
            detail?.takeIf { it.isNotBlank() }?.let { CommandLine(it) }
        }
    }
}

/** The daemon runs on the computer, so behind the release it gets commands, never a button. */
@Composable
private fun DaemonInstructions() {
    Text(
        text = stringResource(R.string.updates_daemon_instructions),
        style = MaterialTheme.typography.bodyMedium
    )
    CommandLine(stringResource(R.string.updates_command_setup))
    CommandLine(stringResource(R.string.updates_command_daemon_install))
}

/** A command is its own code line: selectable, and never inside prose. */
@Composable
internal fun CommandLine(command: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHighest
    ) {
        SelectionContainer {
            Text(
                text = command,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                style = LocalPhonxietyType.current.code(MaterialTheme.typography.bodySmall)
            )
        }
    }
}
