package com.dsadm.eieruhr.ui

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

private const val GUARD_MILLIS = 500L

/**
 * Verschluckt Berührungen kurz nach jedem Wechsel von [screen]. Sonst trifft der zweite Tipp eines
 * Doppeltipps den Knopf, der auf dem neuen Bildschirm an derselben Stelle steht.
 */
@Composable
fun Modifier.ignoreTouchesAfterChange(screen: Any): Modifier {
    val changedAt = remember(screen) { SystemClock.uptimeMillis() }
    return pointerInput(changedAt) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (SystemClock.uptimeMillis() - changedAt < GUARD_MILLIS) event.changes.forEach { it.consume() }
            }
        }
    }
}
