package dev.koboldkrhono.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.koboldkrhono.History
import dev.koboldkrhono.ble.Connection
import dev.koboldkrhono.data.Session
import dev.koboldkrhono.data.Settings
import dev.koboldkrhono.data.Shot

class Actions(
    val connect: () -> Unit = {},
    val select: (address: String) -> Unit = {},
    val disconnect: () -> Unit = {},
    val newSession: () -> Unit = {},
    val setBbMass: (grams: Double, correctCurrent: Boolean) -> Unit = { _, _ -> },
    val toggleExcluded: (Session, Shot) -> Unit = { _, _ -> },
    val rename: (Session, String) -> Unit = { _, _ -> },
    val delete: (Session) -> Unit = {},
    val export: (Session) -> Unit = {},
    val setSettings: (Settings) -> Unit = {},
)

private enum class Tab { Live, Sessions, Settings }

@Composable
fun KrhonoApp(connection: Connection, history: History, settings: Settings, actions: Actions) {
    var tab by rememberSaveable { mutableStateOf(Tab.Live) }
    var openSession by rememberSaveable { mutableStateOf<Long?>(null) }
    val opened = history.sessions.firstOrNull { it.id == openSession }

    BackHandler(tab != Tab.Live) {
        if (tab == Tab.Sessions && opened != null) openSession = null else tab = Tab.Live
    }

    Scaffold(
        bottomBar = {
            Column(Modifier.background(MaterialTheme.colorScheme.background).navigationBarsPadding()) {
                Dashes()
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Tab.entries.forEach {
                        TermChoice(
                            it.name, tab == it,
                            {
                                if (tab == it) openSession = null
                                tab = it
                            },
                            Modifier.weight(1f), Role.Tab,
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().scanLines().padding(padding)) {
            CompositionLocalProvider(LocalWarren provides rememberWarren(settings.leash)) {
                when (tab) {
                    Tab.Live -> LiveScreen(connection, history.current, settings, actions)
                    Tab.Sessions ->
                        if (opened == null) SessionsScreen(history.sessions, settings) { openSession = it.id }
                        else SessionScreen(opened, settings, actions) { openSession = null }
                    Tab.Settings -> SettingsScreen(settings, actions.setSettings)
                }
            }
        }
    }
}
