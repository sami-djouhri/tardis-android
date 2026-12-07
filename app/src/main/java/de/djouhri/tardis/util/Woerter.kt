package de.djouhri.tardis.util

/**
 * Rohwerte aus Docker und der control-map auf Deutsch, dieselben Woerter wie
 * `wort()` in Tardis-Web (`frontend/src/lib/texte.ts`). Vorher stand in der
 * Dienstliste „exited · soll laufen" und „aus (stopped)". Unbekanntes bleibt,
 * wie es kommt: ein erfundenes Wort waere schlimmer als ein englisches.
 */
private val WOERTER = mapOf(
    "running" to "läuft", "exited" to "beendet", "restarting" to "startet neu",
    "paused" to "pausiert", "created" to "angelegt", "dead" to "tot", "stopped" to "gestoppt",
    "healthy" to "gesund", "unhealthy" to "krank", "starting" to "startet", "none" to "ohne Prüfung",
    "manual" to "von Hand", "migrated" to "umgezogen", "planned" to "geplant",
    "on_demand" to "auf Abruf", "retired" to "stillgelegt", "job" to "Einmal-Job",
)

fun wort(roh: String?): String = roh?.let { WOERTER[it.lowercase()] ?: it }.orEmpty()
