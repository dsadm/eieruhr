package com.dsadm.eieruhr.ui

import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dsadm.eieruhr.R
import com.dsadm.eieruhr.data.EggPrefs
import com.dsadm.eieruhr.domain.CookingTally
import com.dsadm.eieruhr.domain.Doneness
import com.dsadm.eieruhr.labelRes
import com.dsadm.eieruhr.timer.Phase

/**
 * Info-Seite: das Ei vor der Sonnenuhr aus dem App-Symbol, die eigene Eier-Bilanz als Strichliste,
 * das freiwillige Trinkgeld und unten, wie bei einem Holzschnitt, Lizenz und Namensstempel.
 */
@Composable
fun AboutScreen(onClose: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val tally = remember { EggPrefs.tally(context) }
    val version = remember {
        context.packageManager
            .getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            .versionName.orEmpty()
    }
    Column(modifier = modifier) {
        ScreenHeader(stringResource(R.string.about_menu), onClose)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SunEgg(start = tally.favorite ?: Doneness.MEDIUM)
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.displaySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 16.dp),
            )
            Text(
                stringResource(R.string.about_version, version),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TallySheet(tally, Modifier.padding(top = 28.dp))
            TipMenu(Modifier.padding(top = 28.dp))
            Colophon(Modifier.padding(top = 32.dp, bottom = 8.dp))
        }
    }
}

/** Osterei: Antippen kocht das Ei eine Stufe weiter, und die Uhr dreht mit; nach „hart“ wieder „weich“. */
@Composable
private fun SunEgg(start: Doneness) {
    val haptics = LocalHapticFeedback.current
    var stage by rememberSaveable { mutableIntStateOf(start.ordinal) }
    // Beim Öffnen kocht das Ei einmal von roh bis zur ersten Stufe.
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { opened = true }
    val doneness = Doneness.entries[stage]
    val cooked by animateFloatAsState(
        if (opened) doneness.targetCookedness else 0f,
        tween(900),
        label = "osterei",
    )
    val description = stringResource(R.string.egg_preview, stringResource(doneness.labelRes))
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = stringResource(R.string.about_egg_cook),
                ) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    stage = (stage + 1) % Doneness.entries.size
                }
                .semantics { contentDescription = description },
        ) {
            // Hier zeigt die Uhr keinen Fortschritt an, den man vorlesen müsste.
            SunClock(cooked, Phase.COOK, Modifier.size(200.dp).clearAndSetSemantics { }) {
                CookingEgg(cooked, Modifier.size(132.dp), animated = false)
            }
        }
        AnimatedVisibility(visible = doneness == Doneness.HARD, label = "osterei") {
            Text(
                stringResource(R.string.about_egg_hard),
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

/** Die Eier-Bilanz als Strichliste, ein Strich je Lauf; die liebste Garstufe steht in Zinnober. */
@Composable
private fun TallySheet(tally: CookingTally, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (tally.runs == 0) {
                        stringResource(R.string.about_tally_none)
                    } else {
                        pluralStringResource(R.plurals.about_tally, tally.runs, tally.runs)
                    },
                    style = MaterialTheme.typography.titleLarge.copy(lineBreak = LineBreak.Heading),
                    fontFamily = Voice,
                    fontWeight = FontWeight.Bold,
                )
                tally.favorite?.let {
                    Text(
                        stringResource(R.string.about_favorite, stringResource(it.labelRes)),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Doneness.entries.filter { tally.count(it) > 0 }.forEach { doneness ->
                val count = tally.count(doneness)
                Column(
                    modifier = Modifier.semantics(mergeDescendants = true) { },
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(doneness.labelRes), style = MaterialTheme.typography.labelLarge)
                        Text(count.toString(), style = MaterialTheme.typography.labelLarge)
                    }
                    TallyMarks(
                        count,
                        if (doneness == tally.favorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

private val BundleWidth = 30.dp
private val BundleGap = 10.dp
private val MarkHeight = 22.dp
private val LineGap = 8.dp

/** Striche in Fünferbündeln, der fünfte quer; bricht um, wenn die Zeile voll ist. */
@Composable
private fun TallyMarks(count: Int, color: Color) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val perLine = ((maxWidth + BundleGap) / (BundleWidth + BundleGap)).toInt().coerceAtLeast(1)
        val bundles = (count + 4) / 5
        val lines = (bundles + perLine - 1) / perLine
        Canvas(Modifier.fillMaxWidth().height(MarkHeight * lines + LineGap * (lines - 1))) {
            val step = BundleWidth.toPx() / 5
            val height = MarkHeight.toPx()
            for (i in 0 until count) {
                val bundle = i / 5
                val left = (bundle % perLine) * (BundleWidth + BundleGap).toPx()
                val top = (bundle / perLine) * (MarkHeight + LineGap).toPx()
                // Kleine, feste Abweichungen, damit die Striche wie von Hand gezogen aussehen.
                val sway = ((i * 7) % 5 - 2) * 0.5.dp.toPx()
                val (from, to) = if (i % 5 == 4) {
                    Offset(left, top + height * 0.78f) to Offset(left + BundleWidth.toPx(), top + height * 0.22f + sway)
                } else {
                    val x = left + step * (i % 5 + 0.6f)
                    Offset(x + sway, top + height * 0.06f) to Offset(x - sway * 0.6f, top + height * 0.94f)
                }
                drawLine(color, from, to, strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
            }
        }
    }
}

/** Was unter einem Druck steht: Versprechen, Lizenz, Quellcode und der Stempel des Urhebers. */
@Composable
private fun Colophon(modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    val sourceUrl = stringResource(R.string.about_source_url)
    val developer = stringResource(R.string.about_developer)
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Text(
            stringResource(R.string.about_promise),
            // Etwas enger als üblich, damit die drei Sätze auf üblichen Breiten in eine Zeile passen.
            style = MaterialTheme.typography.bodyLarge.copy(letterSpacing = 0.1.sp, lineBreak = LineBreak.Heading),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.about_license),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // Öffnet den Browser; die App selbst geht dafür nicht ins Netz.
                TextButton(
                    onClick = { uriHandler.openUri(sourceUrl) },
                    // Bündig mit der Lizenz; die runde Knopfform würde dann den ersten Buchstaben anschneiden.
                    shape = RectangleShape,
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    Text(stringResource(R.string.about_source), style = MaterialTheme.typography.labelLarge)
                }
            }
            Seal("dsadm", Modifier.clearAndSetSemantics { contentDescription = developer })
        }
    }
}

/** Roter Namensstempel, wie ihn Holzschnitte tragen und wie das kleine rote Quadrat im App-Symbol. */
@Composable
private fun Seal(name: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .rotate(-4f)
            .background(Vermilion, RoundedCornerShape(4.dp))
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
