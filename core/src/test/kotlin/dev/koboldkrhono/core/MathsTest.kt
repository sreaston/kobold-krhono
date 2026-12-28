package dev.koboldkrhono.core

import kotlin.math.exp
import kotlin.math.sqrt
import kotlin.test.*

class MathsTest {
    @Test fun `sample deviation divides by n minus one`() {
        // Squared deviations sum to 32 over 8 values: sample sqrt(32/7), population would be 2.
        val s = ShotStats.of(listOf(2.0, 4.0, 4.0, 4.0, 5.0, 5.0, 7.0, 9.0), 0.25)!!
        assertEquals(5.0, s.mean)
        assertEquals(sqrt(32.0 / 7), s.sampleSd!!, 1e-12)
        assertEquals(7.0, s.extremeSpread)
    }

    @Test fun `deviation is undefined for one shot`() {
        assertNull(ShotStats.of(emptyList(), 0.25))
        assertNull(ShotStats.of(listOf(100.0), 0.25)!!.sampleSd)
        assertEquals(0.0, ShotStats.of(listOf(100.0, 100.0), 0.25)!!.sampleSd)
    }

    @Test fun `one joule is 328 fps with a 0_20`() = assertEquals(1.0, energyJoules(100.0, 0.20), 1e-9)

    @Test fun `standard air`() {
        assertEquals(1.225, Air().densityKgM3, 0.001)
        assertEquals(1.79e-5, Air().viscosityPaS, 0.01e-5)
        assertTrue(Air(altitudeM = 1600.0).densityKgM3 < 1.05)
    }

    @Test fun `sphere drag matches textbook values`() {
        assertEquals(0.40, Ballistics.sphereDragCoefficient(1e4), 0.03)
        assertEquals(0.41, Ballistics.sphereDragCoefficient(4e4), 0.03)
        assertEquals(1.09, Ballistics.sphereDragCoefficient(100.0), 0.08)
    }

    @Test fun `time to target agrees with the constant drag solution`() {
        // Hand calculation with Cd fixed at 0.41: t = (e^(kx) - 1) / (k * v0).
        val k = 1.225 * 0.41 * 2.7805e-5 / (2 * 0.00025)
        for (x in listOf(10.0, 30.0, 50.0)) {
            val expected = (exp(k * x) - 1) / (k * 100)
            assertEquals(expected, Ballistics(0.25).at(x, 100.0).timeS, expected * 0.03)
        }
    }

    @Test fun `flight behaves physically`() {
        val b = Ballistics(0.25)
        assertEquals(FlightPoint(0.0, 100.0), b.at(0.0, 100.0))
        assertEquals(0.3, Ballistics(0.25, dragFactor = 0.0).at(30.0, 100.0).timeS, 1e-9)
        assertTrue(b.at(30.0, 100.0).timeS > 0.3)
        assertTrue(b.at(30.0, 110.0).timeS < b.at(30.0, 100.0).timeS)
        // Same energy: the heavy BB starts slower but wins at long range.
        val light = Ballistics(0.20).at(60.0, 122.0)
        val heavy = Ballistics(0.40).at(60.0, 86.3)
        assertTrue(heavy.timeS < light.timeS && heavy.velocityMps > light.velocityMps)
    }

    @Test fun `csv escapes names and marks exclusions`() {
        val csv = shotsToCsv("=M4, \"new\"", 0.25, listOf(CsvShot(0, 100.0, 0, true)))
        assertEquals(
            "\"'=M4, \"\"new\"\"\",1,1970-01-01T00:00:00Z,100.00,328.1,0.25,1.250,0,yes",
            csv.lines()[1],
        )
    }
}
