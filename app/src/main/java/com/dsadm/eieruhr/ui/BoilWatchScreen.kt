package com.dsadm.eieruhr.ui

import android.content.pm.ApplicationInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.dsadm.eieruhr.R
import com.dsadm.eieruhr.boil.BoilDetector
import com.dsadm.eieruhr.boil.BoilListener
import com.dsadm.eieruhr.data.FavoriteEgg
import com.dsadm.eieruhr.labels
import com.dsadm.eieruhr.timer.Notifications
import java.util.Locale

/**
 * Hört über das Mikrofon, bis das Wasser kocht, und klingelt dann.
 * Den Timer startet der Nutzer selbst mit [onStart], sobald die Eier im Wasser sind.
 */
@Composable
fun BoilWatchScreen(onStart: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // Der Detektor überlebt Pausen der App, damit Ruhepegel und Höchstwert erhalten bleiben.
    val detector = remember { BoilDetector() }
    var reading by remember { mutableStateOf(detector.reading) }
    // Bei mehreren Garstufen dürfen nicht alle Eier auf einmal hinein.
    val firstEggsHint = remember {
        val steps = FavoriteEgg.plan(context).steps
        if (steps.all { it.delaySeconds == 0 }) {
            null
        } else {
            context.getString(
                R.string.boil_first_eggs,
                steps.filter { it.delaySeconds == 0 }.map { it.doneness }.labels(context),
            )
        }
    }
    var micFailed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        // Nur solange die App sichtbar ist; im Hintergrund liefert Android ohnehin kein Mikrofon.
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val ok = BoilListener.recordLevels(context) { levelDb ->
                val before = detector.reading.stage
                val now = detector.addSecond(levelDb)
                reading = now
                if (now.stage == BoilDetector.Stage.BOILING && before != BoilDetector.Stage.BOILING) {
                    Notifications.showBoiling(context, firstEggsHint)
                }
            }
            if (!ok) micFailed = true
        }
    }
    DisposableEffect(Unit) {
        onDispose { Notifications.cancelBoiling(context) }
    }
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    BackHandler(onBack = onCancel)

    val boiling = reading.stage == BoilDetector.Stage.BOILING
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(
            stringResource(if (boiling) R.string.boil_detected else R.string.boil_title),
            color = if (boiling) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.headlineLarge,
            textAlign = TextAlign.Center,
        )
        if (micFailed) {
            Text(
                stringResource(R.string.boil_mic_failed),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error,
            )
        } else if (!boiling) {
            Text(
                stringResource(
                    when (reading.stage) {
                        BoilDetector.Stage.CALIBRATING -> R.string.boil_stage_calibrating
                        BoilDetector.Stage.LISTENING -> R.string.boil_stage_listening
                        else -> R.string.boil_stage_heating
                    },
                ),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
        }
        val debuggable = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        if (debuggable && reading.stage != BoilDetector.Stage.CALIBRATING) {
            // Messwerte zum Nachjustieren der experimentellen Erkennung; nur in Debug-Builds.
            Text(
                stringResource(
                    R.string.boil_readout,
                    String.format(Locale.getDefault(), "%+.0f", reading.aboveBaselineDb),
                    String.format(Locale.getDefault(), "%.0f", reading.belowPeakDb),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (firstEggsHint != null) {
            Text(firstEggsHint, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(8.dp))
        Button(
            colors = yolkButtonColors(),
            onClick = onStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
        ) {
            Text(stringResource(R.string.boil_start), style = MaterialTheme.typography.titleLarge)
        }
        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            Text(stringResource(R.string.cancel), style = MaterialTheme.typography.titleMedium)
        }
        Text(
            stringResource(R.string.boil_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
