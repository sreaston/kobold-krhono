package dev.koboldkrhono.core

import java.time.Instant
import java.util.Locale

data class CsvShot(
    val timeMillis: Long,
    val velocityMps: Double,
    val rawRateOfFire: Int,
    val excluded: Boolean,
)

fun shotsToCsv(sessionName: String, bbMassGrams: Double, shots: List<CsvShot>): String = buildString {
    append("session,shot,time_utc,velocity_mps,velocity_fps,bb_g,energy_j,raw_rof,excluded\r\n")
    shots.forEachIndexed { i, shot ->
        append(
            String.format(
                Locale.ROOT, "%s,%d,%s,%.2f,%.1f,%.2f,%.3f,%d,%s\r\n",
                csvField(sessionName), i + 1, Instant.ofEpochMilli(shot.timeMillis),
                shot.velocityMps, shot.velocityMps * FEET_PER_METRE, bbMassGrams,
                energyJoules(shot.velocityMps, bbMassGrams), shot.rawRateOfFire,
                if (shot.excluded) "yes" else "no",
            ),
        )
    }
}

/** Quotes separators, and defuses names a spreadsheet would run as a formula. */
private fun csvField(value: String): String {
    val safe = if (value.firstOrNull() in listOf('=', '+', '-', '@')) "'$value" else value
    return if (safe.any { it in ",\"\r\n" }) "\"${safe.replace("\"", "\"\"")}\"" else safe
}

const val FEET_PER_METRE = 1 / 0.3048
