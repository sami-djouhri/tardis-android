package de.djouhri.tardis.ui.betrieb

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.djouhri.tardis.data.model.tardis.HeilAktion
import de.djouhri.tardis.data.model.tardis.HeilungAus
import de.djouhri.tardis.data.repository.BetriebRepository
import de.djouhri.tardis.ui.components.Card
import de.djouhri.tardis.ui.theme.StatusDown
import de.djouhri.tardis.ui.theme.StatusUp
import de.djouhri.tardis.ui.theme.StatusWarn
import de.djouhri.tardis.ui.theme.TextLeise
import javax.inject.Inject

@HiltViewModel
class HeilungViewModel @Inject constructor(private val repo: BetriebRepository) : ViewModel() {
    val kern = QuelleKern(viewModelScope) { repo.heilung() }

    /** Eine Aktion ausführen; die docker-api prüft Schutzliste und Sperrfrist selbst noch einmal. */
    fun heilen(a: HeilAktion) = kern.handeln(a.id) { repo.heilen(a.id).map { it.ok to it.meldung } }
}

/** Betrieb › Heilung: ausführbare Reparaturen, Diagnosen ohne Knopf, Verlauf. */
@Composable
fun HeilungScreen(viewModel: HeilungViewModel = hiltViewModel()) {
    QuelleRahmen(viewModel.kern, "Lade Heilung…", nichtGemessen = { if (!it.gemessen) it.fehler ?: "Heilung nicht gemessen" else null }) { h, state ->
        var frage by remember { mutableStateOf<HeilAktion?>(null) }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column {
                    Text(
                        if (h.aktionen.isEmpty() && h.diagnosen.isEmpty()) "Nichts zu heilen" else "${h.aktionen.size} ausführbar · ${h.diagnosen.size} nur Diagnose",
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (h.aktionen.isEmpty() && h.diagnosen.isEmpty()) StatusUp else StatusWarn,
                    )
                    if (h.lastSicher == false) {
                        Text(h.lastGrund ?: "Systemlast blockiert Reparaturen", style = MaterialTheme.typography.bodySmall, color = StatusWarn)
                    }
                    Text(
                        if (h.automatik == true) "Automatik an: sichere Aktionen laufen von selbst." else "Automatik aus: nichts läuft ohne dich.",
                        style = MaterialTheme.typography.bodySmall, color = TextLeise,
                    )
                }
            }
            state.hinweis?.let { m ->
                item {
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth().clickable { viewModel.kern.hinweisGelesen() }) {
                        Text(m, Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (h.aktionen.isNotEmpty()) {
                item { Text("Ausführbar", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
                items(h.aktionen, key = { "a-${it.id}" }) { a ->
                    AktionKarte(a, laeuft = state.laeuft == a.id, onAusfuehren = { frage = a })
                }
            }
            if (h.diagnosen.isNotEmpty()) {
                item { Text("Nur Diagnose", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
                items(h.diagnosen, key = { "d-${it.id}" }) { a -> AktionKarte(a, laeuft = false, onAusfuehren = null) }
            }
            if (h.verlauf.isNotEmpty()) {
                item { Text("Verlauf", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            h.verlauf.forEach { v ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${v.ziel ?: "?"} ${v.aktion ?: ""}", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        if (v.ok == true) "ok" else (v.fehler ?: "fehlgeschlagen"),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (v.ok == true) StatusUp else StatusDown,
                                    )
                                }
                                v.zeit?.let { Text(it.replace('T', ' ').take(16), style = MaterialTheme.typography.labelSmall, color = TextLeise) }
                            }
                        }
                    }
                }
            }
        }
        frage?.let { a ->
            AlertDialog(
                onDismissRequest = { frage = null },
                title = { Text("${a.ziel} ${aktionText(a.aktion)}?") },
                text = { Text(a.grund ?: "Reparatur ausführen. Die docker-api prüft Schutzliste und Sperrfrist noch einmal.") },
                confirmButton = { TextButton(onClick = { viewModel.heilen(a); frage = null }) { Text("Ausführen") } },
                dismissButton = { TextButton(onClick = { frage = null }) { Text("Abbrechen") } },
            )
        }
    }
}

private fun aktionText(a: String?) = when (a) { "restart" -> "neu starten"; "start" -> "starten"; else -> a ?: "reparieren" }

@Composable
private fun AktionKarte(a: HeilAktion, laeuft: Boolean, onAusfuehren: (() -> Unit)?) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(a.ziel, style = MaterialTheme.typography.titleMedium)
                    Text(
                        listOfNotNull(a.wirt, a.status, a.health?.takeIf { it != "none" }).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = TextLeise,
                    )
                }
                if (onAusfuehren != null) {
                    Button(onClick = onAusfuehren, enabled = !laeuft) { Text(if (laeuft) "läuft…" else aktionText(a.aktion).replaceFirstChar { it.uppercase() }) }
                }
            }
            a.grund?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = if (onAusfuehren == null) StatusWarn else TextLeise) }
            if (a.blocker.isNotEmpty()) {
                Text("Grund: ${a.blocker.joinToString(", ") { blockerText(it) }}", style = MaterialTheme.typography.labelSmall, color = TextLeise)
            }
        }
    }
}

private fun blockerText(b: String) = when (b) {
    "protected" -> "geschützt"; "stateful" -> "hält Daten"; "cooldown" -> "Sperrfrist"
    "load_guard" -> "Systemlast"; "sensitive" -> "Geheimnisse"; else -> b
}
