package com.ffvpn.client.core

import android.content.Context
import android.os.SystemClock
import com.ffvpn.client.Texts
import com.multicore.vpn.tunnel.Tun2Socks
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Engine for open or lightly filtered networks. A bundled Aether 2.5.0 process
 * first runs gool (a WireGuard hop inside MASQUE over HTTP/2, IPv4 only, full
 * scan, no SNI or MTU override) whose exit Cloudflare places abroad through a
 * public NAT64 and never in Iran: Aether refuses any gool tunnel whose exit
 * lands there. If the foreign exit cannot be had, the second stage is plain
 * MASQUE over HTTP/2 with no exit-loc, which exits in Iran. It serves a local
 * SOCKS5 proxy and only counts as ready once a real request has crossed the
 * tunnel; TUN traffic is handed to it by the userspace tunnel bridge.
 */
class AetherCore : VpnCore {
    override val id = "aether"
    override val proxyAddress get() = Prefs.socksAddress

    @Volatile
    private var context: Context? = null

    @Volatile
    private var listener: ((Int, String, String) -> Unit)? = null

    @Volatile
    private var process: Process? = null

    @Volatile
    private var stopping = true

    @Volatile
    private var vpnStarted = false

    @Volatile
    private var lastLine = ""

    @Volatile
    private var serving = false

    @Volatile
    private var gateway = ""

    @Volatile
    private var exitCountry = ""

    /** Gateways the last scan found answering, in answer order. */
    private val foundGateways = mutableListOf<String>()

    override fun init(context: Context) {
        this.context = context.applicationContext
        workDir.mkdirs()
        AppState.log("engine $id binary=${binary.exists()} abi=${android.os.Build.SUPPORTED_ABIS.firstOrNull()}")
    }

    override fun setSocketProtector(protector: ((Int) -> Boolean)?) = Unit

    override fun setStatusListener(listener: ((Int, String, String) -> Unit)?) {
        this.listener = listener
    }

    override fun connect(): String? {
        val executable = binary
        if (!executable.exists()) return Texts.engineMissing
        workDir.mkdirs()
        AetherArgs.migrateLegacyIdentity(workDir)
        stopping = false
        stopVpn()

        // After an Iran-exit tunnel failed the settled probe, the
        // foreign exit goes first instead of retrying the same path.
        val goolFirst = AetherArgs.preferGool(workDir)
        var result: String?
        if (goolFirst) {
            AppState.log("engine $id previous Iran-exit tunnel failed; trying gool (foreign exit) first")
            emit(1002, "gool scan (foreign exit)", "")
            result = runStageTryingNext(executable, { peer -> goolArgs(peer) }, AetherArgs.STAGE_MS)
            if (stopping) return null
            if (result != null) {
                AppState.log("engine $id gool stage: $result — falling back to default profile")
                emit(1002, "masque scan (default profile)", "")
                result = runStageTryingNext(executable, { peer -> defaultArgs(peer) }, AetherArgs.DEFAULT_STAGE_MS)
                if (stopping) return null
            }
        } else {
            emit(1002, "masque scan (default profile)", "")
            result = runStageTryingNext(executable, { peer -> defaultArgs(peer) }, AetherArgs.DEFAULT_STAGE_MS)
            if (stopping) return null
            if (result != null) {
                AppState.log("engine $id default stage: $result — falling back to gool (foreign exit)")
                emit(1002, "gool scan (foreign exit)", "")
                result = runStageTryingNext(executable, { peer -> goolArgs(peer) }, AetherArgs.STAGE_MS)
                if (stopping) return null
            }
        }
        if (result != null) {
            AppState.log("engine $id gool stage: $result — falling back to plain MASQUE (Iran exit)")
            emit(1002, "masque scan (Iran exit)", "")
            result = runStageTryingNext(executable, { peer -> masqueArgs(peer) }, AetherArgs.STAGE_MS)
            if (stopping) return null
        }
        if (result == null) {
            emit(1004, "ready", "")
            return null
        }
        AppState.log("engine $id masque stage: $result")
        return Texts.endpointNotFound
    }

    override fun disconnect() {
        stopping = true
        stopVpn()
        destroyProcess()
    }

    override fun onReachabilityPassed() {
        // Only a tunnel that passed the full settled check earns back
        // the cached-gateway fast path and the default stage order.
        AetherArgs.clearProbeFailedGateway(workDir)
        AetherArgs.setPreferGool(workDir, false)
    }

    override fun onReachabilityFailed() {
        // Exclude this gateway and forget the cached last connection,
        // so the next attempt cannot reuse the gateway that just
        // failed the settled probe.
        AppState.log(
            "engine $id excluding gateway $gateway after failed reachability " +
                "(exit country ${exitCountry.ifBlank { "unknown" }}); cached gateway cleared"
        )
        AetherArgs.markProbeFailedGateway(workDir, gateway)
        if (exitCountry.equals("IR", ignoreCase = true)) {
            AetherArgs.setPreferGool(workDir, true)
        }
    }

    override fun startVpn(fd: Int): String? {
        val config = writeTunnelConfig()
        val started = try {
            Tun2Socks.TProxyStartService(config.absolutePath, fd)
        } catch (t: Throwable) {
            AppState.log("engine $id tunnel bridge: ${t.message ?: t.javaClass.simpleName}")
            false
        }
        if (!started) {
            return Texts.tunnelFailed
        }
        vpnStarted = true
        repeat(15) {
            Thread.sleep(100L)
            if (runCatching { Tun2Socks.TProxyIsRunning() }.getOrDefault(false)) {
                AppState.log("engine $id tunnel bridge started")
                return null
            }
        }
        stopVpn()
        return Texts.tunnelFailed
    }

    override fun stopVpn() {
        if (!vpnStarted) return
        vpnStarted = false
        runCatching { Tun2Socks.TProxyStopService() }
            .onFailure { AppState.log("engine $id tunnel stop: ${it.message}") }
    }

    override fun isRunning(): Boolean {
        val alive = process?.isAlive == true
        return alive || (vpnStarted && runCatching { Tun2Socks.TProxyIsRunning() }.getOrDefault(false))
    }

    override fun isVpnRunning(): Boolean =
        vpnStarted && runCatching { Tun2Socks.TProxyIsRunning() }.getOrDefault(false)

    /**
     * One stage, but an excluded or probe-failed gateway does not end it:
     * the next gateway the same scan already found answering is forced
     * with --peer on the retry, so exclusion is applied before selection
     * and the stage only gives up when no found gateway is left. Jumping
     * straight to the next stage threw away working gateways the scan
     * had just found.
     */
    private fun runStageTryingNext(
        executable: File,
        argsFor: (String?) -> List<String>,
        timeoutMs: Long
    ): String? {
        var peer: String? = null
        var rescanned = false
        val tried = mutableSetOf<String>()
        while (true) {
            val result = runStage(executable, argsFor(peer), timeoutMs, resetFound = peer == null)
            if (result == null || stopping) return result
            val retryable = result.startsWith("excluded gateway") ||
                result.startsWith("probe failed on gateway")
            if (!retryable) return result
            peer?.let { tried += it }
            val next = synchronized(foundGateways) { foundGateways.toList() }
                .firstOrNull { it !in tried && !AetherArgs.isProbeFailedGateway(workDir, it) }
            if (next == null) {
                // A cached gateway failed before any scan ran, so there
                // is no found list yet: rescan this stage once (the
                // exclusion is already saved, so selection skips it via
                // the next-found retry) instead of jumping stages.
                if (!rescanned && peer == null) {
                    rescanned = true
                    AppState.log("engine $id rescanning the same stage for the next gateway")
                    continue
                }
                return result
            }
            AppState.log(
                "engine $id trying next found gateway $next in the same stage " +
                    "(excluded gateways skipped before selection)"
            )
            peer = next
        }
    }

    private fun runStage(
        executable: File,
        args: List<String>,
        timeoutMs: Long,
        resetFound: Boolean = true
    ): String? {
        destroyProcess()
        serving = false
        gateway = ""
        exitCountry = ""
        if (resetFound) synchronized(foundGateways) { foundGateways.clear() }
        val startedAt = SystemClock.elapsedRealtime()
        val child = try {
            ProcessBuilder(listOf(executable.absolutePath) + args)
                .directory(workDir)
                .redirectErrorStream(true)
                .also { AetherArgs.applyCleanEnv(it, appContext.cacheDir) }
                .start()
        } catch (t: Throwable) {
            return t.message ?: t.javaClass.simpleName
        }
        process = child
        pumpLogs(child)
        var lastProbeAt = 0L
        var probeFailures = 0
        while (!stopping) {
            if (!child.isAlive) {
                val code = runCatching { child.exitValue() }.getOrNull()
                return "process exited ($code) ${lastLine.take(160)}".trim()
            }
            // A gateway excluded by an earlier settled-probe failure
            // must not be reused, cached or freshly scanned: abandon
            // this stage so the next one (foreign exit) gets its turn.
            if (AetherArgs.isProbeFailedGateway(workDir, gateway)) {
                AppState.log("engine $id gateway $gateway is excluded; skipping to next stage")
                destroyProcess()
                return "excluded gateway $gateway"
            }
            // Ready when the SOCKS5 greeting answers and a request
            // crosses: the core only opens its proxy once the tunnel
            // is validated end to end.
            val now = SystemClock.elapsedRealtime()
            if (now - lastProbeAt >= PROBE_RETRY_MS) {
                lastProbeAt = now
                if (socksGreets(Prefs.socksPort)) {
                    // Greeting alone is not enough on this network: the
                    // tunnel can validate yet carry no usable traffic
                    // (probe SSL timeout). Fail fast — two short probes,
                    // then the next stage — instead of burning the whole
                    // stage budget on a dead gateway.
                    // An Iran exit that cannot carry the probe is not
                    // going to start: one short probe, then the next
                    // found gateway, instead of two long timeouts.
                    val iranExit = exitCountry.equals("IR", ignoreCase = true)
                    val crossed = SocksProbe.tlsHandshake(
                        Prefs.socksPort, AetherArgs.PROBE_HOST,
                        AetherArgs.PROBE_PORT,
                        if (iranExit) IR_PROBE_TIMEOUT_MS else PROBE_TIMEOUT_MS
                    )
                    if (crossed != null) {
                        // Not cleared here: the settled reachability
                        // check still has to pass (onReachabilityPassed).
                        return null
                    }
                    probeFailures++
                    AppState.log(
                        "engine $id probe failed ($probeFailures/$PROBE_MAX_FAILURES) gateway=$gateway"
                    )
                    if (probeFailures >= if (iranExit) 1 else PROBE_MAX_FAILURES) {
                        AetherArgs.markProbeFailedGateway(workDir, gateway)
                        destroyProcess()
                        return "probe failed on gateway $gateway; trying next stage"
                    }
                }
            }
            if (SystemClock.elapsedRealtime() - startedAt >= timeoutMs) {
                destroyProcess()
                return "scan timed out after ${timeoutMs / 1000}s"
            }
            try {
                Thread.sleep(300L)
            } catch (_: InterruptedException) {
                break
            }
        }
        destroyProcess()
        return null
    }

    private fun pumpLogs(child: Process) {
        EngineProc.attach(
            child,
            Thread {
                runCatching {
                    // Not `use`d: the stream is closed by EngineProc, once the
                    // child is dead and can no longer write into it.
                    val reader = child.inputStream.bufferedReader()
                    while (true) {
                        val line = runCatching { reader.readLine() }.getOrNull() ?: break
                        lastLine = line.trim()
                        if (lastLine.contains(AetherArgs.SERVING_MARKER, ignoreCase = true)) {
                            serving = true
                        }
                        AetherArgs.gatewayFromLine(lastLine)?.let { gateway = it }
                        AetherArgs.candidateFromLine(lastLine)?.let { candidate ->
                            synchronized(foundGateways) {
                                if (candidate !in foundGateways) foundGateways += candidate
                            }
                        }
                        AetherArgs.noteExitFromLine(lastLine)?.let { exitCountry = it }
                        AppState.log("engine $id: $lastLine")
                    }
                }
            }.apply {
                isDaemon = true
                name = "aether-log"
                start()
            }
        )
    }

    private fun destroyProcess() {
        val child = process ?: return
        process = null
        EngineProc.shutdown(child, { AppState.log("engine $id $it") }, "aether")
        lastLine = ""
        serving = false
    }

    private fun emit(code: Int, message: String, data: String) {
        listener?.invoke(code, message, data)
    }

    /** SOCKS5 greeting readiness check. */
    private fun socksGreets(port: Int): Boolean = runCatching {
        Socket().use { socket ->
            socket.connect(InetSocketAddress(Prefs.LOOPBACK, port), HANDSHAKE_TIMEOUT_MS)
            socket.soTimeout = HANDSHAKE_TIMEOUT_MS
            socket.getOutputStream().write(byteArrayOf(5, 1, 0))
            socket.getOutputStream().flush()
            val reply = ByteArray(2); var read = 0
            while (read < 2) {
                val n = socket.getInputStream().read(reply, read, 2 - read)
                if (n < 0) break; read += n
            }
            read == 2 && reply[0] == 5.toByte() && reply[1] == 0.toByte()
        }
    }.getOrDefault(false)

    /** Default profile first ([AetherArgs.defaultArgs]), shared with the relay. */
    private fun defaultArgs(peer: String? = null): List<String> =
        AetherArgs.defaultArgs(Prefs.socksAddress, workDir, peer)

    /** Foreign exit fallback ([AetherArgs.goolArgs]), shared with the relay. */
    private fun goolArgs(peer: String? = null): List<String> =
        AetherArgs.goolArgs(Prefs.socksAddress, workDir, peer)

    /** Local exit fallback ([AetherArgs.masqueArgs]), shared with the relay. */
    private fun masqueArgs(peer: String? = null): List<String> =
        AetherArgs.masqueArgs(Prefs.socksAddress, workDir, peer)

    private fun writeTunnelConfig(): File {
        val file = File(workDir, TUNNEL_FILE)
        file.writeText(
            """
            tunnel:
              mtu: 1500
              ipv4: 172.19.0.2
              ipv6: 'fd00::2'
              icmp: 'reply'
            socks5:
              address: $LOOPBACK
              port: ${Prefs.socksPort}
              udp: 'udp'
            misc:
              task-stack-size: 32768
              log-level: warn
            """.trimIndent()
        )
        return file
    }

    private val appContext: Context
        get() = context ?: error("AetherCore.init() was not called")

    private val workDir: File
        get() = File(appContext.filesDir, "aether")

    private val binary: File
        get() = File(appContext.applicationInfo.nativeLibraryDir, "libaether.so")

    private companion object {
        const val LOOPBACK = "127.0.0.1"
        const val TUNNEL_FILE = "tunnel.yml"
        const val HANDSHAKE_TIMEOUT_MS = 500
        const val PROBE_TIMEOUT_MS = 6_000
        const val IR_PROBE_TIMEOUT_MS = 3_000
        const val PROBE_MAX_FAILURES = 2
        const val PROBE_RETRY_MS = 1_000L
    }
}
