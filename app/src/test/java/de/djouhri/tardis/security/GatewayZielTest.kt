package de.djouhri.tardis.security

import org.junit.Assert.assertEquals
import org.junit.Test

class GatewayZielTest {

    @Test
    fun `mit zertifikat geht die klartext-lane auf mtls`() {
        assertEquals(GatewayZiel.MTLS, GatewayZiel.datenZiel("http://192.0.2.10:8140", hatZertifikat = true))
        assertEquals(GatewayZiel.MTLS, GatewayZiel.datenZiel("http://192.0.2.10:8140/", hatZertifikat = true))
    }

    @Test
    fun `ohne zertifikat bleibt es beim koppeln auf der klartext-lane`() {
        assertEquals("http://192.0.2.10:8140", GatewayZiel.datenZiel("http://192.0.2.10:8140", hatZertifikat = false))
    }

    @Test
    fun `andere adressen bleiben unangetastet`() {
        for (url in listOf(
            "http://127.0.0.1:8140",          // Platzhalter im oeffentlichen Bau
            "https://192.0.2.10:8443",          // schon mTLS
            "http://192.0.2.10:8444",           // anderer Port
            "http://192.0.2.10:8140",           // anderer Rechner
            "kein url",
        )) {
            assertEquals(url, GatewayZiel.datenZiel(url, hatZertifikat = true))
        }
    }
}
