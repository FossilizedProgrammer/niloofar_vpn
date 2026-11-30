package com.ffvpn.client.core

import android.content.Context
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket

/**
 * The NullDPI core, bundled as libnulldpi.so and exec'd from
 * nativeLibraryDir like every other engine, serving one purpose: a local SOCKS5
 * proxy that reshapes the first packet of each connection so a filter cannot
 * match the handshake it carries.
 *
 * It has two roles, never at once. As the assistant every other core dials
 * through ([ensureStarted]), the engine's handshake is the reshaped one and
 * everything else about the connection is the core's business; a failure to
 * start never blocks a connect, because the caller falls back to the core's
 * plain path and says so in the log. As a core of its own ([startAsEngine],
 * see [NullDpiCore]) it is the whole tunnel and the traffic leaves the phone
 * from its own address, which is why the picker hides it whenever the
 * assistant is on: the same process cannot be both.
 *
 * The runner is started once per session, kept alive while the engine
 * re-dials, and stopped at teardown.
 */
/**
 * The pure pieces of the runner, so a JVM test can hold the exact command
 * line and the port policy without an Android context.
 */
internal object NullDpiSpec {
    /**
     * The desync the core applies to every dial: an urgent byte at the SNI, so
     * the handshake stream stays intact but a filter cannot match it. It needs
     * no privilege on Android and was the technique that survived this link.
     */
    const val STRATEGY = "oob:+sni"

    /**
     * The core's own command line: a local SOCKS5 port, the desync strategy,
     * and the exit when the app's process dies — the same safety net the
     * torrc's __OwningControllerProcess gives Tor. Its HTTP listener is not used
     * here, so it takes a kernel-chosen free port. Nothing else is passed: the
     * resolver, its timeout and every other default come from the core's own
     * command line, so the app upgrades with the core instead of pinning values
     * the CLI has moved past. Only the strategy is the user's, because the
     * core's default is no strategy at all.
     */
    fun args(
        binaryPath: String,
        socksPort: Int,
        parentPid: Long,
        strategy: String = STRATEGY
    ): List<String> =
        listOf(
            binaryPath,
            "serve",
            "--port", "0",
            "--socks-port", socksPort.toString(),
            "--strategy", strategy,
            "--parent-pid", parentPid.toString()
        )

    /**
     * The ports the core may take, in the order it should try them. None may
     * collide with the engine's own SOCKS or HTTP ports, which are
     * user-editable, so those are dropped first.
     */
    fun usablePorts(candidates: List<Int>, socksPort: Int, httpPort: Int): List<Int> =
        candidates.filter { it != socksPort && it != httpPort }.distinct()

    /** The socks5:// URL an engine dialer receives for the runner's address. */
    fun dialProxyUrl(address: String): String = "socks5://$address"
}

object NullDpiRunner {
    private const val TAG = "nulldpi"
    private const val READY_TIMEOUT_MS = 5_000
    private const val POLL_MS = 100L

    @Volatile
    private var child: Process? = null

    @Volatile
    private var address: String? = null

    /**
     * The local SOCKS address while running, null otherwise. With the Aether
     * relay picked as the dial-assist path, this resolves to the relay's
     * address instead — the cores all read it from here, and the relay is the
     * one path the setting asked for.
     */
    val proxyAddress: String?
        get() = if (Prefs.dialerMode == DialerMode.AETHER) {
            AetherRunner.proxyAddress
        } else {
            if (child?.isAlive == true) address else null
        }

    fun binary(context: Context): File =
        File(context.applicationInfo.nativeLibraryDir, "libnulldpi.so")

    /**
     * Starts whichever dial-assist path the user picked and returns its SOCKS
     * address: the NullDPI core (handshakes reshaped) or the Aether relay
     * (dials out over Cloudflare's MASQUE edge). Exactly one — the paths are
     * alternatives, not layers. The NullDPI core is ready in seconds, so the
     * wait here covers it; the Aether relay is warmed up ahead of connects by
     * the setting and never blocks the hunt here — a null return means its
     * gateway has not answered yet and the caller connects direct. Returns
     * null — after logging why — when nothing could be started.
     */
    @Synchronized
    fun ensureStarted(context: Context): String? {
        proxyAddress?.let { return it }
        stop()

        return when (Prefs.dialerMode) {
            DialerMode.NULLDPI -> startNullDpi(context)
            DialerMode.AETHER -> AetherRunner.ensureStarted(context)
            DialerMode.NONE -> null
        }
    }

    /**
     * Starts the core as the session's own tunnel — not as the assistant — and
     * returns its SOCKS address. It listens where the app publishes its SOCKS5
     * listener, so the TUN bridge, the watchdog, the exit probe and LAN sharing
     * reach it exactly like any other core's proxy, and the teardown that stops
     * the assistant stops this too. Null, after logging why, when the binary is
     * missing or the port is taken.
     */
    @Synchronized
    fun startAsEngine(context: Context): String? {
        if (child?.isAlive == true) address?.let { return it }
        stop()
        // Only the port the rest of the app already dials, never a candidate: a
        // core that listened elsewhere would need the proxy front in between.
        return startNullDpi(context, listOf(Prefs.socksPort))
    }

    private fun startNullDpi(
        context: Context,
        ports: List<Int> = NullDpiSpec.usablePorts(
            Prefs.NULLDPI_PORT_CANDIDATES, Prefs.socksPort, Prefs.httpPort
        )
    ): String? {
        val binary = binary(context.applicationContext)
        if (!binary.exists()) {
            AppState.log("$TAG " + "core binary missing, continuing without it")
            return null
        }

        val workDir = File(context.applicationContext.filesDir, "nulldpi").apply { mkdirs() }
        for (port in ports) {
            if (portTaken(port)) continue
            val strategy = NullDpiStrategies.effective(Prefs.nullDpiStrategy)
            val child = start(binary, workDir, port, strategy) ?: continue
            if (awaitReady(port, child)) {
                address = "${Prefs.LOOPBACK}:$port"
                this.child = child
                AppState.log("$TAG " + "ready on $address")
                return address
            }
            EngineProc.shutdown(child, { AppState.log("$TAG " + it) }, TAG)
        }
        AppState.log("$TAG " + "no port could be taken, continuing without it")
        return null
    }

    /** Stops the core if it is running. Safe to call any number of times. */
    @Synchronized
    fun stop() {
        val process = child ?: return
        child = null
        address = null
        EngineProc.shutdown(process, { AppState.log("$TAG " + it) }, TAG)
        AppState.log("$TAG " + "stopped")
    }

    /** Also used by the tuner, which runs its own probes on its own ports. */
    internal fun start(binary: File, workDir: File, port: Int, strategy: String): Process? {
        val args = NullDpiSpec.args(
            binary.absolutePath, port, android.os.Process.myPid().toLong(), strategy
        )
        val process = try {
            ProcessBuilder(args)
                .directory(workDir)
                .apply {
                    // Keep every file the core writes inside the app's sandbox:
                    // its pid/log/config/state paths hang off these variables.
                    environment()["HOME"] = workDir.absolutePath
                    environment()["XDG_CONFIG_HOME"] = File(workDir, "config").apply { mkdirs() }.absolutePath
                    environment()["XDG_STATE_HOME"] = File(workDir, "state").apply { mkdirs() }.absolutePath
                    environment()["TMPDIR"] = File(workDir, "tmp").apply { mkdirs() }.absolutePath
                }
                .redirectErrorStream(true)
                .start()
        } catch (t: Throwable) {
            AppState.log("$TAG " + "start failed: ${t.message ?: t.javaClass.simpleName}")
            return null
        }
        pump(process)
        return process
    }

    private fun pump(process: Process) {
        val thread = Thread {
            runCatching {
                val reader = process.inputStream.bufferedReader()
                while (true) {
                    val line = runCatching { reader.readLine() }.getOrNull() ?: break
                    if (line.isNotBlank()) AppState.log("$TAG " + line.take(200))
                }
            }
        }.apply { isDaemon = true; name = "nulldpi-log"; start() }
        EngineProc.attach(process, thread)
    }

    /**
     * Waits for the SOCKS greeting, not for a working exit: the whole point of
     * the core is to make dialing work on a link where it otherwise would not,
     * so a full reachability probe would fail for exactly the right reason.
     */
    internal fun awaitReady(port: Int, process: Process): Boolean {
        val startedAt = System.currentTimeMillis()
        while (System.currentTimeMillis() - startedAt < READY_TIMEOUT_MS) {
            if (!process.isAlive) return false
            if (greets(port)) return true
            try {
                Thread.sleep(POLL_MS)
            } catch (_: InterruptedException) {
                return false
            }
        }
        return false
    }

    /** TCP connect plus a SOCKS5 greeting, nothing more. */
    private fun greets(port: Int): Boolean = runCatching {
        Socket().use { socket ->
            socket.connect(InetSocketAddress(Prefs.LOOPBACK, port), HANDSHAKE_TIMEOUT_MS)
            socket.soTimeout = HANDSHAKE_TIMEOUT_MS
            socket.getOutputStream().write(byteArrayOf(5, 1, 0))
            socket.getInputStream().read() == 5 && socket.getInputStream().read() == 0
        }
    }.getOrDefault(false)

    private fun portTaken(port: Int): Boolean = runCatching {
        Socket().use { it.connect(InetSocketAddress(Prefs.LOOPBACK, port), HANDSHAKE_TIMEOUT_MS) }
        true
    }.getOrDefault(false)

    private const val HANDSHAKE_TIMEOUT_MS = 1_000
}
