package com.dsadm.eieruhr.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dsadm.eieruhr.R

/** Abschnitte der Anleitung als Paare aus Überschrift und Text. */
private val HelpSections = listOf(
    R.string.help_quick_title to R.string.help_quick_text,
    R.string.help_time_title to R.string.help_time_text,
    R.string.help_multi_title to R.string.help_multi_text,
    R.string.help_profiles_title to R.string.help_profiles_text,
    R.string.help_quench_title to R.string.help_quench_text,
    R.string.help_learn_title to R.string.help_learn_text,
    R.string.help_peel_title to R.string.help_peel_text,
    R.string.help_boil_title to R.string.help_boil_text,
    R.string.help_shortcuts_title to R.string.help_shortcuts_text,
    R.string.help_alarm_title to R.string.help_alarm_text,
    R.string.help_language_title to R.string.help_language_text,
)

/** Bedienungsanleitung; die Texte stehen in res/values/help.xml (deutsch: values-de). */
@Composable
fun HelpScreen(onClose: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler(onBack = onClose)
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.help_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
            )
            TextButton(onClick = onClose) {
                Text(stringResource(R.string.help_close), style = MaterialTheme.typography.titleMedium)
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Kopfbild, scrollt mit dem Text weg.
            Image(
                painter = painterResource(R.drawable.chicken_sun),
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(132.dp),
            )
            HelpSections.forEach { (title, text) ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            stringResource(title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            stringResource(text),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
