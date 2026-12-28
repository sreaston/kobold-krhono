package dev.koboldkrhono.data

import android.content.Context
import androidx.core.content.edit
import dev.koboldkrhono.core.Air
import dev.koboldkrhono.core.FEET_PER_METRE
import dev.koboldkrhono.core.PairingKey
import java.util.Locale

/** How far the kobolds may stray. Short: they stay put. Long: they wander. None: they steal letters too. */
enum class Leash { Short, Long, None }

data class Settings(
    val imperial: Boolean = true,
    /** A light screen for use in the sun, in place of the dark one. */
    val daylight: Boolean = false,
    val leash: Leash = Leash.Long,
    val bbMassGrams: Double = 0.25,
    val temperatureC: Double = 15.0,
    val altitudeM: Double = 0.0,
    val dragFactor: Double = 1.0,
    /** Kept per unit system, so each has round numbers. */
    val distancesFt: List<Int> = listOf(50, 100, 150, 200),
    val distancesM: List<Int> = listOf(15, 30, 45, 60),
) {
    val air get() = Air(temperatureC, altitudeM)
    val distances get() = if (imperial) distancesFt else distancesM
    val velocityUnit get() = if (imperial) "fps" else "m/s"
    val distanceUnit get() = if (imperial) "ft" else "m"
    val temperatureUnit get() = if (imperial) "°F" else "°C"

    fun velocity(mps: Double) = if (imperial) mps * FEET_PER_METRE else mps
    fun metres(distance: Double) = if (imperial) distance / FEET_PER_METRE else distance
    fun distance(metres: Double) = if (imperial) metres * FEET_PER_METRE else metres
    fun temperature(celsius: Double) = if (imperial) celsius * 9 / 5 + 32 else celsius
    fun celsius(temperature: Double) = if (imperial) (temperature - 32) * 5 / 9 else temperature
}

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun load(): Settings {
        val d = Settings(imperial = Locale.getDefault().country in setOf("US", "LR", "MM"))
        return Settings(
            imperial = prefs.getBoolean("imperial", d.imperial),
            daylight = prefs.getBoolean("daylight", d.daylight),
            leash = Leash.entries.firstOrNull { it.name == prefs.getString("leash", null) } ?: d.leash,
            bbMassGrams = double("bb_g", d.bbMassGrams),
            temperatureC = double("temperature_c", d.temperatureC),
            altitudeM = double("altitude_m", d.altitudeM),
            dragFactor = double("drag_factor", d.dragFactor),
            distancesFt = ints("distances_ft", d.distancesFt),
            distancesM = ints("distances_m", d.distancesM),
        )
    }

    fun save(s: Settings) = prefs.edit {
        putBoolean("imperial", s.imperial)
        putBoolean("daylight", s.daylight)
        putString("leash", s.leash.name)
        putString("bb_g", s.bbMassGrams.toString())
        putString("temperature_c", s.temperatureC.toString())
        putString("altitude_m", s.altitudeM.toString())
        putString("drag_factor", s.dragFactor.toString())
        putString("distances_ft", s.distancesFt.joinToString(","))
        putString("distances_m", s.distancesM.joinToString(","))
    }

    var lastDevice: String?
        get() = prefs.getString("last_device", null)
        set(value) = prefs.edit { putString("last_device", value) }

    fun key(address: String): PairingKey? = prefs.getString("key_$address", null)?.let(PairingKey::parse)
    fun saveKey(address: String, key: PairingKey) = prefs.edit { putString("key_$address", key.toString()) }

    private fun double(name: String, default: Double) = prefs.getString(name, null)?.toDoubleOrNull() ?: default
    private fun ints(name: String, default: List<Int>) =
        prefs.getString(name, null)?.split(",")?.mapNotNull { it.toIntOrNull() }?.ifEmpty { null } ?: default
}
