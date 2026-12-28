package dev.koboldkrhono.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.koboldkrhono.data.Settings

@Composable
fun SettingsScreen(settings: Settings, save: (Settings) -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    Panel("Units") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(settings.imperial, { save(settings.copy(imperial = true)) }, { Text("fps, feet") })
            FilterChip(!settings.imperial, { save(settings.copy(imperial = false)) }, { Text("m/s, metres") })
        }
    }

    // Fields hold their own text while being typed in, so start them afresh when units change.
    key(settings.imperial) {
        Panel("Time to target") {
            Field(
                "Distances (${settings.distanceUnit}), separated by commas",
                settings.distances.joinToString(", "),
                "Enter whole numbers from 1 to 500",
            ) { text ->
                val parts = text.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                val values = parts.mapNotNull { it.toIntOrNull()?.takeIf { d -> d in 1..500 } }
                if (values.isEmpty() || values.size != parts.size) return@Field false
                val sorted = values.distinct().sorted()
                save(if (settings.imperial) settings.copy(distancesFt = sorted) else settings.copy(distancesM = sorted))
                true
            }
            NumberField(
                "Air temperature (${settings.temperatureUnit})",
                settings.temperature(settings.temperatureC), 0,
                settings.temperature(-40.0)..settings.temperature(55.0),
            ) { save(settings.copy(temperatureC = settings.celsius(it))) }
            NumberField(
                "Altitude (${settings.distanceUnit})",
                settings.distance(settings.altitudeM), 0,
                settings.distance(-430.0)..settings.distance(5000.0),
            ) { save(settings.copy(altitudeM = settings.metres(it))) }
            NumberField("Drag factor", settings.dragFactor, 2, 0.5..2.0) { save(settings.copy(dragFactor = it)) }
            Note(
                "1.00 is textbook drag on a smooth ball. If a timed shot takes longer than estimated, " +
                    "raise it; if it arrives sooner, lower it.",
            )
        }
    }
}

@Composable
private fun NumberField(
    label: String, value: Double, decimals: Int, range: ClosedFloatingPointRange<Double>, save: (Double) -> Unit,
) = Field(
    label, value.fixed(decimals),
    "Enter a number from ${range.start.fixed(decimals)} to ${range.endInclusive.fixed(decimals)}",
) { text ->
    val number = text.number()?.takeIf { it in range }
    if (number != null) save(number)
    number != null
}

/** Saves as you type whenever [accept] says the text is valid, and shows [help] when it is not. */
@Composable
private fun Field(
    label: String, initial: String, help: String, accept: (String) -> Boolean,
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    var valid by rememberSaveable { mutableStateOf(true) }
    OutlinedTextField(
        text,
        {
            text = it
            valid = accept(it)
        },
        Modifier.fillMaxWidth(),
        label = { Text(label) },
        isError = !valid,
        supportingText = if (valid) null else ({ Text(help) }),
        singleLine = true,
    )
}
