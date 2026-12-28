package dev.koboldkrhono.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import dev.koboldkrhono.core.Ballistics
import dev.koboldkrhono.core.energyJoules
import dev.koboldkrhono.data.Session
import dev.koboldkrhono.data.Settings
import dev.koboldkrhono.data.Shot
import kotlin.math.abs
import kotlin.math.roundToInt

/** Digits of equal width, so readings do not jitter as they change. */
val TextStyle.tabular get() = copy(fontFeatureSettings = "tnum")

fun Double.fixed(decimals: Int): String = String.format("%.${decimals}f", this)

/** Statistics, chart, time to target and shot list: shared by the live and saved views. */
fun LazyListScope.analysis(session: Session, settings: Settings, toggleExcluded: (Session, Shot) -> Unit) {
    session.stats?.let { stats ->
        item(key = "stats") { StatsCard(session, settings) }
        if (stats.count >= 2) item(key = "chart") { ShotChart(session, settings) }
        item(key = "ttt") { TimeToTargetCard(session, settings) }
    }
    item(key = "shots-title") {
        Text(
            "Shots",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
    items(session.shots.asReversed(), key = { it.number }) { shot ->
        ShotRow(shot, session.bbMassGrams, settings) { toggleExcluded(session, shot) }
    }
}

@Composable
fun Panel(title: String, content: @Composable ColumnScope.() -> Unit) = Card(
    Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@Composable
private fun StatsCard(session: Session, settings: Settings) {
    val stats = session.stats ?: return
    fun v(mps: Double) = settings.velocity(mps).fixed(1)
    Panel("Consistency (${settings.velocityUnit})") {
        Row(Modifier.fillMaxWidth()) {
            Stat("Sample SD", stats.sampleSd?.let(::v) ?: "–", emphasised = true)
            Stat("Average", v(stats.mean), emphasised = true)
        }
        Row(Modifier.fillMaxWidth()) {
            Stat("Spread", v(stats.extremeSpread))
            Stat("Low", v(stats.min))
            Stat("High", v(stats.max))
        }
        Row(Modifier.fillMaxWidth()) {
            Stat("Avg energy", "${stats.meanEnergyJoules.fixed(2)} J")
            Stat("Max energy", "${stats.maxEnergyJoules.fixed(2)} J")
            Stat("Counted", "${stats.count} of ${session.shots.size}")
        }
        if (stats.sampleSd == null) Note("SD needs at least two shots.")
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Stat(
    label: String, value: String, emphasised: Boolean = false,
) = Column(Modifier.weight(1f)) {
    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(
        value,
        style = MaterialTheme.typography.run { if (emphasised) headlineMedium else titleMedium }.tabular,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
fun Note(text: String) = Text(
    text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
)

private const val CHART_SHOTS = 50

@Composable
private fun ShotChart(session: Session, settings: Settings) {
    val stats = session.stats ?: return
    val shots = session.counted.takeLast(CHART_SHOTS)
    var selected by remember(session.id) { mutableStateOf<Int?>(null) }
    val picked = shots.firstOrNull { it.number == selected }

    val colours = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.tabular.copy(color = colours.onSurfaceVariant)

    val sd = stats.sampleSd ?: 0.0
    val low = minOf(shots.minOf { it.velocityMps }, stats.mean - sd)
    val high = maxOf(shots.maxOf { it.velocityMps }, stats.mean + sd)
    val margin = maxOf((high - low) * 0.12, 0.1)

    Panel("Shot by shot") {
        val summary = picked?.let {
            "Shot ${it.number}: ${settings.velocity(it.velocityMps).fixed(1)} ${settings.velocityUnit}, " +
                "${energyJoules(it.velocityMps, session.bbMassGrams).fixed(2)} J"
        } ?: "Line is the average, band is ±1 SD. Tap a dot for its reading."
        Note(summary)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(170.dp)
                .semantics { contentDescription = "Chart of the last ${shots.size} counted shots, also listed below" }
                .pointerInput(shots) {
                    val left = 44.dp.toPx()
                    val inset = 8.dp.toPx()
                    detectTapGestures { tap ->
                        val step = (size.width - left - 2 * inset) / (shots.size - 1).coerceAtLeast(1)
                        val i = ((tap.x - left - inset) / step).roundToInt().coerceIn(shots.indices)
                        selected = shots[i].number.takeIf { it != selected }
                    }
                },
        ) {
            val left = 44.dp.toPx()
            val inset = 8.dp.toPx()
            fun y(mps: Double) = (size.height * (1 - (mps - low + margin) / (high - low + 2 * margin))).toFloat()
            fun x(i: Int) = left + inset + i * (size.width - left - 2 * inset) / (shots.size - 1).coerceAtLeast(1)

            drawRect(
                colours.onSurface.copy(alpha = 0.08f),
                topLeft = Offset(left, y(stats.mean + sd)),
                size = Size(size.width - left, y(stats.mean - sd) - y(stats.mean + sd)),
            )
            drawLine(
                colours.outline, Offset(left, y(stats.mean)), Offset(size.width, y(stats.mean)), 1.dp.toPx(),
            )

            // Label the average, then the extremes wherever they do not collide with it.
            val labelled = mutableListOf<Float>()
            for (value in listOf(stats.mean, high, low)) {
                val at = y(value)
                val text = measurer.measure(settings.velocity(value).fixed(1), labelStyle)
                if (labelled.any { abs(it - at) < text.size.height }) continue
                labelled += at
                drawText(text, topLeft = Offset(left - 8.dp.toPx() - text.size.width, at - text.size.height / 2))
            }

            shots.forEachIndexed { i, shot ->
                val centre = Offset(x(i), y(shot.velocityMps))
                drawCircle(colours.surfaceContainerLow, 6.dp.toPx(), centre)
                drawCircle(colours.primary, 4.dp.toPx(), centre)
                if (shot == picked) drawCircle(colours.onSurface, 8.dp.toPx(), centre, style = Stroke(2.dp.toPx()))
            }
        }
        if (session.counted.size > CHART_SHOTS) Note("Showing the last $CHART_SHOTS shots.")
    }
}

@Composable
private fun TimeToTargetCard(session: Session, settings: Settings) {
    val stats = session.stats ?: return
    val last = session.counted.last()
    val flight = Ballistics(session.bbMassGrams, settings.air, settings.dragFactor)

    Panel("Time to target") {
        TableRow("Distance", "Last shot", "Average", "Arrives at", header = true)
        settings.distances.forEach { distance ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val metres = settings.metres(distance.toDouble())
            val average = flight.at(metres, stats.mean)
            TableRow(
                "$distance ${settings.distanceUnit}",
                "${flight.at(metres, last.velocityMps).timeS.fixed(2)} s",
                "${average.timeS.fixed(2)} s",
                "${settings.velocity(average.velocityMps).fixed(0)} ${settings.velocityUnit}",
            )
        }
        Note(
            "Estimated from drag on a 6 mm, ${session.bbMassGrams.fixed(2)} g BB. " +
                "Ignores wind, and assumes hop-up keeps the path flat.",
        )
    }
}

@Composable
private fun TableRow(vararg cells: String, header: Boolean = false) = Row(Modifier.fillMaxWidth()) {
    cells.forEachIndexed { i, cell ->
        Text(
            cell,
            Modifier.weight(1f),
            textAlign = if (i == 0) TextAlign.Start else TextAlign.End,
            style = MaterialTheme.typography.run { if (header) labelMedium else bodyLarge }.tabular,
            color = MaterialTheme.colorScheme.run { if (header) onSurfaceVariant else onSurface },
        )
    }
}

@Composable
private fun ShotRow(shot: Shot, bbMassGrams: Double, settings: Settings, toggle: () -> Unit) = Row(
    Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
) {
    val colours = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodyLarge.tabular.copy(
        color = if (shot.excluded) colours.onSurfaceVariant else colours.onSurface,
        textDecoration = if (shot.excluded) TextDecoration.LineThrough else null,
    )
    Text("${shot.number}", Modifier.weight(0.5f), color = colours.onSurfaceVariant, style = style)
    Text("${settings.velocity(shot.velocityMps).fixed(1)} ${settings.velocityUnit}", Modifier.weight(1f), style = style)
    Text("${energyJoules(shot.velocityMps, bbMassGrams).fixed(2)} J", Modifier.weight(0.8f), style = style)
    TextButton(onClick = toggle) { Text(if (shot.excluded) "Include" else "Exclude") }
}
