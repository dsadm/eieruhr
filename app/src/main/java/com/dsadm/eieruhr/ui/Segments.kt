package com.dsadm.eieruhr.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MultiChoiceSegmentedButtonRowScope
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonColors
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRowScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/*
 * Einheitliches Aussehen aller Segment-Reihen der Einstellungen.
 *
 * Gewählt: helles Dottergelb gefüllt, Text fett und ein 2 dp breiter Rand in Tintenfarbe.
 * Die Füllung allein hebt sich kaum vom Creme-Hintergrund ab; der dunkle Rand (etwa 15:1
 * zum Hintergrund) erfüllt die geforderten 3:1 für die Zustandsanzeige. Das kräftige
 * Dottergelb bleibt dem Start-Knopf vorbehalten, damit er die lauteste Fläche bleibt. Nicht gewählt bleibt beim dünnen
 * Material-Rand in `outline` und normaler Schriftstärke.
 *
 * Das Häkchen bleibt bewusst aus (`icon = {}`): es würde den Text verschieben und
 * in schmalen Segmenten den Platz für „Wachsweich“ kosten.
 *
 * Material legt gewählte Segmente selbst nach oben (zIndex), daher wird der dicke
 * Rand nicht vom überlappenden Nachbarn verdeckt. Die Breite kommt aus
 * `weight(1f)` der Reihe, fette Schrift ändert also keine Segmentgröße.
 *
 * Bei großer Schrift- oder Anzeigegröße passt „Wachsweich“ oder „Gramm“ nicht mehr in
 * ein Segment. Die Beschriftung schrumpft dann schrittweise bis [MinLabelSize], statt
 * abgeschnitten zu werden. Die Untergrenze steht in dp, weil eine sp-Grenze mit der
 * Schriftgröße mitwüchse und bei 200 % selbst schon zu breit wäre. Der Innenabstand ist
 * schmaler als Materials 12 dp.
 */

private val SelectedBorderWidth = 2.dp
private val MinLabelSize = 10.dp
private val SegmentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)

@Composable
private fun segmentColors(): SegmentedButtonColors {
    val scheme = MaterialTheme.colorScheme
    return SegmentedButtonDefaults.colors(
        activeContainerColor = scheme.secondaryContainer,
        activeContentColor = scheme.onSecondaryContainer,
        activeBorderColor = scheme.onSurface,
    )
}

@Composable
private fun segmentBorder(selected: Boolean): BorderStroke =
    if (selected) {
        SegmentedButtonDefaults.borderStroke(MaterialTheme.colorScheme.onSurface, SelectedBorderWidth)
    } else {
        SegmentedButtonDefaults.borderStroke(MaterialTheme.colorScheme.outline)
    }

@Composable
private fun SegmentLabel(text: String, selected: Boolean) {
    FittingLabel(text, MaterialTheme.typography.labelLarge, if (selected) FontWeight.Bold else null)
}

/** Einzeilige Beschriftung, die bis [MinLabelSize] schrumpft, statt abgeschnitten zu werden. */
@Composable
fun FittingLabel(text: String, style: TextStyle, fontWeight: FontWeight? = null) {
    Text(
        text,
        maxLines = 1,
        style = style,
        fontWeight = fontWeight,
        autoSize = TextAutoSize.StepBased(
            minFontSize = with(LocalDensity.current) { MinLabelSize.toSp() },
            maxFontSize = style.fontSize,
        ),
    )
}

/** Segment einer Reihe mit genau einer Auswahl. */
@Composable
fun SingleChoiceSegmentedButtonRowScope.EggSegment(
    label: String,
    selected: Boolean,
    index: Int,
    count: Int,
    onClick: () -> Unit,
) {
    SegmentedButton(
        selected = selected,
        onClick = onClick,
        shape = SegmentedButtonDefaults.itemShape(index, count),
        colors = segmentColors(),
        border = segmentBorder(selected),
        icon = {},
        contentPadding = SegmentPadding,
    ) {
        SegmentLabel(label, selected)
    }
}

/** Segment einer Reihe, in der mehrere gewählt sein dürfen. */
@Composable
fun MultiChoiceSegmentedButtonRowScope.EggSegment(
    label: String,
    checked: Boolean,
    index: Int,
    count: Int,
    onCheckedChange: (Boolean) -> Unit,
) {
    SegmentedButton(
        checked = checked,
        onCheckedChange = onCheckedChange,
        shape = SegmentedButtonDefaults.itemShape(index, count),
        colors = segmentColors(),
        border = segmentBorder(checked),
        icon = {},
        contentPadding = SegmentPadding,
    ) {
        SegmentLabel(label, checked)
    }
}
