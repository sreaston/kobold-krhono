package dev.koboldkrhono.ui

import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.koboldkrhono.data.Leash
import kotlin.random.Random
import kotlinx.coroutines.delay

/**
 * What the kobolds are up to around the screen.
 *
 * They may tamper with panel titles and nothing else: no reading ever passes through here.
 */
@Stable
class Warren(val leash: Leash, private val random: Random = Random.Default) {
    /** The titles on screen, which are the only things within reach. */
    private val titles = mutableStateListOf<String>()

    /** Title to the position of the letter missing from it. */
    private val stolen = mutableStateMapOf<String, Int>()

    /** A passing remark, shown in place of the one about the latest shot. */
    var said by mutableStateOf<String?>(null)

    fun enter(title: String) { titles += title }

    fun leave(title: String) {
        titles -= title
        stolen -= title
    }

    fun loot(title: String): Char? = stolen[title]?.let(title::get)

    fun shown(title: String): String = stolen[title]?.let { title.replaceRange(it, it + 1, " ") } ?: title

    fun steal() {
        if (leash != Leash.None || stolen.size >= MAX_THEFTS) return
        val title = titles.filter { it !in stolen }.randomOrNull(random) ?: return
        val at = title.indices.filter { title[it] in 'a'..'z' }.randomOrNull(random) ?: return
        stolen[title] = at
    }

    /** Tapping a kobold makes it give back whatever it took. */
    fun caught(title: String) {
        val letter = loot(title)
        stolen -= title
        said = if (letter != null) "Vex: \"Vex was only polishing the $letter. Here.\"" else EXCUSES.random(random)
    }

    companion object {
        const val MAX_THEFTS = 2
        private val EXCUSES = listOf(
            "Nib: \"Yip! Nib is WORKING.\"",
            "Mugg: \"Mugg lives here now.\"",
            "Skrit: \"Do not tap the Skrit.\"",
        )
    }
}

val LocalWarren = compositionLocalOf { Warren(Leash.Short) }

@Composable
fun rememberWarren(leash: Leash): Warren {
    val warren = remember(leash) { Warren(leash) }
    val thieving = leash == Leash.None && motionAllowed()
    Ticker(thieving, 5_000) { warren.steal() }
    return warren
}

/** False when the phone's animations are switched off. */
@Composable
fun motionAllowed(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
}

/** Calls [tick] over and over while the app is on screen, and rests when it is not. */
@Composable
fun Ticker(running: Boolean, periodMs: Long, tick: () -> Unit) {
    val latest by rememberUpdatedState(tick)
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(running, periodMs, owner) {
        if (running) owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(periodMs)
                latest()
            }
        }
    }
}

/** Width and height of a wandering kobold, in characters. */
private const val WALKER_COLUMNS = 8
private const val WALKER_ROWS = 4
private val WALKER_SIZE = 18.dp
val WALKER_HEIGHT = WALKER_SIZE * ART_LINE * WALKER_ROWS

/** @param loot a stolen letter, carried in its teeth. */
internal fun walkerArt(right: Boolean, step: Boolean, loot: Char?): String {
    val held = loot ?: ' '
    return if (right) {
        listOf("  \\\\__", "  (o \">$held", ">_/=)-", if (step) "  d b" else "   db")
    } else {
        listOf("  __//", "$held<\" o)", "  -(=\\_<", if (step) "   d b" else "   db")
    }.joinToString("\n") { it.padEnd(WALKER_COLUMNS) }
}

/** Paces the top edge of a panel, between [from] and [to]. */
@Composable
fun Walker(title: String, from: Dp, to: Dp, modifier: Modifier = Modifier) {
    val warren = LocalWarren.current
    DisposableEffect(warren, title) {
        warren.enter(title)
        onDispose { warren.leave(title) }
    }

    val column = WALKER_SIZE * ART_ASPECT
    val last = ((to - from) / column).toInt() - WALKER_COLUMNS
    if (last < 0) return // No room beside a long title.

    var at by rememberSaveable { mutableIntStateOf(Random.nextInt(last + 1)) }
    var right by rememberSaveable { mutableStateOf(Random.nextBoolean()) }
    var step by remember { mutableStateOf(false) }
    var rest by remember { mutableIntStateOf(0) }
    at = at.coerceAtMost(last)

    Ticker(motionAllowed(), 190) {
        when {
            rest > 0 -> rest--
            Random.nextInt(30) == 0 -> rest = 6
            else -> {
                if (at >= last) right = false
                if (at <= 0) right = true
                at = (at + if (right) 1 else -1).coerceIn(0, last)
                step = !step
            }
        }
    }

    val caught = {
        warren.caught(title)
        rest = 8
    }
    Text(
        walkerArt(right, step, warren.loot(title)),
        modifier
            .offset { IntOffset((from + column * at).roundToPx(), 0) }
            .clickable(onClick = caught)
            .clearAndSetSemantics {
                contentDescription = "Wandering kobold"
                onClick {
                    caught()
                    true
                }
            },
        style = artStyle(WALKER_SIZE),
        color = MaterialTheme.colorScheme.tertiary,
        softWrap = false,
    )
}
