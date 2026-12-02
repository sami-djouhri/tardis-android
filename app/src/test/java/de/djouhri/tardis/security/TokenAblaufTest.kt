package de.djouhri.tardis.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Base64

class TokenAblaufTest {

    private fun jwt(nutzteil: String): String {
        val b = Base64.getUrlEncoder().withoutPadding()
        return b.encodeToString("""{"alg":"HS256"}""".toByteArray()) + "." +
            b.encodeToString(nutzteil.toByteArray()) + ".signatur"
    }

    private val jetzt = 1_800_000_000L
    private val tag = 86_400L

    @Test
    fun liestExp() {
        assertEquals(1_234L, TokenAblauf.ablaufSekunden(jwt("""{"sub":"a","exp":1234}""")))
    }

    @Test
    fun unlesbarIstNull() {
        assertNull(TokenAblauf.ablaufSekunden(null))
        assertNull(TokenAblauf.ablaufSekunden("kein.jwt"))
        assertNull(TokenAblauf.ablaufSekunden("a.%%%.c"))
        assertNull(TokenAblauf.ablaufSekunden(jwt("""{"sub":"a"}""")))
    }

    @Test
    fun weitWegKeinHinweis() {
        assertNull(TokenAblauf.hinweis(jwt("""{"exp":${jetzt + 6 * tag}}"""), jetzt))
    }

    @Test
    fun abgelaufenKeinHinweis() {
        assertNull(TokenAblauf.hinweis(jwt("""{"exp":${jetzt - 1}}"""), jetzt))
    }

    @Test
    fun hinweisTexte() {
        assertEquals(
            "Kopplung läuft in 5 Tagen ab. Antippen und in den Einstellungen neu koppeln",
            TokenAblauf.hinweis(jwt("""{"exp":${jetzt + 5 * tag}}"""), jetzt),
        )
        assertEquals(
            "Kopplung läuft morgen ab. Antippen und in den Einstellungen neu koppeln",
            TokenAblauf.hinweis(jwt("""{"exp":${jetzt + tag + 60}}"""), jetzt),
        )
        assertEquals(
            "Kopplung läuft heute ab. Antippen und in den Einstellungen neu koppeln",
            TokenAblauf.hinweis(jwt("""{"exp":${jetzt + 3600}}"""), jetzt),
        )
    }
}
