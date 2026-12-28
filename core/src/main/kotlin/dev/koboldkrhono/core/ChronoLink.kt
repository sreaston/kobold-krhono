package dev.koboldkrhono.core

sealed interface LinkEvent {
    /** The unit accepted [key]; it is worth remembering for next time. */
    data class Ready(val key: PairingKey) : LinkEvent
    data class Shot(val report: ShotReport) : LinkEvent
    data object PoweredOff : LinkEvent
}

/**
 * Handshake and decoding for one connection, free of any Bluetooth code so it can be tested.
 *
 * Each candidate key is tried in turn. If none is accepted we send the all-zero hello, which
 * asks the unit to reveal its key (it may want its power button pressed first).
 *
 * The only frame this class can produce is the hello: it never changes settings on the unit.
 */
class ChronoLink(candidates: List<PairingKey>) {
    private val keys = (candidates.filter { it != PairingKey.NONE }.distinct() + PairingKey.NONE)
    private var index = 0
    private var ready = false

    private val key get() = keys[index]
    private var acceptedKey: PairingKey? = null

    /** True once we are down to asking the unit for its key. */
    val needsButtonPress get() = !ready && key == PairingKey.NONE

    fun hello(): ByteArray = Frame.encode(
        Frame.HELLO,
        byteArrayOf(key.k1.toByte(), key.k2.toByte()),
        PairingKey.NONE,
    )

    /** Call when a hello goes unanswered. Returns the next one to send, or null if already ready. */
    fun onHelloTimeout(): ByteArray? {
        if (ready) return null
        if (index < keys.lastIndex) index++
        return hello()
    }

    fun onBytes(bytes: ByteArray): List<LinkEvent> {
        // A lone zero byte is how the unit announces it is switching off.
        if (bytes.size == 1 && bytes[0].u() == 0) return listOf(LinkEvent.PoweredOff)

        if (!ready) {
            revealedKey(bytes)?.let { return listOf(accept(it)) }
        }

        // Before acceptance, any frame that checks out against a candidate proves that candidate.
        val trial = acceptedKey?.let(::listOf) ?: keys.filter { it != PairingKey.NONE }
        for (candidate in trial) {
            val frame = Frame.decode(bytes, candidate) ?: continue
            return buildList {
                if (!ready) add(accept(candidate))
                ShotReport.from(frame)?.let { add(LinkEvent.Shot(it)) }
            }
        }
        return emptyList()
    }

    private fun accept(key: PairingKey): LinkEvent {
        acceptedKey = key
        ready = true
        return LinkEvent.Ready(key)
    }

    private fun revealedKey(bytes: ByteArray): PairingKey? {
        val frame = Frame.decode(bytes, PairingKey.NONE) ?: return null
        if (frame.command != Frame.HELLO || frame.payload.size != 2) return null
        return PairingKey(frame.payload[0].u(), frame.payload[1].u()).takeIf { it != PairingKey.NONE }
    }
}
