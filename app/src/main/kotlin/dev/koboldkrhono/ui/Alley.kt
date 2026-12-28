package dev.koboldkrhono.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.koboldkrhono.core.Ballistics
import dev.koboldkrhono.data.Leash
import dev.koboldkrhono.data.Shot

private val SPRITE = 18.dp
private const val SPECTATOR_COLUMNS = 5
private const val GUNNER = "\\\\_//\n(o -)=-\n(==)/\n[___]\n[___]"
private const val GUNNER_COLUMNS = 7

/** How long the kobolds stay down after the last one ducks. */
private const val LINGER_S = 0.5f

private fun spectator(eyes: String) = "\\\\_//\n($eyes)\n(===)"

/**
 * Plays a shot at its true speed. One kobold stands at each distance, above that distance's column
 * in the table below, and raises a flag as the BB goes over.
 *
 * The columns are evenly spaced whatever the distances, so only the moment of passing each kobold
 * is to scale, not the ground between them.
 *
 * @param metres distances in ascending order.
 */
@Composable
fun Alley(shot: Shot, metres: List<Double>, flight: Ballistics) {
    val track = remember(shot.velocityMps, metres, flight) { flight.track(metres.last() * 1.1, shot.velocityMps) }
    val times = remember(track) { metres.map { track.timeAt(it).toFloat() } }
    val motion = motionAllowed()
    val playsShots = motion && LocalWarren.current.leash != Leash.Short

    // Seconds since the trigger, or NaN once the BB has gone by. Timed from the shot itself, so
    // scrolling to the alley part way through joins the flight where it really is.
    var clock by remember { mutableFloatStateOf(Float.NaN) }
    var replayAt by remember(shot.number, shot.timeMillis) { mutableLongStateOf(0L) }
    LaunchedEffect(shot.number, shot.timeMillis, replayAt, track) {
        val start = if (replayAt > 0) replayAt else shot.timeMillis
        val end = times.last() + LINGER_S
        fun elapsed() = (System.currentTimeMillis() - start) / 1000f
        if (motion && (replayAt > 0 || playsShots)) {
            while (elapsed() in 0f..end) {
                clock = elapsed()
                withFrameMillis { }
            }
        }
        clock = Float.NaN
    }

    val replay = { replayAt = System.currentTimeMillis() }
    val colours = MaterialTheme.colorScheme
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(104.dp)
            .clipToBounds()
            .clickable(enabled = motion, onClick = replay)
            .clearAndSetSemantics {
                contentDescription = "Firing alley, showing shot ${shot.number} in real time"
                if (motion) onClick("Replay") {
                    replay()
                    true
                }
            },
    ) {
        val columns = metres.size + 1
        val muzzle = SPRITE * ART_ASPECT * GUNNER_COLUMNS
        val posts = metres.indices.map { maxWidth * ((it + 1.5f) / columns) }

        Art(GUNNER, Modifier.align(Alignment.BottomStart))
        posts.forEachIndexed { i, post ->
            val passed = clock.isNaN() || clock >= times[i]
            val width = SPRITE * ART_ASPECT * SPECTATOR_COLUMNS
            val ducking = passed && !clock.isNaN()
            Art(
                spectator(if (ducking) "> <" else if (passed) "^ ^" else "o o"),
                Modifier.align(Alignment.BottomStart).offset(post - width / 2, if (ducking) 13.dp else 0.dp),
            )
            if (passed) {
                Text(
                    "${times[i].toDouble().fixed(2)}s",
                    Modifier
                        .align(Alignment.TopStart)
                        .offset(post - width / 2 - 3.dp)
                        .background(colours.primary)
                        .padding(horizontal = 3.dp),
                    color = colours.onPrimary,
                    style = artStyle(SPRITE),
                    softWrap = false,
                )
            }
        }
        if (!clock.isNaN()) {
            Box(
                Modifier
                    .offset {
                        val x = along(track.distanceAt(clock.toDouble()), metres) { i -> if (i < 0) muzzle else posts[i] }
                        IntOffset((x - 4.dp).roundToPx(), 30.dp.roundToPx())
                    }
                    .size(8.dp)
                    .background(colours.onBackground),
            )
        }
    }
    Dashes()
}

/** Places a distance between its neighbouring posts. [post] takes -1 for the muzzle. */
private fun along(metres: Double, posts: List<Double>, post: (Int) -> Dp): Dp {
    // Past the last post, carry on at the scale of the final stretch.
    val i = posts.indexOfFirst { metres <= it }.let { if (it < 0) posts.lastIndex else it }
    val from = if (i == 0) 0.0 else posts[i - 1]
    val share = ((metres - from) / (posts[i] - from)).toFloat()
    return post(i - 1) + (post(i) - post(i - 1)) * share
}
