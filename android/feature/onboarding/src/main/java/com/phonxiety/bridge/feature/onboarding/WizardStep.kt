package com.phonxiety.bridge.feature.onboarding

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.phonxiety.bridge.designsystem.LocalPhonxietyType
import com.phonxiety.bridge.designsystem.asString
import com.phonxiety.bridge.designsystem.component.ErrorCard
import com.phonxiety.bridge.designsystem.component.KeyValueRow
import com.phonxiety.bridge.designsystem.component.ListRow
import com.phonxiety.bridge.designsystem.component.Section
import com.phonxiety.bridge.designsystem.component.SetupStep
import com.phonxiety.bridge.designsystem.component.SetupStepList
import com.phonxiety.bridge.designsystem.component.SetupStepState
import com.phonxiety.bridge.designsystem.component.StatusLabel
import com.phonxiety.bridge.model.FailureKind
import com.phonxiety.bridge.root.DetectedProvider
import com.phonxiety.bridge.root.InstallOperation
import com.phonxiety.bridge.root.ModuleController
import com.phonxiety.bridge.root.RebootReason
import com.phonxiety.bridge.root.RuntimePermission
import com.phonxiety.bridge.root.VerifyCheck
import com.phonxiety.bridge.root.VerifyOutcome
import com.phonxiety.bridge.root.WizardState

/** One action of a step: the footer's filled button, or a text button under it. */
internal class StepAction(val label: String, val onClick: () -> Unit)

/**
 * What one wizard state puts on the screen. The layout places every part the same way: [title] as
 * the headline, [caption] (the root manager) under it, [explanation] in one or two sentences,
 * [content] for what the state has to show, and [primary] and [secondary] in the pinned footer.
 * A failure carries its explanation inside its error block, so its [explanation] is null rather
 * than said twice. A state that is already working offers no [primary] and so has no footer.
 */
internal class WizardStep(
    val title: String,
    val caption: String? = null,
    val explanation: String? = null,
    val primary: StepAction? = null,
    val secondary: StepAction? = null,
    val showsPrivacyLine: Boolean = true,
    val content: (@Composable ColumnScope.() -> Unit)? = null
)

/** The parts of the current state's step. */
@Composable
internal fun wizardStep(
    state: OnboardingUiState,
    callbacks: OnboardingCallbacks,
    onPasteLink: () -> Unit
): WizardStep {
    val wizard = state.wizard
    val title = wizard.title()
    val caption = wizard.subtitle()
    val checkAgain = StepAction(stringResource(R.string.onboarding_action_check_again), callbacks.onPrimary)
    return when (wizard) {
        WizardState.Checking -> WizardStep(
            title = title,
            explanation = stringResource(R.string.onboarding_checking_body),
            content = { WorkingIndicator() }
        )

        is WizardState.NoRoot -> WizardStep(
            title = title,
            explanation = stringResource(R.string.onboarding_no_root_body),
            primary = checkAgain,
            content = {
                Column {
                    PROVIDER_GUIDES.forEach { guide ->
                        ListRow(
                            headline = stringResource(guide.label),
                            onClick = { callbacks.onOpenUrl(guide.url) }
                        )
                    }
                }
            }
        )

        is WizardState.RootDenied -> {
            val manager = wizard.provider?.let { provider ->
                provider.managerPackage ?: provider.id.managerPackage()
            }
            WizardStep(
                title = title,
                caption = caption,
                explanation = stringResource(R.string.onboarding_grant_resume_note),
                primary = if (manager != null) {
                    StepAction(stringResource(R.string.onboarding_action_open_manager)) {
                        callbacks.onOpenManager(manager)
                    }
                } else {
                    checkAgain
                },
                secondary = if (manager != null) checkAgain else null,
                content = { RootDeniedContent(wizard) }
            )
        }

        is WizardState.ProviderPrep -> WizardStep(
            title = title,
            caption = caption,
            explanation = stringResource(R.string.onboarding_prep_body, wizard.provider.id.managerName()),
            primary = StepAction(
                stringResource(R.string.onboarding_action_install_metamodule),
                callbacks.onPrimary
            ),
            secondary = StepAction(
                stringResource(R.string.onboarding_action_install_later),
                callbacks.onSecondary
            ),
            content = {
                Text(
                    text = stringResource(R.string.onboarding_prep_install, METAMODULE_VERSION),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        )

        is WizardState.ReadyToInstall -> WizardStep(
            title = title,
            explanation = stringResource(R.string.onboarding_install_footnote),
            primary = StepAction(
                stringResource(
                    if (wizard.update) {
                        R.string.onboarding_action_update_module
                    } else {
                        R.string.onboarding_action_install_module
                    }
                ),
                callbacks.onPrimary
            ),
            content = { ChangesSection(wizard) }
        )

        is WizardState.Installing -> {
            val metamodule = wizard.operation == InstallOperation.PREPARE_METAMODULE
            WizardStep(
                title = title,
                explanation = stringResource(
                    if (metamodule) {
                        R.string.onboarding_installing_metamodule_body
                    } else {
                        R.string.onboarding_installing_journal
                    }
                ),
                content = {
                    if (metamodule) {
                        MetamoduleProgress(state.installPhase)
                    } else {
                        Text(
                            text = stringResource(R.string.onboarding_installing_module),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        WorkingIndicator()
                    }
                }
            )
        }

        is WizardState.InstallFailed -> WizardStep(
            title = title,
            primary = StepAction(stringResource(R.string.onboarding_action_retry), callbacks.onPrimary),
            content = {
                ErrorCard(
                    kind = FailureKind.DAEMON,
                    title = stringResource(installFailureTitle(wizard.operation)),
                    message = stringResource(
                        if (wizard.operation == InstallOperation.PREPARE_METAMODULE) {
                            R.string.onboarding_failed_metamodule_message
                        } else {
                            R.string.onboarding_failed_module_message
                        }
                    ),
                    output = wizard.output()
                )
            }
        )

        is WizardState.RebootPending -> WizardStep(
            title = title,
            caption = caption,
            explanation = stringResource(
                if (wizard.reason == RebootReason.METAMODULE_INSTALL) {
                    R.string.onboarding_reboot_metamodule_body
                } else {
                    R.string.onboarding_reboot_module_body
                }
            ),
            primary = StepAction(stringResource(R.string.onboarding_action_reboot_now), callbacks.onPrimary),
            secondary = StepAction(stringResource(R.string.onboarding_action_later), callbacks.onRebootLater),
            content = { RebootContent(wizard) }
        )

        is WizardState.Verify -> {
            val report = wizard.report
            if (report == null) {
                WizardStep(
                    title = title,
                    explanation = stringResource(R.string.onboarding_verify_body),
                    content = { WorkingIndicator() }
                )
            } else {
                WizardStep(
                    title = title,
                    explanation = stringResource(
                        if (report.passed) {
                            R.string.onboarding_verify_passed_body
                        } else {
                            R.string.onboarding_verify_failed_body
                        }
                    ),
                    primary = StepAction(
                        stringResource(R.string.onboarding_action_verify_now),
                        callbacks.onPrimary
                    ),
                    secondary = if (report.passed) {
                        null
                    } else {
                        StepAction(stringResource(R.string.onboarding_action_open_doctor), callbacks.onOpenDoctor)
                    },
                    content = { VerifyContent(wizard) }
                )
            }
        }

        is WizardState.NeedsRuntime -> WizardStep(
            title = title,
            explanation = stringResource(R.string.onboarding_runtime_explanation),
            primary = StepAction(
                stringResource(R.string.onboarding_action_grant_permissions),
                callbacks.onPrimary
            ),
            secondary = StepAction(
                stringResource(R.string.onboarding_action_allow_background),
                callbacks.onSecondary
            ),
            content = { PermissionsContent(wizard.missing, callbacks.onGrantPermission) }
        )

        is WizardState.NeedsPairing -> WizardStep(
            title = title,
            caption = caption,
            explanation = stringResource(R.string.onboarding_pair_body),
            primary = StepAction(stringResource(R.string.onboarding_action_scan), callbacks.onScanQr),
            secondary = StepAction(stringResource(R.string.onboarding_action_paste_link), onPasteLink),
            content = {
                Text(
                    text = stringResource(R.string.onboarding_pair_command),
                    style = LocalPhonxietyType.current.code(MaterialTheme.typography.bodyLarge)
                )
                if (state.pairingError != null) {
                    ErrorCard(
                        kind = FailureKind.REFUSED,
                        title = stringResource(R.string.onboarding_pair_rejected_title),
                        message = pairingRejectionText(state.pairingError).asString(),
                        output = state.pairingError,
                        dismissLabel = stringResource(R.string.onboarding_action_dismiss),
                        onDismiss = callbacks.onDismissPairingError
                    )
                }
            }
        )

        is WizardState.FirstLinkTest -> WizardStep(
            title = title,
            explanation = stringResource(R.string.onboarding_link_test_body),
            content = {
                WorkingIndicator()
                wizard.detail?.let { detail ->
                    Text(
                        text = detail,
                        style = LocalPhonxietyType.current.code(MaterialTheme.typography.bodySmall),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        )

        WizardState.Ready -> WizardStep(
            title = title,
            explanation = stringResource(R.string.onboarding_ready_body),
            primary = StepAction(stringResource(R.string.onboarding_action_open_dashboard), callbacks.onFinished),
            showsPrivacyLine = false
        )

        is WizardState.Doctor -> WizardStep(
            title = title,
            caption = caption,
            primary = checkAgain,
            secondary = StepAction(stringResource(R.string.onboarding_action_open_doctor), callbacks.onOpenDoctor),
            content = {
                ErrorCard(
                    kind = FailureKind.DAEMON,
                    title = stringResource(doctorTitle(wizard.reason)),
                    message = stringResource(doctorMessage(wizard.reason)),
                    output = wizard.output()
                )
            }
        )

        is WizardState.Indeterminate -> WizardStep(
            title = title,
            primary = checkAgain,
            content = {
                ErrorCard(
                    kind = FailureKind.DAEMON,
                    title = stringResource(unknownTitle(wizard.reason)),
                    message = stringResource(unknownMessage(wizard.reason)),
                    output = listOfNotNull(wizard.detail, wizard.output).joinToString("\n")
                        .ifEmpty { null }
                )
            }
        )

        is WizardState.Conflict -> WizardStep(
            title = title,
            primary = checkAgain,
            content = {
                ErrorCard(
                    kind = FailureKind.REFUSED,
                    title = stringResource(R.string.onboarding_conflict_title),
                    message = stringResource(
                        R.string.onboarding_conflict_message,
                        wizard.providers.joinToString { it.providerLabel() }
                    )
                )
                Text(
                    text = stringResource(R.string.onboarding_conflict_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        )
    }
}

/** The step is working on its own; the explanation above says what it is doing. */
@Composable
private fun WorkingIndicator() {
    LinearProgressIndicator(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }
    )
}

@Composable
private fun RootDeniedContent(state: WizardState.RootDenied) {
    val pending = listOfNotNull(state.provider) + state.coProviders
    val grantLines = pending.map { provider ->
        stringResource(
            R.string.onboarding_grant_line,
            provider.id.managerName(),
            provider.id.grantInstruction()
        )
    }
    ErrorCard(
        kind = FailureKind.REFUSED,
        title = if (pending.isEmpty()) {
            stringResource(R.string.onboarding_grant_title_any)
        } else {
            stringResource(R.string.onboarding_grant_title, pending.first().id.managerName())
        },
        message = if (pending.isEmpty()) {
            stringResource(R.string.onboarding_grant_any_manager)
        } else {
            grantLines.joinToString("\n\n")
        },
        output = state.output
    )
}

@Composable
private fun ChangesSection(state: WizardState.ReadyToInstall) {
    Section(title = stringResource(R.string.onboarding_changes_heading)) {
        KeyValueRow(
            label = stringResource(R.string.onboarding_row_module),
            value = ModuleController.MODULE_NAME
        )
        KeyValueRow(
            label = stringResource(R.string.onboarding_row_provider),
            value = state.provider.providerLabel()
        )
        PRIVILEGED_GRANTS.forEach { grant -> GrantRow(grant) }
    }
}

/**
 * The identifiers are long, so each grant is its own stacked row: side by side, the longest one
 * (START_FOREGROUND_SERVICES_FROM_BACKGROUND) squeezes its label into single characters.
 */
@Composable
private fun GrantRow(grant: PrivilegedGrant) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(text = stringResource(grant.label), style = MaterialTheme.typography.bodyLarge)
        Text(
            text = grant.permission,
            style = LocalPhonxietyType.current.code(MaterialTheme.typography.bodySmall),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MetamoduleProgress(phase: SetupInstallPhase?) {
    val downloading = phase is SetupInstallPhase.Downloading
    val installed = phase is SetupInstallPhase.Installing
    val steps = listOf(
        SetupStep(
            title = stringResource(R.string.onboarding_downloading_metamodule),
            state = when {
                downloaded(phase) -> SetupStepState.DONE
                downloading || phase == null -> SetupStepState.ACTIVE
                else -> SetupStepState.DONE
            }
        ),
        SetupStep(
            title = stringResource(R.string.onboarding_installing_metamodule),
            state = if (installed) SetupStepState.ACTIVE else SetupStepState.PENDING
        )
    )
    SetupStepList(steps = steps)
    if (phase is SetupInstallPhase.Downloading) {
        val total = phase.total
        if (total != null && total > 0) {
            val fraction = (phase.bytes.toFloat() / total).coerceIn(0f, 1f)
            val context = LocalContext.current
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f) }
            )
            Text(
                text = stringResource(
                    R.string.onboarding_download_size,
                    Formatter.formatFileSize(context, phase.bytes),
                    Formatter.formatFileSize(context, total)
                ),
                style = LocalPhonxietyType.current.code(MaterialTheme.typography.bodySmall, tabular = true),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            WorkingIndicator()
        }
    }
}

private fun downloaded(phase: SetupInstallPhase?): Boolean = phase is SetupInstallPhase.Downloading && phase.bytes > 0 && phase.total != null &&
    phase.bytes >= phase.total

@Composable
private fun RebootContent(state: WizardState.RebootPending) {
    if (state.reason != RebootReason.MODULE_INSTALL &&
        state.reason != RebootReason.METAMODULE_INSTALL
    ) {
        KeyValueRow(
            label = stringResource(R.string.onboarding_reboot_why),
            value = stringResource(state.reason.humanLabel())
        )
    }
    if (state.failure != null) {
        ErrorCard(
            kind = FailureKind.DAEMON,
            title = stringResource(R.string.onboarding_reboot_failed_title),
            message = stringResource(R.string.onboarding_reboot_failed_message),
            output = state.failure
        )
    }
}

@Composable
private fun VerifyContent(state: WizardState.Verify) {
    val report = state.report ?: return
    var showPassing by rememberSaveable(state) { mutableStateOf(false) }
    val ordered = report.checks.entries.sortedBy { outcomeRank(it.value) }
    val failed = ordered.filter { it.value != VerifyOutcome.PASS }
    val passing = ordered.filter { it.value == VerifyOutcome.PASS }
    StatusLabel(text = report.verdictLabel(), tone = report.verdictTone())
    failed.forEach { (check, outcome) -> CheckRow(check = check, outcome = outcome) }
    if (passing.isNotEmpty()) {
        TextButton(onClick = { showPassing = !showPassing }) {
            Text(
                text = if (showPassing) {
                    stringResource(R.string.onboarding_verify_hide_passing)
                } else {
                    pluralStringResource(
                        R.plurals.onboarding_verify_show_passing,
                        passing.size,
                        passing.size
                    )
                }
            )
        }
        if (showPassing) {
            passing.forEach { (check, outcome) -> CheckRow(check = check, outcome = outcome) }
        }
    }
}

/**
 * One check with its result as a word. The word sits under the name, never beside it: at 200 % a
 * trailing word squeezes the name into five characters and breaks it mid-word.
 */
@Composable
private fun CheckRow(check: VerifyCheck, outcome: VerifyOutcome) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val icon = when (outcome) {
            VerifyOutcome.PASS -> Icons.Filled.Check
            VerifyOutcome.FAIL -> Icons.Filled.Close
            VerifyOutcome.UNKNOWN -> Icons.Filled.Info
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = when (outcome) {
                VerifyOutcome.PASS -> MaterialTheme.colorScheme.onSurfaceVariant
                VerifyOutcome.FAIL -> MaterialTheme.colorScheme.error
                VerifyOutcome.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(check.label()),
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = stringResource(outcome.label()),
                style = MaterialTheme.typography.bodySmall,
                color = if (outcome == VerifyOutcome.FAIL) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

private fun outcomeRank(outcome: VerifyOutcome): Int = when (outcome) {
    VerifyOutcome.FAIL -> 0
    VerifyOutcome.UNKNOWN -> 1
    VerifyOutcome.PASS -> 2
}

private val PERMISSION_LIST_SAVER = listSaver<List<RuntimePermission>, String>(
    save = { permissions -> permissions.map { it.name } },
    restore = { names -> names.map(RuntimePermission::valueOf) }
)

/**
 * Every permission this step asked for, in a stable order. The wizard reports only the missing
 * ones, so the step remembers what it asked for during this visit: a permission granted since then
 * stays on screen with a tick instead of vanishing from under the person's finger.
 */
@Composable
private fun PermissionsContent(
    missing: List<RuntimePermission>,
    onGrant: (RuntimePermission) -> Unit
) {
    var asked by rememberSaveable(stateSaver = PERMISSION_LIST_SAVER) { mutableStateOf(missing) }
    LaunchedEffect(missing) {
        if (missing.any { it !in asked }) asked = (asked + missing).distinct()
    }
    Column {
        RuntimePermission.entries
            .filter { it in asked || it in missing }
            .forEach { permission ->
                PermissionRow(permission = permission, granted = permission !in missing, onGrant = onGrant)
            }
    }
    Text(
        text = stringResource(R.string.onboarding_runtime_body),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Text(
        text = stringResource(R.string.onboarding_runtime_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** A missing permission is one button that asks for it alone; a granted one ends in a tick. */
@Composable
private fun PermissionRow(permission: RuntimePermission, granted: Boolean, onGrant: (RuntimePermission) -> Unit) {
    val grantedLabel = stringResource(R.string.onboarding_permission_granted)
    ListRow(
        headline = stringResource(permission.humanLabel()),
        supporting = stringResource(permission.reason()),
        modifier = Modifier.semantics(mergeDescendants = true) {},
        trailing = {
            if (granted) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = grantedLabel,
                    tint = MaterialTheme.colorScheme.primary
                )
            } else {
                Text(
                    text = stringResource(R.string.onboarding_action_allow),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        onClick = if (granted) {
            null
        } else {
            { onGrant(permission) }
        }
    )
}

/** A provider the phone migrated away from, with what it left behind. */
@Composable
internal fun LeftoverSection(provider: DetectedProvider) {
    Section(title = stringResource(R.string.onboarding_leftovers_title, provider.id.managerName())) {
        provider.artefacts.forEach { artefact ->
            Text(
                text = artefact,
                style = LocalPhonxietyType.current.code(MaterialTheme.typography.bodyMedium)
            )
        }
        Text(
            text = stringResource(
                if (provider.managerInstalled) {
                    R.string.onboarding_leftovers_app
                } else {
                    R.string.onboarding_leftovers_app_missing
                },
                provider.id.managerName()
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private data class ProviderGuide(val label: Int, val url: String)

private val PROVIDER_GUIDES = listOf(
    ProviderGuide(R.string.onboarding_guide_magisk, "https://topjohnwu.github.io/Magisk/install.html"),
    ProviderGuide(R.string.onboarding_guide_kernelsu, "https://kernelsu.org/guide/installation.html"),
    ProviderGuide(R.string.onboarding_guide_kernelsu_next, "https://github.com/KernelSU-Next/KernelSU-Next"),
    ProviderGuide(R.string.onboarding_guide_apatch, "https://apatch.dev/install.html")
)

private data class PrivilegedGrant(val label: Int, val permission: String)

private val PRIVILEGED_GRANTS = listOf(
    PrivilegedGrant(R.string.onboarding_grant_audio_capture, "CAPTURE_AUDIO_OUTPUT"),
    PrivilegedGrant(R.string.onboarding_grant_call_state, "MODIFY_PHONE_STATE"),
    PrivilegedGrant(R.string.onboarding_grant_in_call_control, "CONTROL_INCALL_EXPERIENCE"),
    PrivilegedGrant(R.string.onboarding_grant_self_updates, "INSTALL_SELF_UPDATES"),
    PrivilegedGrant(R.string.onboarding_grant_reboot, "REBOOT"),
    PrivilegedGrant(
        R.string.onboarding_grant_start_after_boot,
        "START_FOREGROUND_SERVICES_FROM_BACKGROUND"
    )
)
