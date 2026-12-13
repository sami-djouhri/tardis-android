package de.djouhri.tardis.data.model.tardis

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RisikoAus(
    val gemessen: Boolean = false,
    val fehler: String? = null,
    val score: Double? = null,
    val stufe: String? = null,
    val quelle: String? = null,
)

@Serializable
data class AbbildWirt(
    val wirt: String,
    val critical: Int? = null,
    val high: Int? = null,
    val abbilder: Int? = null,
    @SerialName("patchalter_tage") val patchalterTage: Double? = null,
)

@Serializable
data class AbbilderAus(
    val gemessen: Boolean = false,
    val fehler: String? = null,
    val grund: String? = null,
    val critical: Int? = null,
    val high: Int? = null,
    val wirte: List<AbbildWirt> = emptyList(),
)

@Serializable
data class IocWirt(
    val wirt: String,
    val erreicht: Boolean? = null,
    val kritisch: Int? = null,
    val neu: Int? = null,
    val root: Boolean? = null,
)

@Serializable
data class IocAus(
    val gemessen: Boolean = false,
    val fehler: String? = null,
    @SerialName("lauf_alter_h") val laufAlterH: Double? = null,
    val kritisch: Int? = null,
    val wirte: List<IocWirt> = emptyList(),
)

@Serializable
data class SicherheitAus(
    val risiko: RisikoAus = RisikoAus(),
    val abbilder: AbbilderAus = AbbilderAus(),
    val ioc: IocAus = IocAus(),
) {
    val nichtsGemessen: Boolean get() = !risiko.gemessen && !abbilder.gemessen && !ioc.gemessen
}

@Serializable
data class HeilAktion(
    val id: String,
    val titel: String,
    val ziel: String = "",
    val wirt: String? = null,
    val aktion: String? = null,
    val ausfuehrbar: Boolean = false,
    val grund: String? = null,
    val detail: String? = null,
    val status: String? = null,
    val health: String? = null,
    val blocker: List<String> = emptyList(),
    @SerialName("cooldown_bis") val cooldownBis: String? = null,
    @SerialName("letzter_lauf") val letzterLauf: String? = null,
)

@Serializable
data class HeilVerlauf(
    val id: String? = null,
    val ziel: String? = null,
    val aktion: String? = null,
    val ok: Boolean? = null,
    val fehler: String? = null,
    val zeit: String? = null,
)

@Serializable
data class HeilungAus(
    val gemessen: Boolean = false,
    val fehler: String? = null,
    @SerialName("last_sicher") val lastSicher: Boolean? = null,
    @SerialName("last_grund") val lastGrund: String? = null,
    val automatik: Boolean? = null,
    val aktionen: List<HeilAktion> = emptyList(),
    val diagnosen: List<HeilAktion> = emptyList(),
    val verlauf: List<HeilVerlauf> = emptyList(),
)

@Serializable
data class HeilErgebnis(val ok: Boolean, val meldung: String, val status: String? = null)

@Serializable
data class HausbusVorschlag(
    val titel: String,
    val schwere: String? = null,
    val detail: String? = null,
    val quelle: String? = null,
    val aktion: String? = null,
)

@Serializable
data class HausbusRegel(
    val id: String,
    val thema: String? = null,
    @SerialName("ereignisse_im_fenster") val ereignisseImFenster: Int? = null,
    val mindestens: Int? = null,
    @SerialName("fenster_s") val fensterS: Int? = null,
    @SerialName("mit_aktion") val mitAktion: Boolean = false,
)

@Serializable
data class HausbusAktion(
    val zeit: String? = null,
    val regel: String? = null,
    val werkzeug: String? = null,
    val status: String? = null,
)

@Serializable
data class HausbusAus(
    val gemessen: Boolean = false,
    val fehler: String? = null,
    val erreichbar: Boolean? = null,
    val stufe: String? = null,
    @SerialName("offene_freigaben") val offeneFreigaben: Int = 0,
    val vorschlaege: List<HausbusVorschlag> = emptyList(),
    val regeln: List<HausbusRegel> = emptyList(),
    val protokoll: List<HausbusAktion> = emptyList(),
)

@Serializable
data class SicherungsAuftrag(
    val id: Int? = null,
    val name: String,
    @SerialName("letzter_lauf") val letzterLauf: String? = null,
    @SerialName("alter_h") val alterH: Double? = null,
    @SerialName("groesse_bytes") val groesseBytes: Long? = null,
    val status: String? = null,
    @SerialName("dauer_s") val dauerS: Double? = null,
    val fehler: String? = null,
    val stufe: String? = null,
    val ton: String = "ok",
)

@Serializable
data class SicherungenAus(
    val gemessen: Boolean = false,
    val fehler: String? = null,
    val gesamt: Int? = null,
    val warnungen: Int? = null,
    val kritisch: Int? = null,
    val auftraege: List<SicherungsAuftrag> = emptyList(),
)

@Serializable
data class SichernErgebnis(val ok: Boolean, val meldung: String)

@Serializable
data class KapazitaetWirt(
    val wirt: String,
    val art: String = "host",
    val node: String? = null,
    @SerialName("ram_frei_bytes") val ramFreiBytes: Long? = null,
    @SerialName("ram_frei_prozent") val ramFreiProzent: Double? = null,
    val kerne: Double? = null,
    @SerialName("kerne_frei") val kerneFrei: Double? = null,
    @SerialName("platte_frei_bytes") val platteFreiBytes: Long? = null,
    @SerialName("platte_frei_prozent") val platteFreiProzent: Double? = null,
)

@Serializable
data class Datentraeger(
    val wirt: String,
    val geraet: String,
    val modell: String? = null,
    @SerialName("restlebensdauer_tage") val restlebensdauerTage: Double? = null,
    val sicherheit: String? = null,
)

@Serializable
data class KapazitaetAus(
    val gemessen: Boolean = false,
    val fehler: String? = null,
    @SerialName("fehlende_messungen") val fehlendeMessungen: List<String> = emptyList(),
    @SerialName("nicht_summieren") val nichtSummieren: String? = null,
    val wirte: List<KapazitaetWirt> = emptyList(),
    @SerialName("schlechtester_datentraeger") val schlechtesterDatentraeger: Datentraeger? = null,
) {
    /**
     * Echte Wirte mit ihren Gästen darunter. Die Zeilen werden nie summiert:
     * ein Gast meldet die Kerne seines Nodes, gedeckelt auf seine Zuteilung.
     */
    fun gruppen(): List<Pair<KapazitaetWirt, List<KapazitaetWirt>>> {
        val wirteEcht = wirte.filter { it.art != "gast" }.sortedBy { it.wirt }
        val gaeste = wirte.filter { it.art == "gast" }
        val zugeordnet = wirteEcht.map { w -> w to gaeste.filter { it.node == w.wirt }.sortedBy { it.wirt } }
        val ohne = gaeste.filter { g -> wirteEcht.none { it.wirt == g.node } }
        return if (ohne.isEmpty()) zugeordnet
        else zugeordnet + (KapazitaetWirt(wirt = "ohne Node", art = "host") to ohne)
    }
}

@Serializable
data class LeitstandPunkt(
    val rang: Int = 0,
    val stufe: String = "",
    val titel: String,
    val detail: String? = null,
    val owner: Boolean = false,
)

@Serializable
data class LeitstandAus(
    val gemessen: Boolean = false,
    val fehler: String? = null,
    val gelesen: Boolean? = null,
    val grund: String? = null,
    @SerialName("stand_vor_s") val standVorS: Int? = null,
    val hinweis: String? = null,
    val punkte: List<LeitstandPunkt> = emptyList(),
    val gesamt: Int? = null,
    @SerialName("owner_offen") val ownerOffen: Int? = null,
    val kritisch: List<String> = emptyList(),
    @SerialName("issues_offen") val issuesOffen: Int? = null,
)
