package com.ffvpn.client.core

import android.content.Context
import com.ffvpn.client.core.AppState.RelayState
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket

/**
 * The Aether engine running not as a tunnel of its own but as the device's
 * relay: a local SOCKS proxy the other cores' dials ride when the setting asks
 * for it. Aether reaches the internet through Cloudflare's MASQUE edge, which
 * is a path most filters treat as ordinary browser traffic to a CDN, so an
 * engine whose own dial would be matched and cut keeps a route through it.
 *
 * It is a path of its own, not a layer under any other assistant: the
 * assistant takes one path at a time, so this relay is the only one. The cores
 * read [proxyAddress], which resolves to this relay while the setting holds.
 *
 * Lifecycle follows the setting, not a session: [warmStart] is called the
 * moment the setting is picked and again at app open, and the relay then runs
 * two hops from [AetherArgs] in turn — gool first (MASQUE over HTTP/2 carrying
 * WireGuard out through a foreign NAT64, so the exit is not in Iran), then
 * plain MASQUE over HTTP/2 with no exit-loc (the exit stays in Iran) when the
 * foreign exit cannot be had. IPv4, a full scan, no SNI or MTU override. The
 * hunt keeps cycling while the setting
 * holds: the network changes under the relay, and a gateway that answered
 * nothing an hour ago can be the only one that works now. A served relay
 * that loses its gateway goes straight back onto the hunt, and readiness
 * means a real request crossed the tunnel, not a listening port alone.
 *
 * It stays up across connects and disconnects, and only [stop] — the setting
 * turned off, or the app exiting — brings it down. A connect that arrives
 * while the hunt is still running goes direct; the moment the gateway
 * answers, the next attempt rides it.
 */
object AetherRunner {
    private const val TAG = "aether-upstream"

    private const val POLL_MS = 500L

    /** Breathing room between hunts, so a dead network is not hammered. */
    private const val CYCLE_PAUSE_MS = AetherArgs.CYCLE_PAUSE_MS

    @Volatile
    private var child: Process? = null

    /** The port the running child was told to bind; null when none runs. */
    @Volatile
    private var childPort: Int? = null

    @Volatile
    private var address: String? = null

    /** The thread that owns the stage ladder, null once nothing hunts. */
    @Volatile
    private var ladder: Thread? = null

    /** Bumped by every stop; a ladder whose ticket is stale walks off. */
    @Volatile
    private var generation = 0L

    /** The local SOCKS address while serving, null otherwise. */
    val proxyAddress: String?
        get() = if (child?.isAlive == true) address else null

    fun binary(context: Context): File =
        File(context.applicationInfo.nativeLibraryDir, "libaether.so")

    /**
     * Starts the relay ahead of any connect, when the setting picks it. Never
     * blocks: the scans run on their own ladder thread and report through
     * [RelayState] and the log. Safe to call any number of times — a relay
     * already hunting or serving is left exactly where it is.
     */
    fun warmStart(context: Context) {
        if (Prefs.dialerMode != DialerMode.AETHER) return
        if (child?.isAlive == true || ladder?.isAlive == true) return
        Thread {
            ensureStarted(context.applicationContext)
        }.apply {
            isDaemon = true
            name = "aether-upstream-warm"
            start()
        }
    }

    /**
     * Starts the relay if it is not already up, and returns its SOCKS address
     * only once it is serving. Never blocks on the hunt: the stage ladder runs
     * on its own thread — killing a scan in progress to start it again would
     * throw the scan away — so the caller connects direct and the next attempt
     * rides the relay. Returns null — after logging why — when the binary is
     * missing.
     */
    @Synchronized
    fun ensureStarted(context: Context): String? {
        proxyAddress?.let { return it }
        if (child?.isAlive == true || ladder?.isAlive == true) {
            // Hunting on the ladder from an earlier start.
            AppState.log("$TAG still hunting for a gateway, connecting direct for now")
            return null
        }
        stop()

        val binary = binary(context.applicationContext)
        if (!binary.exists()) {
            AppState.log("$TAG " + "binary missing, continuing without it")
            return null
        }
        val workDir = File(context.applicationContext.filesDir, "aether").apply { mkdirs() }
        AetherArgs.migrateLegacyIdentity(workDir)
        startLadder(generation, binary, workDir, context.applicationContext.cacheDir)
        AppState.log("$TAG hunting for a gateway in the background; connects go direct until it answers")
        return null
    }

    /** Stops the relay if it is running. Safe to call any number of times. */
    @Synchronized
    fun stop() {
        val wasRunning = child != null || ladder?.isAlive == true
        generation++
        val thread = ladder
        ladder = null
        thread?.interrupt()
        val process = child
        child = null
        childPort = null
        address = null
        if (process != null) {
            EngineProc.shutdown(process, { AppState.log("$TAG " + it) }, TAG)
        }
        if (wasRunning) {
            setRelay(RelayState.OFF)
            AppState.log("$TAG " + "stopped")
        }
    }

    /**
     * The ladder walks the scan profiles in turn and never gives up while the
     * setting holds: a profile that serves once but loses its gateway later
     * sends the ladder straight back to the top, because the profile that
     * worked is the likeliest one to work again.
     */
    private fun startLadder(gen: Long, binary: File, workDir: File, cacheDir: File) {
        Thread {
            val stages = listOf(
                Stage("default profile (masque h3)", AetherArgs.DEFAULT_STAGE_MS) { bind, dir ->
                    AetherArgs.defaultArgs(bind, dir)
                },
                Stage("foreign exit (gool)", AetherArgs.STAGE_MS) { bind, dir ->
                    AetherArgs.goolArgs(bind, dir)
                },
                Stage("Iran exit (masque)", AetherArgs.STAGE_MS) { bind, dir ->
                    AetherArgs.masqueArgs(bind, dir)
                }
            )
            while (gen == generation) {
                for (stage in stages) {
                    if (gen != generation) return@Thread
                    if (runStage(gen, binary, workDir, cacheDir, stage)) break
                }
                if (gen == generation) {
                    try {
                        Thread.sleep(CYCLE_PAUSE_MS)
                    } catch (_: InterruptedException) {
                        return@Thread
                    }
                }
            }
        }.apply {
            isDaemon = true
            name = "aether-upstream-ladder"
            start()
            ladder = this
        }
    }

    private class Stage(
        val profile: String,
        val budgetMs: Long,
        val argsFor: (String, File) -> List<String>
    )

    /**
     * Runs one scan stage up to its budget and reports whether the SOCKS port
     * came to life. When it did, this thread sits on the engine until the
     * gateway drops, so the loss is noticed and the ladder restarts. A dead or
     * expired stage is torn down here — its port has to be free before the
     * next stage can bind.
     */
    private fun runStage(
        gen: Long,
        binary: File,
        workDir: File,
        cacheDir: File,
        stage: Stage
    ): Boolean {
        val port = freePort() ?: return false
        val args = listOf(binary.absolutePath) +
            stage.argsFor("${Prefs.LOOPBACK}:$port", workDir)
        val child = try {
            ProcessBuilder(args)
                .directory(workDir)
                .redirectErrorStream(true)
                .also { AetherArgs.applyCleanEnv(it, cacheDir) }
                .start()
        } catch (t: Throwable) {
            AppState.log("$TAG " + "start failed: ${t.message ?: t.javaClass.simpleName}")
            return false
        }
        pump(child)
        synchronized(this) {
            if (gen != generation) {
                EngineProc.shutdown(child, { AppState.log("$TAG " + it) }, TAG)
                return false
            }
            this.child = child
            childPort = port
            address = null
        }
        setRelay(RelayState.STARTING)
        AppState.log(
            "$TAG ${stage.profile} scan: hunting for a gateway (budget ${stage.budgetMs / 1000}s)"
        )

        val startedAt = System.currentTimeMillis()
        var probeFailures = 0
        while (gen == generation) {
            if (!child.isAlive) {
                clearChild(child)
                EngineProc.shutdown(child, { AppState.log("$TAG " + it) }, TAG)
                AppState.log("$TAG ${stage.profile} engine exited without a gateway")
                return false
            }
            // Listening is not ready: a request must cross the tunnel first;
            // the greeting is only the cheap gate in front of the real probe.
            if (greets(port) && SocksProbe.tlsHandshake(
                    port, AetherArgs.PROBE_HOST, AetherArgs.PROBE_PORT, PROBE_TIMEOUT_MS
                ) != null
            ) {
                AetherArgs.clearProbeFailedGateway(workDir)
                synchronized(this) {
                    if (gen != generation || this.child !== child) return false
                    address = "${Prefs.LOOPBACK}:$port"
                    setRelay(RelayState.CONNECTED)
                    AppState.log("$TAG " + "ready on $address — engines with a dialer exit through it")
                }
                awaitDrop(gen, child)
                return true
            }
            if (greets(port)) {
                probeFailures++
                if (probeFailures >= 2) {
                    AetherArgs.markProbeFailedGateway(workDir, stage.profile)
                    AppState.log("$TAG probe failed twice; next stage, cached gateway forgotten")
                    break
                }
            }
            if (System.currentTimeMillis() - startedAt >= stage.budgetMs) break
            try {
                Thread.sleep(POLL_MS)
            } catch (_: InterruptedException) {
                return false
            }
        }
        // The budget is spent or the relay was stopped: free the port for the
        // next stage. Same work dir and identity the core uses, so a
        // registered masque key carries over either way.
        clearChild(child)
        if (gen == generation) {
            EngineProc.shutdown(child, { AppState.log("$TAG " + it) }, TAG)
            AppState.log("$TAG ${stage.profile} scan found nothing in ${stage.budgetMs / 1000}s")
        }
        return false
    }

    /** Sits on a serving engine until it dies, then hands the loss to the ladder. */
    private fun awaitDrop(gen: Long, child: Process) {
        while (gen == generation && child.isAlive) {
            try {
                Thread.sleep(POLL_MS)
            } catch (_: InterruptedException) {
                return
            }
        }
        clearChild(child)
        if (gen == generation) {
            // The gateway is gone; this only releases the pipe the engine
            // wrote to, which it no longer needs.
            EngineProc.shutdown(child, { AppState.log("$TAG " + it) }, TAG)
            setRelay(RelayState.OFF)
            AppState.log("$TAG gateway dropped, the hunt restarts")
        }
    }

    /** Forgets a tracked child, but only if it is still the one this runner owns. */
    private fun clearChild(child: Process) {
        synchronized(this) {
            if (this.child === child) {
                this.child = null
                childPort = null
                address = null
            }
        }
    }

    private fun freePort(): Int? {
        val ports = Prefs.AETHER_PORT_CANDIDATES
            .filter { it != Prefs.socksPort && it != Prefs.httpPort }
        for (port in ports) {
            if (!portTaken(port)) return port
        }
        AppState.log("$TAG " + "no port could be taken")
        return null
    }

    /** Only a change is worth waking the UI for. */
    private fun setRelay(next: RelayState) {
        if (AppState.state.relay == next) return
        AppState.update { it.copy(relay = next) }
    }

    private fun pump(process: Process) {
        val thread = Thread {
            runCatching {
                val reader = process.inputStream.bufferedReader()
                while (true) {
                    val line = runCatching { reader.readLine() }.getOrNull() ?: break
                    if (line.isNotBlank()) {
                        AetherArgs.noteExitFromLine(line)
                        AppState.log("$TAG " + line.take(200))
                    }
                }
            }
        }.apply { isDaemon = true; name = "aether-upstream-log"; start() }
        EngineProc.attach(process, thread)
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

    /** How long one readiness probe gets to cross the tunnel. */
    private const val PROBE_TIMEOUT_MS = 6_000
}
