package com.example.core

import kotlin.math.floor

class Rng(seed: Long) {
    private var state: Long = if (seed == 0L) -7046029254386353131L else seed

    fun nextLong(): Long {
        state = state xor (state shl 13)
        state = state xor (state ushr 7)
        state = state xor (state shl 17)
        return state
    }

    fun nextFloat(): Float {
        val bits = (nextLong() ushr 40).toInt()
        return bits / 16777216.0f
    }

    fun nextRange(min: Float, max: Float): Float = min + (max - min) * nextFloat()

    fun nextInt(bound: Int): Int {
        if (bound <= 1) return 0
        val v = (nextLong() ushr 1).toInt()
        return v % bound
    }

    companion object {
        fun hashString(input: String): Long {
            var hash = -3750763034362895579L // FNV-1a 64-bit offset
            for (i in input.indices) {
                hash = hash xor input[i].code.toLong()
                hash *= 1099511628211L
            }
            return if (hash == 0L) 1L else hash
        }

        fun hash2D(x: Int, y: Int, seed: Long): Float {
            var h = seed xor (x.toLong() * 374761393L) xor (y.toLong() * 668265263L)
            h = (h xor (h ushr 13)) * 1274126177L
            h = h xor (h ushr 16)
            return ((h ushr 8) and 0xFFFFFFL).toFloat() / 16777216.0f
        }

        fun valueNoise2D(x: Float, y: Float, seed: Long): Float {
            val xi = floor(x).toInt()
            val yi = floor(y).toInt()
            val xf = x - xi
            val yf = y - yi
            val u = xf * xf * (3f - 2f * xf)
            val v = yf * yf * (3f - 2f * yf)
            val n00 = hash2D(xi, yi, seed)
            val n10 = hash2D(xi + 1, yi, seed)
            val n01 = hash2D(xi, yi + 1, seed)
            val n11 = hash2D(xi + 1, yi + 1, seed)
            val nx0 = n00 + (n10 - n00) * u
            val nx1 = n01 + (n11 - n01) * u
            return nx0 + (nx1 - nx0) * v
        }

        fun fbm2D(x: Float, y: Float, seed: Long, octaves: Int = 4): Float {
            var sum = 0f
            var amp = 0.5f
            var freq = 1f
            var norm = 0f
            for (i in 0 until octaves) {
                sum += valueNoise2D(x * freq, y * freq, seed + i * 1013L) * amp
                norm += amp
                amp *= 0.5f
                freq *= 2f
            }
            return if (norm > 0f) sum / norm else 0f
        }
    }
}
