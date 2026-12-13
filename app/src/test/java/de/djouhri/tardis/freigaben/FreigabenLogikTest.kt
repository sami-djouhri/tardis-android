package de.djouhri.tardis.freigaben

import de.djouhri.tardis.data.model.tardis.Befehl
import de.djouhri.tardis.data.model.tardis.BefehlAblehnung
import de.djouhri.tardis.data.model.tardis.BefehlErgebnis
import de.djouhri.tardis.data.model.tardis.HausbusAntwort
import de.djouhri.tardis.data.model.tardis.PaketAntwort
import de.djouhri.tardis.data.model.tardis.PaketTeil
import de.djouhri.tardis.security.FreigabeSchluessel
import de.djouhri.tardis.data.model.tardis.VerlaufEintrag
import de.djouhri.tardis.data.repository.FreigabenRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class FreigabenLogikTest {
    private fun b(id: String, e: BefehlErgebnis? = null, sha: String = "0".repeat(64)) =
        Befehl(id = id, titel = id, sha256 = sha, inhalt = "echo", ergebnis = e)

    @Test
    fun zaehlerAusDenDemoDaten() {
        val z = FreigabenLogik.zaehler(FreigabenRepository.DEMO, FreigabenRepository.DEMO_BEFEHLE)
        assertEquals(2, z.deploys)
        assertEquals(1, z.laufen)      // Beispiel-Timer laeuft
        assertEquals(1, z.gescheitert) // Beispiel-Regel
        // Nur die Regel (gescheitert): der Neustart wartet auf den node1-Laeufer, das Ausrollen hat einen gerissenen Pin.
        assertEquals(1, z.befehleOffen)
        assertTrue(FreigabenLogik.zaehler(null, null).leer)
    }

    @Test
    fun abgelehntZaehltNichtAlsGescheitert() {
        val x = b("a", BefehlErgebnis("fehler", rc = 1)).copy(abgelehnt = BefehlAblehnung("nein"))
        val z = FreigabenLogik.zaehler(null, de.djouhri.tardis.data.model.tardis.BefehleAntwort(befehle = listOf(x)))
        assertEquals(0, z.gescheitert)
        assertEquals(0, z.befehleOffen)
    }

    @Test
    fun wartetLangeAbVierundzwanzigStunden() {
        val jetzt = Instant.parse("2026-11-21T12:00:00Z")
        assertFalse(FreigabenLogik.wartetLange("2026-11-20T13:00:00Z", jetzt))
        assertTrue(FreigabenLogik.wartetLange("2026-11-20T12:00:00+00:00", jetzt))
        assertFalse(FreigabenLogik.wartetLange(null, jetzt))
        assertFalse(FreigabenLogik.wartetLange("kaputt", jetzt))
        assertNull(FreigabenLogik.wartezeit("2026-11-22T12:00:00Z", jetzt))
    }

    @Test
    fun verlaufstexte() {
        fun e(aktion: String, zustand: String? = null, modus: String? = null, rc: Int? = null, grund: String? = null) =
            VerlaufEintrag(0, "befehl", aktion, "T", zustand = zustand, modus = modus, rc = rc, grund = grund)
        assertEquals("Lauf gelungen, Exit 0", FreigabenLogik.verlaufText(e("ergebnis", "ok", "lauf", 0)))
        assertEquals("Probelauf gescheitert, Exit 2", FreigabenLogik.verlaufText(e("ergebnis", "fehler", "probe", 2)))
        assertEquals("abgelehnt: erst Backup", FreigabenLogik.verlaufText(e("abgelehnt", grund = "erst Backup")))
        assertEquals("rot", FreigabenLogik.verlaufStufe(e("ergebnis", "fehler")))
        assertEquals("gelb", FreigabenLogik.verlaufStufe(e("ergebnis", "abgebrochen")))
        assertEquals("neutral", FreigabenLogik.verlaufStufe(e("freigegeben")))
        assertEquals("21.11. 17:00", FreigabenLogik.zeitText(1_795_276_800, ZoneId.of("Europe/Berlin")))
    }

    @Test
    fun ersterLaufMeldetNichtsDanachNurNeues() {
        val alt = b("alt", BefehlErgebnis("ok", rc = 0, ende = 5))
        val neu = b("neu")
        val erst = FreigabenLogik.neuZuMelden(listOf(alt, neu), null, null)
        assertTrue(erst.neuOffen.isEmpty() && erst.neuFertig.isEmpty())
        val gemerktOffen = setOf(FreigabenLogik.offenSchluessel(neu))
        val gemerktFertig = setOf(FreigabenLogik.ergebnisSchluessel(alt)!!)
        val geaendert = neu.copy(sha256 = "1".repeat(64))
        val fertig = alt.copy(ergebnis = BefehlErgebnis("fehler", rc = 1, ende = 9))
        val m = FreigabenLogik.neuZuMelden(listOf(fertig, geaendert), gemerktOffen, gemerktFertig)
        assertEquals(listOf("neu"), m.neuOffen.map { it.id })   // neue Fassung meldet neu
        assertEquals(listOf("alt"), m.neuFertig.map { it.id })  // neues Ergebnis meldet
        // Laufend ist kein Ergebnis
        assertNull(FreigabenLogik.ergebnisSchluessel(b("x", BefehlErgebnis("laeuft"))))
    }

    @Test
    fun hausbusZaehltImKopf() {
        val z = FreigabenLogik.zaehler(null, null, FreigabenRepository.DEMO_HAUSBUS)
        assertEquals(1, z.hausbus)
        assertFalse(z.leer)
        assertTrue(FreigabenLogik.zaehler(null, null, HausbusAntwort(erreichbar = false)).leer)
    }

    @Test
    fun hausbusVerfallsrest() {
        val jetzt = Instant.parse("2026-01-16T07:20:00Z")
        val rest = FreigabenLogik.verfaelltIn("2026-01-16T08:00:00Z", jetzt)!!
        assertEquals("noch 40 min", FreigabenLogik.restText(rest))
        assertEquals("noch 5 h", FreigabenLogik.restText(FreigabenLogik.verfaelltIn("2026-01-16T12:30:00Z", jetzt)!!))
        assertNull(FreigabenLogik.verfaelltIn("2026-01-16T07:00:00Z", jetzt))
        assertNull(FreigabenLogik.verfaelltIn("", jetzt))
    }

    @Test
    fun hausbusVerlaufstext() {
        val e = VerlaufEintrag(1, "hausbus", "freigegeben", "Container neu starten: x", zustand = "ok")
        assertEquals("freigegeben, Hausbus hat es ausgeführt", FreigabenLogik.verlaufText(e))
        assertEquals("freigegeben", FreigabenLogik.verlaufText(e.copy(zustand = null)))
    }

    @Test
    fun reihenfolgeNachWasJetztGeht() {
        val antwort = de.djouhri.tardis.data.model.tardis.BefehleAntwort(
            eingerichtet = true,
            laeufer = listOf(
                de.djouhri.tardis.data.model.tardis.Laeufer("host", eingerichtet = true, version = 2),
                de.djouhri.tardis.data.model.tardis.Laeufer("node1", eingerichtet = false),
            ),
            befehle = listOf(
                b("gruen", BefehlErgebnis("ok", rc = 0)),
                b("fern").copy(wirt = "node1"),
                b("pin").copy(pinsGerissen = listOf("/x")),
                b("rot", BefehlErgebnis("fehler", rc = 1)),
                b("neu-jung").copy(seit = 200),
                b("neu-alt").copy(seit = 100),
                b("nein").copy(abgelehnt = BefehlAblehnung("nein")),
                b("laeuft", BefehlErgebnis("laeuft")),
            ),
        )
        assertEquals(
            listOf("laeuft", "neu-alt", "neu-jung", "rot", "pin", "fern", "gruen", "nein"),
            FreigabenLogik.sortiert(antwort).map { it.id },
        )
        assertEquals(3, FreigabenLogik.zaehler(null, antwort).befehleOffen) // neu-alt, neu-jung, rot
        assertFalse(FreigabenLogik.ausfuehrbar(antwort.befehle[2], antwort))
        // Ohne Laeufer-Angabe gilt der Laeufer als da (aeltere mobile-api).
        assertTrue(FreigabenLogik.ausfuehrbar(b("x"), de.djouhri.tardis.data.model.tardis.BefehleAntwort()))
    }

    @Test
    fun gerissenerPinMeldetNicht() {
        val m = FreigabenLogik.neuZuMelden(listOf(b("pin").copy(pinsGerissen = listOf("/x")), b("neu")), emptySet(), emptySet())
        assertEquals(listOf("neu"), m.neuOffen.map { it.id })
    }

    @Test
    fun liegezeit() {
        val zone = ZoneId.of("Europe/Berlin")
        val jetzt = Instant.parse("2026-11-27T20:00:00Z")
        assertNull(FreigabenLogik.liegtText(null, jetzt, zone))
        assertEquals("liegt seit heute", FreigabenLogik.liegtText(jetzt.epochSecond - 3600, jetzt, zone))
        assertEquals("liegt seit gestern", FreigabenLogik.liegtText(Instant.parse("2026-11-26T22:30:00Z").epochSecond, jetzt, zone))
        assertEquals("liegt seit 6 Tagen", FreigabenLogik.liegtText(Instant.parse("2026-11-21T10:00:00Z").epochSecond, jetzt, zone))
        assertFalse(FreigabenLogik.liegtLange(jetzt.epochSecond - 6 * 86400, jetzt))
        assertTrue(FreigabenLogik.liegtLange(jetzt.epochSecond - 7 * 86400, jetzt))
    }

    @Test
    fun rotGelaufenesLiegtInNachbesserung() {
        val rot = b("rot", BefehlErgebnis("fehler", rc = 1, ende = 9)).copy(inNachbesserung = true)
        val neu = b("neu")
        val antwort = de.djouhri.tardis.data.model.tardis.BefehleAntwort(eingerichtet = true, befehle = listOf(rot, neu))
        val z = FreigabenLogik.zaehler(null, antwort)
        assertEquals(1, z.befehleOffen)   // nur der neue wartet auf den Owner
        assertEquals(1, z.inNachbesserung)
        assertEquals(0, z.gescheitert)    // rot, aber nicht seine Sache
        assertFalse(FreigabenLogik.ausfuehrbar(rot, antwort))
        assertEquals(listOf("neu", "rot"), FreigabenLogik.sortiert(antwort).map { it.id })
        // Der Waechter meldet ihn nicht als neu offen.
        val m = FreigabenLogik.neuZuMelden(listOf(rot, neu), emptySet(), null)
        assertEquals(listOf("neu"), m.neuOffen.map { it.id })
    }

    @Test
    fun zeitfensterAlsSatz() {
        assertEquals("zwischen 9 und 20 Uhr", FreigabenLogik.zeitfensterText("09-20"))
        assertEquals("nachts", FreigabenLogik.zeitfensterText("nachts"))
        assertNull(FreigabenLogik.zeitfensterText(null))
    }

    @Test
    fun befehlNurMitPassendemSha() {
        val text = "#!/bin/sh\necho hallo\n"
        val sha = FreigabenLogik.sha256Hex(text)
        // fester Vektor: sha256("abc") wie hashlib
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", FreigabenLogik.sha256Hex("abc"))
        val ok = Befehl(id = "x", titel = "X", sha256 = sha, inhalt = text)
        assertNull(FreigabenLogik.befehlAbweichung(ok))
        // Gateway zeigt Text A und schickt den sha von Text B: nicht unterschreiben
        val falsch = ok.copy(sha256 = FreigabenLogik.sha256Hex("rm -rf /\n"))
        assertTrue(FreigabenLogik.befehlAbweichung(falsch) != null)
    }

    @Test
    fun paketZeilenWerdenNachgerechnet() {
        val text = "echo paket\n"
        val sha = FreigabenLogik.sha256Hex(text)
        val befehl = Befehl(id = "b1", titel = "B1", wirt = "host", sha256 = sha, inhalt = text)
        val teilB = PaketTeil(art = "befehl", wirt = "host", titel = "B1", id = "b1", sha256 = sha,
            zeile = FreigabeSchluessel.paketZeileBefehl("host", "b1", sha))
        val teilD = PaketTeil(art = "deploy", wirt = "node1", titel = "tanko", projekt = "tanko", repo = "homelab/tanko",
            commit = "abc123", zeile = FreigabeSchluessel.paketZeileDeploy("node1", "tanko", "homelab/tanko", "abc123"))
        assertNull(FreigabenLogik.paketAbweichung(PaketAntwort(teile = listOf(teilB, teilD)), listOf(befehl)))
        // Zeile zeigt auf einen anderen Commit als die Karte
        val untergeschoben = teilD.copy(zeile = FreigabeSchluessel.paketZeileDeploy("node1", "tanko", "homelab/tanko", "fff"))
        assertTrue(FreigabenLogik.paketAbweichung(PaketAntwort(teile = listOf(untergeschoben)), listOf(befehl)) != null)
        // Befehl nicht geladen oder Text weicht ab
        assertTrue(FreigabenLogik.paketAbweichung(PaketAntwort(teile = listOf(teilB)), emptyList()) != null)
        assertTrue(FreigabenLogik.paketAbweichung(PaketAntwort(teile = listOf(teilB)), listOf(befehl.copy(inhalt = "anders"))) != null)
    }

    @Test
    fun auswahlUndProbeDannLaufImPaket() {
        val text = "# probe: ja\necho p\n"
        val sha = FreigabenLogik.sha256Hex(text)
        val befehl = Befehl(id = "p", titel = "P", wirt = "host", sha256 = sha, inhalt = text)
        val teilP = PaketTeil(art = "befehl", wirt = "host", titel = "P", id = "p", sha256 = sha,
            zeile = FreigabeSchluessel.paketZeileBefehl("host", "p", sha), probeLauf = true,
            zeileProbeLauf = FreigabeSchluessel.paketZeileBefehl("host", "p", sha, "probe-lauf"))
        val teilD = PaketTeil(art = "deploy", wirt = "node1", titel = "tanko", projekt = "tanko", repo = "homelab/tanko",
            commit = "abc123", zeile = FreigabeSchluessel.paketZeileDeploy("node1", "tanko", "homelab/tanko", "abc123"))
        val p = PaketAntwort(teile = listOf(teilD, teilP))
        val (alle, probe) = FreigabenLogik.vorauswahl(p)
        assertEquals(2, alle.size)
        assertEquals(setOf(teilP.zeile), probe)
        // Vorauswahl: beide Teile, P als Probe dann Lauf
        val voll = FreigabenLogik.paketAuswahl(p, alle, probe)
        assertEquals(listOf("lauf", "probe-lauf"), voll.teile.map { it.modus })
        assertTrue(voll.zeilen.contains("befehl wirt=host id=p sha256=$sha modus=probe-lauf"))
        assertEquals("probe-lauf", voll.teile[1].eingabe().modus)
        assertNull(FreigabenLogik.paketAbweichung(voll, listOf(befehl)))
        // Nur der Deploy gewaehlt: der Befehl bleibt draussen
        val nurDeploy = FreigabenLogik.paketAuswahl(p, setOf(teilD.zeile), probe)
        assertEquals(listOf(teilD.zeile), nurDeploy.zeilen)
        // Probe-Haken weg: reine Laufzeile
        val ohneProbe = FreigabenLogik.paketAuswahl(p, alle, emptySet())
        assertTrue(ohneProbe.zeilen.contains(teilP.zeile))
        assertNull(FreigabenLogik.paketAbweichung(ohneProbe, listOf(befehl)))
        // Nichts gewaehlt oder probe-lauf ohne Angebot: nicht unterschreiben
        assertTrue(FreigabenLogik.paketAbweichung(FreigabenLogik.paketAuswahl(p, emptySet(), probe), listOf(befehl)) != null)
        val ohneAngebot = PaketAntwort(teile = listOf(teilP.copy(probeLauf = false, modus = "probe-lauf")))
        assertTrue(FreigabenLogik.paketAbweichung(ohneAngebot, listOf(befehl)) != null)
    }
}
