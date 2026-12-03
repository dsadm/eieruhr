package com.dsadm.eieruhr.ui

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.dsadm.eieruhr.data.EggPrefs
import com.dsadm.eieruhr.domain.BoilingPoint
import com.dsadm.eieruhr.domain.EggCalculator

/** Der geltende Siedepunkt und der Weg, ohne Barometer die Höhe einzugeben. */
class BoilingPointState(val current: BoilingPoint, val setAltitude: (metres: Int) -> Unit)

/**
 * Siedepunkt für den Einstellbildschirm: hört auf das Barometer, sonst gilt die eingegebene Höhe.
 * Merkt den Wert für Kachel, Widget und Shortcuts, die keinen eigenen Sensorzugriff haben.
 * Die Regeln stehen in [EggCalculator.boilingPoint].
 */
@Composable
fun rememberBoilingPoint(): BoilingPointState {
    val context = LocalContext.current
    val sensorManager = remember { context.getSystemService(SensorManager::class.java) }
    val sensor = remember { sensorManager?.getDefaultSensor(Sensor.TYPE_PRESSURE) }
    // Bis der erste Messwert da ist, gilt der zuletzt gemessene; so springt die Zeit beim Öffnen nicht.
    var measuredC by remember {
        mutableStateOf(if (sensor != null) EggPrefs.savedBoilingPointC(context) else null)
    }
    var altitudeM by remember { mutableStateOf(EggPrefs.altitudeM(context)) }

    DisposableEffect(sensor) {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                EggCalculator.boilingPointFromPressure(event.values[0].toDouble())?.let { measuredC = it }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sensor != null) {
            sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
        onDispose { sensorManager?.unregisterListener(listener) }
    }

    val current = EggCalculator.boilingPoint(measuredC, hasBarometer = sensor != null, altitudeM = altitudeM)
    LaunchedEffect(current) {
        if (current.shouldStore) EggPrefs.setBoilingPointC(context, current.celsius)
    }
    return BoilingPointState(current) { metres ->
        altitudeM = metres
        EggPrefs.setAltitudeM(context, metres)
    }
}
