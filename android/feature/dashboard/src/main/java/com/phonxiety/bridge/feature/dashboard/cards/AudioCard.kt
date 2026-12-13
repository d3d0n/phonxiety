package com.phonxiety.bridge.feature.dashboard.cards

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.phonxiety.bridge.data.bitrateKbps
import com.phonxiety.bridge.designsystem.component.LevelMeter
import com.phonxiety.bridge.designsystem.component.Section
import com.phonxiety.bridge.designsystem.component.StatTone
import com.phonxiety.bridge.feature.dashboard.R
import com.phonxiety.bridge.model.AudioState

/** The playback ring is 48 kHz mono, so one millisecond of downlink audio is 48 samples. */
internal const val AUDIO_SAMPLES_PER_MILLISECOND = 48L

/**
 * The audio stream's measurements. With no stream there is nothing to measure, so Home shows no
 * Audio section at all rather than zeros.
 */
@Composable
internal fun AudioSection(audio: AudioState) {
    val codec = audio.codec ?: return
    Section(title = stringResource(R.string.dashboard_audio_title)) {
        ValueRow(
            label = stringResource(R.string.dashboard_codec),
            value = humanizeToken(codec)
        )
        ValueRow(
            label = stringResource(R.string.dashboard_bitrate),
            value = bitrateKbps(audio.bitrate)?.let { withUnit(it, UNIT_KILOBITS) } ?: MISSING_VALUE,
            mono = true
        )
        ValueRow(
            label = stringResource(R.string.dashboard_frames_out),
            value = audio.framesOut.toString(),
            mono = true
        )
        ValueRow(
            label = stringResource(R.string.dashboard_playback_drops),
            value = withUnit(playbackDropMillis(audio.drops), UNIT_MILLISECONDS),
            mono = true,
            supporting = stringResource(R.string.dashboard_playback_drops_caption),
            tone = if (audio.drops > 0) StatTone.NEGATIVE else StatTone.NEUTRAL
        )
        LevelMeter(
            label = stringResource(R.string.dashboard_microphone),
            levelDbfs = audio.txLevelDbfs,
            modifier = Modifier.fillMaxWidth()
        )
        LevelMeter(
            label = stringResource(R.string.dashboard_far_end),
            levelDbfs = audio.rxLevelDbfs,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Playback overflows are counted in samples; the row reports the audio time they cost. */
internal fun playbackDropMillis(samples: Long): Long = samples / AUDIO_SAMPLES_PER_MILLISECOND

/** A daemon token the screen shows as words: `reservation_time` → `Reservation time`. */
internal fun humanizeToken(token: String): String = token.replace('_', ' ').replaceFirstChar { it.uppercase() }
