package com.ffvpn.client.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Which cores a picker may offer, and the exact engine flags the Aether exit ask
 * becomes. Both are rules rather than code paths, so they are held here instead
 * of being found only by running the app on a filtered link.
 */
class DialerChoiceTest {
    @Test
    fun theAssistantHidesNullDpiAndTheRelayHidesAether() {
        // With NullDPI picked as the assistant it is the helper, not a tunnel,
        // and every engine dials through it.
        assertTrue(hiddenByDialer("nulldpi", DialerMode.NULLDPI))
        assertFalse(hiddenByDialer("nulldpi", DialerMode.NONE))
        assertFalse(hiddenByDialer("nulldpi", DialerMode.AETHER))

        // With the Aether relay picked, the Aether engine is the relay.
        assertTrue(hiddenByDialer("aether", DialerMode.AETHER))
        assertFalse(hiddenByDialer("aether", DialerMode.NONE))
        assertFalse(hiddenByDialer("aether", DialerMode.NULLDPI))
    }

    @Test
    fun turningTheAssistantOffBringsNullDpiBackAsACore() {
        for (mode in DialerMode.entries) {
            val hidden = hiddenByDialer("nulldpi", mode)
            assertEquals(mode == DialerMode.NULLDPI, hidden)
        }
        // No other core is ever hidden by the assistant.
        listOf("firefox", "tor", "psiphon", "lantern", "sstp").forEach { id ->
            DialerMode.entries.forEach { mode -> assertFalse(hiddenByDialer(id, mode)) }
        }
    }

}
