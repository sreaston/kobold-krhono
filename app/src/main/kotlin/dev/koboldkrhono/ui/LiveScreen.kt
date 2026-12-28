package dev.koboldkrhono.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.koboldkrhono.ble.Connection
import dev.koboldkrhono.core.energyJoules
import dev.koboldkrhono.data.Leash
import dev.koboldkrhono.data.Session
import dev.koboldkrhono.data.Settings
import dev.koboldkrhono.data.Shot
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveScreen(connection: Connection, session: Session?, settings: Settings, actions: Actions) {
    var choosingWeight by rememberSaveable { mutableStateOf(false) }
    val warren = LocalWarren.current
    // A new shot is bigger news than whatever was said before it.
    LaunchedEffect(session?.id, session?.shots?.size) { warren.said = null }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "prompt") { Prompt("krhono --live --leash=${warren.leash.name.lowercase()}") }
        // Once shots are coming in, the crew holding up the reading takes over from this one.
        if (session == null || connection !is Connection.Connected) {
            item(key = "kobold") {
                KoboldArt(koboldFor(connection, session), Modifier.fillMaxWidth().wrapContentWidth())
            }
        }
        item(key = "connection") { ConnectionBar(connection, actions) }
        item(key = "reading") { Reading(session, settings) }
        item(key = "controls") {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                val grams = session?.bbMassGrams ?: settings.bbMassGrams
                TermButton("BB ${grams.fixed(2)} g", { choosingWeight = true })
                TermButton("New session", actions.newSession, enabled = session != null)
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
    if (last != null) Bearers(last, worried = session.smellsWrong(last))
    Text(
        if (last == null) "Yip! Fire a shot to start a session"
        else "Shot ${last.number}  ·  ${energyJoules(last.velocityMps, session.bbMassGrams).fixed(2)} J",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val remark = LocalWarren.current.said ?: session?.let { gossip(it, settings) }
    if (remark != null) {
        Text(
            remark,
            Modifier.padding(top = 12.dp),
            color = MaterialTheme.colorScheme.tertiary,
            textAlign = TextAlign.Center,
            minLines = 2, // So the page stays still as the chatter changes length.
        )
    }
}

/** Three kobolds holding the reading up. They hop at each shot, but the reading itself keeps still. */
@Composable
private fun Bearers(shot: Shot, worried: Boolean) {
    val hops = LocalWarren.current.leash != Leash.Short && motionAllowed()
    var cheering by remember { mutableStateOf(false) }
    var airborne by remember { mutableIntStateOf(-1) }
    LaunchedEffect(shot.number, shot.timeMillis) {
        airborne = -1
        cheering = System.currentTimeMillis() - shot.timeMillis in 0..CHEER_MS
        if (!cheering) return@LaunchedEffect
        if (hops) {
            repeat(3) {
                airborne = it
                delay(90)
            }
            airborne = -1
        }
        delay(CHEER_MS)
        cheering = false
    }
    val mood = if (worried) Kobold.BearerWorried else if (cheering) Kobold.BearerHappy else Kobold.Bearer
    Row(Modifier.padding(top = 10.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        repeat(3) { KoboldArt(mood, Modifier.offset(y = if (it == airborne) (-8).dp else 0.dp)) }
    }
}

private const val CHEER_MS = 1_500L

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
