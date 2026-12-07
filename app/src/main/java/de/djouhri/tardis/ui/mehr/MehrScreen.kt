package de.djouhri.tardis.ui.mehr

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.djouhri.tardis.data.local.SettingsStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import de.djouhri.tardis.ui.components.Card
import de.djouhri.tardis.ui.theme.Abstand
import java.net.URI

@Composable
fun MehrScreen(
    /** Topologie im Tardis-Web; null, solange keine Gateway-Adresse bekannt ist. */
    topologie: String?,
    onWirte: () -> Unit,
    onSicherung: () -> Unit,
    onOwner: () -> Unit,
    onVerfuegbarkeit: () -> Unit,
    onAbruf: () -> Unit,
    onEingang: () -> Unit,
    onEinstellungen: () -> Unit,
) {
    val uri = LocalUriHandler.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Abstand.seite),
        verticalArrangement = Arrangement.spacedBy(Abstand.zwischenKarten),
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column {
                Eintrag("Wirte", "Auslastung aller Wirte mit Verlauf", Icons.Filled.Dns, onWirte)
                Eintrag("Sicherung", "Backups, Rückspielprobe", Icons.Filled.Backup, onSicherung)
                Eintrag("Wartet auf dich", "Deine offenen Schritte", Icons.Filled.Assignment, onOwner)
                Eintrag("Verfügbarkeit", "Laufzeit und Vorfälle", Icons.Filled.Timeline, onVerfuegbarkeit)
                Eintrag("Auf Abruf", "Schlafende Dienste wecken, Wartung", Icons.Filled.Bedtime, onAbruf)
                Eintrag("Eingang", "Termine, Aufgaben, Signale", Icons.Filled.Inbox, onEingang)
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column {
                // Die Karte gibt es nur im Web; die App-Fassung (2.0.16 bis 2.0.46) wurde kaum geöffnet.
                if (topologie != null) {
                    Eintrag("Topologie", "Im Browser öffnen", Icons.AutoMirrored.Filled.OpenInNew) {
                        runCatching { uri.openUri(topologie) }
                    }
                }
                Eintrag("Einstellungen", "Kopplung, Update, Darstellung", Icons.Filled.Settings, onEinstellungen)
            }
        }
    }
}

@Composable
private fun Eintrag(titel: String, untertitel: String, icon: ImageVector, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = { Icon(icon, contentDescription = null) },
        headlineContent = { Text(titel) },
        supportingContent = {
            Text(untertitel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        },
    )
}

/** Topologie-Adresse aus der Gateway-Adresse der Kopplung (sie kommt aus dem QR-Code). */
@HiltViewModel
class WebAdresseViewModel @Inject constructor(settings: SettingsStore) : ViewModel() {
    val topologie: StateFlow<String?> = settings.gatewayUrl
        .map { it?.let { url -> webAdresse(url, "#topologie") } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

/**
 * Adresse des Tardis-Web auf demselben Rechner wie das Gateway, ohne dessen
 * Port. Die Adresse steht nicht im Quelltext (das Repo wird öffentlich
 * gespiegelt), sie kommt aus der Kopplung. Ein Loopback-Gateway (Demo,
 * öffentlicher Bau) ergibt keinen Link.
 */
internal fun webAdresse(gateway: String, pfad: String): String? {
    val host = runCatching { URI(gateway).host }.getOrNull()?.takeIf { it.isNotBlank() } ?: return null
    if (host == "localhost" || host.startsWith("127.")) return null
    return "https://$host/$pfad"
}
