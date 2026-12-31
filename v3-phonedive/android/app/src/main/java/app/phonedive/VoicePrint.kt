package app.phonedive

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Lightweight, 100% offline on-device acoustic voiceprint gate.
 * Computes an L2-normalized 18-dim feature vector (16 Goertzel spectral log-energy bands
 * from 120 Hz to 3800 Hz + zero-crossing rate + RMS energy ratio) from 16 kHz mono PCM16 audio.
 *
 * NOTE: This is a lightweight local speaker similarity filter (not a forensic biometric lock).
 */
object VoicePrint {
    private const val SAMPLE_RATE = 16000.0
    private val BAND_FREQS = doubleArrayOf(
        120.0, 180.0, 250.0, 340.0, 450.0, 580.0, 740.0, 920.0,
        1150.0, 1400.0, 1700.0, 2050.0, 2450.0, 2900.0, 3350.0, 3800.0
    )
    const val DEFAULT_THRESHOLD = 0.80

    fun extractEmbedding(pcm: ShortArray, len: Int = pcm.size): FloatArray? {
        if (len < 1600) return null // Need at least 100 ms of audio
        val n = minOf(len, 16000 * 3) // Up to 3 seconds
        val vec = FloatArray(BAND_FREQS.size + 2)

        // Compute normalized energy & zero-crossing rate
        var energySum = 0.0
        var zcr = 0
        var prev = pcm[0].toInt()
        for (i in 0 until n) {
            val s = pcm[i] / 32768.0
            energySum += s * s
            val cur = pcm[i].toInt()
            if ((cur >= 0) != (prev >= 0)) zcr++
            prev = cur
        }
        val rms = sqrt(energySum / n)
        if (rms < 0.01) return null // Too quiet / silence

        // 16 Goertzel log-energy bands
        for (b in BAND_FREQS.indices) {
            val omega = 2.0 * PI * BAND_FREQS[b] / SAMPLE_RATE
            val coeff = 2.0 * cos(omega)
            var s0: Double
            var s1 = 0.0
            var s2 = 0.0
            for (i in 0 until n) {
                s0 = (pcm[i] / 32768.0) + coeff * s1 - s2
                s2 = s1
                s1 = s0
            }
            val power = (s1 * s1 + s2 * s2 - coeff * s1 * s2).coerceAtLeast(1e-12)
            vec[b] = ln(1.0 + sqrt(power) / (n * rms + 1e-6)).toFloat()
        }

        // Zero-crossing rate + crest factor
        vec[BAND_FREQS.size] = (zcr.toDouble() / n).toFloat()
        vec[BAND_FREQS.size + 1] = rms.coerceAtMost(1.0).toFloat()

        return normalize(vec)
    }

    fun averageEmbeddings(samples: List<FloatArray>): FloatArray? {
        if (samples.isEmpty()) return null
        val dim = samples.first().size
        val acc = FloatArray(dim)
        for (s in samples) {
            if (s.size != dim) continue
            for (i in 0 until dim) acc[i] += s[i]
        }
        return normalize(acc)
    }

    fun cosineSimilarity(a: FloatArray, b: FloatArray): Double {
        if (a.size != b.size || a.isEmpty()) return 0.0
        var dot = 0.0
        var na = 0.0
        var nb = 0.0
        for (i in a.indices) {
            dot += a[i] * b[i]
            na += a[i] * a[i]
            nb += b[i] * b[i]
        }
        val denom = sqrt(na) * sqrt(nb)
        return if (denom > 1e-9) dot / denom else 0.0
    }

    fun matches(enrolled: FloatArray, candidate: FloatArray, threshold: Double = DEFAULT_THRESHOLD): Boolean =
        cosineSimilarity(enrolled, candidate) >= threshold

    fun encode(vec: FloatArray): String = vec.joinToString(",") { "%.5f".format(java.util.Locale.US, it) }

    fun decode(raw: String): FloatArray? {
        if (raw.isBlank()) return null
        val parts = raw.split(',')
        if (parts.size != BAND_FREQS.size + 2) return null
        val out = FloatArray(parts.size)
        for (i in parts.indices) out[i] = parts[i].toFloatOrNull() ?: return null
        return out
    }

    private fun normalize(v: FloatArray): FloatArray {
        var norm = 0.0
        for (x in v) norm += x * x
        val d = sqrt(norm)
        if (d < 1e-9) return v
        return FloatArray(v.size) { (v[it] / d).toFloat() }
    }
}
