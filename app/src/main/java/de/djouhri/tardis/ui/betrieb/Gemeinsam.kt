package de.djouhri.tardis.ui.betrieb

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import de.djouhri.tardis.ui.components.ErrorMessage
import de.djouhri.tardis.ui.components.LoadingIndicator
import de.djouhri.tardis.util.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Ein Stand aus einer Quelle: laden, Fehler, Daten, dazu eine Meldung nach einer Handlung. */
data class QuelleUiState<T>(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    val daten: T? = null,
    val hinweis: String? = null,
    /** Kennung der gerade laufenden Handlung (Knopf gesperrt). */
    val laeuft: String? = null,
)

/**
 * Gemeinsamer Kern der Betrieb-Seiten: eine Quelle, Neu laden, eine Handlung
 * mit Meldung. Als Baustein im ViewModel, nicht als generische Oberklasse:
 * Hilt (KSP) löst den Typparameter einer Oberklasse nicht auf und bricht den
 * Bau ab („SicherheitAus could not be resolved", 2.0.51).
 */
class QuelleKern<T>(private val scope: CoroutineScope, private val quelle: suspend () -> Result<T>) {
    private val _state = MutableStateFlow(QuelleUiState<T>())
    val state = _state.asStateFlow()

    fun load(refresh: Boolean = false) {
        scope.launch {
            _state.update { it.copy(refreshing = refresh) }
            quelle().fold(
                onSuccess = { d -> _state.update { it.copy(loading = false, refreshing = false, error = null, daten = d) } },
                onFailure = { e -> _state.update { it.copy(loading = false, refreshing = false, error = e.userMessage()) } },
            )
        }
    }

    /** Führt [tun] aus, zeigt das Ergebnis als Hinweis und lädt danach neu. */
    fun handeln(kennung: String, tun: suspend () -> Result<Pair<Boolean, String>>) {
        scope.launch {
            _state.update { it.copy(laeuft = kennung) }
            val meldung = tun().fold(
                onSuccess = { (ok, m) -> if (ok) m else "Nicht ausgeführt: $m" },
                onFailure = { e -> "Nicht ausgeführt: ${e.userMessage()}" },
            )
            _state.update { it.copy(laeuft = null, hinweis = meldung) }
            load()
        }
    }

    fun hinweisGelesen() = _state.update { it.copy(hinweis = null) }
}

/** Lade- und Fehlerrahmen mit Ziehen zum Aktualisieren; [inhalt] zeichnet die Daten. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> QuelleRahmen(
    vm: QuelleKern<T>,
    ladeText: String,
    nichtGemessen: (T) -> String? = { null },
    inhalt: @Composable (T, QuelleUiState<T>) -> Unit,
) {
    val state by vm.state.collectAsState()
    LaunchedEffect(Unit) { vm.load() }
    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = { vm.load(refresh = true) },
        modifier = Modifier.fillMaxSize(),
    ) {
        val d = state.daten
        val grund = d?.let(nichtGemessen)
        when {
            state.loading && d == null -> LoadingIndicator(ladeText)
            d == null -> ErrorMessage(message = state.error ?: "Keine Antwort", onRetry = { vm.load() })
            grund != null -> ErrorMessage(message = grund, onRetry = { vm.load() })
            else -> inhalt(d, state)
        }
    }
}
