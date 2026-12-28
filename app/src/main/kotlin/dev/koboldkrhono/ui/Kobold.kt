package dev.koboldkrhono.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import dev.koboldkrhono.ble.Connection
import dev.koboldkrhono.data.Session

/** The crew. All ASCII, and each drawing is padded to a rectangle so it can be centred. */
enum class Kobold(art: String) {
    Asleep(
        """
         \\_____//     z
        <(  - -  )>  Z
          \  "  /  z
         __\vvv/__
        (___===___)\_/>
        """,
    ),
    Searching(
        """
         \\_____//
        <(  o O  )>   _
          \  "  /    /_\
           \vVv/     |*|
          /(===)\____|_|
           d   b\_/>
        """,
    ),
    Worried(
        """
         \\_____//   ?
        <(  O O  )> ?
          \  "  /
           \~~~/
          /(===)\
           d   b\_/>
        """,
    ),
    Ready(
        """
         \\_____//    ^
        <(  o o  )>   |
          \  "  /     |
           \vVv/      |
          /(===)\_____|
           d   b\_/>  |
        """,
    ),
    Hooray(
        """
          \\_____//   yip!
         <(  ^ ^  )>
           \  "  /
        \   \vVv/   /
         \__(===)__/
            d   b\_/>
        """,
    ),
    Hop(
        """
          \\_____//   yap!
         <(  > <  )>
           \  "  /
        \   \VwV/   /
         \__(===)__/\_/>
            "   "
        """,
    ),
    Hoard(
        """
         \\_____//
        <(  o o  )>    ______
          \  "  /     /_____/|
           \vVv/      |  ?  ||
          /(===)\     |_____|/
           d   b\_/>
        """,
    ),
    Tinker(
        """
         \\_____//
        <(  o -  )>   _  _
          \  "  /     \\//
           \vVv/       ||
          /(===)\______||
           d   b\_/>   ||
        """,
    );

    val art: String = art.trimIndent().trim('\n').lines().let { lines ->
        val width = lines.maxOf { it.length }
        lines.joinToString("\n") { it.padEnd(width) }
    }
}

/** What the kobold on the Live screen is up to. It bounces between two cheers as shots arrive. */
fun koboldFor(connection: Connection, session: Session?): Kobold = when (connection) {
    is Connection.Off -> if (connection.message == null) Kobold.Asleep else Kobold.Worried
    is Connection.Scanning -> if (connection.found.isEmpty()) Kobold.Searching else Kobold.Hooray
    is Connection.Connecting -> if (connection.needsButtonPress) Kobold.Worried else Kobold.Searching
    is Connection.Connected -> when (session?.shots?.size) {
        null, 0 -> Kobold.Ready
        else -> if (session.shots.size % 2 == 0) Kobold.Hop else Kobold.Hooray
    }
}

/** Screen readers skip the art: whatever matters is always in the words beside it. */
@Composable
fun KoboldArt(kobold: Kobold, modifier: Modifier = Modifier) = Text(
    kobold.art,
    modifier.clearAndSetSemantics {},
    style = MaterialTheme.typography.bodyMedium.art,
    color = MaterialTheme.colorScheme.tertiary,
    softWrap = false,
)
