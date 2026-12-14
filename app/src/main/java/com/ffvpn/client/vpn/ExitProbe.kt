package com.ffvpn.client.vpn

import com.ffvpn.client.core.AppState
import com.ffvpn.client.core.Prefs
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket

/**
 * Asks an echo service which address the tunnel hands to the outside world and
 * where it lives. The request goes through the core's own SOCKS5 port: the tun
 * builder keeps this app off the tunnel, so a direct connection would report
 * the provider's address instead of the exit's. The hostname travels to the
 * proxy unresolved, so the DNS lookup happens on the far side too.
 *
 * Two services are asked in turn, ip-api first and a Cloudflare trace second.
 * Some exits (a gool hop through a foreign NAT64, say) answer one and not the
 * other, and then the screen stays blank when the only service asked is the
 * wrong one; the trace puts the country code the home screen shows. Only the
 * ip-api answer carries a city, so it still wins when it lands, but the
 * screen is never left empty while this session is up: whatever an earlier
 * answer put there (the exit a core already reported) is kept, not cleared.
 */
object ExitProbe {
    private const val HOST = "ip-api.com"
    private const val PATH = "/json/?fields=status,query,country,city"
    private const val TRACE_HOST = "www.cloudflare.com"
    private const val TRACE_PATH = "/cdn-cgi/trace"
    private const val ATTEMPTS = 4
    private const val RETRY_DELAY_MS = 4_000L
    private const val TIMEOUT_MS = 10_000

    /** Every start and every stop bumps this, so a late answer cannot land in a newer session. */
    @Volatile
    private var generation = 0

    fun start() {
        val token = ++generation
        // Nothing is blanked here: a no-traffic tunnel that still answers the
        // echo query late must not erase an exit the engine already reported
        // (Aether prints its exit line before the TUN comes up), and a stop
        // still clears the screen through its own state reset.
        Thread({ probe(token) }, "exit-probe").apply { isDaemon = true }.start()
    }

    fun cancel() {
        generation++
    }

    private fun probe(token: Int) {
        repeat(ATTEMPTS) { attempt ->
            if (token != generation) return
            if (attempt > 0) {
                runCatching { Thread.sleep(RETRY_DELAY_MS) }
                if (token != generation) return
            }
            // The tunnel may be reported up before its first packet goes through.
            val found = runCatching { fetch() }.getOrNull()
                ?: runCatching { fetchTrace() }.getOrNull()
                ?: return@repeat
            if (token != generation) return
            AppState.update { it.copy(exitIp = found.first, exitPlace = found.second) }
            return
        }
    }

    private fun fetch(): Pair<String, String> {
        val proxy = Proxy(Proxy.Type.SOCKS, InetSocketAddress(Prefs.LOOPBACK, Prefs.socksPort))
        Socket(proxy).use { sock ->
            sock.connect(InetSocketAddress.createUnresolved(HOST, 80), TIMEOUT_MS)
            sock.soTimeout = TIMEOUT_MS
            val request = "GET $PATH HTTP/1.0\r\nHost: $HOST\r\nUser-Agent: NiloofarVPN\r\n" +
                "Accept: application/json\r\nConnection: close\r\n\r\n"
            sock.outputStream.write(request.toByteArray())
            sock.outputStream.flush()
            val answer = String(sock.getInputStream().readBytes(), Charsets.UTF_8)
            val json = JSONObject(answer.substringAfter("\r\n\r\n", answer))
            check(json.optString("status") == "success")
            val ip = json.optString("query")
            check(ip.isNotBlank())
            val place = listOf(json.optString("city"), json.optString("country"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .joinToString(", ")
            return ip to place
        }
    }

    /**
     * The address and country a Cloudflare trace reports, through the same
     * SOCKS port as [fetch]. The trace names only a country code, so the
     * place shown is `IP · Country code` — less than the ip-api city, but it
     * is an answer where ip-api gave none.
     */
    private fun fetchTrace(): Pair<String, String> {
        val proxy = Proxy(Proxy.Type.SOCKS, InetSocketAddress(Prefs.LOOPBACK, Prefs.socksPort))
        Socket(proxy).use { sock ->
            sock.connect(InetSocketAddress.createUnresolved(TRACE_HOST, 80), TIMEOUT_MS)
            sock.soTimeout = TIMEOUT_MS
            val request = "GET $TRACE_PATH HTTP/1.0\r\nHost: $TRACE_HOST\r\nUser-Agent: NiloofarVPN\r\n" +
                "Accept: text/plain\r\nConnection: close\r\n\r\n"
            sock.outputStream.write(request.toByteArray())
            sock.outputStream.flush()
            val answer = String(sock.getInputStream().readBytes(), Charsets.UTF_8)
            val body = answer.substringAfter("\r\n\r\n", answer)
            var ip = ""
            var loc = ""
            for (raw in body.lineSequence()) {
                val line = raw.trim()
                when {
                    line.startsWith("ip=") -> ip = line.substringAfter("ip=").trim()
                    line.startsWith("loc=") -> loc = line.substringAfter("loc=").trim()
                }
            }
            check(ip.isNotBlank())
            return ip to loc
        }
    }
}
