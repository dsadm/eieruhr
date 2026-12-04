package com.dsadm.eieruhr.ui

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.dsadm.eieruhr.domain.Doneness
import kotlin.math.min

/**
 * Wie "durch" ein Ei bei der jeweiligen Garstufe am Ende ist (0 = roh, 1 = komplett fest).
 * Reine Illustration, keine Messung.
 */
val Doneness.targetCookedness: Float
    get() = when (this) {
        Doneness.SOFT -> 0.45f
        Doneness.MEDIUM -> 0.7f
        Doneness.HARD -> 1f
    }

private val Ink = Color(0xFF2A211B)
private val WhiteRaw = Color(0xFFEDE2B4)
private val WhiteSet = Color(0xFFFFFEFA)
private val YolkLiquid = Color(0xFFF28C0A)
private val YolkFirm = Color(0xFFF3D46E)

/** Bis hierhin stockt nur das Eiweiß, danach der Dotter von außen nach innen. */
private const val WHITE_SET_AT = 0.4f
private const val YOLK_STARTS_AT = 0.35f

/** Unter dieser Breite wären die Rasterpunkte nur noch grauer Schleier. */
private val MIN_WIDTH_FOR_SCREENTONE = 48.dp

/**
 * Ei im Querschnitt im Manga-Stil, passend zum Tusche-Holzschnitt des App-Symbols:
 * Tuschekontur, Rasterpunkte auf der Schattenseite, flacher Dotter. [cookedness] von 0 (roh)
 * bis 1 (hart gekocht). Ein flüssiger Dotter glänzt mit Lichtkante und Glitzerstern, ein fester
 * ist matt und schraffiert. Mit [animated] funkelt der Glitzer leicht, außer das System soll
 * Animationen entfernen. [description] ist der Text für Vorlesehilfen; ohne ihn gilt das Ei als
 * reine Dekoration.
 */
@Composable
fun CookingEgg(
    cookedness: Float,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
    description: String? = null,
) {
    val context = LocalContext.current
    val motionAllowed = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
    }
    val wobble = if (animated && motionAllowed) {
        val transition = rememberInfiniteTransition(label = "dotter")
        val value by transition.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse),
            label = "wabern",
        )
        value
    } else {
        0f
    }
    val c = cookedness.coerceIn(0f, 1f)
    val whiteSet = (c / WHITE_SET_AT).coerceIn(0f, 1f)
    val yolkFirm = ((c - YOLK_STARTS_AT) / (1f - YOLK_STARTS_AT)).coerceIn(0f, 1f)

    val semantics = if (description != null) {
        Modifier.semantics {
            contentDescription = description
            role = Role.Image
        }
    } else {
        Modifier
    }
    Canvas(modifier.then(semantics)) {
        // Etwas kleiner als die Fläche, damit die Kontur nicht am Rand abgeschnitten wird.
        val eggHeight = min(size.height, size.width / 0.78f) * 0.94f
        val eggWidth = eggHeight * 0.78f
        val left = (size.width - eggWidth) / 2
        val top = (size.height - eggHeight) / 2
        fun x(fraction: Float) = left + eggWidth * fraction
        fun y(fraction: Float) = top + eggHeight * fraction
        val line = eggWidth * 0.05f

        // Eiform: oben spitz, unten rund.
        val egg = Path().apply {
            moveTo(x(0.5f), y(0f))
            cubicTo(x(0.80f), y(0f), x(1f), y(0.38f), x(1f), y(0.62f))
            cubicTo(x(1f), y(0.83f), x(0.78f), y(1f), x(0.5f), y(1f))
            cubicTo(x(0.22f), y(1f), x(0f), y(0.83f), x(0f), y(0.62f))
            cubicTo(x(0f), y(0.38f), x(0.20f), y(0f), x(0.5f), y(0f))
            close()
        }
        drawPath(egg, lerp(WhiteRaw, WhiteSet, whiteSet))
        if (eggWidth >= MIN_WIDTH_FOR_SCREENTONE.toPx()) {
            clipPath(egg) { drawScreentone(left, top, eggWidth, eggHeight) }
        }
        drawPath(egg, Ink, style = Stroke(width = line))

        val yolkCenter = Offset(x(0.5f), y(0.6f))
        val yolkRadius = eggWidth * 0.28f
        drawCircle(YolkFirm, yolkRadius, yolkCenter)
        // Flüssiger Kern schrumpft, je fester der Dotter wird.
        val liquid = yolkRadius * (1f - yolkFirm)
        if (liquid > 0.5f) {
            drawCircle(YolkLiquid, liquid, yolkCenter)
            // Lichtkante oben links und ein Glitzer: flüssig glänzt.
            drawArc(
                color = Color.White,
                startAngle = 195f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = yolkCenter - Offset(liquid * 0.62f, liquid * 0.62f),
                size = Size(liquid * 1.24f, liquid * 1.24f),
                style = Stroke(width = liquid * 0.16f, cap = StrokeCap.Round),
            )
            drawSparkle(
                center = yolkCenter + Offset(liquid * 0.42f, -liquid * 0.45f),
                radius = liquid * 0.26f * (1f + 0.15f * wobble),
            )
        } else {
            // Fester Dotter: Schraffur statt Glanz.
            for (i in 0..2) {
                val offset = yolkRadius * (0.15f + 0.22f * i)
                drawLine(
                    color = Ink.copy(alpha = 0.5f),
                    start = yolkCenter + Offset(offset, yolkRadius * 0.25f),
                    end = yolkCenter + Offset(offset - yolkRadius * 0.2f, yolkRadius * 0.6f),
                    strokeWidth = line * 0.6f,
                    cap = StrokeCap.Round,
                )
            }
        }
        drawCircle(Ink, yolkRadius, yolkCenter, style = Stroke(width = line * 0.75f))
    }
}

/** Rasterpunkte wie im gedruckten Comic: Licht von oben links, nach unten rechts größere Punkte. */
private fun DrawScope.drawScreentone(left: Float, top: Float, width: Float, height: Float) {
    val step = width * 0.08f
    val light = Offset(left + width * 0.3f, top + height * 0.25f)
    var row = 0
    var py = top
    while (py < top + height) {
        var px = left + if (row % 2 == 1) step / 2 else 0f
        while (px < left + width) {
            val distance = (Offset(px, py) - light).getDistance() / height
            if (distance > 0.58f) {
                val dot = width * (0.008f + 0.02f * ((distance - 0.58f) / 0.4f).coerceAtMost(1f))
                drawCircle(Ink.copy(alpha = 0.45f), dot, Offset(px, py))
            }
            px += step
        }
        py += step * 0.866f
        row++
    }
}

/** Vierzackiger Glitzerstern. */
private fun DrawScope.drawSparkle(center: Offset, radius: Float) {
    val star = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x, center.y, center.x + radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + radius)
        quadraticTo(center.x, center.y, center.x - radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - radius)
        close()
    }
    drawPath(star, Color.White)
}
