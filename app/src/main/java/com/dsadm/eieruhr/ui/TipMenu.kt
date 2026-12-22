package com.dsadm.eieruhr.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dsadm.eieruhr.R
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/** Was man dem Entwickler spendieren kann. Rein freiwillig: Nichts in der App darf davon abhängen. */
private enum class Tip(val euros: Int, @param:StringRes val labelRes: Int) {
    RAW(1, R.string.tip_raw),
    FRIED(3, R.string.tip_fried),
    OMELETTE(5, R.string.tip_omelette),
    BENEDICT(10, R.string.tip_benedict),
}

/** Trinkgeld als kleine Speisekarte; ein Tipp öffnet PayPal mit dem Betrag im Browser. */
@Composable
fun TipMenu(modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    val url = stringResource(R.string.tip_url)
    val openLabel = stringResource(R.string.tip_open)
    val price = remember {
        NumberFormat.getCurrencyInstance(Locale.getDefault()).apply {
            currency = Currency.getInstance("EUR")
            maximumFractionDigits = 0
        }
    }
    Column(modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.tip_title),
            style = MaterialTheme.typography.titleLarge,
            fontFamily = Voice,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Column(Modifier.padding(vertical = 8.dp)) {
            Tip.entries.forEach { tip ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button, onClickLabel = openLabel) {
                            uriHandler.openUri("$url/${tip.euros}EUR")
                        }
                        .heightIn(min = 60.dp)
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TipDrawing(tip, Modifier.size(48.dp))
                    // Name und Punkte füllen die Zeile, damit die Preise rechts bündig stehen.
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(tip.labelRes), style = MaterialTheme.typography.bodyLarge)
                        Leader(Modifier.weight(1f))
                    }
                    Text(price.format(tip.euros), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        Text(
            stringResource(R.string.tip_text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
    }
}

/** Führungspunkte zwischen Gericht und Preis. */
@Composable
private fun Leader(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.outline
    Canvas(modifier.height(4.dp)) {
        val step = 7.dp.toPx()
        var x = size.width
        while (x > 0f) {
            drawCircle(color, 1.dp.toPx(), Offset(x, size.height / 2))
            x -= step
        }
    }
}

private val Ink = Color(0xFF2A211B)
private val White = Color(0xFFFFFEFA)
private val Yolk = Color(0xFFF28C0A)
private val Omelette = Color(0xFFF3D46E)
private val Hollandaise = Color(0xFFFFC233)
private val Muffin = Color(0xFFD9A566)
private val Ham = Color(0xFFE58A78)
private val Chives = Color(0xFF5E7D3A)

private val Outline = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)

/** Dekorativ; der Name steht daneben. Gezeichnet auf einer Fläche von 100 × 100. */
@Composable
private fun TipDrawing(tip: Tip, modifier: Modifier = Modifier) {
    if (tip == Tip.RAW) {
        Box(modifier, contentAlignment = Alignment.Center) { CookingEgg(0f, Modifier.size(44.dp), animated = false) }
        return
    }
    Canvas(modifier) {
        scale(size.minDimension / 100f, pivot = Offset.Zero) {
            when (tip) {
                Tip.RAW -> Unit
                Tip.FRIED -> drawFriedEgg()
                Tip.OMELETTE -> drawOmelette()
                Tip.BENEDICT -> drawBenedict()
            }
        }
    }
}

private fun DrawScope.inked(path: Path, fill: Color) {
    drawPath(path, fill)
    drawPath(path, Ink, style = Outline)
}

private fun DrawScope.drawFriedEgg() {
    val white = Path().apply {
        moveTo(30f, 20f)
        cubicTo(48f, 4f, 66f, 20f, 76f, 24f)
        cubicTo(98f, 32f, 98f, 54f, 86f, 64f)
        cubicTo(78f, 72f, 78f, 90f, 58f, 88f)
        cubicTo(44f, 87f, 40f, 80f, 26f, 80f)
        cubicTo(4f, 79f, 2f, 56f, 13f, 46f)
        cubicTo(22f, 38f, 18f, 30f, 30f, 20f)
        close()
    }
    inked(white, White)
    val center = Offset(50f, 50f)
    drawCircle(Yolk, 19f, center)
    drawArc(
        Color.White, 195f, 70f, useCenter = false,
        topLeft = center - Offset(12f, 12f), size = Size(24f, 24f),
        style = Stroke(width = 4f, cap = StrokeCap.Round),
    )
    drawCircle(Ink, 19f, center, style = Outline)
}

private fun DrawScope.drawOmelette() {
    val folded = Path().apply {
        moveTo(6f, 66f)
        cubicTo(8f, 14f, 92f, 14f, 94f, 66f)
        cubicTo(94f, 80f, 6f, 80f, 6f, 66f)
        close()
    }
    inked(folded, Omelette)
    // Die obere Hälfte liegt über der unteren.
    val fold = Path().apply {
        moveTo(8f, 62f)
        cubicTo(28f, 69f, 72f, 69f, 92f, 62f)
    }
    drawPath(fold, Ink, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
    listOf(Offset(32f, 46f) to Offset(38f, 41f), Offset(50f, 38f) to Offset(57f, 41f), Offset(66f, 52f) to Offset(72f, 47f), Offset(47f, 54f) to Offset(54f, 53f))
        .forEach { (from, to) -> drawLine(Chives, from, to, strokeWidth = 4.5f, cap = StrokeCap.Round) }
}

private fun DrawScope.drawBenedict() {
    fun layer(color: Color, left: Float, top: Float, width: Float, height: Float) {
        val corner = CornerRadius(height / 2.4f)
        drawRoundRect(color, Offset(left, top), Size(width, height), corner)
        drawRoundRect(Ink, Offset(left, top), Size(width, height), corner, style = Outline)
    }
    layer(Muffin, 13f, 70f, 74f, 20f)
    layer(Ham, 7f, 59f, 86f, 12f)
    val poached = Path().apply {
        moveTo(17f, 59f)
        cubicTo(15f, 12f, 85f, 12f, 83f, 59f)
        close()
    }
    inked(poached, White)
    // Die Sauce läuft oben über das pochierte Ei.
    val sauce = Path().apply {
        moveTo(21f, 40f)
        cubicTo(28f, 14f, 72f, 14f, 79f, 40f)
        cubicTo(80f, 52f, 69f, 51f, 68f, 42f)
        cubicTo(65f, 37f, 59f, 38f, 58f, 46f)
        cubicTo(56f, 58f, 45f, 57f, 44f, 46f)
        cubicTo(43f, 38f, 35f, 37f, 33f, 43f)
        cubicTo(31f, 50f, 21f, 49f, 21f, 40f)
        close()
    }
    inked(sauce, Hollandaise)
}
