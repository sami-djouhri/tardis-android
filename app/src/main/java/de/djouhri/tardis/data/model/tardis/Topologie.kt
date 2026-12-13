package de.djouhri.tardis.data.model.tardis

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TopoStil(
    /** Token (Web-CSS ohne `--`), `basis` = Wirtsfarbe, null = hohl. */
    val fuellung: String? = null,
    val kontur: String = "muted",
    val strich: List<Float> = emptyList(),
    val deckkraft: Float = 1f,
)

@Serializable
data class TopoKette(
    val braucht: List<String> = emptyList(),
    @SerialName("braucht_weiter") val brauchtWeiter: List<String> = emptyList(),
    val betroffen: List<String> = emptyList(),
    @SerialName("betroffen_weiter") val betroffenWeiter: List<String> = emptyList(),
) {
    val leer: Boolean get() = braucht.isEmpty() && brauchtWeiter.isEmpty() && betroffen.isEmpty() && betroffenWeiter.isEmpty()
}

@Serializable
data class TopoKnoten(
    val id: String,
    val label: String = id,
    /** host | container | external | cluster */
    val art: String = "container",
    val wirt: String? = null,
    val gruppe: String? = null,
    /** ok | warn | bad | unknown */
    val ton: String = "unknown",
    val zustand: String? = null,
    @SerialName("zustand_grund") val zustandGrund: String? = null,
    /** laeuft | bewusst_aus | aus | unbekannt | auffaellig */
    val grob: String? = null,
    val grund: String? = null,
    val hinweis: String? = null,
    val meta: Map<String, String> = emptyMap(),
    @SerialName("ui_url") val uiUrl: String? = null,
    @SerialName("live_status") val liveStatus: String? = null,
    val ghost: Boolean = false,
    val x: Float = 0f,
    val y: Float = 0f,
    val r: Float = 4f,
    val farbe: String? = null,
    val stil: TopoStil = TopoStil(),
    /** kreis | sechseck | rundquadrat */
    val form: String = "kreis",
    val kette: TopoKette? = null,
    @SerialName("betroffen_durch") val betroffenDurch: List<String> = emptyList(),
)

@Serializable
data class TopoKante(
    val von: String,
    val nach: String,
    val art: String = "default",
    val beleg: String? = null,
    val label: String? = null,
    @SerialName("beleg_text") val belegText: String? = null,
    val farbe: String = "edge-base",
    val strich: List<Float> = emptyList(),
)

@Serializable
data class TopoInsel(
    val wirt: String,
    val farbe: String,
    val umriss: List<List<Float>> = emptyList(),
    val mitte: List<Float> = emptyList(),
)

@Serializable
data class TopoBuendel(
    val a: String,
    val b: String,
    val anzahl: Int = 0,
    val arten: Map<String, Int> = emptyMap(),
)

@Serializable
data class TopoZustandInfo(val wort: String = "", val satz: String = "", val stil: TopoStil = TopoStil(), val zahl: Int = 0)

@Serializable
data class TopoKantenInfo(val farbe: String = "edge-base", val strich: List<Float> = emptyList(), val wort: String = "")

@Serializable
data class TopoLegende(
    val zustaende: Map<String, TopoZustandInfo> = emptyMap(),
    val kanten: Map<String, TopoKantenInfo> = emptyMap(),
)

@Serializable
data class TopologieAnsicht(
    val version: Int = 1,
    val knoten: List<TopoKnoten> = emptyList(),
    val kanten: List<TopoKante> = emptyList(),
    val inseln: List<TopoInsel> = emptyList(),
    val buendel: List<TopoBuendel> = emptyList(),
    val legende: TopoLegende = TopoLegende(),
    val stand: String? = null,
    @SerialName("layout_fertig") val layoutFertig: Boolean = true,
)

@Serializable
data class TopoDurchspiel(
    val aus: List<String> = emptyList(),
    val folgen: Map<String, List<String>> = emptyMap(),
)

@Serializable
data class TopologieAuswahl(
    val id: String,
    @SerialName("umgebung_1") val umgebung1: List<String> = emptyList(),
    @SerialName("umgebung_2") val umgebung2: List<String> = emptyList(),
    val durchspiel: TopoDurchspiel = TopoDurchspiel(),
)
