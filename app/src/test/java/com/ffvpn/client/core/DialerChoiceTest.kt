package com.ffvpn.client.core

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
    fun theRelayHidesAether() {
        // With the Aether relay picked, the Aether engine is the relay.
        assertTrue(hiddenByDialer("aether", DialerMode.AETHER))
        assertFalse(hiddenByDialer("aether", DialerMode.NONE))
    }

    @Test
    fun noOtherCoreIsHiddenByTheAssistant() {
        // No other core is ever hidden by the assistant.
        listOf("firefox", "tor", "psiphon", "sunlion", "lantern", "sstp").forEach { id ->
            DialerMode.entries.forEach { mode -> assertFalse(hiddenByDialer(id, mode)) }
        }
    }
}
