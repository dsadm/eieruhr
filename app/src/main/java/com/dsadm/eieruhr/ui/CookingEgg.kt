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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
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

private val Shell = Color(0xFFE3C29B)
private val WhiteRaw = Color(0xFFEDE2B4)
private val WhiteSet = Color(0xFFFFFEFA)
private val YolkLiquid = Color(0xFFF28C0A)
private val YolkFirm = Color(0xFFF3D46E)

/** Bis hierhin stockt nur das Eiweiß, danach der Dotter von außen nach innen. */
private const val WHITE_SET_AT = 0.4f
private const val YOLK_STARTS_AT = 0.35f

/**
 * Ei im Querschnitt. [cookedness] von 0 (roh) bis 1 (hart gekocht).
 * Mit [animated] wabert der noch flüssige Teil des Dotters leicht, außer das System
 * soll Animationen entfernen. [description] ist der Text für Vorlesehilfen; ohne ihn
 * gilt das Ei als reine Dekoration.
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
        val eggHeight = min(size.height, size.width / 0.78f)
        val eggWidth = eggHeight * 0.78f
        val left = (size.width - eggWidth) / 2
        val top = (size.height - eggHeight) / 2
        fun x(fraction: Float) = left + eggWidth * fraction
        fun y(fraction: Float) = top + eggHeight * fraction

        // Eiform: oben spitz, unten rund.
        val egg = Path().apply {
            moveTo(x(0.5f), y(0f))
            cubicTo(x(0.80f), y(0f), x(1f), y(0.38f), x(1f), y(0.62f))
            cubicTo(x(1f), y(0.83f), x(0.78f), y(1f), x(0.5f), y(1f))
            cubicTo(x(0.22f), y(1f), x(0f), y(0.83f), x(0f), y(0.62f))
            cubicTo(x(0f), y(0.38f), x(0.20f), y(0f), x(0.5f), y(0f))
            close()
        }
        drawPath(egg, Shell)
        scale(0.93f, pivot = Offset(x(0.5f), y(0.55f))) {
            drawPath(egg, lerp(WhiteRaw, WhiteSet, whiteSet))
        }

        val yolkCenter = Offset(x(0.5f), y(0.61f))
        val yolkRadius = eggWidth * 0.27f
        drawCircle(YolkFirm, yolkRadius, yolkCenter)

        // Flüssiger Kern schrumpft, je fester der Dotter wird.
        val liquidRadius = yolkRadius * (1f - yolkFirm) * (1f + 0.03f * wobble)
        if (liquidRadius > 0.5f) {
            drawCircle(
                brush = Brush.radialGradient(
                    0f to YolkLiquid,
                    0.75f to YolkLiquid,
                    1f to lerp(YolkLiquid, YolkFirm, 0.6f),
                    center = yolkCenter,
                    radius = liquidRadius,
                ),
                radius = liquidRadius,
                center = yolkCenter,
            )
            // Glanzlicht auf dem flüssigen Teil.
            drawCircle(
                color = Color.White.copy(alpha = 0.4f * (1f - yolkFirm)),
                radius = liquidRadius * 0.16f,
                center = yolkCenter + Offset(
                    -liquidRadius * (0.35f + 0.04f * wobble),
                    -liquidRadius * 0.35f,
                ),
            )
        }
    }
}
