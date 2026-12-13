package de.djouhri.tardis.ui.betrieb

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.djouhri.tardis.data.model.tardis.SicherheitAus
import de.djouhri.tardis.data.repository.BetriebRepository
import de.djouhri.tardis.ui.components.Card
import de.djouhri.tardis.ui.theme.StatusDown
import de.djouhri.tardis.ui.theme.StatusIdle
import de.djouhri.tardis.ui.theme.StatusUp
import de.djouhri.tardis.ui.theme.StatusWarn
import de.djouhri.tardis.ui.theme.TextLeise
import javax.inject.Inject

@HiltViewModel
class SicherheitViewModel @Inject constructor(private val repo: BetriebRepository) : ViewModel() {
    val kern = QuelleKern(viewModelScope) { repo.sicherheit() }
}

/** Betrieb › Sicherheit: Risiko, CVE je Wirt, IOC-Wächter. Ungemessen bleibt grau, nie grün. */
@Composable
fun SicherheitScreen(viewModel: SicherheitViewModel = hiltViewModel()) {
    QuelleRahmen(viewModel.kern, "Lade Sicherheit…", nichtGemessen = { if (it.nichtsGemessen) "Keine der drei Quellen antwortet: ${it.risiko.fehler ?: it.abbilder.fehler ?: it.ioc.fehler ?: "unbekannt"}" else null }) { s, _ ->
        SicherheitInhalt(s)
    }
}

@Composable
fun SicherheitInhalt(s: SicherheitAus) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Risiko", style = MaterialTheme.typography.titleMedium)
                    val r = s.risiko
                    if (!r.gemessen) {
                        Text(r.fehler ?: "nicht gemessen", color = TextLeise, style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Text(
                            "${r.score?.let { fmt(it) } ?: "?"} · ${stufeText(r.stufe)}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = stufeFarbe(r.stufe),
                        )
                        r.quelle?.let { Text("Quelle $it", style = MaterialTheme.typography.bodySmall, color = TextLeise) }
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Abbilder (CVE)", style = MaterialTheme.typography.titleMedium)
                    val a = s.abbilder
                    if (!a.gemessen) {
                        Text(a.grund ?: a.fehler ?: "nicht gemessen", color = TextLeise, style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Text(
                            "${a.critical ?: 0} kritisch · ${a.high ?: 0} hoch",
                            style = MaterialTheme.typography.titleLarge,
                            color = if ((a.critical ?: 0) > 0) StatusDown else if ((a.high ?: 0) > 0) StatusWarn else StatusUp,
                        )
                        a.wirte.sortedWith(compareBy({ it.critical == null }, { -(it.critical ?: 0) }, { -(it.high ?: 0) })).forEach { w ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(w.wirt, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    if (w.critical == null) "ungemessen" else "${w.critical} krit · ${w.high ?: 0} hoch" +
                                        (w.patchalterTage?.let { " · Stand ${it.toInt()} d" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = when {
                                        w.critical == null -> StatusIdle
                                        w.critical > 0 -> StatusDown
                                        (w.high ?: 0) > 0 -> StatusWarn
                                        else -> TextLeise
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("IOC-Wächter", style = MaterialTheme.typography.titleMedium)
                    val i = s.ioc
                    if (!i.gemessen) {
                        Text(i.fehler ?: "nicht gemessen", color = TextLeise, style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Text(
                            "${i.kritisch ?: 0} harte Befunde" + (i.laufAlterH?.let { " · Lauf vor ${fmt(it)} h" } ?: ""),
                            style = MaterialTheme.typography.titleLarge,
                            color = if ((i.kritisch ?: 0) > 0) StatusDown else StatusUp,
                        )
                        i.wirte.forEach { w ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(w.wirt, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    when {
                                        w.erreicht == false -> "nicht erreicht"
                                        w.kritisch == null -> "ungemessen"
                                        else -> "${w.kritisch} krit · ${w.neu ?: 0} neu" + if (w.root == true) " · root" else ""
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = when {
                                        w.erreicht == false || w.kritisch == null -> StatusIdle
                                        w.kritisch > 0 -> StatusDown
                                        (w.neu ?: 0) > 0 -> StatusWarn
                                        else -> TextLeise
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun fmt(d: Double): String = if (d == d.toLong().toDouble()) d.toLong().toString() else String.format(java.util.Locale.GERMANY, "%.1f", d)

private fun stufeText(s: String?): String = when (s?.lowercase()) {
    "low", "niedrig" -> "niedrig"
    "medium", "mittel" -> "mittel"
    "high", "hoch" -> "hoch"
    "critical", "kritisch" -> "kritisch"
    null -> "unbekannt"
    else -> s
}

@Composable
private fun stufeFarbe(s: String?): Color = when (s?.lowercase()) {
    "low", "niedrig" -> StatusUp
    "medium", "mittel" -> StatusWarn
    "high", "hoch", "critical", "kritisch" -> StatusDown
    else -> StatusIdle
}
