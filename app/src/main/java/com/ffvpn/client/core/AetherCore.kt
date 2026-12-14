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
        stopping = false
        stopVpn()

        emit(1002, "gool scan (foreign exit)", "")
        var result = runStage(executable, goolArgs(), AetherArgs.STAGE_MS)
        if (stopping) return null
        if (result != null) {
            AppState.log("engine $id gool stage: $result — falling back to plain MASQUE (Iran exit)")
            emit(1002, "masque scan (Iran exit)", "")
        }
        if (result != null) {
            result = runStage(executable, masqueArgs(), AetherArgs.STAGE_MS)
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

    private fun runStage(executable: File, args: List<String>, timeoutMs: Long): String? {
        destroyProcess()
        serving = false
        val startedAt = SystemClock.elapsedRealtime()
        val child = try {
            ProcessBuilder(listOf(executable.absolutePath) + args)
                .directory(workDir)
                .redirectErrorStream(true)
                .also { CaBundle.applyTo(it) }
                .start()
        } catch (t: Throwable) {
            return t.message ?: t.javaClass.simpleName
        }
        process = child
        pumpLogs(child)
        var lastProbeAt = 0L
        while (!stopping) {
            if (!child.isAlive) {
                val code = runCatching { child.exitValue() }.getOrNull()
                return "process exited ($code) ${lastLine.take(160)}".trim()
            }
            // Ready only once a request has crossed the tunnel, as Begzar's
            // chain engine reports it: the listening line (or an answering
            // port) opens the gate, a TLS handshake through the SOCKS port
            // decides. A blocked data plane keeps the hunt on its budget.
            val now = SystemClock.elapsedRealtime()
            if ((serving || portAccepts(Prefs.socksPort)) &&
                now - lastProbeAt >= PROBE_RETRY_MS
            ) {
                lastProbeAt = now
                val crossed = SocksProbe.tlsHandshake(
                    Prefs.socksPort,
                    AetherArgs.PROBE_HOST,
                    AetherArgs.PROBE_PORT,
                    PROBE_TIMEOUT_MS
                )
                if (crossed != null) return null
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
                        AetherArgs.noteExitFromLine(lastLine)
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

    /** TCP connect only: is something answering on the SOCKS port yet? */
    private fun portAccepts(port: Int): Boolean = runCatching {
        Socket().use { it.connect(InetSocketAddress(Prefs.LOOPBACK, port), HANDSHAKE_TIMEOUT_MS) }
        true
    }.getOrDefault(false)

    /** Foreign exit first ([AetherArgs.goolArgs]), shared with the relay. */
    private fun goolArgs(): List<String> =
        AetherArgs.goolArgs(Prefs.socksAddress, workDir)

    /** Local exit fallback ([AetherArgs.masqueArgs]), shared with the relay. */
    private fun masqueArgs(): List<String> =
        AetherArgs.masqueArgs(Prefs.socksAddress, workDir)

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
        const val PROBE_TIMEOUT_MS = 12_000
        const val PROBE_RETRY_MS = 1_000L
    }
}
