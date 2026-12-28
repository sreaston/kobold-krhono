package dev.koboldkrhono.core

import kotlin.math.abs
import kotlin.math.sqrt

fun energyJoules(velocityMps: Double, bbMassGrams: Double): Double =
    0.5 * bbMassGrams / 1000.0 * velocityMps * velocityMps

/** Statistics over a string of shots, all velocities in m/s. */
data class ShotStats(
    val count: Int,
    val mean: Double,
    val min: Double,
    val max: Double,
    /** Sample standard deviation (n − 1). Null below two shots, where it is undefined. */
    val sampleSd: Double?,
    /** Mean of each shot's energy, which is slightly more than the energy of the mean shot. */
    val meanEnergyJoules: Double,
    val maxEnergyJoules: Double,
) {
    val extremeSpread get() = max - min

    companion object {
        fun of(velocitiesMps: List<Double>, bbMassGrams: Double): ShotStats? {
            if (velocitiesMps.isEmpty()) return null
            val mean = velocitiesMps.average()
            val max = velocitiesMps.max()
            return ShotStats(
                count = velocitiesMps.size,
                mean = mean,
                min = velocitiesMps.min(),
                max = max,
                sampleSd = if (velocitiesMps.size < 2) null else {
                    sqrt(velocitiesMps.sumOf { (it - mean) * (it - mean) } / (velocitiesMps.size - 1))
                },
                meanEnergyJoules = velocitiesMps.map { energyJoules(it, bbMassGrams) }.average(),
                maxEnergyJoules = energyJoules(max, bbMassGrams),
            )
        }
    }
}

/**
 * Whether a shot is so far from the [others] that it was probably misread: over four standard
 * deviations and at least 3 m/s out. Only ever a hint, as nothing is left out without being asked.
 */
fun looksWrong(velocityMps: Double, others: List<Double>): Boolean {
    if (others.size < 4) return false
    val stats = ShotStats.of(others, 1.0) ?: return false
    return abs(velocityMps - stats.mean) > maxOf(4 * (stats.sampleSd ?: 0.0), 3.0)
}
