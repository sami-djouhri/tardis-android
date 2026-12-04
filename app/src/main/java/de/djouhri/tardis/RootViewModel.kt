package de.djouhri.tardis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.djouhri.tardis.data.demo.DemoModeManager
import de.djouhri.tardis.data.local.SettingsStore
import de.djouhri.tardis.data.local.StandSpeicher
import de.djouhri.tardis.security.SessionState
import de.djouhri.tardis.security.TokenAblauf
import de.djouhri.tardis.widget.WidgetSpeicher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

enum class RootTarget { LOADING, PAIRING, TARDIS }

/** Entscheidet, ob die App das Pairing oder das Tardis zeigt (inkl. Demo-Modus). */
@HiltViewModel
class RootViewModel @Inject constructor(
    settingsStore: SettingsStore,
    demoModeManager: DemoModeManager,
    sessionState: SessionState,
    stand: StandSpeicher,
    widget: WidgetSpeicher,
) : ViewModel() {

    init {
        // Weist das Gateway dieses Geraet ab (abgelaufen, widerrufen), bleibt
        // nichts vom Haus auf dem Telefon: kein gespeicherter Stand, kein
        // Widget. Ein verlorenes Telefon soll nach dem Widerruf leer sein.
        viewModelScope.launch {
            sessionState.sessionExpired.filter { it }.collect {
                stand.leeren()
                widget.leeren()
            }
        }
    }

    val target: StateFlow<RootTarget> =
        combine(settingsStore.isPaired, demoModeManager.active) { paired, demo ->
            when {
                demo || paired -> RootTarget.TARDIS
                else -> RootTarget.PAIRING
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RootTarget.LOADING)

    val demoActive: StateFlow<Boolean> = demoModeManager.active

    val sessionExpired: StateFlow<Boolean> = sessionState.sessionExpired

    /** Band-Text vor dem Ablauf der Kopplung (2.0.44), stuendlich neu bewertet. */
    val ablaufHinweis: StateFlow<String?> =
        combine(settingsStore.jwtToken, stuendlich()) { token, _ ->
            TokenAblauf.hinweis(token, System.currentTimeMillis() / 1000)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun stuendlich() = flow {
        while (true) {
            emit(Unit)
            delay(3_600_000)
        }
    }
}
