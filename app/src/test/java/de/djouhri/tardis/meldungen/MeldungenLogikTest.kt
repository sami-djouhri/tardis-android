package de.djouhri.tardis.meldungen

import de.djouhri.tardis.data.model.tardis.Meldung
import de.djouhri.tardis.data.model.tardis.StummArt
import de.djouhri.tardis.data.repository.MeldungenRepository
import de.djouhri.tardis.meldungen.MeldungenLogik.Ziel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class MeldungenLogikTest {

    @Test
    fun linkzieleAusNtfy() {
        assertEquals(Ziel.Alarm("A-7K2Q"), MeldungenLogik.ziel("tardis://alarm/A-7K2Q"))
        assertEquals(Ziel.Freigaben, MeldungenLogik.ziel("tardis://freigaben"))
        assertEquals(Ziel.Freigaben, MeldungenLogik.ziel("tardis://freigaben/"))
        assertEquals(Ziel.Meldungen, MeldungenLogik.ziel("tardis://meldungen"))
        assertEquals(Ziel.Alarme, MeldungenLogik.ziel("tardis://alarme"))
        assertEquals(Ziel.Owner, MeldungenLogik.ziel("tardis://owner"))
    }

    @Test
    fun kaputteAlarmIdFuehrtZurListeNichtInsLeere() {
        assertEquals(Ziel.Alarme, MeldungenLogik.ziel("tardis://alarm/../../x"))
        assertEquals(Ziel.Alarme, MeldungenLogik.ziel("tardis://alarm/"))
    }

    @Test
    fun fremdesUndUnbekanntesIstKeinZiel() {
        assertNull(MeldungenLogik.ziel("https://192.0.2.10/#overview/A-7K2Q"))
        assertNull(MeldungenLogik.ziel("tardis://einstellungen/entkoppeln"))
        // Die Seite selbst ist ein Ziel (Meldung „Neues Geraet gekoppelt").
        assertEquals(MeldungenLogik.Ziel.Einstellungen, MeldungenLogik.ziel("tardis://einstellungen"))
        assertNull(MeldungenLogik.ziel(""))
        assertNull(MeldungenLogik.ziel(null))
    }

    @Test
    fun filterUndZaehler() {
        val a = MeldungenRepository.demoAntwort(jetzt = 1_000_000)
        assertEquals(mapOf("critical" to 1, "warn" to 1, "stumm" to 1, "info" to 1), MeldungenLogik.zaehler(a.meldungen))
        assertEquals(listOf("d1"), MeldungenLogik.gefiltert(a.meldungen, "critical").map { it.id })
        assertEquals(4, MeldungenLogik.gefiltert(a.meldungen, null).size)
    }

    @Test
    fun stummNurMitArtUndNurBisAblauf() {
        val m = Meldung("x", 0, "warn", "Homelab: disk-warning", art = "disk-warning")
        val stumm = listOf(StummArt("disk-warning", 5_000))
        assertEquals(5_000L, MeldungenLogik.stummBis(m, stumm, 1_000))
        assertNull(MeldungenLogik.stummBis(m, stumm, 6_000))
        assertNull(MeldungenLogik.stummBis(m.copy(art = null), stumm, 1_000))
    }

    @Test
    fun restText() {
        assertEquals("noch 7 h", MeldungenLogik.restText(7 * 3600 + 100, 0))
        assertEquals("noch 40 min", MeldungenLogik.restText(40 * 60, 0))
        assertEquals("noch 1 min", MeldungenLogik.restText(5, 0))
        assertEquals("noch 7 Tage", MeldungenLogik.restText(168 * 3600, 0))
    }

    @Test
    fun tagUeberschrift() {
        val zone = ZoneId.of("Europe/Berlin")
        val heute = LocalDate.of(2026, 11, 27)
        val mittag = heute.atTime(12, 0).atZone(zone).toEpochSecond()
        assertEquals("Heute", MeldungenLogik.tagText(mittag, heute, zone))
        assertEquals("Gestern", MeldungenLogik.tagText(mittag - 86_400, heute, zone))
        assertEquals("25.11.", MeldungenLogik.tagText(mittag - 2 * 86_400, heute, zone))
    }
}
