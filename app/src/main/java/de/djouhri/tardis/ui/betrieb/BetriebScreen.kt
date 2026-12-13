package de.djouhri.tardis.ui.betrieb

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import de.djouhri.tardis.navigation.Gliederung
import de.djouhri.tardis.ui.components.Card
import de.djouhri.tardis.ui.theme.Abstand

/**
 * Bereich Betrieb (Tardis eins 1 und 4): dieselben sechs Ziele wie das Web
 * unter Betrieb, Reihenfolge aus [Gliederung.betriebZiele]. Einstellungen
 * hängen hier an, weil die App sonst keinen Ort dafür hätte (im Web ist das
 * Authelia).
 */
@Composable
fun BetriebScreen(
    alarme: Int = 0,
    onZiel: (id: String) -> Unit,
    onEinstellungen: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Abstand.seite),
        verticalArrangement = Arrangement.spacedBy(Abstand.zwischenKarten),
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column {
                Gliederung.betriebZiele.forEach { z ->
                    Eintrag(z.label, z.beschreibung, symbol(z.id), abzeichen = if (z.id == "alarme") alarme else 0) { onZiel(z.id) }
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column {
                Eintrag("Einstellungen", "Kopplung, Update, Darstellung", Icons.Filled.Settings, onClick = onEinstellungen)
            }
        }
    }
}

private fun symbol(id: String): ImageVector = when (id) {
    "alarme" -> Icons.Filled.NotificationsActive
    "backups" -> Icons.Filled.Backup
    "sicherheit" -> Icons.Filled.Security
    "heilung" -> Icons.Filled.Healing
    "hausbus" -> Icons.Filled.Hub
    else -> Icons.Filled.Inbox
}

@Composable
internal fun Eintrag(titel: String, untertitel: String, icon: ImageVector, abzeichen: Int = 0, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = { Icon(icon, contentDescription = null) },
        headlineContent = { Text(titel) },
        supportingContent = {
            Text(untertitel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        trailingContent = if (abzeichen > 0) ({ Badge { Text(abzeichen.toString()) } }) else null,
    )
}
