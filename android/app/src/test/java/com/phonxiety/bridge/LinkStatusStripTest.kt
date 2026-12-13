package com.phonxiety.bridge

import com.phonxiety.bridge.designsystem.component.StatusTone
import com.phonxiety.bridge.model.PathKind
import org.junit.Assert.assertEquals
import org.junit.Test

/** What the strip prints for each link state; the hide rule itself lives in [LinkStatusTest]. */
class LinkStatusStripTest {
    @Test
    fun anOfflineLinkReadsAsNoLink() {
        val copy = linkStripCopy(LinkSummary(LinkLevel.OFFLINE))

        assertEquals(R.string.link_strip_offline, copy.label)
        assertEquals(StatusTone.NEGATIVE, copy.tone)
    }

    @Test
    fun aConnectingLinkReadsAsAReconnect() {
        val copy = linkStripCopy(LinkSummary(LinkLevel.CONNECTING))

        assertEquals(R.string.link_strip_connecting, copy.label)
        assertEquals(StatusTone.WARNING, copy.tone)
    }

    @Test
    fun aConnectedLinkNamesItsPath() {
        val relay = linkStripCopy(LinkSummary(LinkLevel.UP, PathKind.RELAY, rttMs = 120))
        val direct = linkStripCopy(LinkSummary(LinkLevel.UP, PathKind.DIRECT, rttMs = 24))

        val unknown = linkStripCopy(LinkSummary(LinkLevel.UP, null))

        assertEquals(R.string.link_strip_relay, relay.label)
        assertEquals(StatusTone.WARNING, relay.tone)
        assertEquals(R.string.link_strip_direct, direct.label)
        assertEquals(StatusTone.POSITIVE, direct.tone)
        assertEquals(R.string.link_strip_unknown, unknown.label)
        assertEquals(StatusTone.NEUTRAL, unknown.tone)
    }
}
