package de.djouhri.tardis.ui.meldungen

import androidx.compose.foundation.layout.FlowRow
import de.djouhri.tardis.ui.theme.Abstand
import androidx.compose.foundation.clickable
import de.djouhri.tardis.ui.components.LoadingIndicator
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.djouhri.tardis.data.model.tardis.Meldung
import de.djouhri.tardis.data.model.tardis.MeldungenAntwort
import de.djouhri.tardis.data.repository.MeldungenRepository
import de.djouhri.tardis.meldungen.MeldungenLogik
import de.djouhri.tardis.meldungen.MeldungenLogik.Ziel
import de.djouhri.tardis.ui.components.Card
import de.djouhri.tardis.ui.components.ErrorMessage
import de.djouhri.tardis.ui.components.StatusDot
import de.djouhri.tardis.ui.theme.StatusDown
import de.djouhri.tardis.ui.theme.StatusIdle
import de.djouhri.tardis.ui.theme.StatusWarn
import de.djouhri.tardis.ui.theme.TextLeise
import de.djouhri.tardis.util.userMessage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject

data class MeldungenUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    val antwort: MeldungenAntwort? = null,
    /** Rueckmeldung nach Stummschalten oder Aufheben, eine Zeile. */
    val hinweis: String? = null,
)

@HiltViewModel
class MeldungenViewModel @Inject constructor(
    private val repository: MeldungenRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(MeldungenUiState())
    val state = _state.asStateFlow()

    fun load(refresh: Boolean = false) {
        viewModelScope.launch {
            _state.update { it.copy(refreshing = refresh) }
            repository.liste().fold(
                onSuccess = { a -> _state.update { it.copy(loading = false, refreshing = false, error = null, antwort = a) } },
                onFailure = { e -> _state.update { it.copy(loading = false, refreshing = false, error = e.userMessage()) } },
            )
        }
    }

    /** `stunden` 0 hebt auf. */
    fun stumm(art: String, stunden: Int, text: String) {
        viewModelScope.launch {
            repository.stumm(art, stunden).fold(
                onSuccess = {
                    _state.update { s -> s.copy(hinweis = if (stunden == 0) "$art meldet wieder" else "$art stumm für $text") }
                    load()
                },
                onFailure = { e -> _state.update { it.copy(hinweis = "Stummschalten gescheitert: ${e.userMessage()}") } },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeldungenScreen(onZiel: (Ziel) -> Unit, viewModel: MeldungenViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(Unit) {
        while (true) {
            viewModel.load()
            delay(60_000)
        }
    }
    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = { viewModel.load(refresh = true) },
        modifier = Modifier.fillMaxSize(),
    ) {
        val a = state.antwort
        when {
            state.loading && a == null -> LoadingIndicator("Lade Meldungen…")

            a == null -> ErrorMessage(message = state.error ?: "Keine Antwort", onRetry = { viewModel.load() })

            !a.erreichbar -> ErrorMessage(message = a.fehler ?: "Meldungsverlauf nicht lesbar", onRetry = { viewModel.load() })

            else -> MeldungenInhalt(
                a = a,
                hinweis = state.hinweis ?: state.error?.let { "Aktualisieren gescheitert: $it" },
                onZiel = onZiel,
                onStumm = { art, stunden, text -> viewModel.stumm(art, stunden, text) },
            )
        }
    }
}

private val UHR = DateTimeFormatter.ofPattern("HH:mm")

@Composable
internal fun stufeFarbe(stufe: String): Color = when (stufe) {
    "critical" -> StatusDown
    "warn" -> StatusWarn
    else -> StatusIdle
}

private val STUFEN = listOf("critical" to "Kritisch", "warn" to "Warnung", "info" to "Info", "stumm" to "Stumm")

/** Ohne ViewModel, damit der Bildschirmfoto-Test sie mit Demo-Daten zeichnen kann. */
@Composable
fun MeldungenInhalt(
    a: MeldungenAntwort,
    hinweis: String? = null,
    jetzt: Long = System.currentTimeMillis() / 1000,
    onZiel: (Ziel) -> Unit = {},
    onStumm: (art: String, stunden: Int, text: String) -> Unit = { _, _, _ -> },
) {
    var stufe by rememberSaveable { mutableStateOf<String?>(null) }
    val zaehler = MeldungenLogik.zaehler(a.meldungen)
    val aktiv = stufe?.takeIf { (zaehler[it] ?: 0) > 0 }
    val liste = MeldungenLogik.gefiltert(a.meldungen, aktiv)
    val zone = ZoneId.systemDefault()
    val heute = LocalDate.now(zone)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(Abstand.seite),
        verticalArrangement = Arrangement.spacedBy(Abstand.zwischenKarten),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (a.meldungen.isEmpty()) "keine Meldungen in 72 h" else "${a.meldungen.size} Meldungen in 72 h",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                hinweis?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = StatusWarn) }
                if (!a.stummBekannt) {
                    Text("Hausbus nicht erreichbar: welche Arten stumm sind, ist gerade unbekannt",
                        style = MaterialTheme.typography.bodySmall, color = StatusWarn)
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(selected = aktiv == null, onClick = { stufe = null }, label = { Text("Alle") })
                    STUFEN.forEach { (s, name) ->
                        val n = zaehler[s] ?: 0
                        if (n > 0) {
                            FilterChip(
                                selected = aktiv == s,
                                onClick = { stufe = if (aktiv == s) null else s },
                                label = { Text("$name $n") },
                            )
                        }
                    }
                }
            }
        }
        if (a.stumm.isNotEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(Abstand.karte)) {
                        Text("Stummgeschaltet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Kommt nicht ans Telefon, steht aber hier.",
                            style = MaterialTheme.typography.bodySmall, color = TextLeise,
                        )
                        a.stumm.forEach { s ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    s.art,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                    modifier = Modifier.weight(1f),
                                )
                                Text(MeldungenLogik.restText(s.bis, jetzt), style = MaterialTheme.typography.bodySmall, color = TextLeise)
                                TextButton(onClick = { onStumm(s.art, 0, "") }) { Text("Aufheben") }
                            }
                        }
                    }
                }
            }
        }
        var vorherTag: String? = null
        liste.forEach { m ->
            val tag = MeldungenLogik.tagText(m.zeit, heute, zone)
            if (tag != vorherTag) {
                vorherTag = tag
                item(key = "tag-$tag") {
                    Text(tag, style = MaterialTheme.typography.labelLarge, color = TextLeise, modifier = Modifier.padding(top = 6.dp))
                }
            }
            item(key = m.id) {
                MeldungKarte(m, MeldungenLogik.stummBis(m, a.stumm, jetzt), zone, onZiel, onStumm)
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun MeldungKarte(
    m: Meldung,
    stummBis: Long?,
    zone: ZoneId,
    onZiel: (Ziel) -> Unit,
    onStumm: (String, Int, String) -> Unit,
) {
    var offen by remember(m.id) { mutableStateOf(false) }
    var menue by remember(m.id) { mutableStateOf(false) }
    val ziel = MeldungenLogik.ziel(m.klick)?.takeIf { it != Ziel.Meldungen }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.clickable { offen = !offen }.padding(Abstand.karte)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(color = stufeFarbe(m.stufe))
                Spacer(Modifier.width(8.dp))
                Text(m.titel, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f),
                    maxLines = if (offen) 4 else 1, overflow = TextOverflow.Ellipsis)
                Text(UHR.format(Instant.ofEpochSecond(m.zeit).atZone(zone)), style = MaterialTheme.typography.labelMedium, color = TextLeise)
            }
            if (m.text.isNotBlank()) {
                Text(
                    m.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (offen) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (m.stufe == "stumm" || stummBis != null) {
                Text("stummgeschaltet", style = MaterialTheme.typography.labelSmall, color = TextLeise,
                    modifier = Modifier.padding(top = 4.dp))
            }
            if (ziel != null || m.art != null) {
                // Bricht um statt abzuschneiden: zwei Knöpfe passten bei
                // „Alarm A-7K2Q ansehen" nicht nebeneinander.
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (ziel != null) {
                        TextButton(onClick = { onZiel(ziel) }) {
                            Text(
                                when (ziel) {
                                    is Ziel.Alarm -> "Alarm ansehen"
                                    Ziel.Alarme -> "Alarme ansehen"
                                    Ziel.Freigaben -> "Zu den Freigaben"
                                    Ziel.Owner -> "Wartet auf dich"
                                    Ziel.Einstellungen -> "Zu den Geräten"
                                    Ziel.Meldungen -> ""
                                },
                            )
                        }
                    }
                    m.art?.let { art ->
                        Box {
                            if (stummBis != null) {
                                TextButton(onClick = { onStumm(art, 0, "") }) { Text("Wieder melden", maxLines = 1) }
                            } else {
                                TextButton(onClick = { menue = true }) { Text("Stummschalten…", maxLines = 1) }
                            }
                            DropdownMenu(expanded = menue, onDismissRequest = { menue = false }) {
                                MeldungenLogik.DAUERN.forEach { (stunden, text) ->
                                    DropdownMenuItem(
                                        text = { Text("$art: $text") },
                                        onClick = {
                                            menue = false
                                            onStumm(art, stunden, text)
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
}
