package de.djouhri.tardis.ui.topologie

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.djouhri.tardis.data.model.tardis.TopoKnoten
import de.djouhri.tardis.data.model.tardis.TopoStil
import de.djouhri.tardis.data.model.tardis.TopologieAnsicht
import de.djouhri.tardis.data.model.tardis.TopologieAuswahl
import de.djouhri.tardis.data.repository.TopologieRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// ── Palette: dieselben Werte wie die Web-Tokens (tardis/frontend/src/tokens) ──

internal object TopoPalette {
    private fun c(hex: Long, a: Float = 1f) = Color(hex).copy(alpha = a)
    val werte: Map<String, Color> = mapOf(
        "ok" to c(0xFF8FE3A0), "ok-soft" to c(0xFF8FE3A0, 0.12f),
        "warn" to c(0xFFFFE14D), "warn-soft" to c(0xFFFFE14D, 0.12f),
        "bad" to c(0xFFFF5A4E), "bad-soft" to c(0xFFFF5A4E, 0.14f),
        "info" to c(0xFFC2B6A2), "info-soft" to c(0xFFC2B6A2, 0.12f),
        "accent" to c(0xFFFFB000), "accent-soft" to c(0xFFFFB000, 0.14f),
        "muted" to c(0xFFC2B6A2), "dim" to c(0xFF948A78),
        "surface-2" to c(0xFF201C16), "surface-elev" to c(0xFF2E2920),
        "edge-base" to c(0xFFC2B6A2, 0.2f), "edge-hi" to c(0xFFFFB000, 0.7f),
        "text" to c(0xFFFBF3E6),
    )

    /** Hex-Farbe vom Server (`#ffb000`). */
    fun hex(s: String?): Color? = s?.removePrefix("#")?.takeIf { it.length == 6 }?.toLongOrNull(16)?.let { Color(0xFF000000 or it) }

    /** Token in Farbe; `basis` ist die Wirtsfarbe des Knotens. */
    fun farbe(token: String?, basis: Color): Color? = when (token) {
        null -> null
        "basis" -> basis
        else -> werte[token] ?: werte.getValue("muted")
    }
}

// ── Reine Hilfen (testbar, ohne Rechnung über Rohdaten) ──────────────

/** Auffällig wie im Web: gestört, Wirt schlecht, nicht geführt, aus oder mit betroffen. */
internal fun istAuffaellig(k: TopoKnoten): Boolean =
    k.ton == "bad" || k.ton == "warn" || k.ghost || k.betroffenDurch.isNotEmpty() || k.grob == "aus"

/** Sichtbare Knoten nach den Filtern; der gewählte bleibt immer im Bild. */
internal fun sichtbar(
    a: TopologieAnsicht,
    stillgelegteZeigen: Boolean,
    nurAuffaellig: Boolean,
    umgebung: Set<String>?,
    gewaehlt: String?,
): List<TopoKnoten> {
    val auffWirte = if (nurAuffaellig) a.knoten.filter(::istAuffaellig).mapNotNull { it.wirt }.toSet() else emptySet()
    return a.knoten.filter { k ->
        when {
            k.id == gewaehlt -> true
            umgebung != null -> k.id in umgebung
            !stillgelegteZeigen && k.zustand == "stillgelegt" -> false
            nurAuffaellig -> istAuffaellig(k) || (k.art == "host" && k.id in auffWirte)
            else -> true
        }
    }
}

internal fun sucheTreffer(a: TopologieAnsicht, anfrage: String): List<TopoKnoten> {
    val q = anfrage.trim().lowercase()
    if (q.isEmpty()) return emptyList()
    return a.knoten.filter { q in it.label.lowercase() || q in it.id.lowercase() || q in (it.wirt ?: "").lowercase() }
}

// ── ViewModel ──────────────────────────────────────────────────────────

data class TopologieZustand(
    val ansicht: TopologieAnsicht? = null,
    val laedt: Boolean = true,
    val fehler: String? = null,
)

@HiltViewModel
class TopologieViewModel @Inject constructor(private val repo: TopologieRepository) : ViewModel() {
    private val _zustand = MutableStateFlow(TopologieZustand())
    val zustand: StateFlow<TopologieZustand> = _zustand.asStateFlow()
    private val _auswahl = MutableStateFlow<TopologieAuswahl?>(null)
    val auswahl: StateFlow<TopologieAuswahl?> = _auswahl.asStateFlow()
    private var nachfrage: Job? = null

    init { laden() }

    /** Neu laden. Orte bleiben, wie sie sind, solange der Server dieselben liefert:
     *  Zoom und Verschiebung gehören der Fläche, das Bild springt nicht. */
    fun laden() {
        viewModelScope.launch {
            _zustand.value = _zustand.value.copy(laedt = true)
            repo.ansicht()
                .onSuccess { a ->
                    _zustand.value = TopologieZustand(a, false, null)
                    // Nach einem Strukturwechsel rechnet der Server das Layout noch.
                    nachfrage?.cancel()
                    if (!a.layoutFertig) nachfrage = viewModelScope.launch { delay(6_000); laden() }
                }
                .onFailure { e -> _zustand.value = _zustand.value.copy(laedt = false, fehler = e.message ?: "Topologie nicht erreichbar") }
        }
    }

    fun waehle(id: String?) {
        if (id == null) { _auswahl.value = null; return }
        if (_auswahl.value?.id == id) return
        viewModelScope.launch {
            repo.auswahl(id).onSuccess { _auswahl.value = it }.onFailure { _auswahl.value = null }
        }
    }
}

// ── Fläche ───────────────────────────────────────────────────────────

@Composable
fun TopologieScreen(
    viewModel: TopologieViewModel = hiltViewModel(),
    onOpenDetail: (String, String) -> Unit = { _, _ -> },
    /** Auffrischen alle 60 s, solange die Fläche sichtbar ist (im Test aus). */
    auffrischen: Boolean = true,
) {
    val z by viewModel.zustand.collectAsState()
    val auswahl by viewModel.auswahl.collectAsState()
    if (auffrischen) {
        val besitzer = LocalLifecycleOwner.current
        LaunchedEffect(besitzer) {
            besitzer.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) { delay(60_000); viewModel.laden() }
            }
        }
    }
    val a = z.ansicht
    when {
        a != null -> Karte(a, auswahl, onWaehle = viewModel::waehle, onOpenDetail = onOpenDetail)
        z.laedt -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Lade Topologie…") }
        else -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(z.fehler ?: "Topologie nicht erreichbar", color = TopoPalette.werte.getValue("bad"))
                TextButton(onClick = viewModel::laden) { Text("Erneut") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Karte(
    a: TopologieAnsicht,
    auswahl: TopologieAuswahl?,
    onWaehle: (String?) -> Unit,
    onOpenDetail: (String, String) -> Unit = { _, _ -> },
    startGewaehlt: String? = null,
) {
    var gewaehlt by rememberSaveable { mutableStateOf(startGewaehlt) }
    var durchspielId by rememberSaveable { mutableStateOf<String?>(null) }
    var anfrage by rememberSaveable { mutableStateOf("") }
    var nurAuffaellig by rememberSaveable { mutableStateOf(false) }
    var stillgelegteZeigen by rememberSaveable { mutableStateOf(false) }
    var umgebungStufe by rememberSaveable { mutableStateOf(0) }
    var legendeOffen by rememberSaveable { mutableStateOf(false) }
    var s by remember { mutableFloatStateOf(0f) }          // Bildpunkte je Welteinheit
    var versatz by remember { mutableStateOf(Offset.Zero) }
    var groesse by remember { mutableStateOf(IntSize.Zero) }
    val dichte = LocalDensity.current.density
    val messer = rememberTextMeasurer()

    LaunchedEffect(gewaehlt) { onWaehle(gewaehlt) }
    BackHandler(enabled = gewaehlt != null || durchspielId != null) {
        if (durchspielId != null) durchspielId = null else gewaehlt = null
    }

    val nach = remember(a) { a.knoten.associateBy { it.id } }
    fun name(id: String) = nach[id]?.label ?: id
    val wirtFarbe = remember(a) { a.knoten.filter { it.art == "host" }.associate { it.id to (TopoPalette.hex(it.farbe) ?: Color.Gray) } }
    fun basis(k: TopoKnoten) = TopoPalette.hex(k.farbe) ?: TopoPalette.werte.getValue("muted")

    val auswahlPasst = auswahl?.takeIf { it.id == gewaehlt }
    val umgebung = if (umgebungStufe > 0 && auswahlPasst != null)
        (if (umgebungStufe == 1) auswahlPasst.umgebung1 else auswahlPasst.umgebung2).toSet() else null
    val sicht = remember(a, stillgelegteZeigen, nurAuffaellig, umgebung, gewaehlt) {
        sichtbar(a, stillgelegteZeigen, nurAuffaellig, umgebung, gewaehlt)
    }
    val sichtIds = remember(sicht) { sicht.map { it.id }.toSet() }
    val vorgabeAnsicht = !nurAuffaellig && umgebung == null && !stillgelegteZeigen
    val treffer = remember(a, anfrage) { sucheTreffer(a, anfrage) }
    val trefferIds = remember(treffer) { treffer.map { it.id }.toSet() }
    val gw = gewaehlt?.let { nach[it] }
    val kette = gw?.kette
    val relevant: Set<String>? = gw?.let { k ->
        val nachbarn = a.kanten.filter { it.von == k.id || it.nach == k.id }.map { if (it.von == k.id) it.nach else it.von }
        (nachbarn + k.id + kette?.braucht.orEmpty() + kette?.brauchtWeiter.orEmpty() + kette?.betroffen.orEmpty() + kette?.betroffenWeiter.orEmpty()).toSet()
    }
    val durchspiel = auswahlPasst?.durchspiel?.takeIf { durchspielId != null && durchspielId == auswahlPasst.id }
    val ausSet = durchspiel?.aus?.toSet()
    val folgen = durchspiel?.folgen?.keys

    // Einpassen beim Öffnen und wenn sich das sichtbare Bild ändert (Filter, Umgebung).
    fun einpassen() {
        if (groesse.width == 0 || sicht.isEmpty()) return
        val x0 = sicht.minOf { it.x - it.r }; val x1 = sicht.maxOf { it.x + it.r }
        val y0 = sicht.minOf { it.y - it.r }; val y1 = sicht.maxOf { it.y + it.r }
        val rand = 24f * dichte
        val neu = min((groesse.width - 2 * rand) / max(1f, x1 - x0), (groesse.height - 2 * rand) / max(1f, y1 - y0)).coerceIn(0.05f, 8f * dichte)
        s = neu
        versatz = Offset(groesse.width / 2f - (x0 + x1) / 2f * neu, groesse.height / 2f - (y0 + y1) / 2f * neu)
    }
    LaunchedEffect(groesse, sichtIds.size, umgebungStufe, nurAuffaellig) { einpassen() }
    fun zeige(id: String) {
        val k = nach[id] ?: return
        gewaehlt = id
        if (s > 0f) versatz = Offset(groesse.width / 2f - k.x * s, groesse.height / 3f - k.y * s)
    }

    val schrift = TopoPalette.werte.getValue("text")
    val leise = TopoPalette.werte.getValue("dim")
    val namen: Map<String, TextLayoutResult> = remember(a, messer) {
        a.knoten.associate { k ->
            val wirt = k.art == "host"
            k.id to messer.measure(k.label, TextStyle(color = if (wirt) schrift else leise, fontSize = if (wirt) 12.sp else 9.sp))
        }
    }
    val zahlen: Map<String, TextLayoutResult> = remember(a, messer) {
        a.buendel.associate { b -> "${b.a}|${b.b}" to messer.measure("${b.anzahl}", TextStyle(color = schrift, fontSize = 9.sp)) }
    }

    Column(Modifier.fillMaxSize()) {
        // Werkzeuge: Suche, Filter, Umgebung, Legende.
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
            OutlinedTextField(
                value = anfrage, onValueChange = { anfrage = it.take(80) }, singleLine = true,
                placeholder = { Text("Knoten suchen") }, modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(nurAuffaellig, { nurAuffaellig = !nurAuffaellig }, label = { Text("Nur Auffälliges (${a.knoten.count(::istAuffaellig)})") })
                FilterChip(umgebungStufe > 0, { umgebungStufe = (umgebungStufe + 1) % 3 },
                    label = { Text(if (umgebungStufe == 0) "Umgebung: alles" else "Umgebung: $umgebungStufe Stufe" + if (umgebungStufe == 2) "n" else "") },
                    enabled = gewaehlt != null || umgebungStufe > 0)
                FilterChip(stillgelegteZeigen, { stillgelegteZeigen = !stillgelegteZeigen }, label = { Text("Stillgelegte") })
                FilterChip(legendeOffen, { legendeOffen = !legendeOffen }, label = { Text("Legende") })
                FilterChip(false, { einpassen() }, label = { Text("Einpassen") })
            }
        }
        if (treffer.isNotEmpty() && gewaehlt == null) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                treffer.take(20).forEach { t -> AssistChip(onClick = { zeige(t.id) }, label = { Text(t.label) }) }
            }
        }
        if (legendeOffen) Legende(a)

        Box(Modifier.weight(1f).fillMaxWidth()) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .onSizeChanged { groesse = it }
                    .semantics { contentDescription = "Karte der Wirte und Dienste, mit zwei Fingern zoomen" }
                    .pointerInput(a) {
                        detectTransformGestures { mitte, schieben, faktor, _ ->
                            val neu = (s * faktor).coerceIn(0.03f, 12f * dichte)
                            versatz = mitte - (mitte - versatz) * (neu / s) + schieben
                            s = neu
                        }
                    }
                    .pointerInput(a, sichtIds) {
                        detectTapGestures { tipp ->
                            if (s <= 0f) return@detectTapGestures
                            val welt = (tipp - versatz) / s
                            val naechster = sicht.minByOrNull { hypot(it.x - welt.x, it.y - welt.y) }
                                ?.takeIf { hypot(it.x - welt.x, it.y - welt.y) * s < max(22.dp.toPx(), it.r * s) }
                            gewaehlt = naechster?.id
                        }
                    },
            ) {
                if (s <= 0f) return@Canvas
                fun p(x: Float, y: Float) = Offset(versatz.x + x * s, versatz.y + y * s)
                val fokus = durchspiel == null && relevant == null && trefferIds.isEmpty()

                // Inseln (Vorgabe-Ansicht, ohne Fokus voll, sonst leise).
                if (vorgabeAnsicht) for (ins in a.inseln) {
                    if (ins.umriss.size < 3) continue
                    val f = TopoPalette.hex(ins.farbe) ?: continue
                    val pfad = Path().apply {
                        ins.umriss.forEachIndexed { i, q -> val o = p(q[0], q[1]); if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }
                        close()
                    }
                    drawPath(pfad, f.copy(alpha = if (fokus) 0.07f else 0.03f), style = Fill)
                    drawPath(pfad, f.copy(alpha = if (fokus) 0.35f else 0.15f), style = Stroke(1.2f * dichte))
                }

                // Kanten.
                val zwischenWirten = vorgabeAnsicht && fokus
                for (e in a.kanten) {
                    if (e.von !in sichtIds || e.nach !in sichtIds) continue
                    if (vorgabeAnsicht && e.art == "gehoert") continue  // sagt die Insel
                    val v = nach[e.von] ?: continue; val n = nach[e.nach] ?: continue
                    val quer = v.wirt != null && n.wirt != null && v.wirt != n.wirt && v.art != "external" && n.art != "external"
                    val anGewaehlt = gewaehlt != null && (e.von == gewaehlt || e.nach == gewaehlt)
                    val imSpiel = ausSet != null && (e.von in ausSet || e.nach in ausSet)
                    val grund = TopoPalette.werte[e.farbe] ?: TopoPalette.werte.getValue("edge-base")
                    val alpha = when {
                        anGewaehlt || imSpiel -> 0.95f
                        !fokus -> 0.08f
                        zwischenWirten && quer -> 0.12f
                        else -> 0.55f
                    }
                    // Die Grundkante (edge-base) traegt ihre eigene, leise Deckkraft.
                    val farbe = if (anGewaehlt) TopoPalette.werte.getValue("edge-hi")
                        else grund.copy(alpha = if (e.farbe == "edge-base") min(grund.alpha * 2f, alpha) else alpha)
                    val strich = e.strich.takeIf { it.isNotEmpty() }?.map { it * dichte }?.toFloatArray()
                    drawLine(farbe, p(v.x, v.y), p(n.x, n.y), strokeWidth = (if (anGewaehlt) 1.6f else 1f) * dichte,
                        pathEffect = strich?.let { PathEffect.dashPathEffect(it) })
                }
                // Bündel zwischen Wirten mit Zahl, solange nichts gewählt ist.
                if (zwischenWirten) {
                    val mitten = a.inseln.associate { it.wirt to it.mitte }
                    for (b in a.buendel) {
                        val ma = mitten[b.a]?.takeIf { it.size == 2 } ?: continue
                        val mb = mitten[b.b]?.takeIf { it.size == 2 } ?: continue
                        val o1 = p(ma[0], ma[1]); val o2 = p(mb[0], mb[1])
                        drawLine(TopoPalette.werte.getValue("muted").copy(alpha = 0.45f), o1, o2, strokeWidth = (1f + min(5f, b.anzahl / 3f)) * dichte)
                        val m = (o1 + o2) / 2f
                        val t = zahlen["${b.a}|${b.b}"] ?: continue
                        drawCircle(TopoPalette.werte.getValue("surface-2"), radius = max(t.size.width, t.size.height) * 0.75f, center = m)
                        drawText(t, topLeft = Offset(m.x - t.size.width / 2f, m.y - t.size.height / 2f))
                    }
                }

                // Knoten.
                for (k in sicht) {
                    val o = p(k.x, k.y)
                    val r = max(2f * dichte, k.r * s)
                    if (o.x < -60 || o.y < -60 || o.x > size.width + 60 || o.y > size.height + 60) continue
                    val gedimmt = when {
                        durchspiel != null -> k.id !in ausSet.orEmpty() && k.id !in folgen.orEmpty()
                        relevant != null -> k.id !in relevant
                        trefferIds.isNotEmpty() -> k.id !in trefferIds
                        else -> false
                    }
                    val stil = if (ausSet?.contains(k.id) == true) TopoStil("bad", "bad") else k.stil
                    knoten(k, o, r, stil, basis(k), if (gedimmt) 0.2f else 1f, dichte)
                    val ring = when {
                        folgen?.contains(k.id) == true -> TopoPalette.werte.getValue("warn")
                        k.id == gewaehlt -> TopoPalette.werte.getValue("accent")
                        durchspiel == null && k.betroffenDurch.isNotEmpty() -> TopoPalette.werte.getValue("warn")
                        else -> null
                    }
                    if (ring != null && !gedimmt) drawCircle(ring, radius = r + 3f * dichte, center = o, style = Stroke(1.6f * dichte))
                }

                // Namen in Bildschirmgröße: Wirte immer, Dienste ab genug Zoom
                // oder wenn es gerade um sie geht.
                val alleNamen = s >= 1.1f * dichte
                val hervor: Set<String> = when {
                    durchspiel != null -> (ausSet.orEmpty() + folgen.orEmpty()).takeIf { it.size <= 40 }.orEmpty()
                    relevant != null -> relevant
                    trefferIds.isNotEmpty() -> trefferIds.takeIf { it.size <= 40 }.orEmpty()
                    else -> emptySet()
                }
                for (k in sicht) {
                    if (k.art != "host" && !alleNamen && k.id !in hervor) continue
                    val t = namen[k.id] ?: continue
                    val o = p(k.x, k.y)
                    val bx = o.x - t.size.width / 2f
                    val by = o.y + max(2f * dichte, k.r * s) + 2f * dichte
                    if (bx < -t.size.width || by < -40 || bx > size.width || by > size.height) continue
                    drawText(t, topLeft = Offset(bx, by))
                }
            }

            if (durchspiel != null && gw != null) {
                DurchspielBand(gw, durchspiel.aus, durchspiel.folgen.keys.sortedBy { name(it) }, ::name, Modifier.align(Alignment.BottomCenter)) { durchspielId = null }
            }
        }

        if (gw != null) {
            Blatt(
                k = gw, a = a, name = ::name, durchspielAktiv = durchspielId == gw.id,
                onDurchspiel = { durchspielId = if (durchspielId == gw.id) null else gw.id },
                onSpring = { zeige(it) },
                onOpenDetail = onOpenDetail,
                onSchliessen = { gewaehlt = null; durchspielId = null },
            )
        }
    }
}

/** Ein Knoten nach seinem Stil vom Server: Form, Füllung (null = hohl), Kontur, Strich. */
private fun DrawScope.knoten(k: TopoKnoten, o: Offset, r: Float, stil: TopoStil, basis: Color, dimm: Float, dichte: Float) {
    val alpha = stil.deckkraft * dimm
    val fuell = TopoPalette.farbe(stil.fuellung, basis)
    val kontur = TopoPalette.farbe(stil.kontur, basis) ?: basis
    val strich = stil.strich.takeIf { it.isNotEmpty() }?.map { it * dichte }?.toFloatArray()
    val linie = Stroke(width = 1.4f * dichte, pathEffect = strich?.let { PathEffect.dashPathEffect(it) })
    when (k.form) {
        "sechseck" -> {
            val pfad = Path().apply {
                for (i in 0 until 6) {
                    val w = PI / 6 + i * PI / 3
                    val x = o.x + r * 1.12f * cos(w).toFloat(); val y = o.y + r * 1.12f * sin(w).toFloat()
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
            fuell?.let { drawPath(pfad, it.copy(alpha = it.alpha * alpha)) }
            drawPath(pfad, kontur.copy(alpha = kontur.alpha * alpha), style = linie)
        }
        "rundquadrat" -> {
            val ecke = CornerRadius(r * 0.42f)
            fuell?.let { drawRoundRect(it.copy(alpha = it.alpha * alpha), Offset(o.x - r, o.y - r), Size(2 * r, 2 * r), ecke) }
            drawRoundRect(kontur.copy(alpha = kontur.alpha * alpha), Offset(o.x - r, o.y - r), Size(2 * r, 2 * r), ecke, style = linie)
        }
        else -> {
            fuell?.let { drawCircle(it.copy(alpha = it.alpha * alpha), radius = r, center = o) }
            drawCircle(kontur.copy(alpha = kontur.alpha * alpha), radius = r, center = o, style = linie)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legende(a: TopologieAnsicht) {
    Surface(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                a.legende.zustaende.filterValues { it.zahl > 0 }.forEach { (_, z) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val f = TopoPalette.farbe(z.stil.fuellung, TopoPalette.werte.getValue("accent"))
                        val kt = TopoPalette.farbe(z.stil.kontur, TopoPalette.werte.getValue("accent")) ?: Color.Gray
                        Canvas(Modifier.size(10.dp)) {
                            f?.let { drawCircle(it) }
                            drawCircle(kt, style = Stroke(1.5f * density))
                        }
                        Spacer(Modifier.width(4.dp))
                        Text("${z.wort} ${z.zahl}", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                a.legende.kanten.values.forEach { kt ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val f = TopoPalette.werte[kt.farbe] ?: Color.Gray
                        Canvas(Modifier.width(18.dp).size(width = 18.dp, height = 8.dp)) {
                            val strich = kt.strich.takeIf { it.isNotEmpty() }?.map { it * density }?.toFloatArray()
                            drawLine(f, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), strokeWidth = 1.5f * density,
                                pathEffect = strich?.let { PathEffect.dashPathEffect(it) })
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(kt.wort, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Text("Fläche = Wirt, Zahl = gebündelte Kanten, Größe = Zahl der Verbindungen", style = MaterialTheme.typography.labelSmall,
                color = TopoPalette.werte.getValue("dim"))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DurchspielBand(start: TopoKnoten, aus: List<String>, folgen: List<String>, name: (String) -> String, modifier: Modifier, onEnde: () -> Unit) {
    val wirt = start.art == "host" || start.art == "external"
    val mit = aus.size - 1
    Surface(modifier.fillMaxWidth().padding(10.dp), shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 4.dp) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Gedankenspiel: ${start.label} aus", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                TextButton(onClick = onEnde) { Text("Beenden") }
            }
            Text(
                when {
                    wirt -> "$mit ${if (mit == 1) "Dienst" else "Dienste"} darauf fallen weg" + if (folgen.isNotEmpty()) ", dazu ${folgen.size} auf anderen Wirten." else "."
                    folgen.isNotEmpty() -> "${folgen.size} ${if (folgen.size == 1) "Dienst fällt" else "Dienste fallen"} mit aus."
                    else -> "Nichts fällt mit aus."
                },
                style = MaterialTheme.typography.bodySmall,
            )
            if (folgen.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                folgen.take(14).forEach { Text(name(it), style = MaterialTheme.typography.labelSmall, color = TopoPalette.werte.getValue("warn")) }
                if (folgen.size > 14) Text("+${folgen.size - 14}", style = MaterialTheme.typography.labelSmall)
            }
            Text("Nur Anzeige, nichts wird gestoppt. Zählt die Abhängigkeiten aus der control-map und die belegten.",
                style = MaterialTheme.typography.labelSmall, color = TopoPalette.werte.getValue("dim"))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Blatt(
    k: TopoKnoten,
    a: TopologieAnsicht,
    name: (String) -> String,
    durchspielAktiv: Boolean,
    onDurchspiel: () -> Unit,
    onSpring: (String) -> Unit,
    onOpenDetail: (String, String) -> Unit,
    onSchliessen: () -> Unit,
) {
    val zustandSatz = k.zustand?.let { a.legende.zustaende[it]?.satz }
        ?: when (k.ton) { "bad" -> "Gestört."; "warn" -> "Auffällig."; "ok" -> "In Ordnung."; else -> null }
    Surface(Modifier.fillMaxWidth().heightIn(max = 320.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(k.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = onSchliessen) { Text("Schließen") }
            }
            zustandSatz?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            (k.grund ?: k.zustandGrund)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = TopoPalette.werte.getValue("warn")) }
            if (k.betroffenDurch.isNotEmpty()) {
                Text("Läuft, braucht aber ${k.betroffenDurch.joinToString(", ") { name(it) }}, das gerade aus ist.",
                    style = MaterialTheme.typography.bodySmall, color = TopoPalette.werte.getValue("warn"))
            }
            k.hinweis?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = TopoPalette.werte.getValue("dim")) }
            k.kette?.takeIf { !it.leer }?.let { kt ->
                Text("Ausfall-Kette", style = MaterialTheme.typography.labelLarge)
                listOf(
                    "Braucht" to kt.braucht, "Braucht dahinter" to kt.brauchtWeiter,
                    "Fällt mit aus" to kt.betroffen, "Fällt dahinter mit aus" to kt.betroffenWeiter,
                ).filter { it.second.isNotEmpty() }.forEach { (titel, ids) ->
                    Text("$titel (${ids.size})", style = MaterialTheme.typography.labelSmall, color = TopoPalette.werte.getValue("dim"))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ids.forEach { id -> AssistChip(onClick = { onSpring(id) }, label = { Text(name(id)) }) }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (k.art != "cluster") {
                    TextButton(onClick = onDurchspiel) { Text(if (durchspielAktiv) "Gedankenspiel beenden" else "Ausfall durchspielen") }
                }
                val container = k.meta["container"]
                if (k.art == "container" && container != null && k.wirt != null) {
                    TextButton(onClick = { onOpenDetail(k.wirt, container) }) { Text("Dienst öffnen") }
                }
            }
            k.meta.filterKeys { it != "container" }.entries.take(10).forEach { (s, w) ->
                Row { Text(s, style = MaterialTheme.typography.labelSmall, color = TopoPalette.werte.getValue("dim"), modifier = Modifier.width(110.dp)); Text(w, style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}
