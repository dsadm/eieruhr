@file:OptIn(ExperimentalMaterial3Api::class)

package com.dsadm.eieruhr

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.dsadm.eieruhr.ui.Paper
import com.dsadm.eieruhr.ui.Vermilion
import com.dsadm.eieruhr.ui.Voice
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MultiChoiceSegmentedButtonRow
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dsadm.eieruhr.boil.BoilListener
import com.dsadm.eieruhr.data.EggPrefs
import com.dsadm.eieruhr.data.FavoriteEgg
import com.dsadm.eieruhr.data.Profile
import com.dsadm.eieruhr.domain.BoilingPoint
import com.dsadm.eieruhr.domain.CookingPlan
import com.dsadm.eieruhr.domain.Doneness
import com.dsadm.eieruhr.domain.EggCalculator
import com.dsadm.eieruhr.domain.EggChoice
import com.dsadm.eieruhr.domain.EggSize
import com.dsadm.eieruhr.domain.EggWeight
import com.dsadm.eieruhr.domain.StartTemp
import com.dsadm.eieruhr.timer.Notifications
import com.dsadm.eieruhr.timer.Phase
import com.dsadm.eieruhr.timer.QuickStart
import com.dsadm.eieruhr.timer.QuickStartResult
import com.dsadm.eieruhr.timer.TimerController
import com.dsadm.eieruhr.timer.TimerState
import com.dsadm.eieruhr.ui.BoilWatchScreen
import com.dsadm.eieruhr.ui.CookingEgg
import com.dsadm.eieruhr.ui.EggSegment
import com.dsadm.eieruhr.ui.FittingLabel
import com.dsadm.eieruhr.ui.ignoreTouchesAfterChange
import com.dsadm.eieruhr.ui.EieruhrTheme
import com.dsadm.eieruhr.ui.HelpScreen
import com.dsadm.eieruhr.ui.SunClock
import com.dsadm.eieruhr.ui.alarmButtonColors
import com.dsadm.eieruhr.ui.rememberBoilingPoint
import com.dsadm.eieruhr.ui.targetCookedness
import com.dsadm.eieruhr.ui.yolkButtonColors
import com.dsadm.eieruhr.widget.EggWidgetProvider
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        TimerController.ensureLoaded(this)
        // Nach einem Wechsel der App-Sprache startet die Activity neu: Widget-Texte mitziehen.
        EggWidgetProvider.updateAll(this)
        // Nur beim echten Start, nicht nach Drehen des Bildschirms o. Ä.
        if (savedInstanceState == null) handleShortcut(intent)
        setContent {
            EieruhrTheme {
                EieruhrApp()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShortcut(intent)
    }

    /** App-Shortcuts (langes Drücken aufs Icon) starten direkt eine Garstufe. */
    private fun handleShortcut(intent: Intent?) {
        if (intent == null) return
        val doneness = when (intent.action) {
            ACTION_START_SOFT -> Doneness.SOFT
            ACTION_START_MEDIUM -> Doneness.MEDIUM
            ACTION_START_HARD -> Doneness.HARD
            else -> return
        }
        // Aus "Letzte Apps" kommt derselbe Intent noch einmal: dann nicht erneut starten.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        val message = when (QuickStart.start(this, setOf(doneness))) {
            QuickStartResult.Started -> return
            QuickStartResult.Busy -> R.string.shortcut_busy
            QuickStartResult.NeedsNotifications -> R.string.shortcut_needs_notifications
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private companion object {
        const val ACTION_START_SOFT = "com.dsadm.eieruhr.action.START_SOFT"
        const val ACTION_START_MEDIUM = "com.dsadm.eieruhr.action.START_MEDIUM"
        const val ACTION_START_HARD = "com.dsadm.eieruhr.action.START_HARD"
    }
}

@Composable
private fun EieruhrApp() {
    val context = LocalContext.current
    val state by TimerController.state.collectAsStateWithLifecycle()
    // Siede-Erkennung: Wartebildschirm vor dem eigentlichen Timer.
    var boilWatch by rememberSaveable { mutableStateOf(false) }
    var showHelp by rememberSaveable { mutableStateOf(false) }
    // Beim Öffnen der App fragen wir nach dem letzten Ei, nicht schon beim Alarm: Da ist es noch zu.
    // Wer gerade aufs Kochen wartet oder die Anleitung liest, wird nicht unterbrochen.
    fun dueFeedback(): Doneness? =
        if (TimerController.state.value == TimerState.Idle && !boilWatch && !showHelp) EggPrefs.dueFeedback(context) else null
    var feedbackFor by remember { mutableStateOf(dueFeedback()) }
    LifecycleStartEffect(Unit) {
        feedbackFor = dueFeedback()
        onStopOrDispose { }
    }
    // Letzter laufender Zustand, damit der Timer-Bildschirm beim Ausblenden noch etwas zeigen kann.
    val lastRunning = remember { arrayOfNulls<TimerState.Running>(1) }
    (state as? TimerState.Running)?.let { lastRunning[0] = it }
    LaunchedEffect(state) {
        // Ein neuer Kochvorgang verwirft eine offene Rückfrage; der Abschreck-Timer nicht.
        val current = state
        if (current is TimerState.Running && current.phase == Phase.COOK) {
            feedbackFor = null
            boilWatch = false
            showHelp = false
        }
    }
    val screen = when (state) {
        TimerState.Idle -> when {
            feedbackFor != null -> Screen.FEEDBACK
            boilWatch -> Screen.BOIL_WATCH
            showHelp -> Screen.HELP
            else -> Screen.SETUP
        }
        is TimerState.Running -> Screen.RUNNING
        TimerState.Ringing -> Screen.DONE
    }
    Scaffold { padding ->
        AnimatedContent(
            targetState = screen,
            transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) },
            label = "bildschirm",
            modifier = Modifier
                .fillMaxSize()
                .ignoreTouchesAfterChange(screen)
                .padding(padding),
        ) { target ->
            val modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 16.dp)
            when (target) {
                Screen.SETUP -> SetupScreen(
                    onWaitForBoil = { boilWatch = true },
                    onShowHelp = { showHelp = true },
                    modifier = modifier,
                )
                Screen.HELP -> HelpScreen(onClose = { showHelp = false }, modifier = modifier)
                Screen.FEEDBACK -> {
                    // Während des Ausblendens ist die Rückfrage schon beantwortet: Wert festhalten.
                    val doneness = remember { feedbackFor }
                    if (doneness != null) {
                        FeedbackScreen(
                            doneness = doneness,
                            onAnswer = { deltaSeconds ->
                                if (deltaSeconds != 0) EggPrefs.adjustCorrection(context, doneness, deltaSeconds)
                                EggPrefs.clearFeedback(context)
                                feedbackFor = null
                            },
                            modifier = modifier,
                        )
                    }
                }
                Screen.BOIL_WATCH -> BoilWatchScreen(
                    onStart = {
                        boilWatch = false
                        // Die Erlaubnisse hat der Weg zur Siede-Erkennung schon erfragt.
                        TimerController.start(context, FavoriteEgg.plan(context))
                    },
                    onCancel = { boilWatch = false },
                    modifier = modifier,
                )
                Screen.RUNNING -> {
                    val running = (state as? TimerState.Running) ?: lastRunning[0]
                    if (running != null) {
                        RunningScreen(
                            state = running,
                            onCancel = { TimerController.cancel(context) },
                            onAdded = { TimerController.confirmAdded(context) },
                            modifier = modifier,
                        )
                    }
                }
                Screen.DONE -> DoneScreen(
                    onStop = { quenchSeconds -> TimerController.stopRinging(context, quenchSeconds) },
                    modifier = modifier,
                )
            }
        }
    }
}

private enum class Screen { SETUP, HELP, FEEDBACK, BOIL_WATCH, RUNNING, DONE }

/** Große Zeitanzeige mit gleich breiten Ziffern, damit beim Herunterzählen nichts springt. */
@Composable
private fun timerNumberStyle(): TextStyle = MaterialTheme.typography.displayLarge.copy(
    fontFeatureSettings = "tnum",
)

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

// ───────────────────────── Einstellen ─────────────────────────

@Composable
private fun SetupScreen(onWaitForBoil: () -> Unit, onShowHelp: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var choice by remember { mutableStateOf(FavoriteEgg.load(context)) }
    // Jede Änderung wird gleich das neue Lieblingsei.
    fun update(updated: EggChoice) {
        choice = updated
        FavoriteEgg.save(context, updated)
    }
    var showWeightDialog by remember { mutableStateOf(false) }
    // Hochzählen liest die gelernten Korrekturen neu ein (nach "Zurücksetzen").
    var correctionVersion by remember { mutableIntStateOf(0) }
    val corrections = remember(correctionVersion) { EggPrefs.corrections(context) }
    var notificationsEnabled by remember { mutableStateOf(Notifications.areEnabled(context)) }
    // Erst warnen, nachdem wir einmal gefragt haben; vorher fragt der Start-Knopf selbst.
    var notificationsAsked by remember { mutableStateOf(EggPrefs.notificationsAsked(context)) }
    // Die Erlaubnis kann sich in den Einstellungen geändert haben, während die App im Hintergrund war.
    LifecycleResumeEffect(Unit) {
        notificationsEnabled = Notifications.areEnabled(context)
        onPauseOrDispose { }
    }
    var showMicDenied by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<Profile?>(null) }
    var profiles by remember { mutableStateOf(FavoriteEgg.profiles(context)) }
    var showSaveProfile by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    val activeProfile = profiles.firstOrNull { it.choice == choice }

    val boilingPoint = rememberBoilingPoint()
    var showAltitudeDialog by remember { mutableStateOf(false) }
    val plan = EggCalculator.plan(choice, boilingPoint.current.celsius, corrections)
    val firstEggs = plan.steps.filter { it.delaySeconds == 0 }.map { it.doneness }
    val laterSteps = plan.steps.filter { it.delaySeconds > 0 }

    fun start() {
        TimerController.start(context, plan)
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        EggPrefs.setNotificationsAsked(context)
        notificationsAsked = true
        notificationsEnabled = Notifications.areEnabled(context)
        // Ohne Erlaubnis nicht stumm loslaufen: erst die Warnung zeigen.
        if (granted) start()
    }
    // Siede-Erkennung braucht das Mikrofon; die Benachrichtigungen fragen wir gleich mit ab.
    val boilPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        EggPrefs.setNotificationsAsked(context)
        notificationsAsked = true
        notificationsEnabled = Notifications.areEnabled(context)
        // Nach dauerhaftem Ablehnen zeigt Android keinen Dialog mehr: dann den Weg erklären.
        if (BoilListener.hasPermission(context)) onWaitForBoil() else showMicDenied = true
    }
    fun waitForBoil() {
        if (BoilListener.hasPermission(context) && (Notifications.areEnabled(context) || notificationsAsked)) {
            onWaitForBoil()
        } else {
            boilPermissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS))
        }
    }
    val learned = Doneness.entries.filter { it in choice.donenesses && corrections.getValue(it) != 0 }

    val haptics = LocalHapticFeedback.current
    Column(modifier = modifier) {
        // Oberer Teil scrollt, falls er nicht passt; der Start-Knopf bleibt immer sichtbar.
        // Die Auswahl steht unten über dem Start-Knopf, Ei und Kochzeit mittig im Platz darüber.
        // Das Menü hängt fest in der Ecke und wandert nicht mit.
        BoxWithConstraints(Modifier.weight(1f)) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Spacer(Modifier.height(0.dp))
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    ResultHeader(
                        donenesses = choice.donenesses,
                        plan = plan,
                        boilingPoint = boilingPoint.current,
                        onEditAltitude = { showAltitudeDialog = true },
                        corrections = corrections.filterKeys { it in learned },
                    )

                    ProfileRow(
                        profiles = profiles,
                        activeProfile = activeProfile,
                        onApply = { update(it.choice) },
                        onDelete = { deleteCandidate = it },
                    )
                }

                // ── Einstellungen ──
                Column(
                    modifier = Modifier.padding(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        // Bei wenig Platz endet der Hinweis mit „…“, statt umzubrechen.
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            SectionLabel(stringResource(R.string.section_doneness), Modifier.alignByBaseline())
                            Text(
                                stringResource(R.string.doneness_multi_hint),
                                modifier = Modifier
                                    .alignByBaseline()
                                    .weight(1f, fill = false)
                                    .padding(start = 12.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        MultiChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            Doneness.entries.forEachIndexed { index, option ->
                                EggSegment(
                                    label = stringResource(option.labelRes),
                                    checked = option in choice.donenesses,
                                    index = index,
                                    count = Doneness.entries.size,
                                    onCheckedChange = { checked ->
                                        val donenesses = choice.donenesses
                                        val updated = if (checked) donenesses + option else donenesses - option
                                        // Mindestens eine Garstufe bleibt gewählt.
                                        if (updated.isNotEmpty()) {
                                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                            update(choice.copy(donenesses = updated))
                                        }
                                    },
                                )
                            }
                        }
                    }
                    // Das letzte Feld (null) steht für ein selbst gewogenes Ei und öffnet die Eingabe.
                    Choice(
                        title = stringResource(R.string.section_size),
                        options = EggSize.entries + null,
                        selected = (choice.weight as? EggWeight.SizeClass)?.size,
                        label = { option ->
                            val grams = (choice.weight as? EggWeight.Weighed)?.value
                            when {
                                option != null -> option.name
                                grams != null -> stringResource(R.string.grams_value, grams)
                                else -> stringResource(R.string.size_weighed)
                            }
                        },
                        onSelect = { option ->
                            if (option == null) {
                                showWeightDialog = true
                            } else {
                                update(choice.copy(weight = EggWeight.SizeClass(option)))
                            }
                        },
                    )
                    Choice(
                        title = stringResource(R.string.section_start_temp),
                        options = StartTemp.entries,
                        selected = choice.startTemp,
                        label = { stringResource(it.labelRes) },
                        onSelect = { update(choice.copy(startTemp = it)) },
                    )
                }
            }
            Box(Modifier.align(Alignment.TopEnd)) {
                SetupMenu(
                    onShowHelp = onShowHelp,
                    onSaveProfile = if (activeProfile == null) ({ showSaveProfile = true }) else null,
                    onWaitForBoil = ::waitForBoil,
                    onResetCorrections = if (learned.isEmpty()) null else ({
                        learned.forEach { EggPrefs.resetCorrection(context, it) }
                        correctionVersion++
                    }),
                    onShowAbout = { showAbout = true },
                )
            }
        }

        // ── Fester unterer Bereich: Hinweis und Start ──
        Spacer(Modifier.height(12.dp))
        if (!notificationsEnabled && notificationsAsked) {
            Text(
                stringResource(R.string.notifications_denied),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(
                onClick = { openNotificationSettings(context) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.open_settings))
            }
        } else {
            // Nur bei mehreren Garstufen nötig: Welche Eier kommen zuerst ins Wasser? Der Platz
            // für zwei Zeilen bleibt immer frei, damit die Auswahl darüber beim Umschalten nicht springt.
            val hint = if (laterSteps.isEmpty()) null else stringResource(R.string.hint_first_eggs, firstEggs.labels(context))
            Crossfade(targetState = hint, label = "hinweis") { text ->
                Text(
                    text.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        Button(
            colors = yolkButtonColors(),
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                // Wer schon gefragt wurde und die Warnung sieht, darf trotzdem (stumm) starten.
                if (Notifications.areEnabled(context) || notificationsAsked) start()
                else permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
        ) {
            Text(stringResource(R.string.start), style = MaterialTheme.typography.titleLarge)
        }
    }

    deleteCandidate?.let { candidate ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text(stringResource(R.string.profile_delete_title, candidate.name)) },
            confirmButton = {
                TextButton(onClick = {
                    profiles = FavoriteEgg.deleteProfile(context, candidate.name)
                    deleteCandidate = null
                }) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showMicDenied) {
        AlertDialog(
            onDismissRequest = { showMicDenied = false },
            title = { Text(stringResource(R.string.mic_denied_title)) },
            text = { Text(stringResource(R.string.mic_denied_text)) },
            confirmButton = {
                TextButton(onClick = {
                    showMicDenied = false
                    openAppSettings(context)
                }) {
                    Text(stringResource(R.string.open_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { showMicDenied = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showAltitudeDialog) {
        NumberDialog(
            title = stringResource(R.string.altitude_dialog_title),
            label = stringResource(R.string.altitude_dialog_label),
            unit = stringResource(R.string.altitude_unit),
            range = EggCalculator.ALTITUDE_RANGE_M,
            hint = stringResource(
                R.string.altitude_dialog_range,
                EggCalculator.ALTITUDE_RANGE_M.first,
                EggCalculator.ALTITUDE_RANGE_M.last,
            ),
            initial = (boilingPoint.current.source as? BoilingPoint.Source.Altitude)?.metres ?: 0,
            onConfirm = { metres ->
                boilingPoint.setAltitude(metres)
                showAltitudeDialog = false
            },
            onDismiss = { showAltitudeDialog = false },
        )
    }

    if (showWeightDialog) {
        NumberDialog(
            title = stringResource(R.string.weight_dialog_title),
            label = stringResource(R.string.weight_dialog_label),
            unit = stringResource(R.string.grams_unit),
            range = EggCalculator.WEIGHED_GRAMS_RANGE,
            hint = stringResource(
                R.string.weight_dialog_range,
                EggCalculator.WEIGHED_GRAMS_RANGE.first,
                EggCalculator.WEIGHED_GRAMS_RANGE.last,
            ),
            initial = (choice.weight as? EggWeight.Weighed)?.value
                ?: choice.weight.grams.roundToInt(),
            onConfirm = { grams ->
                update(choice.copy(weight = EggWeight.Weighed(grams)))
                showWeightDialog = false
            },
            onDismiss = { showWeightDialog = false },
        )
    }

    if (showAbout) AboutDialog(onDismiss = { showAbout = false })

    if (showSaveProfile) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveProfile = false },
            title = { Text(stringResource(R.string.profile_dialog_title)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(20) },
                    label = { Text(stringResource(R.string.profile_name)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        profiles = FavoriteEgg.saveProfile(context, Profile(name.trim(), choice))
                        showSaveProfile = false
                    },
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveProfile = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

/** Kopf des Einstellbildschirms: Vorschau der Eier, Kochzeit, Siedepunkt und gelernte Korrekturen. */
@Composable
private fun ResultHeader(
    donenesses: Set<Doneness>,
    plan: CookingPlan,
    boilingPoint: BoilingPoint,
    /** Nur ohne Barometer erreichbar, siehe [BoilingPoint.altitudeEditable]. */
    onEditAltitude: () -> Unit,
    /** Nur die gewählten Garstufen mit einer gelernten Korrektur ungleich 0. */
    corrections: Map<Doneness, Int>,
) {
    Box(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Feste Höhe, damit beim Wechsel zwischen einem und mehreren Eiern nichts springt.
            Crossfade(targetState = donenesses.size == 1, label = "eier") { single ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(124.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (single) SingleEggPreview(donenesses.first()) else PlanPreview(plan)
                }
            }
            Text(formatDuration(plan.totalSeconds * 1000L), style = timerNumberStyle())
            val celsius = String.format(Locale.getDefault(), "%.1f", boilingPoint.celsius)
            val source = boilingPoint.source
            if (!boilingPoint.altitudeEditable) {
                Text(
                    stringResource(R.string.boiling_point_measured, celsius),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                // Kein Barometer: Die Höhe lässt sich eingeben, damit der Siedepunkt trotzdem stimmt.
                // Nur Text, damit die Zeile so hoch bleibt wie mit Barometer.
                Text(
                    if (source is BoilingPoint.Source.Altitude) {
                        stringResource(R.string.boiling_point_altitude, celsius, source.metres)
                    } else {
                        stringResource(R.string.boiling_point_enter_altitude)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onEditAltitude)
                        .padding(horizontal = 8.dp),
                )
            }
            if (corrections.isNotEmpty()) {
                val values = corrections.map { (doneness, seconds) ->
                    val value = String.format(Locale.getDefault(), "%+d", seconds)
                    if (donenesses.size == 1) {
                        stringResource(R.string.correction_value, value)
                    } else {
                        stringResource(R.string.correction_value_for, stringResource(doneness.labelRes), value)
                    }
                }
                Text(
                    stringResource(R.string.correction_learned, values.joinToString(" · ")),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SingleEggPreview(doneness: Doneness) {
    val cooked by animateFloatAsState(
        targetValue = doneness.targetCookedness,
        animationSpec = tween(500),
        label = "vorschau",
    )
    CookingEgg(
        cookedness = cooked,
        modifier = Modifier.size(112.dp),
        description = stringResource(R.string.egg_preview, stringResource(doneness.labelRes)),
    )
}

/** Gestaffelter Ablauf: die Eier in der Reihenfolge, in der sie ins Wasser kommen. */
@Composable
private fun PlanPreview(plan: CookingPlan) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        plan.steps.forEach { step ->
            key(step.doneness) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CookingEgg(step.doneness.targetCookedness, Modifier.size(80.dp))
                    Text(stringResource(step.doneness.labelRes), style = MaterialTheme.typography.labelLarge)
                    Text(
                        if (step.delaySeconds == 0) {
                            stringResource(R.string.plan_now_short)
                        } else {
                            stringResource(R.string.plan_later_short, formatDuration(step.delaySeconds * 1000L))
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * Gespeicherte Profile als Chips; ohne Profile bleibt die Zeile weg. Gespeichert wird über das Menü.
 * Ist ein Profil aktiv, steht der Löschen-Chip in derselben Zeile.
 */
@Composable
private fun ProfileRow(
    profiles: List<Profile>,
    activeProfile: Profile?,
    onApply: (Profile) -> Unit,
    onDelete: (Profile) -> Unit,
) {
    if (profiles.isEmpty()) return
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        profiles.forEach { profile ->
            FilterChip(
                selected = profile == activeProfile,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onApply(profile)
                },
                label = { Text(profile.name) },
            )
        }
        if (activeProfile != null) {
            DeleteChip(onClick = { onDelete(activeProfile) })
        }
    }
}

/** Menü oben rechts für alles, was man selten braucht. Null blendet einen Eintrag aus. */
@Composable
private fun SetupMenu(
    onShowHelp: () -> Unit,
    onSaveProfile: (() -> Unit)?,
    onWaitForBoil: () -> Unit,
    onResetCorrections: (() -> Unit)?,
    onShowAbout: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    IconButton(onClick = { expanded = true }) {
        Icon(
            painter = painterResource(R.drawable.ic_more_vert),
            contentDescription = stringResource(R.string.menu_open),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = { expanded = false },
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        @Composable
        fun item(labelRes: Int, onClick: () -> Unit) = DropdownMenuItem(
            text = { Text(stringResource(labelRes)) },
            onClick = {
                expanded = false
                onClick()
            },
        )
        item(R.string.help_title, onShowHelp)
        onSaveProfile?.let { item(R.string.profile_add, it) }
        onResetCorrections?.let { item(R.string.correction_reset_menu, it) }
        item(R.string.boil_wait, onWaitForBoil)
        item(R.string.about_menu, onShowAbout)
    }
}

/** Roter Namensstempel, wie ihn Holzschnitte tragen und wie das kleine rote Quadrat im App-Symbol. */
@Composable
private fun Seal(name: String) {
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier = Modifier
            .rotate(-4f)
            .background(Vermilion, shape)
            .padding(3.dp)
            .border(1.5.dp, Paper, RoundedCornerShape(2.dp))
            .padding(horizontal = 12.dp, vertical = 2.dp),
    ) {
        Text(
            name,
            color = Paper,
            fontFamily = Voice,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

/** Name, Version, wer die App gemacht hat, und die eigene Eier-Bilanz. */
@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    // Osterei: Antippen kocht das Ei eine Stufe weiter; nach "hart" geht es wieder bei "weich" los.
    var stage by remember { mutableIntStateOf(Doneness.MEDIUM.ordinal) }
    val doneness = Doneness.entries[stage]
    val cooked by animateFloatAsState(doneness.targetCookedness, tween(600), label = "osterei")
    val tally = remember { EggPrefs.tally(context) }
    val version = remember { context.packageManager
            .getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            .versionName.orEmpty() }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            CookingEgg(
                cookedness = cooked,
                modifier = Modifier
                    .size(56.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = stringResource(R.string.about_egg_cook),
                    ) {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        stage = (stage + 1) % Doneness.entries.size
                    },
            )
        },
        title = { Text(stringResource(R.string.app_name)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.about_version, version), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(R.string.about_developer), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        stringResource(R.string.about_license),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    // Öffnet den Browser; die App selbst geht dafür nicht ins Netz.
                    val uriHandler = LocalUriHandler.current
                    val sourceUrl = stringResource(R.string.about_source_url)
                    TextButton(onClick = { uriHandler.openUri(sourceUrl) }) {
                        Text(stringResource(R.string.about_source), style = MaterialTheme.typography.labelLarge)
                    }
                    Text(
                        stringResource(R.string.about_promise),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (tally.runs == 0) {
                            stringResource(R.string.about_tally_none)
                        } else {
                            pluralStringResource(R.plurals.about_tally, tally.runs, tally.runs)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                    tally.favorite?.let {
                        Text(
                            stringResource(R.string.about_favorite, stringResource(it.labelRes)),
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                Seal("dsadm")
                AnimatedVisibility(visible = doneness == Doneness.HARD, label = "osterei") {
                    Text(
                        stringResource(R.string.about_egg_hard),
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) }
        },
    )
}

@Composable
private fun DeleteChip(onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(stringResource(R.string.delete)) },
        leadingIcon = {
            Icon(
                painter = painterResource(R.drawable.ic_delete),
                contentDescription = null,
                modifier = Modifier.size(AssistChipDefaults.IconSize),
            )
        },
    )
}

/** Eingabe einer ganzen Zahl in [range], z. B. Gewicht in Gramm oder Höhe in Metern. */
@Composable
private fun NumberDialog(
    title: String,
    label: String,
    unit: String,
    range: IntRange,
    hint: String,
    initial: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    // Der Wert ist markiert, damit man gleich den neuen tippen kann.
    var field by remember {
        val text = initial.toString()
        mutableStateOf(TextFieldValue(text, selection = TextRange(0, text.length)))
    }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val maxDigits = range.last.toString().length
    val value = field.text.toIntOrNull()?.takeIf { it in range }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = field,
                onValueChange = { input ->
                    val digits = input.text.filter { it.isDigit() }.take(maxDigits)
                    field = if (digits == input.text) input else TextFieldValue(digits, TextRange(digits.length))
                },
                label = { Text(label) },
                suffix = { Text(unit) },
                supportingText = { Text(hint) },
                isError = field.text.isNotEmpty() && value == null,
                singleLine = true,
                modifier = Modifier.focusRequester(focusRequester),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { value?.let(onConfirm) }),
            )
        },
        confirmButton = {
            TextButton(enabled = value != null, onClick = { value?.let(onConfirm) }) {
                Text(stringResource(R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun <T> Choice(
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionLabel(title)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, option ->
                EggSegment(
                    label = label(option),
                    selected = option == selected,
                    index = index,
                    count = options.size,
                    onClick = {
                        if (option != selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSelect(option)
                    },
                )
            }
        }
    }
}

/** Öffnet die Benachrichtigungs-Einstellungen dieser App. */
private fun openNotificationSettings(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
    )
}

/** Öffnet die App-Info dieser App; von dort geht es zu den Berechtigungen. */
private fun openAppSettings(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
    )
}

// ───────────────────────── Läuft ─────────────────────────

@Composable
private fun RunningScreen(
    state: TimerState.Running,
    onCancel: () -> Unit,
    onAdded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    KeepScreenOn()
    var confirmCancel by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = SystemClock.elapsedRealtime()
            delay(200)
        }
    }
    val remaining = (state.endElapsedMillis - now).coerceAtLeast(0)
    val context = LocalContext.current
    val doneAt = remember(state.endElapsedMillis) {
        val wallClock = System.currentTimeMillis() + (state.endElapsedMillis - SystemClock.elapsedRealtime())
        DateFormat.getTimeFormat(context).format(Date(wallClock))
    }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (state.phase == Phase.QUENCH) {
            Text(
                stringResource(R.string.quench_title),
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(24.dp))
        }
        val progress = 1f - remaining.toFloat() / state.totalMillis.coerceAtLeast(1)
        val target = remember { EggPrefs.lastTarget(context) }.targetCookedness
        SunClock(progress = progress, phase = state.phase, modifier = Modifier.size(260.dp)) {
            CookingEgg(
                // Beim Abschrecken ist das Ei schon fertig gegart.
                cookedness = if (state.phase == Phase.QUENCH) target else progress * target,
                modifier = Modifier.size(170.dp),
                animated = state.phase == Phase.COOK,
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            // Aufrunden, damit die Anzeige erst bei wirklich abgelaufener Zeit 0:00 zeigt.
            formatDuration(remaining + 999),
            style = timerNumberStyle(),
        )
        Text(
            stringResource(R.string.done_at, doneAt),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        val nextAddition = state.additions.firstOrNull()
        // Bei gestaffeltem Kochen hat der Bereich für Zugaben eine feste Mindesthöhe, damit Uhr und
        // Zeit nicht nach oben springen, wenn „Ist drin“ erscheint. Gilt für den ganzen Lauf.
        val staggered = remember(state.endElapsedMillis) {
            state.additions.isNotEmpty() || state.prompt.isNotEmpty()
        }
        Column(
            modifier = if (staggered) Modifier.fillMaxWidth().heightIn(min = ADDITION_AREA_HEIGHT) else Modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (state.prompt.isNotEmpty()) {
                Text(
                    stringResource(R.string.add_now, state.prompt.labels(context)),
                    color = MaterialTheme.colorScheme.tertiary,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    colors = alarmButtonColors(),
                    onClick = onAdded,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp),
                ) {
                    Text(stringResource(R.string.added), style = MaterialTheme.typography.titleLarge)
                }
            } else if (nextAddition != null) {
                Text(
                    stringResource(
                        R.string.next_addition_in,
                        stringResource(nextAddition.doneness.labelRes),
                        formatDuration((nextAddition.atElapsedMillis - now).coerceAtLeast(0) + 999),
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        OutlinedButton(
            // Eine abgebrochene Kochzeit lässt sich nicht zurückholen: nachfragen. Abschrecken nicht.
            onClick = { if (state.phase == Phase.COOK) confirmCancel = true else onCancel() },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            Text(
                stringResource(if (state.phase == Phase.QUENCH) R.string.quench_skip else R.string.cancel),
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }

    if (confirmCancel && state.phase == Phase.COOK) {
        AlertDialog(
            onDismissRequest = { confirmCancel = false },
            title = { Text(stringResource(R.string.cancel_confirm_title)) },
            text = { Text(stringResource(R.string.cancel_confirm_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmCancel = false
                    onCancel()
                }) {
                    Text(stringResource(R.string.cancel_confirm_yes))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmCancel = false }) {
                    Text(stringResource(R.string.cancel_confirm_no))
                }
            },
        )
    }
}

/** Platz für die Aufforderung zum Dazugeben: zwei Zeilen Text, Abstand und der Knopf „Ist drin“. */
private val ADDITION_AREA_HEIGHT = 140.dp

// ───────────────────────── Fertig ─────────────────────────

/** [onStop] bekommt die Dauer des Abschreck-Timers in Sekunden, 0 = keiner. */
@Composable
private fun DoneScreen(onStop: (Int) -> Unit, modifier: Modifier = Modifier) {
    KeepScreenOn()
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Rein dekorativ; "Fertig!" darunter sagt dasselbe.
        Image(
            painter = painterResource(R.drawable.chicken_sun),
            contentDescription = null,
            modifier = Modifier.size(220.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(R.string.done_title),
            color = MaterialTheme.colorScheme.tertiary,
            style = MaterialTheme.typography.displayLarge,
        )
        Text(stringResource(R.string.done_text), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(48.dp))
        Button(
            colors = alarmButtonColors(),
            onClick = { onStop(0) },
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp),
        ) {
            Text(stringResource(R.string.stop), style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp))
        }
        Spacer(Modifier.height(24.dp))
        // Statt einer Voreinstellung: Wer abschrecken will, entscheidet das hier.
        Text(
            stringResource(R.string.quench_choose),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EggPrefs.QUENCH_OPTIONS_SECONDS.forEach { seconds ->
                OutlinedButton(
                    onClick = { onStop(seconds) },
                    // Schmaler Innenabstand, damit „1 min“ auch bei großer Schrift ganz hineinpasst.
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                ) {
                    FittingLabel(quenchLabel(LocalContext.current, seconds), MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

// ───────────────────────── Rückfrage ─────────────────────────

/** [onAnswer] bekommt die gewünschte Änderung der Kochzeit in Sekunden (0 = passt). */
@Composable
private fun FeedbackScreen(doneness: Doneness, onAnswer: (Int) -> Unit, modifier: Modifier = Modifier) {
    // Zurück heißt: nicht bewerten, die Zeit bleibt, wie sie ist.
    BackHandler { onAnswer(0) }
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(
            stringResource(R.string.feedback_title),
            style = MaterialTheme.typography.headlineLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        val buttonModifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
        FilledTonalButton(onClick = { onAnswer(EggPrefs.CORRECTION_STEP_SECONDS) }, modifier = buttonModifier) {
            Text(stringResource(R.string.feedback_too_soft), style = MaterialTheme.typography.titleLarge)
        }
        Button(onClick = { onAnswer(0) }, modifier = buttonModifier, colors = yolkButtonColors()) {
            Text(stringResource(R.string.feedback_perfect), style = MaterialTheme.typography.titleLarge)
        }
        FilledTonalButton(onClick = { onAnswer(-EggPrefs.CORRECTION_STEP_SECONDS) }, modifier = buttonModifier) {
            Text(stringResource(R.string.feedback_too_hard), style = MaterialTheme.typography.titleLarge)
        }
        Text(
            stringResource(R.string.feedback_hint, stringResource(doneness.labelRes)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = { onAnswer(0) }) {
            Text(stringResource(R.string.feedback_skip))
        }
    }
}

// ───────────────────────── Hilfen ─────────────────────────

@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}
