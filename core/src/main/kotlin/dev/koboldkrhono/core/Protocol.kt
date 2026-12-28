package dev.koboldkrhono.core

/**
 * Wire format of the AC6000 BT chronograph (see docs/PROTOCOL.md).
 *
 *     AA | total length | command | payload... | checksum
 *
 * The checksum covers every preceding byte plus the unit's two-byte pairing key.
 */
data class PairingKey(val k1: Int, val k2: Int) {
    override fun toString() = "%02x%02x".format(k1, k2)

    companion object {
        /** Used for the hello exchange itself, and to ask a unit for its key. */
        val NONE = PairingKey(0, 0)

        fun parse(hex: String): PairingKey? {
            if (hex.length != 4) return null
            val value = hex.toIntOrNull(16) ?: return null
            return PairingKey(value shr 8, value and 0xFF)
        }

        /**
         * The key is broadcast in the manufacturer data. [data] excludes the two-byte
         * company id, as Android delivers it: `08 c4 94 52 04` holds the key c494.
         */
        fun fromManufacturerData(data: ByteArray): PairingKey? =
            if (data.size >= 3) PairingKey(data[1].u(), data[2].u()) else null
    }
}

class Frame(val command: Int, val payload: ByteArray) {
    companion object {
        private const val HEADER = 0xAA

        const val HELLO = 0x4B
        const val ACK = 0x41
        const val SHOT = 0x52

        fun encode(command: Int, payload: ByteArray, key: PairingKey): ByteArray {
            val body = byteArrayOf(HEADER.toByte(), (payload.size + 4).toByte(), command.toByte()) + payload
            return body + checksum(body, body.size, key).toByte()
        }

        /** Returns null unless header, length and checksum are all correct for [key]. */
        fun decode(bytes: ByteArray, key: PairingKey): Frame? {
            if (bytes.size < 4 || bytes[0].u() != HEADER || bytes[1].u() != bytes.size) return null
            if (checksum(bytes, bytes.size - 1, key) != bytes.last().u()) return null
            return Frame(bytes[2].u(), bytes.copyOfRange(3, bytes.size - 1))
        }

        private fun checksum(bytes: ByteArray, count: Int, key: PairingKey): Int {
            var sum = key.k1 + key.k2
            for (i in 0 until count) sum += bytes[i].u()
            return sum and 0xFF
        }
    }
}

/** @property rawRateOfFire full-auto field; its unit is not known, so it is stored untouched. */
data class ShotReport(val velocityMps: Double, val rawRateOfFire: Int) {
    companion object {
        fun from(frame: Frame): ShotReport? {
            val p = frame.payload
            if (frame.command != Frame.SHOT || p.size < 6) return null
            val centimetresPerSecond = p[2].u() or (p[3].u() shl 8)
            if (centimetresPerSecond == 0) return null
            return ShotReport(centimetresPerSecond / 100.0, p[4].u() or (p[5].u() shl 8))
        }
    }
}

internal fun Byte.u(): Int = toInt() and 0xFF
