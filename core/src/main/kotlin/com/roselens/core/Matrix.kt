package com.roselens.core

/** Linear RGB or sRGB triple. Components are nominally in [0, 1]. */
data class Rgb(val r: Double, val g: Double, val b: Double) {
    fun map(f: (Double) -> Double) = Rgb(f(r), f(g), f(b))
    fun clamp01() = map { it.coerceIn(0.0, 1.0) }
}

/**
 * 3x3 matrix applied to column vectors [r, g, b]. Stored row-major:
 * element (row, col) is at index row * 3 + col.
 */
class Mat3(private val v: DoubleArray) {
    init {
        require(v.size == 9) { "Mat3 needs 9 elements, got ${v.size}" }
    }

    operator fun get(row: Int, col: Int): Double = v[row * 3 + col]

    operator fun plus(o: Mat3) = Mat3(DoubleArray(9) { v[it] + o.v[it] })

    operator fun minus(o: Mat3) = Mat3(DoubleArray(9) { v[it] - o.v[it] })

    operator fun times(scalar: Double) = Mat3(DoubleArray(9) { v[it] * scalar })

    operator fun times(o: Mat3) = Mat3(
        DoubleArray(9) { i ->
            val row = i / 3
            val col = i % 3
            (0 until 3).sumOf { k -> this[row, k] * o[k, col] }
        }
    )

    fun apply(c: Rgb): Rgb = Rgb(
        this[0, 0] * c.r + this[0, 1] * c.g + this[0, 2] * c.b,
        this[1, 0] * c.r + this[1, 1] * c.g + this[1, 2] * c.b,
        this[2, 0] * c.r + this[2, 1] * c.g + this[2, 2] * c.b,
    )

    /** Column-major floats, the layout GLSL / AGSL `float3x3` uniforms expect. */
    fun toColumnMajorFloats(): FloatArray = FloatArray(9) { i ->
        val col = i / 3
        val row = i % 3
        this[row, col].toFloat()
    }

    companion object {
        fun of(vararg values: Double): Mat3 = Mat3(values.copyOf())

        /** Element-wise linear blend: `a` at t = 0, `b` at t = 1. */
        fun lerp(a: Mat3, b: Mat3, t: Double): Mat3 = a * (1.0 - t) + b * t

        val IDENTITY = of(
            1.0, 0.0, 0.0,
            0.0, 1.0, 0.0,
            0.0, 0.0, 1.0,
        )
    }
}
