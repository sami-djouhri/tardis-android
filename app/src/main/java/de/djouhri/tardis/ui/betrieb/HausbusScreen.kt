package de.djouhri.tardis.ui.betrieb

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.djouhri.tardis.data.model.tardis.HausbusAus
import de.djouhri.tardis.data.repository.BetriebRepository
import de.djouhri.tardis.ui.components.Card
import de.djouhri.tardis.ui.theme.StatusDown
import de.djouhri.tardis.ui.theme.StatusUp
import de.djouhri.tardis.ui.theme.StatusWarn
import de.djouhri.tardis.ui.theme.TextLeise
import javax.inject.Inject

@HiltViewModel
class HausbusViewModel @Inject constructor(private val repo: BetriebRepository) : ViewModel() {
    val kern = QuelleKern(viewModelScope) { repo.hausbus() }
}

/**
 * Betrieb › Hausbus: Vorschläge, Regeln, Protokoll. Entschieden wird nicht
 * hier, sondern unter Freigaben (Hausbus-Fragen); der Knopf führt dorthin.
 */
@Composable
fun HausbusScreen(onFreigaben: () -> Unit, viewModel: HausbusViewModel = hiltViewModel()) {
    QuelleRahmen(viewModel.kern, "Lade Hausbus…", nichtGemessen = { if (!it.gemessen) it.fehler ?: "Hausbus nicht gemessen" else null }) { h, _ ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column {
                    Text(
                        when {
                            h.erreichbar == false -> "brain-bus antwortet nicht"
                            h.vorschlaege.isEmpty() -> "Keine Vorschläge"
                            else -> "${h.vorschlaege.size} ${if (h.vorschlaege.size == 1) "Vorschlag" else "Vorschläge"}"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = when {
                            h.erreichbar == false -> StatusDown
                            h.vorschlaege.any { it.schwere == "critical" } -> StatusDown
                            h.vorschlaege.isNotEmpty() -> StatusWarn
                            else -> StatusUp
                        },
                    )
                    Text("${h.regeln.size} Regeln · ${h.protokoll.size} Einträge im Protokoll", style = MaterialTheme.typography.bodySmall, color = TextLeise)
                    if (h.offeneFreigaben > 0) {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Text("${h.offeneFreigaben} ${if (h.offeneFreigaben == 1) "Frage wartet" else "Fragen warten"}", color = StatusWarn, style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = onFreigaben) { Text("Zu den Freigaben") }
                        }
                    }
                }
            }
            if (h.vorschlaege.isNotEmpty()) {
                item { Text("Vorschläge", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
                items(h.vorschlaege) { v ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(v.titel, style = MaterialTheme.typography.titleMedium, color = when (v.schwere) { "critical" -> StatusDown; "warning" -> StatusWarn; else -> MaterialTheme.colorScheme.onSurface })
                            v.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            v.aktion?.let { Text("Vorschlag: $it", style = MaterialTheme.typography.bodySmall, color = TextLeise) }
                            v.quelle?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = TextLeise) }
                        }
                    }
                }
            }
            if (h.regeln.isNotEmpty()) {
                item { Text("Regeln", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            h.regeln.forEach { r ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text(r.id, style = MaterialTheme.typography.bodyMedium)
                                        r.thema?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = TextLeise) }
                                    }
                                    Text(
                                        (r.ereignisseImFenster?.let { "$it" } ?: "?") + (r.mindestens?.let { "/$it" } ?: "") + if (r.mitAktion) " · handelt" else "",
                                        style = MaterialTheme.typography.bodySmall, color = TextLeise,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (h.protokoll.isNotEmpty()) {
                item { Text("Protokoll", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            h.protokoll.forEach { a ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${a.werkzeug ?: "?"}${a.regel?.let { " · $it" } ?: ""}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    Text(a.status ?: "", style = MaterialTheme.typography.bodySmall, color = if (a.status == "ok" || a.status == "done") StatusUp else TextLeise)
                                }
                                a.zeit?.let { Text(it.replace('T', ' ').take(16), style = MaterialTheme.typography.labelSmall, color = TextLeise) }
                            }
                        }
                    }
                }
            }
        }
    }
}
