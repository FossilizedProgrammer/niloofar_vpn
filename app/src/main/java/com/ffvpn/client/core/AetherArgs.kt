package com.ffvpn.client.core

import java.io.File
import java.util.Locale

/**
 * The one place that knows how Aether is asked to run, for both the Aether
 * core and the Aether relay. Begzar's MASQUE hop is the model: one hop, MASQUE
 * over HTTP/2 by default, IPv4 only, a full scan for a gateway, and no SNI or
 * MTU override unless the user set one (this app sets none). The engine only
 * reports ready once a request has crossed the tunnel, so readiness here is a
 * real SOCKS5 CONNECT plus a TLS handshake, never a log line alone.
 *
 * The exit is foreign when it can be: Aether first runs as gool, a WireGuard
 * hop inside the MASQUE tunnel, dialled out through a public NAT64 in another
 * country (the Netherlands, Britain, Finland or the United States), so
 * Cloudflare puts the exit there instead of here. `--exit-loc !IR` refuses
 * any gool tunnel whose exit lands in Iran, the direct-NAT64 fallback
 * included, so the socks port is only exposed with a non-Iran exit.
 *
 * If the foreign exit cannot be had, the hunt falls back to plain MASQUE over
 * HTTP/2 with no exit-loc, which exits in Iran: slower to want, still a
 * working tunnel. The ladder therefore tries gool first and MASQUE second,
 * and keeps cycling while the setting holds, because a NAT64 that refused
 * just now can answer on the next hunt.
 */
internal object AetherArgs {
    const val ENGINE_VERSION = "2.5.0"

    private const val IDENTITY_FILE = "identity.toml"

    /** The identity the engine registers once and reuses on every start. */
    fun identityFile(workDir: File): File = File(workDir, IDENTITY_FILE)

    /**
     * HTTP/2 first, as Begzar's default chain does. The scan itself tries
     * several names and openers and keeps what answers, so an HTTP/3 stage
     * after it would only repeat the same hunt on a second carrier.
     */
    fun goolArgs(bindAddress: String, workDir: File): List<String> = listOf(
        "--bind", bindAddress,
        "--config", identityFile(workDir).absolutePath,
        "--log-level", "info",
        "--scan", "balanced",
        "--gool",
        "--h2",
        "-4",
        "--quick-reconnect",
        "--fragment",
        "--exit-loc", "!IR"
    )

    /** Plain MASQUE over HTTP/2, no exit-loc: the exit stays where the line is (Iran). */
    fun masqueArgs(bindAddress: String, workDir: File): List<String> = listOf(
        "--bind", bindAddress,
        "--config", identityFile(workDir).absolutePath,
        "--log-level", "info",
        "--scan", "balanced",
        "--masque",
        "--h2",
        "-4",
        "--quick-reconnect",
        "--fragment"
    )

    /** Aether 2.5.0 serving line, kept only as a diagnostic marker. */
    const val SERVING_MARKER = "socks5 server listening"

    private val EXIT_IP = Regex("""exit:\s*(\d{1,3}(?:\.\d{1,3}){3})""")
    private val EXIT_CC_AFTER_IP = Regex("""exit:\s*\d{1,3}(?:\.\d{1,3}){3}\s*,\s*([A-Z]{2})\b""")
    private val EXIT_CC = Regex(
        """exit location (?:is|changed to) ([A-Z]{2})\b|exit location ([A-Z]{2}) accepted"""
    )

    /**
     * Aether already asks Cloudflare where the tunnel comes out and prints it
     * (`gool exit: 104.28.x.x, NL via AMS` for the foreign exit, the same
     * `exit:` line for plain MASQUE, and an `exit location NL accepted` line
     * when the country is checked). That line is written into the state the
     * home screen reads, so the address and its country show even when the
     * app's own echo query gets no answer through the foreign exit. A later
     * echo answer (city included) still replaces what is here.
     */
    fun noteExitFromLine(line: String) {
        if (!line.contains("exit:", ignoreCase = true) &&
            !line.contains("exit location", ignoreCase = true)
        ) return
        val ip = EXIT_IP.find(line)?.groupValues?.getOrNull(1).orEmpty()
        val cc = EXIT_CC_AFTER_IP.find(line)?.groupValues?.getOrNull(1)?.ifBlank { null }
            ?: EXIT_CC.find(line)?.let { m ->
                m.groupValues.drop(1).firstOrNull { it.length == 2 }
            }
        if (ip.isBlank() && cc.isNullOrBlank()) return
        val place = cc?.let {
            runCatching { Locale("", it).getDisplayCountry(Locale.ENGLISH) }
                .getOrNull()?.ifBlank { null } ?: it
        }.orEmpty()
        AppState.update { state ->
            state.copy(
                exitIp = ip.ifBlank { state.exitIp },
                exitPlace = place.ifBlank { state.exitPlace }
            )
        }
    }

    /** How long one hunt gets before the caller gives up or retries. */
    const val STAGE_MS = 120_000L

    /** Breathing room between hunts, so a dead network is not hammered. */
    const val CYCLE_PAUSE_MS = 5_000L

    /** The chain engine is up once a request has crossed it (75 s there). */
    const val READY_TIMEOUT_MS = 75_000L

    /** Waited after the engine says it is running, before probing through it. */
    const val READY_GRACE_MS = 250L

    /** How often the engine process is checked while it starts. */
    const val POLL_MS = 500L

    /** Host the readiness probe asks through the tunnel. */
    const val PROBE_HOST = "www.google.com"

    const val PROBE_PORT = 443
}
