package com.dsadm.eieruhr.boil

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.log10

object BoilListener {
    private const val SAMPLE_RATE = 16_000

    fun hasPermission(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /**
     * Hört über das Mikrofon mit und meldet einmal pro Sekunde den Pegel in dB.
     * Es wird nichts gespeichert oder übertragen, nur die Lautstärke berechnet.
     * Läuft, bis die Coroutine abgebrochen wird; false, wenn das Mikrofon nicht nutzbar ist.
     */
    suspend fun recordLevels(context: Context, onSecond: (levelDb: Float) -> Unit): Boolean =
        withContext(Dispatchers.Default) {
            if (!hasPermission(context)) return@withContext false
            val minBuffer = AudioRecord.getMinBufferSize(
                SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
            )
            if (minBuffer <= 0) return@withContext false
            // VOICE_RECOGNITION: ohne automatische Pegelregelung, die den Verlauf verfälschen würde.
            val record = try {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    maxOf(minBuffer, SAMPLE_RATE * 2),
                )
            } catch (e: SecurityException) {
                return@withContext false
            }
            if (record.state != AudioRecord.STATE_INITIALIZED) {
                record.release()
                return@withContext false
            }
            try {
                record.startRecording()
                val buffer = ShortArray(SAMPLE_RATE / 10)
                var previous = 0f
                var sumSquares = 0.0
                var count = 0
                while (isActive) {
                    val read = record.read(buffer, 0, buffer.size)
                    if (read < 0) return@withContext false
                    for (i in 0 until read) {
                        val sample = buffer[i] / 32768f
                        // Betont das helle Rauschen des Wassers gegenüber tiefem Brummen (Kühlschrank, Abzug).
                        val filtered = sample - 0.95f * previous
                        previous = sample
                        sumSquares += filtered * filtered
                    }
                    count += read
                    if (count >= SAMPLE_RATE) {
                        onSecond((10 * log10(sumSquares / count + 1e-12)).toFloat())
                        sumSquares = 0.0
                        count = 0
                    }
                }
                true
            } finally {
                try {
                    record.stop()
                } catch (e: IllegalStateException) {
                    // War noch nicht gestartet.
                }
                record.release()
            }
        }
}
