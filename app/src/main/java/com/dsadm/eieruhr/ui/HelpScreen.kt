package com.dsadm.eieruhr.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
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
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            stringResource(title),
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, lineHeight = 25.sp),
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                        )
                        HelpBody(stringResource(text))
                    }
                }
            }
        }
    }
}

/** Fließtext der Anleitung: etwas enger als bodyLarge, mit festem Zeilenabstand. */
@Composable
private fun bodyStyle(): TextStyle =
    MaterialTheme.typography.bodyLarge.copy(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.1.sp,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f),
    )

/** Ein Anleitungstext, gegliedert nach [parseHelp]: Absätze, Schritte und Begriffe. */
@Composable
private fun HelpBody(text: String) {
    val style = bodyStyle()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        parseHelp(text).forEach { paragraph ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                paragraph.forEach { line ->
                    when (line) {
                        is HelpLine.Step -> Step(line, style)
                        is HelpLine.Term -> Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)) {
                                    append(line.term)
                                    append(": ")
                                }
                                append(line.text)
                            },
                            style = style,
                        )
                        is HelpLine.Plain -> Text(line.text, style = style)
                    }
                }
            }
        }
    }
}

/** Schritt mit roter Stempel-Nummer und hängendem Einzug. */
@Composable
private fun Step(step: HelpLine.Step, style: TextStyle) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(22.dp)
                .background(Vermilion, CircleShape),
        ) {
            Text(
                step.number.toString(),
                color = Paper,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                lineHeight = 13.sp,
            )
        }
        Text(step.text, style = style, modifier = Modifier.weight(1f))
    }
}
