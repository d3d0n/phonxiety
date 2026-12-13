package com.phonxiety.bridge.feature.dashboard.cards

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.phonxiety.bridge.designsystem.BrandLockup
import com.phonxiety.bridge.designsystem.component.StatusPill
import com.phonxiety.bridge.model.BridgeState
import com.phonxiety.bridge.model.CallPhase

/** The logo and, while a call runs, the pill that names its phase. */
@Composable
internal fun DashboardHeader(bridge: BridgeState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BrandLockup(modifier = Modifier.weight(1f), height = 22.dp)
        HeaderStatus(bridge)
    }
}

@Composable
internal fun HeaderStatus(bridge: BridgeState) {
    val call = bridge.call.takeIfLive() ?: return
    StatusPill(
        label = phaseLabel(call.phase),
        tone = phaseTone(call.phase),
        pulse = call.phase == CallPhase.DIALING
    )
}
