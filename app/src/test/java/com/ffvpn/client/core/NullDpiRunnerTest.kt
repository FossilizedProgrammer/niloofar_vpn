package com.ffvpn.client.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The NullDPI core is a command line, a port policy and an address. These hold
 * the exact command line the engines' dials ride on, the port policy that keeps
 * the core off the app's own user-editable ports, and the socks5:// URL the
 * Firefox engine receives through --dial-proxy.
 */
class NullDpiRunnerTest {
    @Test
    fun argsCarryServeSocksPortStrategyAndTheParentWatchOnly() {
        // Everything the core can default — the resolver, its budget — is left
        // to the core, so the app's tunnel is the CLI's tunnel by construction.
        val args = NullDpiSpec.args("/x/libnulldpi.so", 10809, 4242L)
        assertEquals(
            listOf(
                "/x/libnulldpi.so",
                "serve",
                "--port", "0",
                "--socks-port", "10809",
                "--strategy", "oob:+sni",
                "--parent-pid", "4242"
            ),
            args
        )
    }

    @Test
    fun untilAStrategyIsPickedTheCoreUsesOobAtTheSni() {
        assertEquals("oob:+sni", NullDpiStrategies.DEFAULT)
        assertEquals("oob:+sni", NullDpiStrategies.effective(""))
        assertEquals("split:+sni", NullDpiStrategies.effective("split:+sni"))
        assertTrue(NullDpiStrategies.choices.any { it.id == NullDpiStrategies.DEFAULT })
    }

    @Test
    fun everyBuiltInTheEngineTakesWithoutRootIsOffered() {
        // The engine's own list, minus the raw-packet shapes an app has no
        // CAP_NET_RAW for: a picker that leaves one out hides a working shape.
        val offered = NullDpiStrategies.choices.map { it.id }.toSet()
        listOf(
            "none", "first-byte", "sni-split", "split:+sni", "split:+sni_end",
            "split:1", "tlsrec:+sni", "tlsrec:-1+sni_end", "disorder",
            "disorder:+sni", "oob:+sni", "oob:+sni_end", "chunk:1", "chunk:100",
            "tlsminor:1", "tlsrec:-1+sni_end/disorder:+sni"
        ).forEach { assertTrue("$it is missing", it in offered) }
        assertTrue(NullDpiStrategies.choices.none { it.id.startsWith("fake") })
    }

    @Test
    fun aTypedChainIsAcceptedExactlyAsTheEngineTakesIt() {
        assertEquals(null, NullDpiStrategies.problemWith("tlsrec:-1+sni_end/disorder:+sni"))
        assertEquals(null, NullDpiStrategies.problemWith("chunk:1"))
        assertEquals(null, NullDpiStrategies.problemWith("sni-split:50"))
        assertEquals("fake", NullDpiStrategies.problemWith("fake"))
        assertEquals("split:onward", NullDpiStrategies.problemWith("split:onward"))
        assertEquals(null, NullDpiStrategies.problemWith(""))
    }

    @Test
    fun portsDifferingFromTheEnginePortsAreTakenInOrder() {
        assertEquals(
            listOf(10809, 10810, 10811),
            NullDpiSpec.usablePorts(listOf(10809, 10810, 10811), 1080, 8080)
        )
    }

    @Test
    fun aPortTheUserPinnedForTheEngineIsSkipped() {
        // The user's own SOCKS port may sit anywhere in 1024..65535, including
        // on a port the core would otherwise take.
        assertEquals(
            listOf(10810, 10811),
            NullDpiSpec.usablePorts(listOf(10809, 10810, 10811), 10809, 8080)
        )
        assertEquals(
            listOf(10809, 10811),
            NullDpiSpec.usablePorts(listOf(10809, 10810, 10811), 1080, 10810)
        )
    }

    @Test
    fun emptyCandidatesLeaveNoPorts() {
        assertTrue(NullDpiSpec.usablePorts(emptyList(), 1080, 8080).isEmpty())
    }

    @Test
    fun candidatesAreNeverRepeated() {
        assertEquals(
            listOf(10809, 10810, 10811),
            NullDpiSpec.usablePorts(listOf(10809, 10810, 10810, 10809, 10811), 1080, 8080)
        )
    }

    @Test
    fun theDialProxyUrlPointsAtTheRunnerAddress() {
        // The URL the Firefox engine hands to --dial-proxy; the NullDPI core
        // and the ffvpn engine both accept socks5:// and nothing else here.
        assertEquals("socks5://127.0.0.1:10809", NullDpiSpec.dialProxyUrl("127.0.0.1:10809"))
        assertEquals("socks5://127.0.0.1:10810", NullDpiSpec.dialProxyUrl("127.0.0.1:10810"))
    }
}
