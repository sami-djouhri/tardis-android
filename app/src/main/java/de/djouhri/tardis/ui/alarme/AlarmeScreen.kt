package de.djouhri.tardis.ui.alarme

import de.djouhri.tardis.ui.theme.Abstand
import androidx.compose.ui.text.style.TextOverflow
import android.content.ClipData
import de.djouhri.tardis.ui.components.LoadingIndicator
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import de.djouhri.tardis.ui.components.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.djouhri.tardis.data.model.tardis.AlarmGruppe
import de.djouhri.tardis.data.model.tardis.AlarmeResponse
import de.djouhri.tardis.data.model.tardis.gruppiert
import de.djouhri.tardis.data.repository.OpsRepository
import de.djouhri.tardis.ui.components.ErrorMessage
import de.djouhri.tardis.ui.components.StatusDot
import de.djouhri.tardis.ui.theme.TextLeise
import de.djouhri.tardis.ui.theme.StatusDown
import de.djouhri.tardis.ui.theme.StatusUp
import de.djouhri.tardis.ui.theme.StatusWarn
import de.djouhri.tardis.util.seitText
import de.djouhri.tardis.util.uhrzeitAus
import de.djouhri.tardis.util.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import de.djouhri.tardis.widget.WidgetSpeicher
import javax.inject.Inject

data class AlarmeUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    /** Der Abruf selbst scheiterte (Netz, Token). Etwas anderes als `antwort.erreichbar == false`. */
    val error: String? = null,
    val antwort: AlarmeResponse? = null,
    /** Zeitpunkt (epoch ms), wenn [antwort] der letzte Stand aus dem Speicher ist. */
    val altStand: Long? = null,
) {
    /** Nur mit einer erreichbaren Quelle ist eine Zahl eine Aussage. */
    val anzahl: Int? get() = antwort?.takeIf { it.erreichbar }?.alarme?.size
    val kritisch: Int get() = antwort?.takeIf { it.erreichbar }?.kritisch ?: 0
}

/**
 * Gehoert der Activity, nicht dem Tab: die Uebersicht und der Zaehler an der
 * Navigationsleiste lesen denselben Stand. Sonst fragte jede Flaeche fuer sich,
 * und der Zaehler zeigte eine andere Zahl als die Liste darunter.
 */
@HiltViewModel
class AlarmeViewModel @Inject constructor(
    private val opsRepository: OpsRepository,
    private val widget: WidgetSpeicher,
) : ViewModel() {

    private val _state = MutableStateFlow(AlarmeUiState())
    val state = _state.asStateFlow()

    /** Alarm-ID aus einem ntfy-Link (tardis://alarm/A-7K2Q): die Liste hebt ihn hervor. */
    private val _markiert = MutableStateFlow<String?>(null)
    val markiert = _markiert.asStateFlow()

    fun markieren(id: String?) {
        _markiert.value = id
    }

    fun load(refresh: Boolean = false) {
        viewModelScope.launch {
            _state.update { it.copy(refreshing = refresh) }
            opsRepository.alarmeStand().fold(
                onSuccess = { stand ->
                    val a = stand.daten
                    _state.update { AlarmeUiState(loading = false, antwort = a, altStand = stand.alt) }
                    // Das Widget bekommt denselben Stand, den die Leiste zeigt;
                    // ein alter aus dem Speicher nicht, er truege sonst „jetzt".
                    if (stand.alt == null && widget.alarmeGesehen(a)) widget.neuZeichnen()
                },
                onFailure = { e ->
                    // Die letzte gute Liste bleibt stehen, der Fehler kommt dazu:
                    // ein Funkloch soll die Liste nicht leeren.
                    _state.update { it.copy(loading = false, refreshing = false, error = e.userMessage()) }
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmeScreen(viewModel: AlarmeViewModel) {
    val state by viewModel.state.collectAsState()
    val markiert by viewModel.markiert.collectAsState()
    val listState = rememberLazyListState()
    var bereich by rememberSaveable { mutableStateOf<String?>(null) }

    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = { viewModel.load(refresh = true) },
        modifier = Modifier.fillMaxSize(),
    ) {
        val antwort = state.antwort
        when {
            state.loading && antwort == null -> LoadingIndicator("Lade Alarme…")

            antwort == null -> ErrorMessage(message = state.error ?: "Keine Antwort", onRetry = { viewModel.load() })

            else -> {
                // Ein Bereich, der nach dem Aktualisieren leer ist, filtert nicht ins Nichts.
                // Ein markierter Alarm zeigt sich auch dann, wenn ein Filter ihn verbergen wuerde.
                val markierterBereich = markiert?.let { id -> antwort.alarme.firstOrNull { it.kurzId == id }?.bereich }
                val aktiv = bereich?.takeIf { b -> antwort.alarme.any { it.bereich == b } }
                    ?.takeIf { markierterBereich == null || it == markierterBereich }
                val gruppen = antwort.alarme
                    .filter { aktiv == null || it.bereich == aktiv }
                    .gruppiert()
                val zeile = markiert?.let { id -> gruppen.indexOfFirst { g -> g.alarme.any { it.kurzId == id } } } ?: -1
                LaunchedEffect(markiert, zeile) {
                    if (zeile >= 0) listState.animateScrollToItem(zeile + 1)
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(Abstand.seite),
                    verticalArrangement = Arrangement.spacedBy(Abstand.zwischenKarten),
                ) {
                    item {
                        Kopf(state, antwort, aktiv) { bereich = it }
                        if (markiert != null && zeile < 0 && antwort.erreichbar) {
                            // Der Link kam aus einer Meldung; der Alarm ist inzwischen vorbei.
                            Text(
                                "Alarm $markiert ist nicht mehr aktiv",
                                style = MaterialTheme.typography.bodyMedium,
                                color = StatusUp,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                    items(gruppen, key = { it.name }) { g ->
                        AlarmKarte(g, hervorheben = markiert != null && g.alarme.any { it.kurzId == markiert })
                    }
                }
            }
        }
    }
}

@Composable
private fun Kopf(
    state: AlarmeUiState,
    antwort: AlarmeResponse,
    bereich: String?,
    setzeBereich: (String?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!antwort.erreichbar) {
            // Der wichtigste Satz dieser Flaeche: ohne Quelle gibt es keine
            // Aussage, auch nicht „alles ruhig".
            Text(
                "Nicht gemessen: Alarmquelle nicht erreichbar",
                style = MaterialTheme.typography.headlineSmall,
                color = StatusWarn,
            )
            antwort.fehler?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            return@Column
        }
        Text(
            when {
                antwort.alarme.isEmpty() -> "keine aktiven Alarme"
                antwort.kritisch > 0 -> "${antwort.alarme.size} aktiv, ${antwort.kritisch} kritisch"
                else -> "${antwort.alarme.size} aktiv"
            },
            style = MaterialTheme.typography.headlineSmall,
            color = when {
                antwort.alarme.isEmpty() -> StatusUp
                antwort.kritisch > 0 -> StatusDown
                else -> StatusWarn
            },
        )
        // Prometheus zuletzt nicht erreicht: die Liste ist der letzte gute Stand.
        antwort.fehler?.let {
            Text("Letzter Abruf von Prometheus gescheitert, Liste kann veraltet sein", color = StatusWarn,
                style = MaterialTheme.typography.bodySmall)
        }
        state.error?.let {
            Text("Aktualisieren gescheitert: $it", color = StatusWarn, style = MaterialTheme.typography.bodySmall)
        }
        uhrzeitAus(antwort.stand)?.let {
            Text("Stand $it Uhr", style = MaterialTheme.typography.bodySmall, color = TextLeise)
        }
        val bereiche = antwort.alarme.groupingBy { it.bereich }.eachCount()
        if (bereiche.size > 1) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = bereich == null,
                    onClick = { setzeBereich(null) },
                    label = { Text("Alle") },
                )
                bereiche.entries.sortedByDescending { it.value }.forEach { (name, anzahl) ->
                    FilterChip(
                        selected = bereich == name,
                        onClick = { setzeBereich(if (bereich == name) null else name) },
                        label = { Text("$name $anzahl") },
                    )
                }
            }
        }
    }
}

@Composable
private fun AlarmKarte(gruppe: AlarmGruppe, hervorheben: Boolean = false) {
    val farbe = if (gruppe.istKritisch) StatusDown else StatusWarn
    val context = LocalContext.current
    // Gedrueckt halten kopiert die Alarm-ID (dieselbe wie in ntfy und im Web).
    fun kopiere(id: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("alarm-id", id))
        Toast.makeText(context, "Alarm-ID $id kopiert", Toast.LENGTH_SHORT).show()
    }
    val rahmen = if (hervorheben) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.medium) else Modifier
    Card(modifier = Modifier.fillMaxWidth().then(rahmen)) {
        Column(modifier = Modifier.padding(Abstand.karte)) {
            // Der Regelname ist ein Prometheus-Wort („ZertifikatLaeuftAb") und
            // stand gross als Titel. Er bleibt als Kennung klein darueber; lesen
            // soll man zuerst den Klartext jedes Alarms darunter.
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(color = farbe)
                Spacer(Modifier.width(8.dp))
                Text(
                    gruppe.name,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (gruppe.alarme.size > 1) {
                    Text("×${gruppe.alarme.size}", style = MaterialTheme.typography.labelMedium, color = farbe)
                }
            }
            gruppe.alarme.forEach { a ->
                Spacer(Modifier.height(Abstand.unterKopf))
                val id = a.kurzId ?: gruppe.name
                // Antippen klappt die Beschreibung auf (dort steht meist der
                // Handgriff), gedrueckt halten kopiert die ID. Vorher tat
                // Antippen nichts, und lange Beschreibungen fuellten die Liste.
                var auf by rememberSaveable(id) { mutableStateOf(hervorheben) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(onClick = { auf = !auf }, onLongClick = { kopiere(id) }),
                ) {
                Text(a.zusammenfassung.ifBlank { gruppe.name }, style = MaterialTheme.typography.titleSmall)
                a.beschreibung?.takeIf { it != a.zusammenfassung }?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (auf) Int.MAX_VALUE else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // Was tun und der erste Befehl der Regel, erst aufgeklappt: sie
                // sind lang und gelten fuer alle Alarme der Gruppe gleich.
                if (auf) {
                    a.hinweis?.takeIf { it.isNotBlank() }?.let {
                        Spacer(Modifier.height(4.dp))
                        Text("Was tun", style = MaterialTheme.typography.labelSmall, color = TextLeise)
                        Text(it, style = MaterialTheme.typography.bodySmall)
                    }
                    a.ersterSchritt?.takeIf { it.isNotBlank() }?.let { befehl ->
                        Spacer(Modifier.height(4.dp))
                        Text(befehl, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
                        TextButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("befehl", befehl))
                            Toast.makeText(context, "Befehl kopiert", Toast.LENGTH_SHORT).show()
                        }) { Text("Befehl kopieren") }
                    }
                }
                val neben = listOfNotNull(a.kurzId, a.instanz, seitText(a.seit))
                if (neben.isNotEmpty()) {
                    Text(
                        neben.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextLeise,
                    )
                }
                }
            }
        }
    }
}
