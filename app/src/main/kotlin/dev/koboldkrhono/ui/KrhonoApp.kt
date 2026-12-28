package dev.koboldkrhono.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import dev.koboldkrhono.History
import dev.koboldkrhono.R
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

private enum class Tab(val label: String, val icon: Int) {
    Live("Live", R.drawable.ic_live),
    Sessions("Sessions", R.drawable.ic_sessions),
    Settings("Settings", R.drawable.ic_settings),
}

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
            NavigationBar {
                Tab.entries.forEach {
                    NavigationBarItem(
                        selected = tab == it,
                        onClick = {
                            if (tab == it) openSession = null
                            tab = it
                        },
                        icon = { Icon(painterResource(it.icon), contentDescription = null) },
                        label = { Text(it.label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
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
