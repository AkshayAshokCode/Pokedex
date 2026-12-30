package com.akshayashokcode.pokedex.domain

import kotlin.math.abs

/** Decoded mono sound. */
class Pcm(val sampleRate: Int, val samples: ShortArray) {
    val seconds: Float get() = samples.size.toFloat() / sampleRate

    /** How loud each [slice] seconds is, scaled so the loudest is 1. Drives the bounce and the vibration. */
    fun loudness(slice: Float = 0.02f): FloatArray {
        val size = (sampleRate * slice).toInt().coerceAtLeast(1)
        val levels = FloatArray((samples.size + size - 1) / size) { index ->
            val from = index * size
            val to = minOf(from + size, samples.size)
            var sum = 0L
            for (i in from until to) sum += abs(samples[i].toInt())
            sum.toFloat() / (to - from)
        }
        val peak = levels.maxOrNull() ?: 0f
        return if (peak == 0f) levels else FloatArray(levels.size) { levels[it] / peak }
    }

    fun toWav(): ByteArray {
        val out = ByteArray(44 + samples.size * 2)
        fun text(at: Int, value: String) = value.forEachIndexed { i, c -> out[at + i] = c.code.toByte() }
        fun number(at: Int, value: Int, bytes: Int) = repeat(bytes) { out[at + it] = (value shr (8 * it)).toByte() }
        text(0, "RIFF"); number(4, 36 + samples.size * 2, 4); text(8, "WAVEfmt ")
        number(16, 16, 4); number(20, 1, 2); number(22, 1, 2)
        number(24, sampleRate, 4); number(28, sampleRate * 2, 4); number(32, 2, 2); number(34, 16, 2)
        text(36, "data"); number(40, samples.size * 2, 4)
        samples.forEachIndexed { i, sample -> number(44 + i * 2, sample.toInt(), 2) }
        return out
    }

    companion object {
        /** Mixes interleaved channels down to one. */
        fun mono(sampleRate: Int, channels: Int, interleaved: ShortArray): Pcm {
            if (channels == 1) return Pcm(sampleRate, interleaved)
            return Pcm(sampleRate, ShortArray(interleaved.size / channels) { frame ->
                var sum = 0
                for (c in 0 until channels) sum += interleaved[frame * channels + c]
                (sum / channels).toShort()
            })
        }

        fun isWav(bytes: ByteArray) = bytes.size > 12 && bytes.decodeToString(0, 4) == "RIFF"

        /** Reads 16-bit PCM WAV, the only kind among the cries. */
        fun fromWav(bytes: ByteArray): Pcm {
            fun number(at: Int, size: Int) = (0 until size).sumOf { (bytes[at + it].toInt() and 0xFF) shl (8 * it) }
            var at = 12
            var channels = 1
            var rate = 0
            while (at + 8 <= bytes.size) {
                val name = bytes.decodeToString(at, at + 4)
                val size = number(at + 4, 4)
                val body = at + 8
                if (name == "fmt ") {
                    require(number(body, 2) == 1 && number(body + 14, 2) == 16) { "Not 16-bit PCM" }
                    channels = number(body + 2, 2)
                    rate = number(body + 4, 4)
                } else if (name == "data") {
                    require(rate > 0) { "No format before the data" }
                    // Some files claim more data than they have.
                    val end = if (size < 0) bytes.size else minOf(body.toLong() + size, bytes.size.toLong()).toInt()
                    return mono(rate, channels, ShortArray((end - body) / 2) { number(body + it * 2, 2).toShort() })
                }
                at = body + size + (size and 1)
            }
            error("No sound in this WAV")
        }
    }
}
