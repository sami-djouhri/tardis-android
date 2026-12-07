package de.djouhri.tardis.security

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.util.Base64

object TokenAblauf {

    /** Ab so vielen Resttagen erscheint das Band. */
    const val VORWARNUNG_TAGE = 5

    private const val TAG_S = 86_400L

    /** `exp` (Unix-Sekunden) aus dem JWT, oder null bei unlesbarem Token. */
    fun ablaufSekunden(jwt: String?): Long? {
        val teile = jwt?.split('.') ?: return null
        if (teile.size != 3) return null
        return runCatching {
            val json = String(Base64.getUrlDecoder().decode(teile[1].trimEnd('=')), Charsets.UTF_8)
            Json.parseToJsonElement(json).jsonObject["exp"]?.jsonPrimitive?.longOrNull
        }.getOrNull()
    }

    fun hinweis(jwt: String?, jetztSekunden: Long): String? {
        val exp = ablaufSekunden(jwt) ?: return null
        val rest = exp - jetztSekunden
        if (rest <= 0 || rest > VORWARNUNG_TAGE * TAG_S) return null
        val tage = rest / TAG_S
        val wann = when (tage) {
            0L -> "heute"
            1L -> "morgen"
            else -> "in $tage Tagen"
        }
        return "Kopplung läuft $wann ab. Antippen und in den Einstellungen neu koppeln"
    }
}
