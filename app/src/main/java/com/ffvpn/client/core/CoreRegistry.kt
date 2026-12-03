package com.ffvpn.client.core

/**
 * True for the core the picked path turns into a helper: Aether is the relay
 * under [DialerMode.AETHER]. Such a core is not offered as a tunnel while its
 * path is picked, and comes back the moment it is turned off.
 */
internal fun hiddenByDialer(coreId: String, dialer: DialerMode): Boolean =
    coreId == "aether" && dialer == DialerMode.AETHER

object CoreRegistry {
    private val cores = LinkedHashMap<String, VpnCore>()

    fun register(core: VpnCore) {
        cores[core.id] = core
    }

    fun all(): List<VpnCore> = cores.values.toList()

    /**
     * The cores a picker may offer while [dialer] is the picked path. The one an
     * assistant turns into a helper is not a tunnel choice then: Aether is the
     * relay under [DialerMode.AETHER]. With the path off, both are cores.
     */
    fun choices(dialer: DialerMode): List<VpnCore> =
        all().filter { core -> !hiddenByDialer(core.id, dialer) }

    /** The first core still offered under [dialer], for a selection it hides. */
    fun fallback(dialer: DialerMode): VpnCore? = choices(dialer).firstOrNull()

    fun get(id: String?): VpnCore = cores[id] ?: cores.values.firstOrNull()
        ?: error("no core registered")

    fun default(): VpnCore = get(null)
}
