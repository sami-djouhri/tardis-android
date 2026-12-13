package de.djouhri.tardis.data.update

import de.djouhri.tardis.data.model.tardis.AppVersion
import de.djouhri.tardis.data.model.tardis.Neuigkeit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Gleiche Faelle wie NeuigkeitenTest in saganta-apps core. */
class NeuigkeitenTest {
    private val v = AppVersion(
        versionCode = 7, versionName = "2.0.7", changelog = "Sieben",
        neuigkeiten = listOf(Neuigkeit(5, "2.0.5", "Fuenf"), Neuigkeit(7, "2.0.7", "Sieben"), Neuigkeit(6, "2.0.6", "Sechs")),
    )

    @Test fun `uebersprungene Fassungen erscheinen alle, neueste zuerst`() {
        val l = Neuigkeiten.zwischen(Neuigkeiten.von(v), 5, 7)
        assertEquals("2.0.7\nSieben\n\n2.0.6\nSechs", Neuigkeiten.alsText(l))
    }

    @Test fun `ohne Liste gilt changelog`() {
        assertEquals(listOf(Neuigkeit(7, "2.0.7", "Sieben")), Neuigkeiten.von(v.copy(neuigkeiten = emptyList())))
    }

    @Test fun `Was ist neu nach Update, nicht nach Neuinstallation`() {
        val l = Neuigkeiten.von(v)
        assertEquals(listOf(7, 6), Neuigkeiten.nachUpdate(l, 5, 7, true).map { it.versionCode })
        assertEquals(listOf(7), Neuigkeiten.nachUpdate(l, null, 7, true).map { it.versionCode })
        assertTrue(Neuigkeiten.nachUpdate(l, null, 7, false).isEmpty())
        assertTrue(Neuigkeiten.nachUpdate(l, 7, 7, true).isEmpty())
    }
}
