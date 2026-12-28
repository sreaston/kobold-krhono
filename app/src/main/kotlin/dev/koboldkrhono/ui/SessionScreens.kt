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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.koboldkrhono.data.Session
import dev.koboldkrhono.data.Settings

@Composable
fun SessionsScreen(sessions: List<Session>, settings: Settings, open: (Session) -> Unit) {
    if (sessions.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(32.dp), Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                KoboldArt(Kobold.Hoard)
                Text("No sessions yet. The hoard is empty!", textAlign = TextAlign.Center)
                Note("Your first shot will start one.")
            }
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        item { Box(Modifier.padding(start = 16.dp, top = 16.dp)) { Prompt("ls hoard/") } }
        items(sessions, key = { it.id }) { session ->
            Row(
                Modifier.fillMaxWidth().clickable { open(session) }.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Art(chest(session.shots.size))
                Column {
                    Text(session.name, style = MaterialTheme.typography.titleMedium)
                    Note("${session.shots.size} shots  ·  ${session.bbMassGrams.fixed(2)} g")
                    session.stats?.let { stats ->
                        val average = "avg ${settings.velocity(stats.mean).fixed(1)} ${settings.velocityUnit}"
                        val sd = stats.sampleSd?.let { "  ·  SD ${settings.velocity(it).fixed(1)}" }.orEmpty()
                        Note(average + sd)
                    }
                }
            }
            Dashes(Modifier.padding(horizontal = 16.dp))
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
                    TermButton("Back", back)
                    TermButton("Rename", { renaming = true })
                    TermButton("Export", { actions.export(session) })
                    TermButton("Delete", { deleting = true })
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
                TermButton(
                    "Save",
                    {
                        actions.rename(session, name.trim())
                        renaming = false
                    },
                    enabled = name.isNotBlank(),
                )
            },
            dismissButton = { TermButton("Cancel", { renaming = false }) },
        )
    }

    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("Delete this session?") },
            text = { Text("Its ${session.shots.size} shots will be gone for good.") },
            confirmButton = {
                TermButton("Delete", {
                    deleting = false
                    actions.delete(session)
                })
            },
            dismissButton = { TermButton("Keep", { deleting = false }) },
        )
    }
}
