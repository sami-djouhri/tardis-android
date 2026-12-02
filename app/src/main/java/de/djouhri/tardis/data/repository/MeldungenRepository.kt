package de.djouhri.tardis.data.repository

import de.djouhri.tardis.data.api.MeldungenApi
import de.djouhri.tardis.data.demo.DemoModeManager
import de.djouhri.tardis.data.model.tardis.Meldung
import de.djouhri.tardis.data.model.tardis.MeldungenAntwort
import de.djouhri.tardis.data.model.tardis.StummArt
import de.djouhri.tardis.data.model.tardis.StummErgebnis
import de.djouhri.tardis.data.model.tardis.StummSetzen
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MeldungenRepository @Inject constructor(
    private val api: MeldungenApi,
    private val demo: DemoModeManager,
) {
    suspend fun liste(): Result<MeldungenAntwort> {
        if (demo.isActive) return Result.success(demoAntwort())
        return runCatching { api.liste() }
    }

    /** `stunden` 0 hebt auf. */
    suspend fun stumm(art: String, stunden: Int): Result<StummErgebnis> {
        if (demo.isActive) return Result.success(StummErgebnis(art = art, aufgehoben = stunden == 0))
        return runCatching { api.stumm(StummSetzen(art, stunden)) }
    }

    companion object {
        /** Erfundene Meldungen fuer Demo und Bildschirmfoto-Test, keine echten Dienste. */
        fun demoAntwort(jetzt: Long = System.currentTimeMillis() / 1000): MeldungenAntwort = MeldungenAntwort(
            erreichbar = true,
            meldungen = listOf(
                Meldung("d1", jetzt - 120, "critical", "Homelab A-7K2Q: PlatteVoll",
                    "Erster Schritt: df -h\nDie Platte von beispiel-wirt ist zu 97 % voll.",
                    "tardis://alarm/A-7K2Q", art = "PlatteVoll", alarmId = "A-7K2Q"),
                Meldung("d2", jetzt - 1800, "warn", "Deploy wartet: beispiel-dienst auf node1",
                    "Neue Ansicht", "tardis://freigaben"),
                Meldung("d3", jetzt - 3600, "stumm", "Homelab: beispiel-regel",
                    "Routine, gerade stummgeschaltet.", "tardis://meldungen", art = "beispiel-regel"),
                Meldung("d4", jetzt - 26 * 3600, "info", "Tages-Report beispiel-wirt",
                    "Alles ruhig.", "tardis://meldungen"),
            ),
            stumm = listOf(StummArt("beispiel-regel", jetzt + 7 * 3600)),
        )
    }
}
