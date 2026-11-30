package com.ffvpn.client.core

import android.content.Context
import android.os.SystemClock
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/**
 * One entry of the list the lantern engine publishes for itself. [latencyMs]
 * is the engine's own URL-test time; -1 means the engine never measured this
 * server (it did not answer, or the run carried no speed test).
 */
data class RadianceServer(
    val tag: String,
    val address: String,
    val protocol: String,
    val country: String,
    val reachable: Boolean?,
    val latencyMs: Int = -1
)

/** A server plus how long it took us to reach it. */
data class RadianceCandidate(
    val server: RadianceServer,
    val latencyMs: Int
)

/**
 * Prepares the list of available servers the way the reference client does:
 * ask the engine itself (so the list always comes from the same control plane
 * that will serve the traffic) and let its own speed test rank the entries —
 * an offline URL test through the tunnel protocol, which a plain TCP connect
 * from us cannot approximate.
 */
object LanternServers {
    private const val MARKER = "RADIANCE_SERVERS_JSON "
    private const val CACHE_FILE = "lantern_servers.json"
    private const val LIST_TIMEOUT_MS = 180_000L

    fun workDir(context: Context): File = File(context.applicationContext.filesDir, "lantern")

    fun binary(context: Context): File =
        File(context.applicationContext.applicationInfo.nativeLibraryDir, "liblantern.so")

    fun cacheFile(workDir: File): File = File(workDir, CACHE_FILE)

    /**
     * Runs `--list-servers --speed-test --json` once and returns the parsed
     * list, engine latencies included. With the setting on the listing rides
     * the NullDPI core like every other dial the engine makes.
     */
    fun fetch(
        binary: File,
        workDir: File,
        stop: () -> Boolean,
        log: (String) -> Unit
    ): List<RadianceServer> {
        val args = mutableListOf(
            binary.absolutePath,
            "--data-path", workDir.absolutePath,
            "--list-servers", "--speed-test", "--json",
            "--log-level", "warn"
        )
        NullDpiRunner.proxyAddress?.let { through ->
            args.addAll(listOf("--upstream", NullDpiSpec.dialProxyUrl(through)))
            log("engine lantern listing through the nulldpi core at $through")
        }
        val child = try {
            ProcessBuilder(args)
                .directory(workDir)
                .redirectErrorStream(true)
                .also { CaBundle.applyTo(it) }
                .start()
        } catch (t: Throwable) {
            log("engine lantern list failed to start: ${t.message ?: t.javaClass.simpleName}")
            return emptyList()
        }
        val startedAt = SystemClock.elapsedRealtime()
        var payload: String? = null
        val reader = child.inputStream.bufferedReader()
        while (payload == null && !stop()) {
            val line = runCatching { reader.readLine() }.getOrNull()
            if (line == null) break
            val index = line.indexOf(MARKER)
            if (index >= 0) {
                payload = line.substring(index + MARKER.length)
            }
            if (SystemClock.elapsedRealtime() - startedAt > LIST_TIMEOUT_MS) break
        }
        EngineProc.stopOnce(child, log, "lantern list")
        val list = parse(payload)
        if (list.isEmpty()) {
            log("engine lantern produced no server list, using cache")
            return readCache(workDir)
        }
        writeCache(workDir, payload!!)
        log(
            "engine lantern listed ${list.size} server(s), " +
                list.count { it.latencyMs >= 0 } + " answered its speed test"
        )
        return list
    }

    private fun parse(payload: String?): List<RadianceServer> {
        if (payload.isNullOrBlank()) return emptyList()
        val array = runCatching { JSONArray(payload) }.getOrNull() ?: return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val tag = item.optString("name")
                if (tag.isBlank()) continue
                val reachable = if (item.isNull("reachable")) null else item.optBoolean("reachable")
                val latency = if (item.isNull("latency_ms")) -1 else item.optInt("latency_ms", -1)
                add(
                    RadianceServer(
                        tag = tag,
                        address = item.optString("addr"),
                        protocol = item.optString("protocol"),
                        country = item.optString("country_code").ifBlank { item.optString("country") },
                        reachable = reachable,
                        latencyMs = latency
                    )
                )
            }
        }
    }

    private fun writeCache(workDir: File, payload: String) {
        runCatching { cacheFile(workDir).writeText(payload) }
    }

    fun readCache(workDir: File): List<RadianceServer> =
        runCatching { parse(cacheFile(workDir).readText()) }.getOrDefault(emptyList())

    /**
     * Engine-verified servers first, then unreachable ones; inside each group
     * the engine's own measured latency wins, and ties break on the tag so the
     * order stays stable between attempts.
     */
    fun rank(candidates: List<RadianceCandidate>): List<RadianceCandidate> =
        candidates.sortedWith(
            compareBy(
                { if (it.server.reachable == false) 1 else 0 },
                { if (it.latencyMs < 0) Int.MAX_VALUE else it.latencyMs },
                { it.server.tag }
            )
        )

    /**
     * Radiance only accepts a device id from the host app on android, and the
     * config service rejects requests without one, so seed it into the engine's
     * own settings file before the first run.
     */
    fun ensureDeviceId(workDir: File, deviceId: String, log: (String) -> Unit) {
        val file = File(workDir, "settings.json")
        val json = runCatching {
            if (file.exists()) JSONObject(file.readText()) else JSONObject()
        }.getOrDefault(JSONObject())
        if (json.optString("device_id").isNotBlank()) return
        json.put("device_id", deviceId)
        runCatching { file.writeText(json.toString()) }
            .onFailure { log("engine lantern device id seed failed: ${it.message}") }
    }
}
