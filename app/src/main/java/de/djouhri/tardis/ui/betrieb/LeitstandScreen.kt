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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.djouhri.tardis.data.model.tardis.LeitstandAus
import de.djouhri.tardis.data.repository.BetriebRepository
import de.djouhri.tardis.ui.components.Card
import de.djouhri.tardis.ui.theme.StatusDown
import de.djouhri.tardis.ui.theme.StatusWarn
import de.djouhri.tardis.ui.theme.TextLeise
import javax.inject.Inject

@HiltViewModel
class LeitstandViewModel @Inject constructor(private val repo: BetriebRepository) : ViewModel() {
    val kern = QuelleKern(viewModelScope) { repo.leitstand() }
}

/**
 * Übersicht › Leitstand: was als Nächstes dran ist, aus dem ZIELBILD. Nur
 * lesen; gepflegt wird die Quelle. `gelesen = false` heißt „Datei da, Aufbau
 * unbekannt" und ist etwas anderes als eine leere Liste.
 */
@Composable
fun LeitstandScreen(viewModel: LeitstandViewModel = hiltViewModel()) {
    QuelleRahmen(viewModel.kern, "Lade Leitstand…", nichtGemessen = { if (!it.gemessen) it.fehler ?: "ZIELBILD nicht lesbar" else null }) { l, _ ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column {
                    Text(
                        when {
                            l.gelesen == false -> "Gliederung nicht erkannt"
                            l.punkte.isEmpty() -> "Nichts Offenes"
                            else -> "${l.gesamt ?: l.punkte.size} offene Punkte"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (l.gelesen == false) StatusDown else MaterialTheme.colorScheme.onSurface,
                    )
                    if (l.gelesen == false) Text(l.grund ?: "Der Leser passt nicht mehr auf die Datei.", color = StatusDown, style = MaterialTheme.typography.bodySmall)
                    Text(
                        listOfNotNull(
                            l.ownerOffen?.let { "$it warten auf dich" },
                            l.issuesOffen?.let { "$it Issues" },
                            l.standVorS?.let { "Stand vor ${it / 60} min" },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = TextLeise,
                    )
                }
            }
            l.hinweis?.let { h ->
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Notiz über der Liste", style = MaterialTheme.typography.labelMedium, color = TextLeise)
                            Text(h, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (l.kritisch.isNotEmpty()) {
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Kritisch offen", style = MaterialTheme.typography.titleMedium, color = StatusDown)
                            l.kritisch.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        }
                    }
                }
            }
            items(l.punkte, key = { "${it.rang}-${it.titel}" }) { p ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${p.rang}. ${p.titel}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                            if (p.owner) Text("deine Hand", style = MaterialTheme.typography.labelSmall, color = StatusWarn)
                        }
                        Text(p.stufe, style = MaterialTheme.typography.labelSmall, color = TextLeise)
                        p.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
    }
}
