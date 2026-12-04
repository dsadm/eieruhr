package com.dsadm.eieruhr.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.dsadm.eieruhr.timer.Phase
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Laufende Uhr als Sonnenscheibe aus dem App-Symbol: ein blasses Zifferblatt mit zwölf
 * Strichen, über das von zwölf Uhr an im Uhrzeigersinn ein zinnoberroter Sektor wächst,
 * wie bei einem Küchenwecker zum Aufziehen. Wo der Sektor liegt, stehen die Striche in
 * Papierfarbe, wie die hellen Striche auf der roten Sonne im Symbol. Beim Abschrecken
 * ([Phase.QUENCH]) ist der Sektor gedämpft, damit Abkühlen nicht nach Kochen aussieht.
 * [content] liegt mittig darüber.
 */
@Composable
fun SunClock(
    progress: Float,
    phase: Phase,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val p = progress.coerceIn(0f, 1f)
    val colors = MaterialTheme.colorScheme
    val dial = colors.surfaceContainerHighest
    val tick = colors.onSurfaceVariant.copy(alpha = 0.6f)
    val sector = if (phase == Phase.QUENCH) colors.outline.copy(alpha = 0.45f) else Vermilion
    // Papierfarbe auch im dunklen Schema, damit die Striche wie im Symbol hell auf Rot stehen.
    val tickOnSector = if (phase == Phase.QUENCH) colors.surface else Paper

    Box(modifier.progressSemantics(p), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val radius = min(size.width, size.height) / 2
            val center = Offset(size.width / 2, size.height / 2)
            drawCircle(dial, radius, center)
            val sweep = 360f * p
            val sectorPath = Path().apply {
                // Ein Bogen über volle 360 Grad wäre leer, daher am Ende ein ganzer Kreis.
                if (sweep >= 360f) {
                    addOval(Rect(center, radius))
                } else {
                    moveTo(center.x, center.y)
                    arcTo(Rect(center, radius), -90f, sweep, forceMoveTo = false)
                    close()
                }
            }
            if (sweep > 0f) drawPath(sectorPath, sector)

            val outer = radius * 0.92f
            val inner = radius * 0.80f
            val width = 3.dp.toPx()
            fun ticks(color: Color, indices: IntRange = 0 until 12) {
                for (i in indices) {
                    val angle = Math.toRadians((i * 30.0) - 90.0)
                    val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
                    drawLine(
                        color = color,
                        start = center + direction * inner,
                        end = center + direction * outer,
                        strokeWidth = width,
                        cap = StrokeCap.Round,
                    )
                }
            }
            // Der Strich bei zwölf Uhr läge genau auf der Startkante des Sektors und wäre längs
            // geteilt: Sobald die Uhr läuft, steht er ganz in Papierfarbe.
            if (sweep > 0f) {
                ticks(tick, 1 until 12)
                ticks(tickOnSector, 0..0)
                // Auf dem Sektor dieselben Striche in Papierfarbe, genau an seiner Kante abgeschnitten.
                clipPath(sectorPath) { ticks(tickOnSector, 1 until 12) }
            } else {
                ticks(tick)
            }
        }
        content()
    }
}
