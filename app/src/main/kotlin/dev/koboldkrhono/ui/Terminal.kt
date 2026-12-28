package dev.koboldkrhono.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** A box with its title set into the top edge. */
@Composable
fun Panel(title: String, content: @Composable ColumnScope.() -> Unit) = Box(Modifier.fillMaxWidth()) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline)
            .padding(start = 14.dp, end = 14.dp, top = 20.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
    Text(
        "[ $title ]",
        Modifier
            .padding(start = 12.dp)
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 4.dp),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
    )
}

/** @param loud shown in inverse video, for the main thing to do on a screen. */
@Composable
fun TermButton(
    label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, loud: Boolean = false,
) = Box(
    modifier
        .heightIn(min = 48.dp)
        .clickable(enabled, role = Role.Button, onClick = onClick)
        .semantics(mergeDescendants = true) { contentDescription = label },
    Alignment.Center,
) {
    val colours = MaterialTheme.colorScheme
    Text(
        "[ $label ]",
        Modifier
            .clearAndSetSemantics {}
            .background(if (loud && enabled) colours.primary else Color.Transparent)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelLarge,
        color = when {
            !enabled -> colours.outline
            loud -> colours.onPrimary
            else -> colours.primary
        },
        maxLines = 1,
    )
}

/** One of a set, shown in inverse video when chosen. */
@Composable
fun TermChoice(
    label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, role: Role = Role.RadioButton,
) = Box(
    modifier.heightIn(min = 48.dp).selectable(selected, role = role, onClick = onClick), Alignment.Center,
) {
    val colours = MaterialTheme.colorScheme
    Text(
        label,
        Modifier
            .background(if (selected) colours.primary else Color.Transparent)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) colours.onPrimary else colours.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 1,
    )
}

@Composable
fun Dashes(modifier: Modifier = Modifier) {
    val colour = MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier.fillMaxWidth().padding(vertical = 1.dp).drawBehind {
            drawLine(colour, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx(), pathEffect = dashed(5.dp.toPx()))
        },
    )
}

fun dashed(length: Float) = PathEffect.dashPathEffect(floatArrayOf(length, length))

/** A shell prompt with a blinking cursor: decoration only, so hidden from screen readers. */
@Composable
fun Prompt(command: String) {
    var lit by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(600)
            lit = !lit
        }
    }
    Text(
        "kobold@cave:~$ $command" + if (lit) "_" else " ",
        Modifier.clearAndSetSemantics {},
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
    )
}

/** Faint scan lines, drawn behind the content so they never touch the text. */
@Composable
fun Modifier.scanLines(): Modifier {
    val colour = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.035f)
    return drawBehind {
        val step = 4.dp.toPx()
        var y = 0f
        while (y < size.height) {
            drawLine(colour, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            y += step
        }
    }
}

/** ASCII art needs its lines close enough for the strokes to join. */
val TextStyle.art get() = copy(lineHeight = fontSize * 0.85f)
