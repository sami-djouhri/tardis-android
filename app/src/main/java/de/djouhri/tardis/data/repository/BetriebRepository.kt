package de.djouhri.tardis.data.repository

import de.djouhri.tardis.data.api.BetriebApi
import de.djouhri.tardis.data.demo.DemoModeManager
import de.djouhri.tardis.data.model.tardis.HausbusAus
import de.djouhri.tardis.data.model.tardis.HeilErgebnis
import de.djouhri.tardis.data.model.tardis.HeilungAus
import de.djouhri.tardis.data.model.tardis.KapazitaetAus
import de.djouhri.tardis.data.model.tardis.LeitstandAus
import de.djouhri.tardis.data.model.tardis.SichernErgebnis
import de.djouhri.tardis.data.model.tardis.SicherheitAus
import de.djouhri.tardis.data.model.tardis.SicherungenAus
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Betrieb (Tardis eins 4). Bewusst ohne Speicher des letzten Standes: hier
 * wird gehandelt (heilen, sichern), und gehandelt wird nur auf dem Stand von
 * jetzt. Im Demo-Modus gibt es keine Betriebsdaten, die Antwort sagt das.
 */
@Singleton
class BetriebRepository @Inject constructor(
    private val api: BetriebApi,
    private val demo: DemoModeManager,
) {
    private val DEMO = "Im Demo-Modus gibt es keinen Betrieb."

    suspend fun sicherheit(): Result<SicherheitAus> =
        if (demo.isActive) Result.failure(IllegalStateException(DEMO)) else runCatching { api.sicherheit() }

    suspend fun heilung(): Result<HeilungAus> =
        if (demo.isActive) Result.failure(IllegalStateException(DEMO)) else runCatching { api.heilung() }

    suspend fun heilen(id: String): Result<HeilErgebnis> =
        if (demo.isActive) Result.success(HeilErgebnis(false, DEMO)) else runCatching { api.heilen(id) }

    suspend fun hausbus(): Result<HausbusAus> =
        if (demo.isActive) Result.failure(IllegalStateException(DEMO)) else runCatching { api.hausbus() }

    suspend fun sicherungen(): Result<SicherungenAus> =
        if (demo.isActive) Result.failure(IllegalStateException(DEMO)) else runCatching { api.sicherungen() }

    suspend fun sichern(id: Int): Result<SichernErgebnis> =
        if (demo.isActive) Result.success(SichernErgebnis(false, DEMO)) else runCatching { api.sichern(id) }

    suspend fun kapazitaet(): Result<KapazitaetAus> =
        if (demo.isActive) Result.failure(IllegalStateException(DEMO)) else runCatching { api.kapazitaet() }

    suspend fun leitstand(): Result<LeitstandAus> =
        if (demo.isActive) Result.failure(IllegalStateException(DEMO)) else runCatching { api.leitstand() }
}
