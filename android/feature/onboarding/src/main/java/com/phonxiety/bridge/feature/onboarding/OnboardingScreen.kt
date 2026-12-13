package com.phonxiety.bridge.feature.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.phonxiety.bridge.designsystem.PhonxietyTheme
import com.phonxiety.bridge.designsystem.component.PrimaryActionButton
import com.phonxiety.bridge.designsystem.component.SetupStepList
import com.phonxiety.bridge.designsystem.component.SetupStepState
import com.phonxiety.bridge.root.DetectedProvider
import com.phonxiety.bridge.root.RuntimePermission
import com.phonxiety.bridge.root.WizardState

/**
 * The setup screen: every wizard state is one step that fills the screen. Each state supplies its
 * parts ([wizardStep]) and [WizardStepLayout] places them the same way every time, with the
 * state's actions pinned to the bottom so no state ever pushes them below the fold.
 *
 * [pairingSheetVisible] is controlled by the host when the scanner needs to hand the person over to
 * the paste field; when it is null the screen owns the sheet.
 */
@Composable
fun OnboardingScreen(
    state: OnboardingUiState,
    callbacks: OnboardingCallbacks,
    modifier: Modifier = Modifier,
    pairingSheetVisible: Boolean? = null,
    onPairingSheetVisibleChange: (Boolean) -> Unit = {}
) {
    var ownedSheet by rememberSaveable { mutableStateOf(false) }
    var pastedLink by rememberSaveable { mutableStateOf("") }
    var stepsExpanded by rememberSaveable { mutableStateOf(false) }
    val sheetVisible = pairingSheetVisible ?: ownedSheet

    fun setSheetVisible(visible: Boolean) {
        if (pairingSheetVisible == null) ownedSheet = visible
        onPairingSheetVisibleChange(visible)
    }

    // Only a confirmed pairing closes and clears the sheet that produced it. Leaving the pairing step
    // is not proof: a resume probe checks the phone for a moment and then settles back, and the
    // link someone pasted must still be there when they return from another app.
    LaunchedEffect(state.pairingConfirmed) {
        if (state.pairingConfirmed && sheetVisible) {
            setSheetVisible(false)
            pastedLink = ""
        }
    }

    val wizard = state.wizard
    val step = wizardStep(state = state, callbacks = callbacks, onPasteLink = { setSheetVisible(true) })
    // A rejection is inline next to the command at the pairing step. A deep link that arrives while
    // the wizard is at another step has no such place, so the note sits in that step instead of the
    // feedback being dropped.
    val rejection = state.pairingError?.takeIf { wizard !is WizardState.NeedsPairing }

    // The screen owns its background in tests and in the app: without this, text outside a Surface
    // inherits the platform's black instead of the scheme's onSurface.
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        WizardStepLayout(
            wizard = wizard,
            step = step,
            stepsExpanded = stepsExpanded,
            onToggleSteps = { stepsExpanded = !stepsExpanded },
            modifier = modifier,
            notice = if (rejection == null) {
                null
            } else {
                { PairingRejectionNote(rejection, callbacks.onDismissPairingError) }
            },
            // The finished step is a title, a sentence and the way out; the migration report stays
            // with the steps that still act on this phone.
            leftovers = if (wizard == WizardState.Ready) emptyList() else state.leftovers
        )
    }

    if (sheetVisible) {
        PairingSheet(
            pastedLink = pastedLink,
            onPastedLinkChange = { pastedLink = it },
            pairingError = state.pairingError,
            callbacks = callbacks,
            onDismiss = { setSheetVisible(false) },
            onScanQr = {
                setSheetVisible(false)
                callbacks.onScanQr()
            }
        )
    }
}

/**
 * The one layout of every wizard state: the progress line, the step's title and caption, its
 * explanation, what it needs to show, the call-audio line, and the footer with the one filled
 * action and the text actions under it. A state without an action (it is already working) has no
 * footer.
 */
@Composable
private fun WizardStepLayout(
    wizard: WizardState,
    step: WizardStep,
    stepsExpanded: Boolean,
    onToggleSteps: () -> Unit,
    modifier: Modifier = Modifier,
    notice: (@Composable () -> Unit)? = null,
    leftovers: List<DetectedProvider> = emptyList()
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                StepProgress(wizard = wizard, expanded = stepsExpanded, onToggle = onToggleSteps)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = step.title,
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.semantics { heading() }
                    )
                    step.caption?.let { caption ->
                        Text(
                            text = caption,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                step.explanation?.let { explanation ->
                    Text(
                        text = explanation,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                notice?.invoke()
                step.content?.invoke(this)
                leftovers.forEach { leftover -> LeftoverSection(leftover) }
                if (step.showsPrivacyLine) {
                    Text(
                        text = stringResource(R.string.onboarding_privacy_footer),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            step.primary?.let { primary -> StepFooter(primary = primary, secondary = step.secondary) }
        }
    }
}

/** "Step 2 of 6 · Module", and the way to open the whole plan under it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepProgress(wizard: WizardState, expanded: Boolean, onToggle: () -> Unit) {
    val steps = wizard.toSteps()
    val completed = steps.count { it.state == SetupStepState.DONE }
    val currentIndex = steps.indexOfFirst { it.state == SetupStepState.ACTIVE }
        .takeIf { it >= 0 }
        ?: steps.indexOfFirst { it.state == SetupStepState.FAILED }.takeIf { it >= 0 }
        ?: completed.coerceAtMost(steps.lastIndex)
    val summary = if (completed == steps.size) {
        pluralStringResource(R.plurals.onboarding_steps_done, steps.size, steps.size)
    } else {
        stringResource(
            R.string.onboarding_steps_summary,
            (currentIndex + 1).coerceAtMost(steps.size),
            steps.size,
            steps[currentIndex.coerceIn(0, steps.lastIndex)].title
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        // The toggle drops under the summary when the fonts are large instead of squeezing it.
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = summary,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = onToggle) {
                Text(
                    stringResource(
                        if (expanded) {
                            R.string.onboarding_steps_hide
                        } else {
                            R.string.onboarding_steps_show
                        }
                    )
                )
            }
        }
        // The plan is history, not the answer: it opens on request and reads as states, not actions.
        if (expanded) {
            SetupStepList(steps = steps)
        }
    }
}

@Composable
private fun StepFooter(primary: StepAction, secondary: StepAction?) {
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            PrimaryActionButton(label = primary.label, onClick = primary.onClick)
            if (secondary != null) {
                TextButton(
                    onClick = secondary.onClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(secondary.label)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Previews
// ---------------------------------------------------------------------------------------------

@Preview(name = "No root", showBackground = true)
@Composable
private fun NoRootPreview() {
    OnboardingThemePreview(WizardState.NoRoot(listOf(OnboardingSamples.magisk)))
}

@Preview(name = "Ready to install", showBackground = true)
@Composable
private fun ReadyPreview() {
    OnboardingThemePreview(WizardState.ReadyToInstall(OnboardingSamples.magisk))
}

@Preview(name = "Needs permissions", showBackground = true)
@Composable
private fun NeedsRuntimePreview() {
    OnboardingThemePreview(
        WizardState.NeedsRuntime(
            OnboardingSamples.magisk,
            listOf(RuntimePermission.RECORD_AUDIO, RuntimePermission.ACCESS_LOCAL_NETWORK)
        )
    )
}

@Composable
private fun OnboardingThemePreview(wizard: WizardState) {
    PhonxietyTheme(dynamicColor = false) {
        OnboardingScreen(state = OnboardingUiState(wizard), callbacks = OnboardingCallbacks())
    }
}
