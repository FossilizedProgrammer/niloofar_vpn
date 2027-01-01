package com.ffvpn.client.core

import java.io.File
import java.util.Locale

/**
 * The one place that knows how Aether is asked to run, for both the Aether
 * core and the Aether relay. The MASQUE hop is one hop, MASQUE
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

    private const val IDENTITY_FILE = "aether.toml"

    /** The identity the engine registers once and reuses on every start. */
    fun identityFile(workDir: File): File = File(workDir, IDENTITY_FILE)

    /**
     * Earlier builds named the identity identity.toml; the current
     * profile uses aether.toml (siblings aether-masque.toml etc.).
     * Copy any legacy identity files over once so the registered WARP
     * identity is preserved under the current naming.
     */
    fun migrateLegacyIdentity(workDir: File) {
        val pairs = listOf(
            "identity.toml" to "aether.toml",
            "identity-masque.toml" to "aether-masque.toml",
            "identity-masque-gool.toml" to "aether-masque-gool.toml",
            "identity-secondary.toml" to "aether-secondary.toml",
            "identity-masque-secondary.toml" to "aether-masque-secondary.toml"
        )
        for ((old, new) in pairs) {
            val from = File(workDir, old); val to = File(workDir, new)
            if (from.isFile && !to.exists()) runCatching { from.copyTo(to) }
        }
    }

    /**
     * Process environment: strip inherited proxy /
     * AETHER_* / RUST_LOG overrides and point TMPDIR at the app cache
     * (Android has no writable /tmp; the Rust core honours TMPDIR).
     */
    fun applyCleanEnv(builder: ProcessBuilder, cacheDir: File) {
        val env = builder.environment()
        env.keys.filter { key ->
            val name = key.uppercase()
            name.startsWith("AETHER_") || name in setOf(
                "HTTP_PROXY", "HTTPS_PROXY", "ALL_PROXY", "SOCKS_PROXY",
                "NO_PROXY", "RUST_LOG", "SSL_CERT_FILE"
            )
        }.forEach { env.remove(it) }
        env["TMPDIR"] = cacheDir.absolutePath
    }

    /**
     * HTTP/2 first. The scan itself tries
     * several names and openers and keeps what answers, so an HTTP/3 stage
     * after it would only repeat the same hunt on a second carrier.
     */
    fun goolArgs(bindAddress: String, workDir: File, peer: String? = null): List<String> = listOf(
        "--bind", bindAddress,
        "--config", identityFile(workDir).absolutePath,
        "--log-level", "info",
        "--scan", "balanced",
        "--gool",
        // HTTP/3 with the opener: the scan that answers on this network.
        // HTTP/2 scanned thousands of candidates with no opener and
        // found nothing inside the stage budget.
        "--h3",
        "--opener", "auto",
        "-4",
        if (hasProbeFailedGateway(workDir)) "--no-quick-reconnect" else "--quick-reconnect",
        "--fragment",
        "--exit-loc", "!IR"
    ) + peerArgs(peer)

    /**
     * Default Aether profile: plain MASQUE over
     * HTTP/3, balanced scan, IPv4, keepalive 5, config aether.toml,
     * no log-level / fragment / exit-loc / quick-reconnect. Runs
     * first with a 300 s ready budget; gool and MASQUE/HTTP-2 stay
     * as fallbacks. Aether core itself is CluvexStudio/Aether
     * v2.5.0, AGPL-3.0, unmodified.
     */
    fun defaultArgs(bindAddress: String, workDir: File, peer: String? = null): List<String> =
        listOf(
            "--bind", bindAddress,
            "--config", identityFile(workDir).absolutePath,
            "--scan", "balanced",
            "--ip", "v4",
            "--protocol", "masque",
            "--h3",
            "--opener", "auto",
            "--keepalive", "5"
        ) + (if (hasProbeFailedGateway(workDir)) listOf("--no-quick-reconnect") else emptyList()) +
            peerArgs(peer)

    /**
     * A gateway already found by a scan and not excluded, forced with
     * --peer so selection never lands on an excluded gateway first.
     */
    fun peerArgs(peer: String?): List<String> =
        if (peer.isNullOrBlank()) emptyList() else listOf("--peer", peer)

    private val CANDIDATE_LINE = Regex("""candidate ok\s+(\S+)""")

    /** A gateway a scan found answering, in the order it answered. */
    fun candidateFromLine(line: String): String? =
        CANDIDATE_LINE.find(line)?.groupValues?.getOrNull(1)?.trim('(', ')', ',', ';')

    // --- probe-failed gateway memory -------------------------------------
    // The core caches its last gateway (aether-lastconn.toml) and reuses
    // it on the next start. When our through-tunnel probe fails on that
    // gateway, it must never be reused: remember it, delete the cache,
    // and force a fresh scan (--no-quick-reconnect) until a probe passes.
    private const val PROBE_FAILED_FILE = "probe-failed-gateway.txt"

    fun hasProbeFailedGateway(workDir: File): Boolean =
        File(workDir, PROBE_FAILED_FILE).let { it.isFile && it.length() > 0 }

    /** Gateways whose tunnel failed a through-tunnel probe, one per line. */
    fun probeFailedGateways(workDir: File): Set<String> = runCatching {
        File(workDir, PROBE_FAILED_FILE).readLines()
            .map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }.getOrDefault(emptySet())

    fun isProbeFailedGateway(workDir: File, gateway: String): Boolean =
        gateway.isNotBlank() && gateway in probeFailedGateways(workDir)

    fun markProbeFailedGateway(workDir: File, gateway: String) {
        if (gateway.isNotBlank()) {
            runCatching {
                val kept = (probeFailedGateways(workDir) + gateway).toList().takeLast(16)
                File(workDir, PROBE_FAILED_FILE).writeText(kept.joinToString("\n"))
            }
        } else if (!hasProbeFailedGateway(workDir)) {
            runCatching { File(workDir, PROBE_FAILED_FILE).writeText("unknown") }
        }
        forgetCachedGateway(workDir)
    }

    // --- foreign-exit preference --------------------------------------
    // A plain MASQUE tunnel that exits in Iran and then fails the
    // settled probe should not be retried first on the next attempt:
    // the gool stage (foreign exit) goes first until a tunnel passes.
    private const val PREFER_GOOL_FILE = "prefer-gool.txt"

    fun preferGool(workDir: File): Boolean = File(workDir, PREFER_GOOL_FILE).isFile

    fun setPreferGool(workDir: File, prefer: Boolean) {
        runCatching {
            val file = File(workDir, PREFER_GOOL_FILE)
            if (prefer) file.writeText("1") else file.delete()
        }
    }

    fun clearProbeFailedGateway(workDir: File) {
        runCatching { File(workDir, PROBE_FAILED_FILE).delete() }
    }

    /** Delete the core's last-connection cache (both namings). */
    fun forgetCachedGateway(workDir: File) {
        listOf("aether-lastconn.toml", "identity-lastconn.toml").forEach {
            runCatching { File(workDir, it).delete() }
        }
    }

    private val GATEWAY_LINE = Regex(
        "(?:selected MASQUE gateway|cached gateway|using cloudflare edge)\\s+(\\S+)"
    )

    fun gatewayFromLine(line: String): String? =
        GATEWAY_LINE.find(line)?.groupValues?.getOrNull(1)?.trim('(', ')', ',', ';')


    /** Ready budget for the first stage. */
    const val DEFAULT_STAGE_MS = 300_000L

    /** Plain MASQUE over HTTP/2, no exit-loc: the exit stays where the line is (Iran). */
    fun masqueArgs(bindAddress: String, workDir: File, peer: String? = null): List<String> = listOf(
        "--bind", bindAddress,
        "--config", identityFile(workDir).absolutePath,
        "--log-level", "info",
        "--scan", "balanced",
        "--masque",
        "--h3",
        "--opener", "auto",
        "-4",
        if (hasProbeFailedGateway(workDir)) "--no-quick-reconnect" else "--quick-reconnect",
        "--fragment"
    ) + peerArgs(peer)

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
    /** Returns the exit country code from the line, if it carries one. */
    fun noteExitFromLine(line: String): String? {
        if (!line.contains("exit:", ignoreCase = true) &&
            !line.contains("exit location", ignoreCase = true)
        ) return null
        val ip = EXIT_IP.find(line)?.groupValues?.getOrNull(1).orEmpty()
        val cc = EXIT_CC_AFTER_IP.find(line)?.groupValues?.getOrNull(1)?.ifBlank { null }
            ?: EXIT_CC.find(line)?.let { m ->
                m.groupValues.drop(1).firstOrNull { it.length == 2 }
            }
        if (ip.isBlank() && cc.isNullOrBlank()) return null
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
        return cc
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
