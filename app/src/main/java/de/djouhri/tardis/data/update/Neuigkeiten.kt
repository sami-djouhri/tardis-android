package de.djouhri.tardis.data.update

import de.djouhri.tardis.data.model.tardis.AppVersion
import de.djouhri.tardis.data.model.tardis.Neuigkeit

/**
 * Was eine Fassung bringt, im Banner vor dem Update und einmal danach.
 *
 * Gleiche Regeln wie saganta-apps `core/update/Neuigkeiten.kt` (dort die
 * Begruendungen). Wer hier eine Regel aendert, aendert sie dort mit.
 */
object Neuigkeiten {

    /** Alle Eintraege, neueste zuerst; ohne Liste gilt `changelog` fuer die angebotene Fassung. */
    fun von(v: AppVersion): List<Neuigkeit> {
        val liste = v.neuigkeiten.filter { it.text.isNotBlank() && it.versionCode > 0 }
            .map { it.copy(text = it.text.trim(), versionName = it.versionName.ifBlank { it.versionCode.toString() }) }
        if (liste.isNotEmpty()) return liste.distinctBy { it.versionCode }.sortedByDescending { it.versionCode }
        if (v.changelog.isBlank() || v.versionCode <= 0) return emptyList()
        return listOf(Neuigkeit(v.versionCode, v.versionName.ifBlank { v.versionCode.toString() }, v.changelog.trim()))
    }

    fun zwischen(liste: List<Neuigkeit>, unten: Int, oben: Int): List<Neuigkeit> =
        liste.filter { it.versionCode in (unten + 1)..oben }.sortedByDescending { it.versionCode }

    fun alsText(liste: List<Neuigkeit>): String = when (liste.size) {
        0 -> ""
        1 -> liste.single().text
        else -> liste.joinToString("\n\n") { "${it.versionName}\n${it.text}" }
    }

    /** Was „Was ist neu?" zeigt; eine Neuinstallation zeigt nichts. */
    fun nachUpdate(liste: List<Neuigkeit>, zuletztGesehen: Int?, installiert: Int, warUpdate: Boolean): List<Neuigkeit> {
        val unten = zuletztGesehen ?: if (warUpdate) installiert - 1 else return emptyList()
        if (unten >= installiert) return emptyList()
        return zwischen(liste, unten, installiert)
    }
}
