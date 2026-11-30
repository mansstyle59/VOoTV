package app.tvo.tv

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Son d'ouverture de TVO, fabriqué en direct (aucun fichier) : un souffle qui monte,
 * puis un « boum » grave et un accord lumineux au moment où l'on plonge dans le logo.
 */
object IntroSound {
    private const val RATE = 44100

    fun play(volume: Float = 0.35f) {
        thread(name = "tvo-intro") {
            runCatching {
                val secs = 2.2
                val n = (RATE * secs).toInt()
                val pcm = ShortArray(n)
                val rnd = java.util.Random(7)
                var lp = 0.0
                // Accord (mi) : notes en Hz, et un grave qui descend
                val notes = doubleArrayOf(164.81, 246.94, 329.63, 415.30, 493.88)
                for (i in 0 until n) {
                    val t = i.toDouble() / RATE
                    var v = 0.0
                    // Souffle : bruit filtré qui monte jusqu'à 0,55 s puis s'éteint
                    val wEnv = if (t < 0.55) (t / 0.55) * (t / 0.55) else exp(-(t - 0.55) * 9)
                    lp += (rnd.nextGaussian() - lp) * (0.02 + 0.25 * (t / secs).coerceAtMost(1.0))
                    v += lp * 0.35 * wEnv
                    if (t >= 0.5) {
                        val u = t - 0.5
                        // Boum grave (de 70 Hz à 40 Hz)
                        val f = 40 + 30 * exp(-u * 6)
                        v += sin(2 * PI * f * u) * exp(-u * 3.2) * 0.9 * (if (u < 0.01) u / 0.01 else 1.0)
                        // Accord lumineux, attaque douce
                        val att = (u / 0.04).coerceAtMost(1.0)
                        notes.forEachIndexed { k, fq -> v += sin(2 * PI * fq * u) * exp(-u * (1.6 + k * 0.25)) * 0.13 * att }
                    }
                    pcm[i] = (v * volume * 32767).coerceIn(-32767.0, 32767.0).toInt().toShort()
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(n * 2).build()
                track.write(pcm, 0, n)
                track.play()
                Thread.sleep((secs * 1000).toLong() + 200)
                track.release()
            }
        }
    }
}
