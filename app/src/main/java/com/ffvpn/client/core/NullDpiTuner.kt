package com.ffvpn.client.core

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.File
import java.util.Collections
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Finds the reshape that gets through the network this phone is on, and keeps
 * it as the default for both roles the core plays.
 *
 * Each candidate gets its own copy of the engine on a port of its own — never
 * the ports the app itself dials — and is judged by the sites in
 * [NullDpiStrategies.targets]. Every run also asks [NullDpiStrategies.control],
 * a site this link does not filter: when the control opens and the targets do
 * not, the core and its resolver are working and the link blocks the targets by
 * address, which no other handshake shape is going to change. That distinction
 * is carried in the report so the sheet can say which of the two happened
 * instead of blaming the strategies for both.
 *
 * A candidate that opens nothing is not a candidate: the run then keeps
 * whatever the setting already said.
 */
object NullDpiTuner {
    data class Outcome(
        val strategy: String,
        val reached: Int,
        val total: Int,
        val millis: Long,
        val control: Boolean
    )

    /**
     * [green] holds every candidate that opened at least one test site, best
     * first. The tuner no longer picks one of them: it reports the whole set so
     * the sheet can mark all of them and let the user choose.
     */
    data class Report(
        val green: List<Outcome>,
        val tried: List<Outcome>,
        val baseline: String,
        val controlOpened: Boolean
    )

    /** The tests are all done; called on the main thread. */
    fun run(context: Context, onFinished: ((Report) -> Unit)? = null): Report {
        val app = context.applicationContext
        val baseline = NullDpiStrategies.effective(Prefs.nullDpiStrategy)
        val candidates = (listOf(baseline) + NullDpiStrategies.choices.map { it.id })
            .map { it.trim() }
            .distinct()
        val binary = NullDpiRunner.binary(app)
        val workDir = File(app.filesDir, "nulldpi").apply { mkdirs() }
        if (!binary.exists()) {
            return Report(emptyList(), emptyList(), baseline, false)
                .also { report -> onFinished?.let { Handler(Looper.getMainLooper()).post { it(report) } } }
        }

        val outcomes = Collections.synchronizedList(mutableListOf<Outcome>())
        val done = AtomicInteger(0)
        val total = candidates.size
        val pool = Executors.newFixedThreadPool(PARALLEL)
        try {
            candidates.forEachIndexed { index, strategy ->
                pool.execute {
                    runCatching { measure(binary, workDir, FIRST_PORT + index, strategy) }
                        .getOrNull()
                        ?.let { outcomes.add(it) }
                    val finished = done.incrementAndGet()
                    AppState.log("nulldpi tune: $finished/$total ($strategy)")
                }
            }
            pool.shutdown()
            pool.awaitTermination(TUNE_TIMEOUT_MINUTES, TimeUnit.MINUTES)
        } catch (interrupted: InterruptedException) {
            Thread.currentThread().interrupt()
        } finally {
            pool.shutdownNow()
        }

        val tried = outcomes.toList().sortedWith(
            compareByDescending<Outcome> { it.reached }.thenBy { it.millis }
        )
        val green = tried.filter { it.reached > 0 }
        AppState.log(
            "nulldpi tune: control=" + (tried.any { it.control }) + " " +
                tried.joinToString { "${it.strategy}=${it.reached}/${it.total}" }
        )
        return Report(green, tried, baseline, tried.any { it.control })
            .also { report -> onFinished?.let { Handler(Looper.getMainLooper()).post { it(report) } } }
    }

    private fun measure(binary: File, workDir: File, port: Int, strategy: String): Outcome? {
        val process = NullDpiRunner.start(binary, workDir, port, strategy) ?: return null
        return try {
            if (!NullDpiRunner.awaitReady(port, process)) return null
            var reached = 0
            var millis = 0L
            NullDpiStrategies.targets.forEach { target ->
                val took = SocksProbe.tlsHandshake(port, target.host, target.port, TARGET_TIMEOUT_MS)
                if (took != null) {
                    reached++
                    millis += took
                }
            }
            val control = SocksProbe.tlsHandshake(
                port, NullDpiStrategies.control.host, NullDpiStrategies.control.port, TARGET_TIMEOUT_MS
            ) != null
            Outcome(strategy, reached, NullDpiStrategies.targets.size, millis, control)
        } finally {
            EngineProc.shutdown(process, { AppState.log("nulldpi tune: $it") }, "nulldpi")
        }
    }

    /**
     * Six sites, each with a real handshake on a phone link: three seconds was
     * shorter than the core's own DoH budget, so a shape that works but resolves
     * slowly was recorded as one that never opened anything.
     */
    private const val TARGET_TIMEOUT_MS = 7_000
    private const val PARALLEL = 3
    private const val FIRST_PORT = 10830
    private const val TUNE_TIMEOUT_MINUTES = 3L
}
