package com.ffvpn.client.core

/**
 * The handshake reshapes the bundled NullDPI engine can apply without root, and
 * the sites its tuner asks for to tell them apart.
 *
 * Every step the engine documents is here, including the chains it accepts with
 * "/" — the same names its command line takes, so a shape found in the desktop
 * tool can be typed in verbatim. The ones that inject raw packets (fake,
 * fake-ttl, fake-md5) are left out on purpose: Android gives an app no
 * CAP_NET_RAW, so the core refuses those strategies on a phone that is not
 * rooted — packet mode needs nftables and NFQUEUE, not the app sandbox.
 */
object NullDpiStrategies {
    /** The shape that survived the link this core was written for. */
    const val DEFAULT = "oob:+sni"

    /** One strategy the engine accepts, with the name a picker shows. */
    data class Choice(val id: String, val label: String)

    /** One host the tuner dials through the core. */
    data class Target(val host: String, val port: Int)

    /**
     * Every built-in the engine will start without privileges. The order is the
     * order the picker shows: the default first, then the shapes that change
     * more and more of the opening bytes.
     */
    val choices = listOf(
        Choice("oob:+sni", "OOB at the SNI"),
        Choice("oob:+sni_end", "OOB at the end of the SNI"),
        Choice("split:+sni", "Split at the SNI"),
        Choice("split:+sni_end", "Split at the end of the SNI"),
        Choice("split:1", "One-byte split"),
        Choice("first-byte", "Split after the first byte"),
        Choice("sni-split", "SNI split"),
        Choice("disorder", "Disorder"),
        Choice("disorder:+sni", "Disorder at the SNI"),
        Choice("tlsrec:+sni", "TLS record split"),
        Choice("tlsrec:-1+sni_end", "TLS record split at the SNI end"),
        Choice("tlsrec:-1+sni_end/disorder:+sni", "Record split + disorder"),
        Choice("chunk:1", "One-byte chunks"),
        Choice("chunk:100", "100-byte chunks"),
        Choice("tlsminor:1", "TLS 1.0 record version"),
        Choice("none", "No desync")
    )

    /**
     * Names a filter is most likely to catch by what the handshake says. A
     * strategy that opens one of them is doing something on this link; one that
     * opens none is not worth keeping as the default.
     */
    val targets = listOf(
        Target("www.youtube.com", 443),
        Target("www.whatsapp.net", 443),
        Target("www.facebook.com", 443),
        Target("www.reddit.com", 443),
        Target("www.instagram.com", 443),
        Target("x.com", 443)
    )

    /**
     * A site that is not filtered here. If it opens while the targets do not,
     * the core and its resolver are fine and the link blocks the targets'
     * addresses — the one thing no handshake shape can change.
     */
    val control = Target("example.com", 443)

    /** Empty means the default: the picker only writes an id. */
    fun effective(stored: String): String = stored.trim().ifBlank { DEFAULT }

    fun label(id: String): String =
        choices.firstOrNull { it.id.trim() == id.trim() }?.label ?: id.trim()

    /** The steps the engine's parser takes without privileges. */
    private val STEPS = setOf(
        "none", "first-byte", "sni-split", "split", "disorder", "oob", "tlsrec",
        "chunk", "tlsminor"
    )

    /** The anchors the engine resolves a cut position against. */
    private val ANCHORS = setOf("sni_mid", "sni_end", "sni", "host", "mid", "end", "null")

    /**
     * A cut position as the engine reads it: an offset, an anchor, or both
     * joined with "+" — "3+sni", "-1+sni_end", "sni", "1".
     */
    private fun isPosition(text: String): Boolean {
        if (text.isEmpty()) return false
        val cut = text.indexOf('+')
        if (cut < 0) {
            val digits = text.removePrefix("-")
            return text in ANCHORS || (digits.isNotEmpty() && digits.isDigits())
        }
        val offset = text.substring(0, cut)
        val anchor = text.substring(cut + 1)
        if (offset.isEmpty() && anchor.isEmpty()) return false
        if (offset.isNotEmpty()) {
            val digits = offset.removePrefix("-")
            if (digits.isEmpty() || !digits.isDigits()) return false
        }
        return anchor.isEmpty() || anchor in ANCHORS
    }

    /**
     * Null when [custom] can be handed to the engine, else the part to blame.
     * Parsing in full is the engine's job; this only keeps a typo from being
     * saved and then failing at connect time, where it reads as a dead core.
     */
    fun problemWith(custom: String): String? {
        val text = custom.trim()
        if (text.isEmpty()) return null
        if (text.length > MAX_LENGTH) return text
        for (raw in text.split("/")) {
            val step = raw.trim()
            val parts = step.split(":")
            val name = parts[0]
            val args = parts.drop(1)
            if (name !in STEPS) return step.ifEmpty { text }
            val bad = when (name) {
                "none", "first-byte" -> args.isNotEmpty()
                "sni-split" -> args.size > 1 || (args.isNotEmpty() && !args[0].isDigits())
                "chunk" -> args.isEmpty() || !args[0].isDigits() ||
                    args.size > 2 || (args.size == 2 && !args[1].isDigits())
                "tlsminor" -> {
                    val version = args.singleOrNull()?.toIntOrNull()
                    version == null || version !in 0..255
                }
                else -> args.size > 2 ||
                    (args.isNotEmpty() && args[0].split(",").any { !isPosition(it) }) ||
                    (args.size == 2 && !args[1].isDigits())
            }
            if (bad) return step.ifEmpty { text }
        }
        return null
    }

    private fun String.isDigits(): Boolean = isNotEmpty() && all { it in '0'..'9' }

    private const val MAX_LENGTH = 120
}
