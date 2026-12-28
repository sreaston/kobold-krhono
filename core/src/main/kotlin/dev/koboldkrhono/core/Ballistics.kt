package dev.koboldkrhono.core

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow

data class Air(val temperatureC: Double = 15.0, val altitudeM: Double = 0.0) {
    private val kelvin = temperatureC + 273.15

    /** Dry air, with pressure from the standard barometric formula. */
    val densityKgM3: Double
        get() = 101_325.0 * exp(-altitudeM / 8_434.0) / (287.05 * kelvin)

    /** Sutherland's formula. */
    val viscosityPaS: Double
        get() = 1.716e-5 * (kelvin / 273.15).pow(1.5) * (273.15 + 110.4) / (kelvin + 110.4)
}

data class FlightPoint(val timeS: Double, val velocityMps: Double)

/** Arrival times at points [stepM] apart along a flight. */
class Track internal constructor(private val times: DoubleArray, private val stepM: Double) {
    fun distanceAt(timeS: Double): Double {
        if (timeS <= 0) return 0.0
        val next = times.indexOfFirst { it >= timeS }
        if (next < 0) return times.lastIndex * stepM
        return (next - 1 + (timeS - times[next - 1]) / (times[next] - times[next - 1])) * stepM
    }

    fun timeAt(distanceM: Double): Double {
        val at = (distanceM / stepM).coerceIn(0.0, times.lastIndex.toDouble())
        val i = at.toInt().coerceAtMost(times.lastIndex - 1)
        return times[i] + (times[i + 1] - times[i]) * (at - i)
    }
}

/**
 * Time of flight for a smooth 6 mm BB, slowed by drag along a flat path.
 *
 * Assumes hop-up cancels gravity and ignores wind and spin drag. [dragFactor] scales the
 * textbook drag, so the model can be matched to a real timed shot.
 */
class Ballistics(
    private val bbMassGrams: Double,
    private val air: Air = Air(),
    private val dragFactor: Double = 1.0,
) {
    init {
        require(bbMassGrams > 0) { "BB mass must be positive" }
    }

    fun at(distanceM: Double, muzzleVelocityMps: Double): FlightPoint {
        require(muzzleVelocityMps > 0) { "Velocity must be positive" }
        if (distanceM <= 0) return FlightPoint(0.0, muzzleVelocityMps)
        var end = FlightPoint(0.0, muzzleVelocityMps)
        march(distanceM, muzzleVelocityMps) { t, v -> end = FlightPoint(t, v) }
        return end
    }

    /** The whole flight out to [distanceM], for showing where the BB is at any moment. */
    fun track(distanceM: Double, muzzleVelocityMps: Double): Track {
        require(muzzleVelocityMps > 0 && distanceM > 0) { "Velocity and distance must be positive" }
        val times = mutableListOf(0.0)
        march(distanceM, muzzleVelocityMps) { t, _ -> times += t }
        return Track(times.toDoubleArray(), distanceM / (times.size - 1))
    }

    private inline fun march(distanceM: Double, muzzleVelocityMps: Double, step: (Double, Double) -> Unit) {
        // March through distance. Over one step drag is taken as constant, for which the
        // exact solution is v = v0 * exp(-k * dx).
        val steps = (distanceM / STEP_M).toInt().coerceAtLeast(1)
        val dx = distanceM / steps
        var v = muzzleVelocityMps
        var t = 0.0
        repeat(steps) {
            val middle = v * exp(-decayPerMetre(v) * dx / 2)
            val next = v * exp(-decayPerMetre(middle) * dx)
            t += dx / middle
            v = next
            step(t, v)
        }
    }

    private fun decayPerMetre(v: Double): Double {
        val reynolds = air.densityKgM3 * v * DIAMETER_M / air.viscosityPaS
        return air.densityKgM3 * sphereDragCoefficient(reynolds) * dragFactor * AREA_M2 /
            (2 * bbMassGrams / 1000.0)
    }

    companion object {
        /** "6 mm" BBs are made to 5.95 mm. */
        const val DIAMETER_M = 0.00595
        private const val AREA_M2 = PI * DIAMETER_M * DIAMETER_M / 4
        private const val STEP_M = 0.1

        /** Smooth-sphere correlation from F. A. Morrison, valid for Reynolds numbers up to 1e6. */
        fun sphereDragCoefficient(re: Double): Double {
            val a = re / 5.0
            val b = re / 2.63e5
            val c = re / 1e6
            return 24 / re +
                2.6 * a / (1 + a.pow(1.52)) +
                0.411 * b.pow(-7.94) / (1 + b.pow(-8.0)) +
                0.25 * c / (1 + c)
        }
    }
}
