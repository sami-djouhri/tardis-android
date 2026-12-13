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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.djouhri.tardis.data.model.tardis.KapazitaetAus
import de.djouhri.tardis.data.model.tardis.KapazitaetWirt
import de.djouhri.tardis.data.repository.BetriebRepository
import de.djouhri.tardis.ui.components.Card
import de.djouhri.tardis.ui.theme.StatusDown
import de.djouhri.tardis.ui.theme.StatusWarn
import de.djouhri.tardis.ui.theme.TextLeise
import javax.inject.Inject

@HiltViewModel
class KapazitaetViewModel @Inject constructor(private val repo: BetriebRepository) : ViewModel() {
    val kern = QuelleKern(viewModelScope) { repo.kapazitaet() }
}

/**
 * Übersicht › Kapazität: wo ist noch Platz. Gäste stehen unter ihrem Node und
 * werden nie summiert (ein Gast meldet die Kerne seines Nodes).
 */
@Composable
fun KapazitaetScreen(viewModel: KapazitaetViewModel = hiltViewModel()) {
    QuelleRahmen(viewModel.kern, "Lade Kapazität…", nichtGemessen = { if (!it.gemessen && it.wirte.isEmpty()) it.fehler ?: "Kapazität nicht gemessen" else null }) { k, _ ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!k.gemessen) {
                item { Text("Unvollständig: ${k.fehlendeMessungen.joinToString(", ")} fehlt", color = StatusWarn, style = MaterialTheme.typography.bodyMedium) }
            }
            k.schlechtesterDatentraeger?.let { d ->
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Schwächster Datenträger", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${d.wirt} ${d.geraet}" + (d.modell?.let { " · $it" } ?: ""),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                d.restlebensdauerTage?.let { "noch ${it.toInt()} Tage" + if (d.sicherheit == "annahme") " (Hochrechnung)" else "" } ?: "keine Prognose",
                                style = MaterialTheme.typography.bodySmall,
                                color = when { d.restlebensdauerTage == null -> TextLeise; d.restlebensdauerTage < 90 -> StatusDown; d.restlebensdauerTage < 365 -> StatusWarn; else -> TextLeise },
                            )
                        }
                    }
                }
            }
            items(k.gruppen(), key = { it.first.wirt }) { (wirt, gaeste) ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        WirtZeile(wirt, fett = true)
                        gaeste.forEach { WirtZeile(it, fett = false) }
                    }
                }
            }
            k.nichtSummieren?.let { item { Text(it, style = MaterialTheme.typography.labelSmall, color = TextLeise) } }
        }
    }
}

@Composable
private fun WirtZeile(w: KapazitaetWirt, fett: Boolean) {
    Column(Modifier.padding(start = if (fett) 0.dp else 12.dp)) {
        Text(w.wirt, style = if (fett) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Mass("RAM", w.ramFreiBytes?.let { gb(it) }, w.ramFreiProzent)
            Mass("Kerne", w.kerneFrei?.let { fmt(it) }, w.kerne?.let { k -> w.kerneFrei?.let { it / k * 100 } })
            Mass("Platte", w.platteFreiBytes?.let { gb(it) }, w.platteFreiProzent)
        }
    }
}

@Composable
private fun Mass(name: String, frei: String?, prozent: Double?) {
    Text(
        "$name ${frei ?: "–"} frei" + (prozent?.let { " (${it.toInt()} %)" } ?: ""),
        style = MaterialTheme.typography.bodySmall,
        color = when { prozent == null -> TextLeise; prozent < 10 -> StatusDown; prozent < 25 -> StatusWarn; else -> TextLeise },
    )
}

private fun gb(b: Long): String = String.format(java.util.Locale.GERMANY, "%.1f GB", b / 1e9)
