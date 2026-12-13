package de.djouhri.tardis.navigation

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Die eine Gliederung (Tardis eins 1): `gliederung.json` ist die Quelle im
 * tardis-Repo, hier liegt ihre Kopie unter test/resources. Der Web-Test prüft,
 * dass die Kopie der Quelle gleicht; dieser Test prüft, dass die App ihr folgt.
 */
class GliederungTest {
    private val register by lazy {
        val text = checkNotNull(javaClass.classLoader?.getResourceAsStream("gliederung.json")) { "gliederung.json fehlt in test/resources" }
            .bufferedReader().readText()
        Json.parseToJsonElement(text).jsonObject["bereiche"]!!.jsonArray.map { it.jsonObject }
    }

    private fun inhalte(bereich: String, app: String): List<Pair<String, String>> =
        register.first { it["id"]!!.jsonPrimitive.content == bereich }["inhalte"]!!.jsonArray
            .map { it.jsonObject }
            .filter { it["app"]!!.jsonPrimitive.content == app }
            .map { it["id"]!!.jsonPrimitive.content to it["label"]!!.jsonPrimitive.content }

    @Test
    fun `fuenf Bereiche mit denselben Namen in derselben Reihenfolge`() {
        val soll = register.map { it["id"]!!.jsonPrimitive.content to it["label"]!!.jsonPrimitive.content }
        assertEquals(soll, Gliederung.bereiche.map { it.id to it.label })
        assertEquals(soll.map { it.second }, leistenNamen())
    }

    @Test
    fun `Betrieb hat genau die Ziele des Registers`() {
        assertEquals(inhalte("betrieb", "ziel"), Gliederung.betriebZiele.map { it.id to it.label })
    }

    @Test
    fun `Dienste und Uebersicht haben die Ziele des Registers`() {
        assertEquals(inhalte("dienste", "ziel"), Gliederung.diensteZiele.map { it.id to it.label })
        assertEquals(inhalte("uebersicht", "ziel"), Gliederung.uebersichtZiele.map { it.id to it.label })
    }

    @Test
    fun `Register kennt nur erlaubte Werte`() {
        for (b in register) for (i in b["inhalte"]!!.jsonArray.map { it.jsonObject }) {
            assertNotNull(listOf("ziel", "teil", "geplant", "web", "nein").firstOrNull { it == i["app"]!!.jsonPrimitive.content })
        }
    }
}
