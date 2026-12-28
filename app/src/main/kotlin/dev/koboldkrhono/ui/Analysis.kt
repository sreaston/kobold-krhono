package dev.koboldkrhono.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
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

fun Double.fixed(decimals: Int): String = String.format("%.${decimals}f", this)

/** Statistics, firing alley, chart, hoard and shot list: shared by the live and saved views. */
fun LazyListScope.analysis(session: Session, settings: Settings, toggleExcluded: (Session, Shot) -> Unit) {
    session.stats?.let { stats ->
        item(key = "stats") { StatsCard(session, settings) }
        item(key = "ttt") { TimeToTargetCard(session, settings) }
        if (stats.count >= 2) item(key = "chart") { ShotChart(session, settings) }
    }
    item(key = "hoard") { HoardCard(session) }
    item(key = "shots-title") {
        Column(Modifier.padding(start = 16.dp, top = 8.dp)) {
            Text(
                "[ shots ]",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Note("Feed a misread to Grub to leave it out of the numbers.")
        }
    }
    items(session.shots.asReversed(), key = { it.number }) { shot ->
        val warren = LocalWarren.current
        ShotRow(shot, session.bbMassGrams, settings) {
            warren.said =
                if (shot.excluded) "Grub: \"Bleh. Here is shot ${shot.number}. A bit wet.\""
                else "Grub: \"Crunch. Shot ${shot.number} tasted ${if (session.smellsWrong(shot)) "wrong" else "fine"}.\""
            toggleExcluded(session, shot)
        }
    }
}

@Composable
private fun HoardCard(session: Session) = Panel("the hoard") {
    val counted = session.counted.size
    val hungry = session.shots.lastOrNull()?.let(session::smellsWrong) == true
    Row(verticalAlignment = Alignment.Bottom) {
        KoboldArt(if (hungry) Kobold.GrubHungry else Kobold.Grub, size = 18.dp)
        Art(
            heap(counted), Modifier.weight(1f).wrapContentWidth(), 20.dp, MaterialTheme.colorScheme.onSurface,
        )
    }
    Note("$counted counted, ${session.shots.size - counted} eaten")
}

@Composable
private fun StatsCard(session: Session, settings: Settings) {
    val stats = session.stats ?: return
    fun v(mps: Double) = settings.velocity(mps).fixed(1)
    Panel("consistency (${settings.velocityUnit})") {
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
        style = MaterialTheme.typography.run { if (emphasised) headlineMedium else titleMedium },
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
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = colours.onSurfaceVariant)

    val sd = stats.sampleSd ?: 0.0
    val low = minOf(shots.minOf { it.velocityMps }, stats.mean - sd)
    val high = maxOf(shots.maxOf { it.velocityMps }, stats.mean + sd)
    val margin = maxOf((high - low) * 0.12, 0.1)

    // Two kobolds hold the rope beside the chart, so leave them room.
    val holder = measurer.measure("<(o o)>", artStyle(18.dp).copy(color = colours.tertiary))
    val rope = measurer.measure("SD ${settings.velocity(sd).fixed(1)}", labelStyle.copy(color = colours.onSurface))
    val crew = maxOf(holder.size.width, rope.size.width)

    Panel("shot by shot") {
        val summary = picked?.let {
            "Shot ${it.number}: ${settings.velocity(it.velocityMps).fixed(1)} ${settings.velocityUnit}, " +
                "${energyJoules(it.velocityMps, session.bbMassGrams).fixed(2)} J"
        } ?: "Dashes are the average, the rope is ±1 SD. Tap a block for its reading."
        Note(summary)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(170.dp)
                .semantics { contentDescription = "Chart of the last ${shots.size} counted shots, also listed below" }
                .pointerInput(shots, crew) {
                    val left = 52.dp.toPx()
                    val inset = 8.dp.toPx()
                    detectTapGestures { tap ->
                        val step = (size.width - crew - left - 3 * inset) / (shots.size - 1).coerceAtLeast(1)
                        val i = ((tap.x - left - inset) / step).roundToInt().coerceIn(shots.indices)
                        selected = shots[i].number.takeIf { it != selected }
                    }
                },
        ) {
            val left = 52.dp.toPx()
            val inset = 8.dp.toPx()
            val right = size.width - crew - inset
            fun y(mps: Double) = (size.height * (1 - (mps - low + margin) / (high - low + 2 * margin))).toFloat()
            fun x(i: Int) = left + inset + i * (right - left - 2 * inset) / (shots.size - 1).coerceAtLeast(1)

            drawRect(
                colours.onSurface.copy(alpha = 0.08f),
                topLeft = Offset(left, y(stats.mean + sd)),
                size = Size(right - left, y(stats.mean - sd) - y(stats.mean + sd)),
            )
            drawLine(
                colours.outline, Offset(left, y(stats.mean)), Offset(right, y(stats.mean)), 1.dp.toPx(),
                pathEffect = dashed(6.dp.toPx()),
            )

            // The holders stand at one SD, but never so close that they hide the figure between them.
            val centre = size.width - crew / 2f
            val gap = holder.size.height / 2f + rope.size.height / 2f
            val middle = y(stats.mean).coerceIn(gap + holder.size.height / 2f, size.height - gap - holder.size.height / 2f)
            val reach = maxOf(y(stats.mean) - y(stats.mean + sd), gap)
            val top = (middle - reach).coerceAtLeast(holder.size.height / 2f)
            val bottom = (middle + reach).coerceAtMost(size.height - holder.size.height / 2f)
            fun hang(from: Float, to: Float) = drawLine(
                colours.outline, Offset(centre, from), Offset(centre, to), 2.dp.toPx(), pathEffect = dashed(2.dp.toPx()),
            )
            hang(top, middle - rope.size.height / 2f)
            hang(middle + rope.size.height / 2f, bottom)
            for (at in listOf(top, bottom)) {
                drawText(holder, topLeft = Offset(centre - holder.size.width / 2f, at - holder.size.height / 2f))
            }
            drawText(rope, topLeft = Offset(centre - rope.size.width / 2f, middle - rope.size.height / 2f))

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
                block(colours.background, 12.dp.toPx(), centre)
                block(colours.primary, 8.dp.toPx(), centre)
                if (shot == picked) block(colours.onSurface, 18.dp.toPx(), centre, Stroke(2.dp.toPx()))
            }
        }
        if (session.counted.size > CHART_SHOTS) Note("Showing the last $CHART_SHOTS shots.")
    }
}

private fun DrawScope.block(colour: Color, side: Float, centre: Offset, style: DrawStyle = Fill) =
    drawRect(colour, centre - Offset(side / 2, side / 2), Size(side, side), style = style)

/** Beyond this many distances, or with large text, columns no longer fit on a phone. */
private const val MAX_COLUMNS = 5

@Composable
private fun TimeToTargetCard(session: Session, settings: Settings) {
    val stats = session.stats ?: return
    val last = session.counted.last()
    val flight = remember(session.bbMassGrams, settings.air, settings.dragFactor) {
        Ballistics(session.bbMassGrams, settings.air, settings.dragFactor)
    }
    val distances = settings.distances
    val metres = remember(distances, settings.imperial) { distances.map { settings.metres(it.toDouble()) } }
    val lastTimes = remember(flight, metres, last.velocityMps) { metres.map { flight.at(it, last.velocityMps).timeS } }
    val average = remember(flight, metres, stats.mean) { metres.map { flight.at(it, stats.mean) } }

    Panel("time to target") {
        val columns = distances.size <= MAX_COLUMNS && LocalDensity.current.fontScale <= 1.15f
        if (columns) {
            Alley(last, metres, flight)
            TableRow(settings.distanceUnit, distances.map { "$it" }, header = true)
            TableRow("Last", lastTimes.map { "${it.fixed(2)}s" })
            TableRow("Avg", average.map { "${it.timeS.fixed(2)}s" })
            TableRow(settings.velocityUnit, average.map { settings.velocity(it.velocityMps).fixed(0) })
            Note("The bottom row is the speed on arrival. Tap the alley to see the shot again.")
        } else {
            Alley(last, metres.take(MAX_COLUMNS), flight)
            TableRow("At", listOf("Last", "Avg", "Arrives"), header = true)
            distances.forEachIndexed { i, distance ->
                Dashes()
                TableRow(
                    "$distance ${settings.distanceUnit}",
                    listOf(
                        "${lastTimes[i].fixed(2)} s",
                        "${average[i].timeS.fixed(2)} s",
                        "${settings.velocity(average[i].velocityMps).fixed(0)} ${settings.velocityUnit}",
                    ),
                )
            }
        }
        Note(
            "Estimated from drag on a 6 mm, ${session.bbMassGrams.fixed(2)} g BB. " +
                "Ignores wind, and assumes hop-up keeps the path flat.",
        )
    }
}

@Composable
private fun TableRow(label: String, cells: List<String>, header: Boolean = false) = Row(Modifier.fillMaxWidth()) {
    val type = MaterialTheme.typography.bodyMedium
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Text(label, Modifier.weight(1f), color = muted, style = type)
    cells.forEach {
        Text(
            it, Modifier.weight(1f),
            textAlign = TextAlign.Center,
            style = type,
            color = if (header) muted else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ShotRow(shot: Shot, bbMassGrams: Double, settings: Settings, toggle: () -> Unit) = Row(
    Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
) {
    val colours = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodyLarge.copy(
        color = if (shot.excluded) colours.onSurfaceVariant else colours.onSurface,
        textDecoration = if (shot.excluded) TextDecoration.LineThrough else null,
    )
    Text("${shot.number}", Modifier.weight(0.5f), color = colours.onSurfaceVariant, style = style)
    Text("${settings.velocity(shot.velocityMps).fixed(1)} ${settings.velocityUnit}", Modifier.weight(1f), style = style)
    Text("${energyJoules(shot.velocityMps, bbMassGrams).fixed(2)} J", Modifier.weight(0.8f), style = style)
    if (shot.excluded) {
        TermButton("Cough up", toggle, description = "Include shot ${shot.number} again")
    } else {
        TermButton("Feed to Grub", toggle, description = "Exclude shot ${shot.number}")
    }
}
