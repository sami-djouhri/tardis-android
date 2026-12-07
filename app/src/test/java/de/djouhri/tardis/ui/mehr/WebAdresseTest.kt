package de.djouhri.tardis.ui.mehr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WebAdresseTest {
    @Test
    fun ohneGatewayPortUndMitHttps() {
        assertEquals("https://10.0.0.9/#topologie", webAdresse("http://10.0.0.9:8140", "#topologie"))
    }

    @Test
    fun oeffentlicherBauHatKeinenLink() {
        assertNull(webAdresse("http://127.0.0.1:8140", "#topologie"))
        assertNull(webAdresse("http://localhost:8140", "#topologie"))
    }

    @Test
    fun kaputteAdresseHatKeinenLink() {
        assertNull(webAdresse("kein url", "#topologie"))
        assertNull(webAdresse("", "#topologie"))
    }
}
