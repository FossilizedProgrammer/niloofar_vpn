package com.ffvpn.client.core

import android.content.Context
import com.ffvpn.client.Texts
import com.multicore.vpn.tunnel.Tun2Socks
import java.io.File

/**
 * NullDPI as a tunnel of its own, for the install that keeps the assistant off.
 *
 * The core is a local SOCKS5 proxy that reshapes the opening packet of every
 * connection it carries. It has no exit: the traffic leaves the phone from this
 * phone's own address, so what it buys is narrow, and the line under the picker
 * says so — a filter that matches the domain name in the handshake is bypassed,
 * while an address that is blocked outright stays blocked. It is the core for a
 * link that filters names and not addresses.
 *
 * The process belongs to [NullDpiRunner], so the same stop that ends the
 * assistant ends this, but it starts here: the service only starts the assistant
 * when the setting picks one, and this core is offered exactly when it does not.
 */
class NullDpiCore : VpnCore {
    override val id = "nulldpi"

    override val proxyAddress get() = NullDpiRunner.proxyAddress ?: Prefs.socksAddress

    /**
     * The proxy is TCP only — it has no UDP associate — so name lookups are
     * answered by the tunnel bridge's mapped DNS and carried to the resolver
     * over TCP, the way Tor's are.
     */
    override val vpnDnsServers: List<String> = listOf(MAPPED_DNS)

    /**
     * The default check site is YouTube, whose own addresses are blocked on
     * exactly the links this core exists for. A site that is reached by address
     * proves the path without asking the core to do the one thing it cannot.
     */
    override val probeHost: String = "example.com"

    /**
     * The engine dials names through DoH with an empty cache on every start: the
     * first CONNECT of a session can spend fifteen seconds resolving before it
     * replies at all, and the ones after it are answered in a fifth of a second.
     * A six-second probe would call that tunnel dead and restart it, which starts
     * the cold cache over — so this core gets a window that covers the first dial.
     */
    override val trafficProbeTimeoutMs: Int = 30_000

    @Volatile
    private var context: Context? = null

    @Volatile
    private var listener: ((Int, String, String) -> Unit)? = null

    @Volatile
    private var stopping = true

    @Volatile
    private var vpnStarted = false

    override fun init(context: Context) {
        this.context = context.applicationContext
        workDir.mkdirs()
        AppState.log("engine $id binary=${binary.exists()}")
    }

    override fun setSocketProtector(protector: ((Int) -> Boolean)?) = Unit

    override fun setStatusListener(listener: ((Int, String, String) -> Unit)?) {
        this.listener = listener
    }

    /**
     * The SOCKS greeting is the whole readiness test: the core exists to make
     * dialing work on a link where a full reachability check fails for exactly
     * the right reason, and it has no exit of its own to carry a probe to.
     */
    override fun connect(): String? {
        if (!binary.exists()) return Texts.engineMissing
        workDir.mkdirs()
        stopping = false
        stopVpn()
        emit(1002, "starting", "")
        val address = NullDpiRunner.startAsEngine(appContext)
        if (stopping) {
            NullDpiRunner.stop()
            return null
        }
        if (address == null) return Texts.nullDpiCoreFailed
        AppState.log("engine $id tunnel up on $address")
        emit(1004, "ready", "")
        return null
    }

    override fun disconnect() {
        stopping = true
        stopVpn()
        NullDpiRunner.stop()
    }

    override fun startVpn(fd: Int): String? {
        val config = writeTunnelConfig()
        val started = try {
            Tun2Socks.TProxyStartService(config.absolutePath, fd)
        } catch (t: Throwable) {
            AppState.log("engine $id tunnel bridge: ${t.message ?: t.javaClass.simpleName}")
            false
        }
        if (!started) return Texts.tunnelFailed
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

    override fun isRunning(): Boolean =
        NullDpiRunner.proxyAddress != null ||
            (vpnStarted && runCatching { Tun2Socks.TProxyIsRunning() }.getOrDefault(false))

    override fun isVpnRunning(): Boolean =
        vpnStarted && runCatching { Tun2Socks.TProxyIsRunning() }.getOrDefault(false)

    private fun emit(code: Int, message: String, data: String) {
        listener?.invoke(code, message, data)
    }

    private fun writeTunnelConfig(): File {
        val file = File(workDir, TUNNEL_FILE)
        runCatching {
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
                mapdns:
                  address: $MAPPED_DNS
                  port: 53
                  network: 100.64.0.0
                  netmask: 255.192.0.0
                  cache-size: 10000
                misc:
                  task-stack-size: 32768
                  log-level: warn
                """.trimIndent()
            )
        }.onFailure { AppState.log("engine $id tunnel config: ${it.message}") }
        return file
    }

    private val appContext: Context
        get() = context ?: error("NullDpiCore.init() was not called")

    private val workDir: File
        get() = File(appContext.filesDir, "nulldpi")

    private val binary: File
        get() = NullDpiRunner.binary(appContext)

    private companion object {
        const val LOOPBACK = "127.0.0.1"
        const val MAPPED_DNS = "9.9.9.9"
        const val TUNNEL_FILE = "tunnel.yml"
    }
}
