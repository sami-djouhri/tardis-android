package de.djouhri.tardis.ui.topologie

import de.djouhri.tardis.data.repository.TopologieRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Vertrag mit Tardis: die Beispielantwort (`src/main/resources/
 * topologie-ansicht.beispiel.json`, Quelle `tardis/topologie-ansicht.beispiel.json`,
 * dort gegen die Rechnung geprüft) muss sich lesen lassen und das enthalten,
 * was die Karte zeichnet. Ändert der Server ein Feld, wird dieser Test rot,
 * nicht die Karte leer.
 */
class TopologieBeispielTest {
    private val a = TopologieRepository.beispiel()
    private val k = a.knoten.associateBy { it.id }

    @Test
    fun liestKnotenKantenInselnUndLegende() {
        assertEquals(89, a.knoten.size)
        assertEquals(101, a.kanten.size)
        assertEquals(7, a.inseln.size)
        assertTrue(a.layoutFertig)
        assertTrue(a.legende.zustaende.getValue("gestoert").zahl >= 1)
        assertTrue(a.knoten.all { it.r > 0f && it.x.isFinite() && it.y.isFinite() })
    }

    @Test
    fun gestoerterDienstUndKette() {
        assertEquals("gestoert", k.getValue("dienst-a05").zustand)
        assertEquals("bad", k.getValue("dienst-a05").stil.kontur)
        val a01 = k.getValue("dienst-a01")
        assertEquals(listOf("dienst-a05"), a01.kette?.braucht)
        assertEquals(listOf("dienst-a03", "app-b03"), a01.kette?.betroffen)
        assertEquals(listOf("dienst-a05"), a01.betroffenDurch)
    }

    @Test
    fun wirteHabenFarbeUndFormen() {
        val alpha = k.getValue("alpha")
        assertEquals("host", alpha.art)
        assertTrue(alpha.farbe!!.startsWith("#"))
        assertEquals("sechseck", a.knoten.first { it.art == "cluster" }.form)
        assertEquals("rundquadrat", a.knoten.first { it.art == "external" }.form)
    }

    @Test
    fun filterRechnenNichtsUndBehaltenDieAuswahl() {
        val alle = sichtbar(a, stillgelegteZeigen = true, nurAuffaellig = false, umgebung = null, gewaehlt = null)
        assertEquals(a.knoten.size, alle.size)
        val auff = sichtbar(a, stillgelegteZeigen = false, nurAuffaellig = true, umgebung = null, gewaehlt = null)
        assertTrue(auff.any { it.id == "dienst-a05" })
        assertFalse(auff.any { it.zustand == "laeuft" && it.betroffenDurch.isEmpty() && it.art == "container" })
        val nah = sichtbar(a, false, false, setOf("dienst-a01", "dienst-a05"), gewaehlt = "dienst-a01")
        assertEquals(setOf("dienst-a01", "dienst-a05"), nah.map { it.id }.toSet())
    }

    @Test
    fun sucheFindetNachNameUndWirt() {
        assertTrue(sucheTreffer(a, "app-b0").all { "app-b0" in it.label })
        assertTrue(sucheTreffer(a, "  ").isEmpty())
    }

    @Test
    fun paletteKenntAlleTokensDerAntwort() {
        val tokens = a.knoten.flatMap { listOfNotNull(it.stil.fuellung, it.stil.kontur) }.toSet() - "basis" +
            a.kanten.map { it.farbe }
        assertTrue("unbekannt: ${tokens - TopoPalette.werte.keys}", (tokens - TopoPalette.werte.keys).isEmpty())
    }
}
