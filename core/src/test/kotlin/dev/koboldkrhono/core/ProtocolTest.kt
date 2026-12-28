package dev.koboldkrhono.core

import kotlin.test.*

/** Frames below were captured from two real units by the projects credited in docs/PROTOCOL.md. */
class ProtocolTest {
    private val keyA = PairingKey(0xC4, 0x94)
    private val keyB = PairingKey(0xDF, 0x02)

    private fun shot(hex: String, key: PairingKey) =
        Frame.decode(hex.bytes(), key)?.let(ShotReport::from)?.velocityMps

    @Test fun `decodes real shots from both units`() {
        assertEquals(2.82, shot("aa0a5200001a01000079", keyA))
        assertEquals(3.75, shot("aa0a52000077010000d6", keyA))
        assertEquals(2.03, shot("aa0a520000cb000000b2", keyB))
        assertEquals(96.97, shot("aa0a520000e1250000ed", keyB))
        assertEquals(115.93, shot("aa0a520000492d00005d", keyB))
    }

    @Test fun `rejects wrong key, corruption, truncation and junk`() {
        assertNull(shot("aa0a5200001a01000079", keyB))
        assertNull(shot("aa0a5200001b01000079", keyA))
        assertNull(shot("aa0a5200001a010000", keyA))
        assertNull(Frame.decode(byteArrayOf(), keyA))
        assertNull(Frame.decode("aa".bytes(), keyA))
    }

    @Test fun `reads key from advertisement`() {
        assertEquals(keyA, PairingKey.fromManufacturerData("08c4945204".bytes()))
        assertNull(PairingKey.fromManufacturerData("08c4".bytes()))
        assertEquals(keyA, PairingKey.parse(keyA.toString()))
        assertNull(PairingKey.parse("nope"))
    }

    @Test fun `hello with advertised key is acknowledged`() {
        val link = ChronoLink(listOf(keyA))
        assertEquals("aa064bc49453", link.hello().hex())
        assertEquals(listOf<LinkEvent>(LinkEvent.Ready(keyA)), link.onBytes("aa05414b93".bytes()))
        val event = link.onBytes("aa0a5200001a01000079".bytes()).single()
        assertEquals(2.82, assertIs<LinkEvent.Shot>(event).report.velocityMps)
        assertNull(link.onHelloTimeout())
    }

    @Test fun `falls back to asking the unit for its key`() {
        val link = ChronoLink(listOf(keyA))
        assertFalse(link.needsButtonPress)
        assertEquals("aa064b0000fb", link.onHelloTimeout()?.hex())
        assertTrue(link.needsButtonPress)
        assertEquals("aa064b0000fb", link.onHelloTimeout()?.hex())
        assertEquals(listOf<LinkEvent>(LinkEvent.Ready(keyB)), link.onBytes("aa064bdf02dc".bytes()))
        assertIs<LinkEvent.Shot>(link.onBytes("aa0a520000e1250000ed".bytes()).single())
    }

    @Test fun `works with no advertised key`() =
        assertEquals("aa064b0000fb", ChronoLink(emptyList()).hello().hex())

    @Test fun `a valid shot before the ack is kept`() {
        val events = ChronoLink(listOf(keyA)).onBytes("aa0a5200001a01000079".bytes())
        assertEquals(LinkEvent.Ready(keyA), events[0])
        assertIs<LinkEvent.Shot>(events[1])
    }

    @Test fun `recognises power off and ignores unsolicited status`() {
        val link = ChronoLink(listOf(keyA))
        link.onBytes("aa05414b93".bytes())
        assertEquals(emptyList(), link.onBytes("aa0b4700400158 02c800b7".replace(" ", "").bytes()))
        assertEquals(listOf<LinkEvent>(LinkEvent.PoweredOff), link.onBytes(byteArrayOf(0)))
    }
}

private fun String.bytes() = chunked(2).map { it.toInt(16).toByte() }.toByteArray()
private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }
