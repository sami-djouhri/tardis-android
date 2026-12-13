package de.djouhri.tardis.freigaben

import de.djouhri.tardis.data.model.tardis.Befehl
import de.djouhri.tardis.data.model.tardis.BefehleAntwort
import de.djouhri.tardis.data.model.tardis.FreigabenAntwort
import de.djouhri.tardis.data.model.tardis.HausbusAntwort
import de.djouhri.tardis.data.model.tardis.PaketAntwort
import de.djouhri.tardis.data.model.tardis.PaketTeil
import de.djouhri.tardis.security.FreigabeSchluessel
import java.security.MessageDigest
import de.djouhri.tardis.data.model.tardis.VerlaufEintrag
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Rechnungen fuer Freigaben ohne Android: Zaehler im Kopf, Erinnerung nach 24 h,
 * Texte im Verlauf und was der Waechter neu melden soll. Getestet in FreigabenLogikTest.
 */
object FreigabenLogik {

    /** sha256 ueber den Skripttext, so wie mobile-api ihn rechnet (`hashlib.sha256(inhalt.encode())`). */
    fun sha256Hex(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    /**
     * Unterschrieben wird nur, was die App selbst nachrechnen kann: der sha256 des gezeigten
     * Skripttexts muss zu dem Wert passen, den das Gateway mitschickt. Sonst `null`, und der
     * Fehlertext steht im Rueckgabewert von [befehlAbweichung].
     */
    fun befehlAbweichung(b: Befehl): String? =
        if (sha256Hex(b.inhalt) == b.sha256) null
        else "${b.titel}: der gezeigte Skripttext passt nicht zum mitgeschickten sha256, nicht unterschrieben"

    /**
     * Tagespaket: jede Manifestzeile wird aus den gezeigten Feldern neu gebaut und muss gleich
     * sein; ein Befehls-Teil muss zu einem geladenen Befehl gehoeren, dessen Text denselben
     * sha256 ergibt. Liefert den ersten Widerspruch oder `null`.
     */
    fun paketAbweichung(p: PaketAntwort, befehle: List<Befehl>?): String? {
        if (p.teile.isEmpty()) return "Nichts ausgewählt"
        for (t in p.teile) {
            if (t.modus == "probe-lauf" && !t.probeLauf) return "${t.titel}: Probe dann Lauf geht hier nicht, nicht unterschrieben"
            val erwartet = erwarteteZeile(t) ?: return "${t.titel}: Teil ohne Pflichtfelder, nicht unterschrieben"
            if (erwartet != t.zeileWirksam) return "${t.titel}: Manifestzeile passt nicht zu den gezeigten Angaben, nicht unterschrieben"
            if (t.art == "befehl") {
                val b = befehle?.firstOrNull { it.wirt == t.wirt && it.id == t.id }
                    ?: return "${t.titel}: Befehl nicht geladen, Skripttext nicht pruefbar; erst neu laden"
                if (sha256Hex(b.inhalt) != t.sha256) return "${t.titel}: Skripttext passt nicht zum sha256 im Paket, nicht unterschrieben"
            }
        }
        return null
    }

    private fun erwarteteZeile(t: PaketTeil): String? = when (t.art) {
        "befehl" -> if (t.id != null && t.sha256 != null) FreigabeSchluessel.paketZeileBefehl(t.wirt, t.id, t.sha256, t.modus) else null
        "deploy" -> if (t.projekt != null && t.repo != null && t.commit != null)
            FreigabeSchluessel.paketZeileDeploy(t.wirt, t.projekt, t.repo, t.commit) else null
        else -> null
    }

    /** Schluessel eines Teils fuer Auswahl und Probe-Haken: die Zeile ohne Modus ist je Teil eindeutig. */
    fun teilSchluessel(t: PaketTeil): String = t.zeile

    /**
     * Was unterschrieben wird: nur die angehakten Teile, Befehle mit Probe-Haken als
     * Probe dann Lauf (nur wo das Gateway es anbietet). Unterschrieben ist genau diese Auswahl,
     * ein nicht gewaehlter Teil bleibt offen und kommt morgen wieder.
     */
    fun paketAuswahl(p: PaketAntwort, gewaehlt: Set<String>, probe: Set<String>): PaketAntwort =
        p.copy(teile = p.teile.filter { teilSchluessel(it) in gewaehlt }.map { t ->
            if (t.art == "befehl" && t.probeLauf && teilSchluessel(t) in probe) t.copy(modus = "probe-lauf") else t
        })

    /** Vorauswahl: alles angehakt, Probe vorab ueberall, wo sie geht. */
    fun vorauswahl(p: PaketAntwort): Pair<Set<String>, Set<String>> =
        p.teile.map { teilSchluessel(it) }.toSet() to p.teile.filter { it.probeLauf }.map { teilSchluessel(it) }.toSet()

    /** Ab hier erinnert der Waechter noch einmal und die Karte zeigt die Wartezeit gelb. */
    val ERINNERN_NACH: Duration = Duration.ofHours(24)

    data class Zaehler(
        val deploys: Int,
        val befehleOffen: Int,
        val laufen: Int,
        val gescheitert: Int,
        val hausbus: Int = 0,
        /** Rot gelaufen, in Nachbesserung: kein Handgriff, nur zur Kenntnis. */
        val inNachbesserung: Int = 0,
    ) {
        val leer: Boolean get() = deploys == 0 && befehleOffen == 0 && laufen == 0 && gescheitert == 0 && hausbus == 0
    }

    fun ausfuehrbar(b: Befehl, antwort: BefehleAntwort?): Boolean =
        b.offen && !b.inNachbesserung && b.pinsGerissen.isEmpty() && antwort?.laeufer(b.wirt)?.eingerichtet != false

    fun liegtInNachbesserung(b: Befehl): Boolean = b.offen && b.inNachbesserung

    /** "09-20" wird "zwischen 9 und 20 Uhr"; Unlesbares bleibt, wie es kommt. */
    fun zeitfensterText(f: String?): String? {
        f ?: return null
        val teile = f.split("-").map { it.trim().toIntOrNull() }
        return if (teile.size == 2 && teile.all { it != null }) "zwischen ${teile[0]} und ${teile[1]} Uhr" else f
    }

    /**
     * Reihenfolge der Liste: was laeuft, dann was jetzt geht (Gescheitertes nach
     * Neuem), dann was nicht geht (Festnagelung, fehlender Laeufer), Erledigtes
     * und Abgelehntes unten. Innerhalb einer Stufe das Aelteste zuerst.
     */
    fun rang(b: Befehl, antwort: BefehleAntwort?): Int = when {
        b.laeuft || b.wartet -> 0
        ausfuehrbar(b, antwort) && !b.gescheitert -> 1
        ausfuehrbar(b, antwort) -> 2
        b.offen && b.pinsGerissen.isNotEmpty() -> 3
        liegtInNachbesserung(b) -> 4
        b.offen -> 5
        b.abgelehnt != null -> 7
        else -> 6
    }

    fun sortiert(antwort: BefehleAntwort): List<Befehl> =
        antwort.befehle.sortedWith(compareBy<Befehl> { rang(it, antwort) }.thenBy { it.seit ?: Long.MAX_VALUE })

    /** "liegt seit heute", "seit gestern", "seit 5 Tagen"; null ohne Zeit. */
    fun liegtText(seit: Long?, jetzt: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): String? {
        seit ?: return null
        val tage = java.time.temporal.ChronoUnit.DAYS.between(
            Instant.ofEpochSecond(seit).atZone(zone).toLocalDate(), jetzt.atZone(zone).toLocalDate(),
        )
        return when {
            tage <= 0 -> "liegt seit heute"
            tage == 1L -> "liegt seit gestern"
            else -> "liegt seit $tage Tagen"
        }
    }

    /** Ab einer Woche wird die Liegezeit gelb: dann stimmt meist etwas mit dem Skript nicht mehr. */
    fun liegtLange(seit: Long?, jetzt: Instant = Instant.now()): Boolean =
        seit != null && Duration.between(Instant.ofEpochSecond(seit), jetzt) >= Duration.ofDays(7)

    fun zaehler(a: FreigabenAntwort?, b: BefehleAntwort?, h: HausbusAntwort? = null): Zaehler {
        val befehle = b?.befehle.orEmpty()
        return Zaehler(
            deploys = a?.wartend?.size ?: 0,
            befehleOffen = befehle.count { ausfuehrbar(it, b) },
            laufen = befehle.count { it.laeuft || it.wartet },
            gescheitert = befehle.count { it.gescheitert && it.abgelehnt == null && !it.inNachbesserung },
            hausbus = h?.freigaben?.size ?: 0,
            inNachbesserung = befehle.count { liegtInNachbesserung(it) },
        )
    }

    /** Restzeit bis zum Verfall einer Hausbus-Freigabe; `null` bei fehlender oder vergangener Zeit. */
    fun verfaelltIn(verfaellt: String, jetzt: Instant = Instant.now()): Duration? {
        val ende = runCatching { OffsetDateTime.parse(verfaellt).toInstant() }.getOrNull() ?: return null
        val d = Duration.between(jetzt, ende)
        return if (d.isNegative) null else d
    }

    /** "noch 5 h", "noch 40 min"; unter einer Stunde soll die Karte warnen. */
    fun restText(d: Duration): String = if (d.toHours() >= 1) "noch ${d.toHours()} h" else "noch ${d.toMinutes()} min"

    fun wartezeit(seit: String?, jetzt: Instant = Instant.now()): Duration? {
        val beginn = seit?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() } ?: return null
        val d = Duration.between(beginn, jetzt)
        return if (d.isNegative) null else d
    }

    fun wartetLange(seit: String?, jetzt: Instant = Instant.now()): Boolean =
        wartezeit(seit, jetzt)?.let { it >= ERINNERN_NACH } == true

    private val TAG_UHRZEIT = DateTimeFormatter.ofPattern("d.M. HH:mm", Locale.GERMANY)

    fun zeitText(sekunden: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        TAG_UHRZEIT.format(Instant.ofEpochSecond(sekunden).atZone(zone))

    /** Eine Zeile je Eintrag, ohne Titel und Zeit (die stehen daneben). */
    fun verlaufText(e: VerlaufEintrag): String = when (e.aktion) {
        "freigegeben" -> when (e.art) {
            "deploy" -> "freigegeben${e.betreff?.let { ": $it" } ?: ""}"
            "hausbus" -> if (e.zustand == "ok") "freigegeben, Hausbus hat es ausgeführt" else "freigegeben"
            else -> "zum Lauf freigegeben"
        }
        "probe" -> "Probelauf freigegeben"
        "abbruch" -> "Abbruch unterschrieben"
        "abgelehnt" -> "abgelehnt${e.grund?.let { ": $it" } ?: ""}"
        "ergebnis" -> {
            val wie = if (e.modus == "probe") "Probelauf" else "Lauf"
            when (e.zustand) {
                "ok" -> "$wie gelungen, Exit 0"
                "abgebrochen" -> "$wie abgebrochen"
                "abgelehnt" -> "vom Läufer abgewiesen${e.grund?.let { ": $it" } ?: ""}"
                else -> "$wie gescheitert, Exit ${e.rc ?: "?"}"
            }
        }
        else -> e.aktion
    }

    /** gruen, gelb, rot oder neutral fuer die Farbe einer Verlaufszeile. */
    fun verlaufStufe(e: VerlaufEintrag): String = when {
        e.aktion == "ergebnis" && e.zustand == "ok" -> "gruen"
        e.aktion == "ergebnis" && e.zustand == "abgebrochen" -> "gelb"
        e.aktion == "ergebnis" -> "rot"
        e.aktion == "abgelehnt" -> "gelb"
        else -> "neutral"
    }

    /** Kennung einer offenen Fassung: eine geaenderte meldet neu. */
    fun offenSchluessel(b: Befehl): String = "${b.wirt}/${b.id}:${b.sha256}"

    /** Kennung eines fertigen Ergebnisses (laeuft zaehlt nicht). */
    fun ergebnisSchluessel(b: Befehl): String? {
        val e = b.ergebnis ?: return null
        if (e.zustand == "laeuft" || e.veraltet) return null
        return "${b.wirt}/${b.id}:${b.sha256}:${e.ende ?: e.angenommen ?: 0}:${e.modus}"
    }

    data class Meldung(val neuOffen: List<Befehl>, val neuFertig: List<Befehl>)

    /**
     * Was neu ist gegenueber dem Gemerkten. Beim allerersten Lauf (`gemerkt == null`)
     * wird nichts gemeldet, nur gemerkt: sonst kaemen alle alten Ergebnisse auf einmal.
     */
    fun neuZuMelden(befehle: List<Befehl>, gemerktOffen: Set<String>?, gemerktFertig: Set<String>?): Meldung {
        // Was ohnehin nicht laufen kann, meldet der Waechter nicht.
        val offen = befehle.filter { it.offen && it.pinsGerissen.isEmpty() && !it.inNachbesserung }
        val fertig = befehle.filter { ergebnisSchluessel(it) != null }
        val neuFertig = if (gemerktFertig == null) emptyList() else fertig.filter { ergebnisSchluessel(it) !in gemerktFertig }
        // Ein gerade gescheiterter Befehl ist wieder offen; er wird einmal gemeldet, als Ergebnis.
        val schonGemeldet = neuFertig.map { it.wirt to it.id }.toSet()
        return Meldung(
            neuOffen = if (gemerktOffen == null) emptyList()
            else offen.filter { offenSchluessel(it) !in gemerktOffen && (it.wirt to it.id) !in schonGemeldet },
            neuFertig = neuFertig,
        )
    }
}
