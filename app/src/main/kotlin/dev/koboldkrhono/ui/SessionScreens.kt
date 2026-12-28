package dev.koboldkrhono.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.koboldkrhono.data.Session
import dev.koboldkrhono.data.Settings

@Composable
fun SessionsScreen(sessions: List<Session>, settings: Settings, open: (Session) -> Unit) {
    if (sessions.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(32.dp), Alignment.Center) {
            Text("No sessions yet. Your first shot will start one.")
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        items(sessions, key = { it.id }) { session ->
            Column(
                Modifier.fillMaxWidth().clickable { open(session) }.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(session.name, style = MaterialTheme.typography.titleMedium)
                val stats = session.stats
                Note(
                    buildList {
                        add("${session.shots.size} shots")
                        add("${session.bbMassGrams.fixed(2)} g")
                        if (stats != null) {
                            add("avg ${settings.velocity(stats.mean).fixed(1)} ${settings.velocityUnit}")
                            stats.sampleSd?.let { add("SD ${settings.velocity(it).fixed(1)}") }
                        }
                    }.joinToString("  ·  "),
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
fun SessionScreen(session: Session, settings: Settings, actions: Actions, back: () -> Unit) {
    var renaming by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Column {
                Text(session.name, style = MaterialTheme.typography.headlineSmall)
                Note("${session.shots.size} shots  ·  ${session.bbMassGrams.fixed(2)} g BBs")
                Row {
                    TextButton(back) { Text("Back") }
                    TextButton({ renaming = true }) { Text("Rename") }
                    TextButton({ actions.export(session) }) { Text("Export") }
                    TextButton({ deleting = true }) { Text("Delete") }
                }
            }
        }
        analysis(session, settings, actions.toggleExcluded)
    }

    if (renaming) {
        var name by rememberSaveable { mutableStateOf(session.name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Rename session") },
            text = { OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true) },
            confirmButton = {
                TextButton(
                    {
                        actions.rename(session, name.trim())
                        renaming = false
                    },
                    enabled = name.isNotBlank(),
                ) { Text("Save") }
            },
            dismissButton = { TextButton({ renaming = false }) { Text("Cancel") } },
        )
    }

    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("Delete this session?") },
            text = { Text("Its ${session.shots.size} shots will be gone for good.") },
            confirmButton = {
                TextButton({
                    deleting = false
                    actions.delete(session)
                }) { Text("Delete") }
            },
            dismissButton = { TextButton({ deleting = false }) { Text("Keep") } },
        )
    }
}
