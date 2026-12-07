package de.djouhri.tardis.ui.theme

import androidx.compose.ui.unit.dp

/**
 * Die Abstaende der App an einer Stelle. Vorher standen Karteninnenraender mit
 * 12, 14 und 16 dp nebeneinander und die Listen hatten mal 10, mal 12 dp Luft;
 * einzeln sieht man das nie, beim Wechsel zwischen zwei Bildschirmen sofort.
 */
object Abstand {
    /** Rand der Bildschirmflaeche. */
    val seite = 16.dp
    /** Innenrand jeder Karte. */
    val karte = 16.dp
    /** Luft zwischen zwei Karten einer Liste. */
    val zwischenKarten = 12.dp
    /** Zwischen Kopf und Inhalt einer Karte. */
    val unterKopf = 6.dp
    /** Zeilen innerhalb einer Karte. */
    val zeile = 4.dp
}
