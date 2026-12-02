package de.djouhri.tardis.data.model.tardis

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Meldungszentrale (`/v1/meldungen`): der ntfy-Verlauf der Betriebskanaele, 72 h. */
@Serializable
data class MeldungenAntwort(
    val erreichbar: Boolean = false,
    val meldungen: List<Meldung> = emptyList(),
    val stumm: List<StummArt> = emptyList(),
    /** `false`: brain-bus nicht erreichbar, die Stummliste ist unbekannt (nicht leer). */
    @SerialName("stumm_bekannt") val stummBekannt: Boolean = true,
    val fehler: String? = null,
)

@Serializable
data class Meldung(
    val id: String,
    /** Unix-Sekunden. */
    val zeit: Long,
    /** critical, warn, info oder stumm. */
    val stufe: String,
    val titel: String,
    val text: String = "",
    val klick: String = "",
    /** Meldungsart; nur brain-bus-Meldungen haben eine und lassen sich stummschalten. */
    val art: String? = null,
    @SerialName("alarm_id") val alarmId: String? = null,
)

@Serializable
data class StummArt(val art: String, val bis: Long)

@Serializable
data class StummSetzen(val art: String, val stunden: Int)

@Serializable
data class StummErgebnis(
    val ok: Boolean = true,
    val art: String = "",
    val bis: Long? = null,
    val aufgehoben: Boolean = false,
)
