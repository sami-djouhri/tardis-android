package de.djouhri.tardis

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import dagger.hilt.android.AndroidEntryPoint
import de.djouhri.tardis.freigaben.FreigabeWaechter
import de.djouhri.tardis.meldungen.MeldungenLogik
import de.djouhri.tardis.navigation.TardisMainScreen
import de.djouhri.tardis.security.AppSperre
import de.djouhri.tardis.ui.components.LoadingIndicator
import de.djouhri.tardis.ui.pairing.PairingScreen
import de.djouhri.tardis.ui.security.SperrBildschirm
import de.djouhri.tardis.ui.theme.Aussehen
import de.djouhri.tardis.ui.theme.HomelabTheme

// FragmentActivity (statt ComponentActivity), damit BiometricPrompt die lokale
// Zusatzbestaetigung schreibender Aktionen anzeigen kann.
@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    /**
     * Wohin die App beim Oeffnen springen soll: Freigabe-Benachrichtigung oder
     * `tardis://`-Link aus ntfy. Die Zahl zaehlt hoch, auch bei laufender App,
     * damit derselbe Link ein zweites Mal wirkt.
     */
    private val zielAnfrage = mutableStateOf<Pair<Int, MeldungenLogik.Ziel>?>(null)

    /** Biometrie-Sperre (seit 2.0.24): bei jedem Start und nach 5 min im Hintergrund. */
    private val gesperrt = mutableStateOf(AppSperre.prozess.gesperrt)

    override fun onStart() {
        super.onStart()
        gesperrt.value = AppSperre.prozess.inDenVordergrund()
    }

    override fun onStop() {
        super.onStop()
        AppSperre.prozess.inDenHintergrund()
    }

    private fun ziel(intent: Intent?) {
        intent ?: return
        val ziel = when {
            intent.getStringExtra(FreigabeWaechter.EXTRA_ZIEL) == FreigabeWaechter.ZIEL_FREIGABEN -> {
                intent.removeExtra(FreigabeWaechter.EXTRA_ZIEL)
                MeldungenLogik.Ziel.Freigaben
            }
            // Nur VIEW mit tardis://; der Link selbst wird nicht ausgefuehrt, nur als Ziel gelesen.
            intent.action == Intent.ACTION_VIEW -> MeldungenLogik.ziel(intent.dataString).also { intent.data = null }
            else -> null
        } ?: return
        zielAnfrage.value = ((zielAnfrage.value?.first ?: 0) + 1) to ziel
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        ziel(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Bildschirmschutz (seit 2.0.22): keine Bildschirmfotos, keine Aufnahme
        // durch andere Apps, leere Vorschau in der App-Uebersicht. Die App zeigt
        // Hostnamen, Logs und Freigaben; das gehoert in keine Bildschirmaufnahme.
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        if (savedInstanceState == null) ziel(intent)
        // Immer dunkel, also helle Leistensymbole, unabhaengig vom System.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        // Vor dem ersten Bild: sonst blitzt vor der gewaehlten Farbe das Rot auf.
        Aussehen.laden(this)
        setContent {
            HomelabTheme {
                if (gesperrt.value) {
                    SperrBildschirm(onEntsperrt = {
                        AppSperre.prozess.entsperren()
                        gesperrt.value = false
                    })
                } else {
                    TardisRoot(zielAnfrage = zielAnfrage.value)
                }
            }
        }
    }
}

@Composable
private fun TardisRoot(zielAnfrage: Pair<Int, MeldungenLogik.Ziel>?, rootViewModel: RootViewModel = hiltViewModel()) {
    val target by rootViewModel.target.collectAsState()
    val demoActive by rootViewModel.demoActive.collectAsState()
    val sessionExpired by rootViewModel.sessionExpired.collectAsState()
    val ablaufHinweis by rootViewModel.ablaufHinweis.collectAsState()
    when (target) {
        RootTarget.LOADING -> LoadingIndicator()
        RootTarget.PAIRING -> PairingScreen()
        RootTarget.TARDIS -> TardisMainScreen(
            demoActive = demoActive,
            sessionExpired = sessionExpired,
            ablaufHinweis = ablaufHinweis,
            zielAnfrage = zielAnfrage,
        )
    }
}
