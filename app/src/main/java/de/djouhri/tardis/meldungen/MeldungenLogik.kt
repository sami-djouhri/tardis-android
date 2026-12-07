package de.djouhri.tardis.meldungen

import de.djouhri.tardis.data.model.tardis.Meldung
import de.djouhri.tardis.data.model.tardis.StummArt
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Rechnungen der Meldungszentrale ohne Android: wohin ein `tardis://`-Link
 * fuehrt, welche Meldungen ein Filter zeigt, wie lange eine Art noch stumm ist.
 * Getestet in MeldungenLogikTest.
 */
object MeldungenLogik {

    /** Wohin ein Antippen (ntfy oder Liste) fuehrt. */
    sealed interface Ziel {
        data class Alarm(val id: String) : Ziel
        data object Alarme : Ziel
        data object Freigaben : Ziel
        data object Meldungen : Ziel
        data object Owner : Ziel
        data object Einstellungen : Ziel
    }

    private val ALARM_ID = Regex("^A-[0-9A-Z]{4}$")

    /**
     * `tardis://alarm/A-7K2Q`, `tardis://freigaben` ... Alles andere (fremdes
     * Schema, unbekanntes Ziel, kaputte Alarm-ID) ergibt null: die App oeffnet
     * dann einfach, wo sie war, statt irgendwohin zu springen.
     */
    fun ziel(link: String?): Ziel? {
        if (link.isNullOrBlank() || !link.startsWith("tardis://")) return null
        val teile = link.removePrefix("tardis://").trimEnd('/').split('/')
        return when (teile.firstOrNull()) {
            "alarm" -> teile.getOrNull(1)?.takeIf { ALARM_ID.matches(it) }?.let { Ziel.Alarm(it) } ?: Ziel.Alarme
            "alarme" -> Ziel.Alarme
            "freigaben" -> Ziel.Freigaben
            "meldungen" -> Ziel.Meldungen
            "owner" -> Ziel.Owner
            // Meldung „Neues Geraet gekoppelt": dort steht die Geraeteliste zum Widerrufen.
            // Nur die Seite selbst, kein Unterziel: ein Link darf hoechstens
            // hinfuehren, nie eine Handlung wie Entkoppeln vorwaehlen.
            "einstellungen" -> Ziel.Einstellungen.takeIf { teile.size == 1 }
            else -> null
        }
    }

    /** Filter oben in der Liste; `null` zeigt alles. "stumm" zeigt nur Stummgeschaltetes. */
    fun gefiltert(meldungen: List<Meldung>, stufe: String?): List<Meldung> =
        if (stufe == null) meldungen else meldungen.filter { it.stufe == stufe }

    fun zaehler(meldungen: List<Meldung>): Map<String, Int> = meldungen.groupingBy { it.stufe }.eachCount()

    /** Bis wann die Art dieser Meldung stumm ist, oder null. */
    fun stummBis(m: Meldung, stumm: List<StummArt>, jetzt: Long): Long? =
        m.art?.let { art -> stumm.firstOrNull { it.art == art && it.bis > jetzt }?.bis }

    /** "noch 7 h", "noch 40 min", "noch 3 Tage". */
    fun restText(bis: Long, jetzt: Long): String {
        val s = (bis - jetzt).coerceAtLeast(0)
        return when {
            s >= 48 * 3600 -> "noch ${s / 86400} Tage"
            s >= 3600 -> "noch ${s / 3600} h"
            else -> "noch ${(s / 60).coerceAtLeast(1)} min"
        }
    }

    /** Ueberschrift je Tag: "Heute", "Gestern", sonst das Datum. */
    fun tagText(zeit: Long, heute: LocalDate, zone: ZoneId = ZoneId.systemDefault()): String {
        val tag = Instant.ofEpochSecond(zeit).atZone(zone).toLocalDate()
        return when (tag) {
            heute -> "Heute"
            heute.minusDays(1) -> "Gestern"
            else -> "${tag.dayOfMonth}.${tag.monthValue}."
        }
    }

    /** Dauern zum Stummschalten, wie brain-bus sie annimmt. */
    val DAUERN: List<Pair<Int, String>> = listOf(1 to "1 Stunde", 8 to "8 Stunden", 24 to "1 Tag", 168 to "1 Woche")
}
