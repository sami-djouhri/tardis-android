package de.djouhri.tardis.data.repository

import de.djouhri.tardis.data.api.TopologieApi
import de.djouhri.tardis.data.demo.DemoModeManager
import de.djouhri.tardis.data.model.tardis.TopoDurchspiel
import de.djouhri.tardis.data.model.tardis.TopologieAnsicht
import de.djouhri.tardis.data.model.tardis.TopologieAuswahl
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Topologie (seit 2.0.53). Im Demo-Modus kommt die gemeinsame Beispielantwort
 * aus den Ressourcen (`topologie-ansicht.beispiel.json`, erfundene Namen); die
 * Auswahl kennt dort nur die direkte Nachbarschaft aus der Kette, gerechnet wird
 * auch in der Demo nichts.
 */
@Singleton
class TopologieRepository @Inject constructor(
    private val api: TopologieApi,
    private val demo: DemoModeManager,
) {
    suspend fun ansicht(): Result<TopologieAnsicht> =
        if (demo.isActive) runCatching { beispiel() } else runCatching { api.ansicht() }

    suspend fun auswahl(id: String): Result<TopologieAuswahl> {
        if (!demo.isActive) return runCatching { api.auswahl(id) }
        return runCatching {
            val k = beispiel().knoten.firstOrNull { it.id == id }?.kette
            val nah = listOf(id) + k?.braucht.orEmpty() + k?.betroffen.orEmpty()
            TopologieAuswahl(id, nah, nah + k?.brauchtWeiter.orEmpty() + k?.betroffenWeiter.orEmpty(),
                TopoDurchspiel(listOf(id), (k?.betroffen.orEmpty() + k?.betroffenWeiter.orEmpty()).associateWith { listOf(id) }))
        }
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
        @Volatile private var zwischen: TopologieAnsicht? = null

        /** Die Beispielantwort, einmal gelesen. */
        fun beispiel(): TopologieAnsicht = zwischen ?: run {
            val text = TopologieRepository::class.java.getResourceAsStream("/topologie-ansicht.beispiel.json")
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: error("Beispiel der Topologie fehlt")
            json.decodeFromString(TopologieAnsicht.serializer(), text).also { zwischen = it }
        }
    }
}
