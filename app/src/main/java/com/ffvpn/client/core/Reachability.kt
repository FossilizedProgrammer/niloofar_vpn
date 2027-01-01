package com.ffvpn.client.core

import android.os.SystemClock
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * A core can report itself ready while the exit it chose carries nothing: the
 * SOCKS handshake is answered locally, and on a filtered link the blocking only
 * shows up at the first real request. That is the tunnel that "connects" but
 * leaves YouTube and Facebook shut, so the app asks for them through the core's
 * own SOCKS port before it says connected.
 *
 * The request is a hand-written SOCKS5 CONNECT that carries the hostname, so the
 * exit resolves it. Resolving on the phone first would test the local resolver
 * as much as the tunnel, and a filtered resolver would fail a tunnel that is
 * perfectly good. The TLS handshake then checks the certificate against the
 * name, exactly as a browser would. Any HTTP status proves the path end to end —
 * a 403 or a 404 is still a working tunnel — while a timeout, a reset or a TLS
 * failure does not. Both sites have to answer: a path that carries google but
 * drops the two blocked ones is the very failure this check exists for.
 */
object Reachability {
    data class Outcome(val ok: Boolean, val detail: String)

    private val TARGETS = listOf(
        "www.youtube.com" to "youtube",
        "www.facebook.com" to "facebook"
    )

    /**
     * Opera's free SurfEasy exits refuse youtube and facebook themselves (403),
     * and stall cloudflare, so those cannot tell a working Opera tunnel from a
     * dead one. ipify is the site its exits answer every time: the exit still
     * resolves the name and the certificate still has to match.
     */
    private val OPERA_TARGETS = listOf(
        "api.ipify.org" to "ipify"
    )

    /** The sites this core is asked for; only Opera's own exit filters any. */
    private fun targetsFor(coreId: String?): List<Pair<String, String>> = when (coreId) {
        "opera" -> OPERA_TARGETS
        else -> TARGETS
    }

    private const val HTTPS_PORT = 443

    /**
     * How long one request may take. Cores whose proxy answers a CONNECT only
     * after it has resolved the name itself need longer than this.
     */
    private const val PER_REQUEST_MS = 6_000
    private const val HOP_CONNECT_MS = 2_000
    private const val BUDGET_MS = 45_000L
    private const val ROUNDS = 2
    private const val RETRY_PAUSE_MS = 1_500L

    /**
     * A relay can answer once and drop the link seconds later, which is exactly
     * how a tunnel looks "connected" while the browser gets nothing. The answer
     * that counts is the one after the interface, its DNS and the app's own
     * probes are already running, so both sites are asked a second time.
     */
    private const val SETTLE_MS = 3_000L

    /**
     * Settled re-probes per site. One timeout after both sites already
     * answered is a slow link, not a dead tunnel: tearing a working
     * tunnel down for it only restarts the hunt on the same gateway.
     * A site counts as dropped only after this many consecutive
     * settled failures, with a pause between tries.
     */
    private const val SETTLED_TRIES = 3
    private const val SETTLED_PAUSE_MS = 2_000L

    /**
     * Blocking. [proxy] is the core's local SOCKS5 address; [cancelled] is polled
     * between requests so turning the tunnel off does not wait out the budget.
     */
    fun verify(
        proxy: String,
        coreId: String? = null,
        perRequestMs: Int = PER_REQUEST_MS,
        cancelled: () -> Boolean = { false }
    ): Outcome {
        val port = proxy.substringAfterLast(':').toIntOrNull()
        val host = proxy.substringBeforeLast(':').trim().removeSurrounding("[", "]")
        if (port == null || port !in 1..65535 || host.isBlank()) {
            // Nothing local to dial, so there is nothing this can prove. Let the
            // core's own watchdog be the judge rather than blocking the connect.
            return Outcome(true, "no local proxy to probe ($proxy)")
        }
        val targets = targetsFor(coreId)
        // VeePN's free exits need a moment after "connected" before they carry
        // YouTube/Facebook; probing immediately makes a live tunnel look dead.
        val initialSettle = if (coreId == "veepn") 15_000L else 0L
        if (initialSettle > 0) {
            if (!pauseUnlessCancelled(cancelled, initialSettle)) return Outcome(false, "cancelled")
        }
        // The budget follows the per-request timeout: two targets each given a
        // longer window, the settle pause, and the second round have to fit.
        val budget = maxOf(BUDGET_MS, perRequestMs * 2L + 10_000L)
        val deadline = SystemClock.elapsedRealtime() + budget
        val failed = LinkedHashSet<String>()
        for ((name, label) in targets) {
            var round = 0
            var answered = false
            while (round < ROUNDS && !answered) {
                if (cancelled()) return Outcome(false, "cancelled")
                if (SystemClock.elapsedRealtime() >= deadline) break
                if (probe(host, port, name, perRequestMs)) {
                    AppState.log("reachability: $label answered through the tunnel")
                    answered = true
                    break
                }
                round += 1
                if (round < ROUNDS && SystemClock.elapsedRealtime() < deadline) {
                    runCatching { Thread.sleep(RETRY_PAUSE_MS) }
                }
            }
            if (!answered) failed += label
        }
        if (failed.isNotEmpty()) {
            return Outcome(false, "no answer from ${failed.joinToString(", ")}")
        }
        if (!pauseUnlessCancelled(cancelled, SETTLE_MS)) return Outcome(false, "cancelled")
        val dropped = targets.filter { (name, label) ->
            var consecutive = 0
            var answered = false
            while (consecutive < SETTLED_TRIES && !answered) {
                if (cancelled()) return Outcome(false, "cancelled")
                if (probe(host, port, name, perRequestMs)) {
                    if (consecutive > 0) {
                        AppState.log(
                            "reachability: $label answered on settled retry " +
                                "${consecutive + 1}/$SETTLED_TRIES; keeping the tunnel"
                        )
                    }
                    answered = true
                } else {
                    consecutive++
                    if (consecutive < SETTLED_TRIES) {
                        AppState.log(
                            "reachability: $label settled probe failed " +
                                "$consecutive/$SETTLED_TRIES; retrying before judging the tunnel"
                        )
                        if (!pauseUnlessCancelled(cancelled, SETTLED_PAUSE_MS)) {
                            return Outcome(false, "cancelled")
                        }
                    }
                }
            }
            !answered
        }.map { it.second }
        if (dropped.isEmpty()) {
            return Outcome(true, "${targets.joinToString(" and ") { it.second }} answered")
        }
        return Outcome(false, "no answer from ${dropped.joinToString(", ")} once the link settled")
    }

    /**
     * Opens the core's SOCKS port, asks it for `host:443` by name, and speaks
     * HTTPS over that stream. Name-based CONNECT is the whole point: the exit
     * resolves and dials, so the probe sees the same path a browser would.
     */
    private fun probe(
        hopHost: String,
        hopPort: Int,
        host: String,
        perRequestMs: Int
    ): Boolean = runCatching {
        val raw = Socket()
        raw.connect(InetSocketAddress(hopHost, hopPort), HOP_CONNECT_MS)
        raw.use { socket ->
            socket.soTimeout = perRequestMs
            val input = socket.getInputStream()
            val output = socket.getOutputStream()

            // Greeting: SOCKS5 with no authentication.
            output.write(byteArrayOf(5, 1, 0))
            output.flush()
            val greeting = ByteArray(2)
            if (!readFully(input, greeting)) return false
            if (greeting[0] != 5.toByte() || greeting[1] != 0.toByte()) return false

            // CONNECT, address type 3 (domain name), then the port big-endian.
            val name = host.toByteArray(Charsets.US_ASCII)
            val request = ByteArray(7 + name.size)
            request[0] = 5
            request[1] = 1
            request[2] = 0
            request[3] = 3
            request[4] = name.size.toByte()
            name.copyInto(request, 5)
            request[5 + name.size] = (HTTPS_PORT shr 8).toByte()
            request[6 + name.size] = HTTPS_PORT.toByte()
            output.write(request)
            output.flush()

            val reply = ByteArray(4)
            if (!readFully(input, reply)) return false
            if (reply[0] != 5.toByte() || reply[1] != 0.toByte()) return false
            // Skip the bound address the reply carries before the stream starts.
            val skipped = when (reply[3].toInt() and 0xFF) {
                1 -> 4 + 2
                3 -> {
                    val length = input.read()
                    if (length < 0) return false
                    length + 2
                }
                4 -> 16 + 2
                else -> return false
            }
            if (!readFully(input, ByteArray(skipped))) return false

            val tls = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                .createSocket(socket, host, HTTPS_PORT, true) as SSLSocket
            tls.use { secure ->
                secure.soTimeout = perRequestMs
                val params = secure.sslParameters
                // Asks for SNI (host is passed to createSocket) and rejects a
                // certificate that does not belong to the name.
                params.endpointIdentificationAlgorithm = "HTTPS"
                secure.sslParameters = params
                secure.startHandshake()

                val out = secure.outputStream
                out.write(
                    (
                        "HEAD / HTTP/1.1\r\n" +
                            "Host: $host\r\n" +
                            "User-Agent: NiloofarVPN\r\n" +
                            "Accept: */*\r\n" +
                            "Connection: close\r\n\r\n"
                        ).toByteArray(Charsets.US_ASCII)
                )
                out.flush()
                val status = secure.inputStream.bufferedReader(Charsets.US_ASCII).readLine()
                status != null && status.startsWith("HTTP/")
            }
        }
    }.onFailure {
        AppState.log("reachability: $host probe failed: ${it.javaClass.simpleName}: ${it.message}")
    }.getOrDefault(false)

    private fun pauseUnlessCancelled(cancelled: () -> Boolean, millis: Long): Boolean {
        val until = SystemClock.elapsedRealtime() + millis
        while (SystemClock.elapsedRealtime() < until) {
            if (cancelled()) return false
            runCatching { Thread.sleep(100) }
        }
        return !cancelled()
    }

    private fun readFully(input: InputStream, buffer: ByteArray): Boolean {
        var read = 0
        while (read < buffer.size) {
            val n = input.read(buffer, read, buffer.size - read)
            if (n < 0) return false
            read += n
        }
        return true
    }
}
