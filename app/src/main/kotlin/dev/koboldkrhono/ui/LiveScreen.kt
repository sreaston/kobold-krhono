package dev.koboldkrhono.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.wrapContentWidth
import dev.koboldkrhono.ble.Connection
import dev.koboldkrhono.core.energyJoules
import dev.koboldkrhono.data.Session
import dev.koboldkrhono.data.Settings

@Composable
fun LiveScreen(connection: Connection, session: Session?, settings: Settings, actions: Actions) {
    var choosingWeight by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "prompt") { Prompt("krhono --live") }
        item(key = "kobold") {
            KoboldArt(koboldFor(connection, session), Modifier.fillMaxWidth().wrapContentWidth())
        }
        item(key = "connection") { ConnectionBar(connection, actions) }
        item(key = "reading") { Reading(session, settings) }
        item(key = "controls") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val grams = session?.bbMassGrams ?: settings.bbMassGrams
                TermButton("BB ${grams.fixed(2)} g", { choosingWeight = true }, Modifier.weight(1f))
                TermButton("New session", actions.newSession, Modifier.weight(1f), enabled = session != null)
            }
        }
        if (session != null) analysis(session, settings, actions.toggleExcluded)
    }

    if (choosingWeight) {
        WeightDialog(
            current = session?.bbMassGrams ?: settings.bbMassGrams,
            hasShots = session != null,
            onDismiss = { choosingWeight = false },
        ) { grams, correct ->
            choosingWeight = false
            actions.setBbMass(grams, correct)
        }
    }
}

@Composable
private fun ConnectionBar(connection: Connection, actions: Actions) = Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    val (title, detail) = when (connection) {
        is Connection.Off -> "Not connected" to connection.message
        is Connection.Scanning ->
            if (connection.found.isEmpty()) "Looking for your chronograph…" to "Make sure it is switched on."
            else "Choose your chronograph" to null
        is Connection.Connecting -> "Connecting to ${connection.name}…" to
            "Press the chronograph's power button once to approve this phone.".takeIf { connection.needsButtonPress }
        is Connection.Connected -> "Connected" to connection.name
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            detail?.let { Note(it) }
        }
        when (connection) {
            is Connection.Off -> TermButton("Connect", actions.connect, loud = true)
            is Connection.Connected -> TermButton("Disconnect", actions.disconnect)
            else -> TermButton("Cancel", actions.disconnect)
        }
    }
    (connection as? Connection.Scanning)?.found?.forEach { device ->
        TermButton(device.name, { actions.select(device.address) }, Modifier.fillMaxWidth(), loud = true)
    }
}

@Composable
private fun Reading(session: Session?, settings: Settings) = Column(
    Modifier.fillMaxWidth().padding(vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    val last = session?.shots?.lastOrNull()
    // Already huge, so it ignores the system text size rather than running off the screen.
    val size = with(LocalDensity.current) { 120.dp.toSp() }
    Row {
        Text(
            last?.let { settings.velocity(it.velocityMps).fixed(1) } ?: "–",
            Modifier.alignByBaseline(),
            style = MaterialTheme.typography.displayLarge.copy(fontSize = size, lineHeight = size),
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            " ${settings.velocityUnit}",
            Modifier.alignByBaseline(),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Text(
        if (last == null) "Yip! Fire a shot to start a session"
        else "Shot ${last.number}  ·  ${energyJoules(last.velocityMps, session.bbMassGrams).fixed(2)} J",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private val COMMON_WEIGHTS = listOf(0.20, 0.23, 0.25, 0.28, 0.30, 0.32, 0.36, 0.40, 0.43, 0.45)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeightDialog(
    current: Double, hasShots: Boolean, onDismiss: () -> Unit, onPick: (Double, Boolean) -> Unit,
) = BasicAlertDialog(onDismiss) {
    Surface(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        WeightForm(current, hasShots, onDismiss, onPick)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WeightForm(
    current: Double, hasShots: Boolean, onDismiss: () -> Unit, onPick: (grams: Double, correctCurrent: Boolean) -> Unit,
) = Column(
    Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    var text by rememberSaveable { mutableStateOf(current.fixed(2)) }
    val grams = text.number()?.takeIf { it in 0.05..2.0 }

    Text("BB weight", style = MaterialTheme.typography.headlineSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        COMMON_WEIGHTS.forEach { weight ->
            TermChoice(weight.fixed(2), grams == weight, { text = weight.fixed(2) })
        }
    }
    OutlinedTextField(
        text, { text = it },
        Modifier.fillMaxWidth(),
        label = { Text("Grams") },
        isError = grams == null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
    if (hasShots) Note("Switched BBs? Start a new session. Picked the wrong weight? Correct this one.")
    FlowRow(Modifier.align(Alignment.End)) {
        TermButton("Cancel", onDismiss)
        if (hasShots) {
            TermButton("Correct", { grams?.let { onPick(it, true) } }, enabled = grams != null)
        }
        TermButton(if (hasShots) "New session" else "Set", { grams?.let { onPick(it, false) } }, enabled = grams != null)
    }
}

/** Accepts either decimal separator, since keyboards differ by region. */
fun String.number(): Double? = trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }
