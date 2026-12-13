package de.djouhri.tardis.navigation

object Gliederung {
    data class Bereich(val id: String, val label: String)
    data class Inhalt(val id: String, val label: String, val beschreibung: String)

    /** Reihenfolge und Namen der unteren Leiste; identisch mit der Web-Leiste. */
    val bereiche = listOf(
        Bereich("uebersicht", "Übersicht"),
        Bereich("freigaben", "Freigaben"),
        Bereich("dienste", "Dienste"),
        Bereich("betrieb", "Betrieb"),
        Bereich("topologie", "Topologie"),
    )

    /** Eigene Seiten unter Betrieb (`app: ziel` im Register), in dieser Reihenfolge. */
    val betriebZiele = listOf(
        Inhalt("alarme", "Alarme", "Was gerade feuert, nach Schwere"),
        Inhalt("backups", "Sicherungen", "Stand je Wirt, Aufträge anstoßen"),
        Inhalt("sicherheit", "Sicherheit", "Risiko, CVE je Abbild, IOC-Wächter"),
        Inhalt("heilung", "Heilung", "Reparaturen ausführen, Verlauf"),
        Inhalt("hausbus", "Hausbus", "Vorschläge, Regeln, Protokoll"),
        Inhalt("eingang", "Eingang", "Termine, Aufgaben, Signale"),
    )

    /** Eigene Seiten unter Dienste. */
    val diensteZiele = listOf(
        Inhalt("verfuegbarkeit", "Verfügbarkeit", "Laufzeit und Vorfälle"),
        Inhalt("abruf", "Auf Abruf", "Schlafende Dienste wecken, Wartung"),
    )

    /** Eigene Seiten unter Übersicht (von Karten aus erreichbar). */
    val uebersichtZiele = listOf(
        Inhalt("wirte", "Wirte", "Auslastung aller Wirte mit Verlauf"),
        Inhalt("leitstand", "Leitstand", "Was als Nächstes dran ist"),
        Inhalt("kapazitaet", "Kapazität", "Wo ist noch Platz"),
    )
}
