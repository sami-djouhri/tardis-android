package de.djouhri.tardis.ui.update

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import de.djouhri.tardis.BuildConfig
import de.djouhri.tardis.data.local.SettingsStore
import de.djouhri.tardis.data.model.tardis.AppVersion
import de.djouhri.tardis.data.model.tardis.Neuigkeit
import de.djouhri.tardis.data.repository.UpdateRepository
import de.djouhri.tardis.data.update.HashUrteil
import de.djouhri.tardis.data.update.Neuigkeiten
import de.djouhri.tardis.data.update.UpdateRegeln
import de.djouhri.tardis.util.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class UpdateUiState(
    val prueftGerade: Boolean = false,
    val geprueft: Boolean = false,
    val angeboten: AppVersion? = null,
    /** Fortschritt in Worten, nicht in Prozent: die Datei kommt am Stueck. */
    val laedtGerade: Boolean = false,
    val bereit: File? = null,
    val urteil: HashUrteil? = null,
    val fehler: String? = null,
    /** Titel und Text fuer „Was ist neu?" einmal nach einem Update. */
    val wasIstNeu: Pair<String, String>? = null,
) {
    val installierteVersion: String get() = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
}

/**
 * Kuemmert sich selbst um Updates: sehen, holen, pruefen, uebergeben.
 *
 * Geteilt zwischen Banner und Einstellungen, damit beide denselben Stand
 * zeigen. Die letzte Handlung bleibt beim Nutzer, denn mehr erlaubt Android
 * einer App, die nicht Geraeteverwalter ist, auch nicht: der Paket-Installer
 * fragt selbst noch einmal.
 */
@HiltViewModel
class UpdateViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: UpdateRepository,
    private val settingsStore: SettingsStore,
) : ViewModel() {

    private val _state = MutableStateFlow(UpdateUiState())
    val state = _state.asStateFlow()

    init {
        pruefeWennFaellig()
        pruefeWasIstNeu()
    }

    private val merkzettel get() = context.getSharedPreferences("tardis_was_ist_neu", Context.MODE_PRIVATE)

    /**
     * Einmal nach einem Update: was die neue Fassung bringt. Quelle ist erst der
     * Merkzettel aus [installieren], sonst `/app-version`. Antwortet das Gateway
     * nicht, versucht es der naechste Start (der Stand wird erst danach gemerkt).
     */
    private fun pruefeWasIstNeu() {
        viewModelScope.launch {
            val installiert = BuildConfig.VERSION_CODE
            val zuletzt = if (merkzettel.contains("zuletzt")) merkzettel.getInt("zuletzt", 0) else null
            if (zuletzt != null && zuletzt >= installiert) return@launch
            val paket = context.packageManager.getPackageInfo(context.packageName, 0)
            val warUpdate = paket.lastUpdateTime > paket.firstInstallTime
            val gemerkt = if (merkzettel.getInt("gemerkt_code", -1) == installiert) {
                merkzettel.getString("gemerkt", null)?.let { Neuigkeit(installiert, BuildConfig.VERSION_NAME, it) }
            } else null
            var auswahl = Neuigkeiten.nachUpdate(listOfNotNull(gemerkt), zuletzt, installiert, warUpdate)
            if (auswahl.isEmpty() && (zuletzt != null || warUpdate)) {
                val fern = repository.neuesteVersion().getOrNull() ?: return@launch
                auswahl = Neuigkeiten.nachUpdate(Neuigkeiten.von(fern), zuletzt, installiert, warUpdate)
            }
            merkzettel.edit().putInt("zuletzt", installiert).remove("gemerkt").remove("gemerkt_code").apply()
            if (auswahl.isNotEmpty()) {
                val text = if (gemerkt != null && auswahl.size == 1) gemerkt.text else Neuigkeiten.alsText(auswahl)
                _state.update { it.copy(wasIstNeu = "Was ist neu in ${auswahl.first().versionName}?" to text) }
            }
        }
    }

    fun wasIstNeuGesehen() = _state.update { it.copy(wasIstNeu = null) }

    /** Text fuer den Banner: alle Fassungen seit der installierten. */
    fun neuigkeitenText(version: AppVersion): String =
        Neuigkeiten.alsText(Neuigkeiten.zwischen(Neuigkeiten.von(version), BuildConfig.VERSION_CODE, version.versionCode))

    /**
     * Selbsttaetige Pruefung, hoechstens alle paar Stunden.
     *
     * Ohne den Abstand baut jeder App-Start eine Verbindung auf, die niemand
     * angefordert hat; ohne die Pruefung ueberhaupt merkt niemand, dass eine
     * neue Version bereitliegt. Die alte App tat Letzteres.
     */
    fun pruefeWennFaellig() {
        viewModelScope.launch {
            val letzte = settingsStore.letzteUpdatePruefung()
            if (!UpdateRegeln.darfPruefen(System.currentTimeMillis(), letzte)) return@launch
            pruefe(stillBeiFehler = true, achteAufUebersprungen = true)
        }
    }

    /**
     * @param stillBeiFehler true fuer die selbsttaetige Pruefung: wer die App
     *   oeffnet und gerade kein WireGuard anhat, soll keine Fehlermeldung
     *   sehen, die er nicht angefordert hat.
     * @param achteAufUebersprungen nur fuer die selbsttaetige Pruefung. Wer von
     *   Hand nachsieht, will die Antwort auch dann, wenn er dieselbe Version
     *   vorher weggetippt hat: sonst antwortet die App "Aktuell", obwohl sie es
     *   nicht ist, und das waere die schlimmere Auskunft.
     */
    fun pruefe(stillBeiFehler: Boolean = false, achteAufUebersprungen: Boolean = false) {
        viewModelScope.launch {
            _state.update { it.copy(prueftGerade = true, fehler = null) }
            repository.neuesteVersion().fold(
                onSuccess = { version ->
                    settingsStore.setLetzteUpdatePruefung(System.currentTimeMillis())
                    val uebersprungen =
                        if (achteAufUebersprungen) settingsStore.uebersprungeneVersion.first() else 0
                    val neu = repository.istNeuer(version) && version.versionCode != uebersprungen
                    _state.update {
                        it.copy(
                            prueftGerade = false,
                            geprueft = true,
                            angeboten = if (neu) version else null,
                        )
                    }
                },
                onFailure = { fehler ->
                    _state.update {
                        it.copy(
                            prueftGerade = false,
                            geprueft = !stillBeiFehler,
                            fehler = if (stillBeiFehler) null else fehler.userMessage(),
                        )
                    }
                },
            )
        }
    }

    fun holen() {
        val version = _state.value.angeboten ?: return
        viewModelScope.launch {
            _state.update { it.copy(laedtGerade = true, fehler = null) }
            repository.herunterladen(version).fold(
                onSuccess = { geladen ->
                    _state.update {
                        it.copy(laedtGerade = false, bereit = geladen.datei, urteil = geladen.urteil)
                    }
                },
                onFailure = { fehler ->
                    _state.update { it.copy(laedtGerade = false, fehler = fehler.userMessage()) }
                },
            )
        }
    }

    /** Merkt sich, dass genau diese Nummer nicht mehr gemeldet werden soll. */
    fun spaeter() {
        val version = _state.value.angeboten ?: return
        viewModelScope.launch {
            settingsStore.setUebersprungeneVersion(version.versionCode)
            _state.update { it.copy(angeboten = null, bereit = null) }
        }
    }

    /**
     * Uebergibt die geladene Datei an Androids Paket-Installer.
     *
     * Ab Android 8 braucht das die Erlaubnis "Unbekannte Apps installieren" fuer
     * genau diese App. Fehlt sie, fuehrt der Systemdialog selbst dorthin; ohne
     * den Hinweis unten sieht ein Abbruch aber aus, als sei nichts passiert.
     */
    fun installieren(): Result<Unit> = runCatching {
        val datei = _state.value.bereit ?: error("Es liegt keine geladene Datei bereit.")
        _state.value.angeboten?.let { v ->
            // Text fuer „Was ist neu?" nach dem Neustart, auch ohne Netz.
            merkzettel.edit().putInt("gemerkt_code", v.versionCode).putString("gemerkt", neuigkeitenText(v)).apply()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            error(
                "Android erlaubt dieser App das Installieren noch nicht. " +
                    "Der nächste Dialog führt zur Einstellung; danach hier erneut tippen.",
            )
        }
        val uri = FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.updates", datei)
        val absicht = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(absicht)
    }.onFailure { fehler ->
        _state.update { it.copy(fehler = fehler.message ?: fehler.userMessage()) }
    }.map { }
}
