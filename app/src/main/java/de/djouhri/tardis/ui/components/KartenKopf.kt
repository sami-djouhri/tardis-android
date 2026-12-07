package de.djouhri.tardis.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * Kopfzeile einer Karte: Titel in titleMedium, rechts der Pfeil, wenn die
 * Karte woandershin fuehrt. Vorher baute jede Karte der Startseite ihren Kopf
 * selbst, und zwei fuehrten weiter, ohne es zu zeigen.
 */
@Composable
fun KartenKopf(
    titel: String,
    modifier: Modifier = Modifier,
    pfeil: Boolean = true,
    farbe: Color = Color.Unspecified,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(titel, style = MaterialTheme.typography.titleMedium, color = farbe, modifier = Modifier.weight(1f))
        if (pfeil) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
