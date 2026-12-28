package dev.koboldkrhono.data

import dev.koboldkrhono.core.ShotStats

data class Shot(
    val number: Int,
    val timeMillis: Long,
    val velocityMps: Double,
    val rawRateOfFire: Int = 0,
    /** Kept on record but left out of the statistics, for misreads and double feeds. */
    val excluded: Boolean = false,
)

/** @property id start time in epoch milliseconds. */
data class Session(
    val id: Long,
    val name: String,
    val bbMassGrams: Double,
    val shots: List<Shot> = emptyList(),
) {
    val counted: List<Shot> by lazy { shots.filterNot { it.excluded } }
    val stats: ShotStats? by lazy { ShotStats.of(counted.map { it.velocityMps }, bbMassGrams) }
}
