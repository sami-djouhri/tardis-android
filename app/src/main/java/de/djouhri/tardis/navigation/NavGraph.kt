package de.djouhri.tardis.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.graphics.Color
import de.djouhri.tardis.ui.theme.einblenden
import de.djouhri.tardis.ui.theme.glitch
import de.djouhri.tardis.ui.theme.glut
import de.djouhri.tardis.ui.theme.rememberGlitch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import de.djouhri.tardis.ui.abruf.AbrufScreen
import de.djouhri.tardis.ui.backups.BackupsScreen
import de.djouhri.tardis.ui.owner.OwnerScreen
import de.djouhri.tardis.ui.sprache.SprachBlatt
import de.djouhri.tardis.data.local.StandSpeicher
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import de.djouhri.tardis.ui.alarme.AlarmeScreen
import de.djouhri.tardis.ui.alarme.AlarmeViewModel
import de.djouhri.tardis.meldungen.MeldungenLogik
import de.djouhri.tardis.ui.meldungen.MeldungenScreen
import de.djouhri.tardis.ui.inbox.InboxScreen
import de.djouhri.tardis.freigaben.FreigabenLogik
import de.djouhri.tardis.ui.freigaben.FreigabenScreen
import de.djouhri.tardis.ui.freigaben.FreigabenViewModel
import kotlinx.coroutines.delay
import de.djouhri.tardis.ui.overview.OverviewScreen
import de.djouhri.tardis.ui.reliability.ReliabilityScreen
import de.djouhri.tardis.ui.wirte.WirteScreen
import de.djouhri.tardis.ui.betrieb.BetriebScreen
import de.djouhri.tardis.ui.betrieb.HausbusScreen
import de.djouhri.tardis.ui.betrieb.HeilungScreen
import de.djouhri.tardis.ui.betrieb.KapazitaetScreen
import de.djouhri.tardis.ui.betrieb.LeitstandScreen
import de.djouhri.tardis.ui.betrieb.SicherheitScreen
import de.djouhri.tardis.ui.topologie.TopologieScreen
import de.djouhri.tardis.ui.services.ServiceDetailScreen
import de.djouhri.tardis.ui.services.ServicesScreen
import de.djouhri.tardis.ui.settings.SettingsScreen
import de.djouhri.tardis.ui.update.UpdateBanner
import de.djouhri.tardis.ui.update.UpdateViewModel
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.serialization.Serializable

@Serializable object OverviewRoute
@Serializable object ServicesRoute
@Serializable object AlarmeRoute
@Serializable object AbrufRoute
@Serializable object InboxRoute
@Serializable object SettingsRoute
@Serializable object ReliabilityRoute
@Serializable object BetriebRoute
@Serializable object TopologieRoute
@Serializable object SicherheitRoute
@Serializable object HeilungRoute
@Serializable object HausbusRoute
@Serializable object KapazitaetRoute
@Serializable object LeitstandRoute
@Serializable object WirteRoute
@Serializable object FreigabenRoute
@Serializable object BackupsRoute
@Serializable object OwnerRoute
@Serializable object MeldungenRoute

/** Reicht den Speicher-Zustand an das Band „Ohne Verbindung" (2.0.25). */
@HiltViewModel
class OfflineViewModel @Inject constructor(speicher: StandSpeicher) : ViewModel() {
    val ausSpeicher = speicher.ausSpeicher
}
@Serializable data class ServiceDetailRoute(val host: String, val name: String)

private data class TopLevelDest(
    val label: String,
    val route: Any,
    val icon: ImageVector,
)

private val topLevelDests = Gliederung.bereiche.map { b ->
    when (b.id) {
        "uebersicht" -> TopLevelDest(b.label, OverviewRoute, Icons.Filled.Dashboard)
        "freigaben" -> TopLevelDest(b.label, FreigabenRoute, Icons.Filled.VerifiedUser)
        "dienste" -> TopLevelDest(b.label, ServicesRoute, Icons.Filled.Storage)
        "betrieb" -> TopLevelDest(b.label, BetriebRoute, Icons.Filled.Build)
        else -> TopLevelDest(b.label, TopologieRoute, Icons.Filled.Hub)
    }
}

/** Namen der Leiste, für den Gliederungstest ohne Compose. */
internal fun leistenNamen(): List<String> = topLevelDests.map { it.label }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TardisMainScreen(
    demoActive: Boolean = false,
    sessionExpired: Boolean = false,
    ablaufHinweis: String? = null,
    /**
     * Gesetzt, wenn die App ueber eine Benachrichtigung oder einen `tardis://`-Link
     * (ntfy) geoeffnet wurde; die Zahl zaehlt hoch, damit derselbe Link zweimal wirkt.
     */
    zielAnfrage: Pair<Int, MeldungenLogik.Ziel>? = null,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    // Wie das UpdateViewModel: der Activity zugeordnet, damit Zaehler an der
    // Leiste, Karte auf der Uebersicht und Liste denselben Stand zeigen.
    val alarmeViewModel: AlarmeViewModel = hiltViewModel()
    val alarme by alarmeViewModel.state.collectAsState()
    // Jede Minute nachsehen, solange die App im Vordergrund ist. Im
    // Hintergrund fragt sie nichts: dafuer gibt es ntfy.
    // Wartende Freigaben fuer den Zaehler oben rechts; derselbe Stand wie auf der Seite.
    val freigabenViewModel: FreigabenViewModel = hiltViewModel()
    val freigaben by freigabenViewModel.state.collectAsState()
    // Abgewiesen (abgelaufen, widerrufen): nicht weiter jede Minute anklopfen.
    // Bis 2.0.44 lief die Schleife weiter und sammelte 401 um 401 im Gateway-Log.
    val abgewiesen by rememberUpdatedState(sessionExpired)
    LaunchedEffect(demoActive) {
        while (true) {
            if (!abgewiesen) {
                alarmeViewModel.load()
                freigabenViewModel.load()
            }
            delay(60_000)
        }
    }
    val offline: OfflineViewModel = hiltViewModel()
    val ausSpeicher by offline.ausSpeicher.collectAsState()
    var sprachBlatt by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(zielAnfrage) {
        when (val ziel = zielAnfrage?.second) {
            null -> Unit
            is MeldungenLogik.Ziel.Alarm -> {
                alarmeViewModel.markieren(ziel.id)
                alarmeViewModel.load()
                navController.navigate(AlarmeRoute) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                }
            }
            MeldungenLogik.Ziel.Alarme -> navController.navigate(AlarmeRoute) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
            }
            MeldungenLogik.Ziel.Freigaben -> navController.navigate(FreigabenRoute) { launchSingleTop = true }
            MeldungenLogik.Ziel.Meldungen -> navController.navigate(MeldungenRoute) { launchSingleTop = true }
            MeldungenLogik.Ziel.Owner -> navController.navigate(OwnerRoute) { launchSingleTop = true }
            MeldungenLogik.Ziel.Einstellungen -> navController.navigate(SettingsRoute) { launchSingleTop = true }
        }
    }

    // Alles, was auf eine Entscheidung wartet: Deploys, Befehle, Hausbus-Fragen.
    val wartend = FreigabenLogik.zaehler(freigaben.antwort, freigaben.befehle, freigaben.hausbus)
        .let { it.deploys + it.befehleOffen + it.hausbus }

    val isTopLevel = topLevelDests.any { dest ->
        currentDestination?.hierarchy?.any { it.hasRoute(dest.route::class) } == true
    }

    val title = when {
        currentDestination?.hasRoute(SettingsRoute::class) == true -> "Einstellungen"
        currentDestination?.hasRoute(ReliabilityRoute::class) == true -> "Verfügbarkeit"
        currentDestination?.hasRoute(WirteRoute::class) == true -> "Wirte"
        currentDestination?.hierarchy?.any { it.hasRoute(TopologieRoute::class) } == true -> "Topologie"
        currentDestination?.hierarchy?.any { it.hasRoute(FreigabenRoute::class) } == true -> "Freigaben"
        currentDestination?.hierarchy?.any { it.hasRoute(BetriebRoute::class) } == true -> "Betrieb"
        currentDestination?.hasRoute(SicherheitRoute::class) == true -> "Sicherheit"
        currentDestination?.hasRoute(HeilungRoute::class) == true -> "Heilung"
        currentDestination?.hasRoute(HausbusRoute::class) == true -> "Hausbus"
        currentDestination?.hasRoute(KapazitaetRoute::class) == true -> "Kapazität"
        currentDestination?.hasRoute(LeitstandRoute::class) == true -> "Leitstand"
        currentDestination?.hasRoute(BackupsRoute::class) == true -> "Sicherung"
        currentDestination?.hasRoute(OwnerRoute::class) == true -> "Wartet auf dich"
        currentDestination?.hasRoute(MeldungenRoute::class) == true -> "Meldungen"
        currentDestination?.hasRoute(ServiceDetailRoute::class) == true ->
            backStackEntry?.toRoute<ServiceDetailRoute>()?.name ?: "Dienst"
        currentDestination?.hierarchy?.any { it.hasRoute(ServicesRoute::class) } == true -> "Dienste"
        currentDestination?.hierarchy?.any { it.hasRoute(InboxRoute::class) } == true -> "Eingang"
        currentDestination?.hierarchy?.any { it.hasRoute(AlarmeRoute::class) } == true -> "Alarme"
        currentDestination?.hierarchy?.any { it.hasRoute(AbrufRoute::class) } == true -> "Auf Abruf"
        else -> "Tardis"
    }

    // Glitch ueber dem Kopf, wenn waehrend des Ansehens ein Alarm NEU
    // dazukommt (Kennung, die im letzten Stand fehlte). Nicht beim Oeffnen.
    val alarmKennungen = alarme.antwort?.takeIf { it.erreichbar }?.alarme
        ?.map { it.kurzId ?: "${it.name}@${it.instanz}" }?.toSet()
    val kopfGlitch = rememberGlitch(alarmKennungen, ::kommtNeuerAlarmDazu)

    Scaffold(
        // Durchsichtig, damit der Nebel des Themes durchscheint.
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                modifier = Modifier.glitch(kopfGlitch),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text(title) },
                navigationIcon = {
                    if (!isTopLevel) {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                        }
                    }
                },
                actions = {
                    if (isTopLevel) {
                        IconButton(onClick = { sprachBlatt = true }) {
                            Icon(Icons.Filled.Mic, contentDescription = "Mit host sprechen")
                        }
                        IconButton(onClick = {
                            navController.navigate(MeldungenRoute) { launchSingleTop = true }
                        }) {
                            Icon(Icons.Filled.Notifications, contentDescription = "Meldungen")
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (isTopLevel) {
                TardisLeiste(
                    aktiv = { route ->
                        currentDestination?.hierarchy?.any { it.hasRoute(route::class) } == true
                    },
                    alarme = alarme,
                    wartend = wartend,
                    onWahl = { route ->
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding)) {
            // Hier erzeugt, nicht in den Zielen: so teilen Banner und
            // Einstellungen denselben Stand (der Besitzer ist die Activity,
            // nicht ein einzelner Navigationseintrag). Sonst prueft jede
            // Flaeche fuer sich, und die eine zeigt ein Update an, das die
            // andere schon geladen hat.
            val updateViewModel: UpdateViewModel = hiltViewModel()
            if (!demoActive) {
                UpdateBanner(updateViewModel)
            }
            if (demoActive) {
                TardisBanner(
                    text = "DEMO - Beispieldaten, keine Verbindung zum Gateway",
                    container = MaterialTheme.colorScheme.tertiaryContainer,
                    onContainer = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }
            // Ein alter Stand ohne dieses Band saehe aus wie eine frische Messung.
            // Bei Abweisung ist der Stand geloescht, und „Ohne Verbindung" waere
            // falsch: die Verbindung steht, das Gateway lehnt nur ab.
            ausSpeicher?.let { zeit ->
                if (!demoActive && !sessionExpired) {
                    TardisBanner(
                        text = "Ohne Verbindung. Gespeicherter Stand von ${de.djouhri.tardis.util.uhrzeitOderTag(zeit)}",
                        container = MaterialTheme.colorScheme.secondaryContainer,
                        onContainer = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
            if (ablaufHinweis != null && !sessionExpired && !demoActive) {
                TardisBanner(
                    text = ablaufHinweis,
                    container = MaterialTheme.colorScheme.tertiaryContainer,
                    onContainer = MaterialTheme.colorScheme.onTertiaryContainer,
                    onClick = { navController.navigate(SettingsRoute) { launchSingleTop = true } },
                )
            }
            if (sessionExpired && !demoActive) {
                TardisBanner(
                    text = "Sitzung abgelaufen. Antippen und in den Einstellungen neu koppeln",
                    container = MaterialTheme.colorScheme.errorContainer,
                    onContainer = MaterialTheme.colorScheme.onErrorContainer,
                    onClick = { navController.navigate(SettingsRoute) { launchSingleTop = true } },
                )
            }
            NavHost(
                navController = navController,
                startDestination = OverviewRoute,
                // Beim Seitenwechsel faehrt eine Abtastlinie in der Akzentfarbe nach unten.
                modifier = Modifier.einblenden(currentDestination?.route, MaterialTheme.colorScheme.primary),
            ) {
                composable<OverviewRoute> {
                    OverviewScreen(
                        onOpenServices = {
                            navController.navigate(ServicesRoute) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onOpenDetail = { host, name ->
                            navController.navigate(ServiceDetailRoute(host, name))
                        },
                        alarme = alarme,
                        onOpenAlarm = { id ->
                            alarmeViewModel.markieren(id)
                            navController.navigate(AlarmeRoute) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                            }
                        },
                        onOpenInbox = {
                            navController.navigate(InboxRoute) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onAlarmeNeu = { alarmeViewModel.load() },
                        onOpenVerfuegbarkeit = { navController.navigate(ReliabilityRoute) { launchSingleTop = true } },
                        onOpenTopologie = {
                            navController.navigate(TopologieRoute) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onOpenWirte = { navController.navigate(WirteRoute) { launchSingleTop = true } },
                        onOpenBackups = { navController.navigate(BackupsRoute) { launchSingleTop = true } },
                        onOpenOwner = { navController.navigate(OwnerRoute) { launchSingleTop = true } },
                        onOpenKapazitaet = { navController.navigate(KapazitaetRoute) { launchSingleTop = true } },
                        onOpenLeitstand = { navController.navigate(LeitstandRoute) { launchSingleTop = true } },
                        onOpenAlarme = {
                            navController.navigate(AlarmeRoute) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                    )
                }
                composable<AlarmeRoute> {
                    AlarmeScreen(alarmeViewModel)
                }
                composable<AbrufRoute> {
                    AbrufScreen()
                }
                composable<ServicesRoute> {
                    ServicesScreen(
                        onOpenDetail = { host, name ->
                            navController.navigate(ServiceDetailRoute(host, name))
                        },
                        onOpenVerfuegbarkeit = { navController.navigate(ReliabilityRoute) { launchSingleTop = true } },
                        onOpenAbruf = { navController.navigate(AbrufRoute) { launchSingleTop = true } },
                    )
                }
                composable<ServiceDetailRoute> { entry ->
                    val route = entry.toRoute<ServiceDetailRoute>()
                    ServiceDetailScreen(host = route.host, name = route.name)
                }
                composable<InboxRoute> {
                    InboxScreen()
                }
                composable<ReliabilityRoute> {
                    ReliabilityScreen()
                }
                composable<BetriebRoute> {
                    BetriebScreen(
                        alarme = alarme.anzahl ?: 0,
                        onZiel = { id ->
                            val ziel: Any = when (id) {
                                "alarme" -> AlarmeRoute
                                "backups" -> BackupsRoute
                                "sicherheit" -> SicherheitRoute
                                "heilung" -> HeilungRoute
                                "hausbus" -> HausbusRoute
                                else -> InboxRoute
                            }
                            navController.navigate(ziel) { launchSingleTop = true }
                        },
                        onEinstellungen = { navController.navigate(SettingsRoute) { launchSingleTop = true } },
                    )
                }
                composable<SicherheitRoute> { SicherheitScreen() }
                composable<HeilungRoute> { HeilungScreen() }
                composable<HausbusRoute> {
                    HausbusScreen(onFreigaben = { navController.navigate(FreigabenRoute) { launchSingleTop = true } })
                }
                composable<KapazitaetRoute> { KapazitaetScreen() }
                composable<LeitstandRoute> { LeitstandScreen() }
                composable<TopologieRoute> {
                    TopologieScreen(onOpenDetail = { host, name -> navController.navigate(ServiceDetailRoute(host, name)) })
                }
                composable<WirteRoute> {
                    WirteScreen()
                }
                composable<BackupsRoute> {
                    BackupsScreen()
                }
                composable<OwnerRoute> {
                    OwnerScreen(onOpenFreigaben = { schritt ->
                        // Der Schritt geht mit: Freigaben rollt zu seinem Befehl und rahmt ihn.
                        freigabenViewModel.markieren(schritt)
                        navController.navigate(FreigabenRoute) { launchSingleTop = true }
                    })
                }
                composable<FreigabenRoute> {
                    FreigabenScreen(freigabenViewModel)
                }
                composable<MeldungenRoute> {
                    MeldungenScreen(onZiel = { ziel ->
                        when (ziel) {
                            // Alarme ist ein Ziel der Leiste: wie dort anspringen, sonst liegt es
                            // über den Meldungen auf dem Stapel und Zurück führt dorthin.
                            is MeldungenLogik.Ziel.Alarm -> {
                                alarmeViewModel.markieren(ziel.id)
                                navController.navigate(AlarmeRoute) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                }
                            }
                            MeldungenLogik.Ziel.Alarme -> navController.navigate(AlarmeRoute) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                            }
                            MeldungenLogik.Ziel.Freigaben -> navController.navigate(FreigabenRoute) { launchSingleTop = true }
                            MeldungenLogik.Ziel.Owner -> navController.navigate(OwnerRoute) { launchSingleTop = true }
                            MeldungenLogik.Ziel.Einstellungen -> navController.navigate(SettingsRoute) { launchSingleTop = true }
                            MeldungenLogik.Ziel.Meldungen -> Unit
                        }
                    })
                }
                composable<SettingsRoute> {
                    SettingsScreen(updateViewModel = updateViewModel)
                }
            }
            if (sprachBlatt) {
                SprachBlatt(onSchliessen = { sprachBlatt = false })
            }
        }
    }
}

/**
 * Wahr, wenn [jetzt] eine Alarm-Kennung traegt, die in [vorher] fehlte. Ein
 * Alarm, der endet, ist kein Anlass; ebenso wenig der Wechsel von „nicht
 * erreichbar" (null) auf einen Stand, sonst glitcht jede wiederhergestellte
 * Verbindung.
 */
internal fun kommtNeuerAlarmDazu(vorher: Any?, jetzt: Any?): Boolean =
    vorher is Set<*> && jetzt is Set<*> && (jetzt - vorher).isNotEmpty()

/**
 * Die untere Leiste, eigenstaendig, damit der Bildschirmfoto-Test sie ohne
 * Navigation und Hilt zeichnen kann: bei fuenf Eintraegen ist die Frage, ob
 * „Übersicht" auf einem schmalen Telefon noch ganz dasteht.
 */
@Composable
internal fun TardisLeiste(
    aktiv: (Any) -> Boolean,
    alarme: de.djouhri.tardis.ui.alarme.AlarmeUiState,
    onWahl: (Any) -> Unit,
    /** Wartende Freigaben als Abzeichen am Eintrag Freigaben. */
    wartend: Int = 0,
) {
    NavigationBar {
        topLevelDests.forEach { dest ->
            NavigationBarItem(
                icon = {
                    val zahl = when (dest.route) {
                        BetriebRoute -> alarme.anzahl ?: 0
                        FreigabenRoute -> wartend
                        else -> 0
                    }
                    val kritisch = dest.route == BetriebRoute && alarme.kritisch > 0
                    if (zahl > 0) {
                        BadgedBox(badge = {
                            val farbe = if (kritisch) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.tertiary
                            Badge(
                                containerColor = farbe,
                                modifier = if (kritisch) Modifier.glut(farbe, weite = 1.6f) else Modifier,
                            ) { Text(if (zahl > 99) "99+" else "$zahl") }
                        }) {
                            val was = if (dest.route == FreigabenRoute) "warten auf dich" else "Alarme aktiv"
                            Icon(dest.icon, contentDescription = "${dest.label}, $zahl $was")
                        }
                    } else {
                        Icon(dest.icon, contentDescription = dest.label)
                    }
                },
                label = { Text(dest.label, maxLines = 1) },
                selected = aktiv(dest.route),
                onClick = { onWahl(dest.route) },
                // Der aktive Eintrag im Ton der Farbwahl; Materials Vorgabe
                // (secondaryContainer) war auf der dunklen Leiste kaum zu sehen.
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                ),
            )
        }
    }
}

@Composable
private fun TardisBanner(
    text: String,
    container: androidx.compose.ui.graphics.Color,
    onContainer: androidx.compose.ui.graphics.Color,
    onClick: (() -> Unit)? = null,
) {
    Surface(
        color = container,
        modifier = Modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it },
    ) {
        Text(
            text = text,
            color = onContainer,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}
